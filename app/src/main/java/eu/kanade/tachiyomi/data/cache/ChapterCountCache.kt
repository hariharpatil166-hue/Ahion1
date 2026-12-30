package eu.kanade.tachiyomi.data.cache

import android.content.Context
import eu.kanade.tachiyomi.source.isNovelSource
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import mihon.app.di.appGraph
import org.json.JSONArray
import org.json.JSONObject
import tachiyomi.domain.library.model.LibraryManga
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class CachedChapterCountEntry(
    val key: String,
    val mangaId: Long? = null,
    val sourceId: Long? = null,
    val sourceName: String? = null,
    val isNovel: Boolean? = null,
    val url: String? = null,
    val title: String,
    val thumbnailUrl: String? = null,
    val genre: String? = null,
    val chapterCount: Int,
    val updatedAt: Long,
)

/**
 * Inbuilt local cache storing manga/novel metadata + chapter count on disk with:
 * - Weekly (7-day) refresh window so sources are never spammed
 * - Strict 1 item per second (1000ms) rate-limited background fetcher
 * - Support for both library entries (by mangaId) and online/non-library entries (by sourceId + url)
 * - Offline inspection via [entries], [cacheVersion], [lastFullSyncMs], and [getDiskSizeBytes]
 */
object ChapterCountCache {

    private const val CACHE_FILE_NAME = "scorpion_chapter_count_cache_v2.json"
    private const val META_PREFS = "scorpion_chapter_count_cache_meta"
    private const val KEY_LAST_FULL_SYNC = "last_full_sync_ms"

    /** 7 days in milliseconds (weekly update window). */
    val WEEKLY_TTL_MS: Long = TimeUnit.DAYS.toMillis(7)

    /** Strict rate limit: 1 manga/novel per second across all sources. */
    const val FETCH_INTERVAL_MS: Long = 1_000L

    private const val DISK_FLUSH_BATCH_SIZE = 5

    @Volatile
    private var loaded = false

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fetchMutex = Mutex()
    private val inFlightKeys = ConcurrentHashMap.newKeySet<String>()

    private val _entries = MutableStateFlow<Map<String, CachedChapterCountEntry>>(emptyMap())
    val entries: StateFlow<Map<String, CachedChapterCountEntry>> = _entries.asStateFlow()

    private val _cacheVersion = MutableStateFlow(0L)
    val cacheVersion: StateFlow<Long> = _cacheVersion.asStateFlow()

    private val _isFetchingOnline = MutableStateFlow(false)
    val isFetchingOnline: StateFlow<Boolean> = _isFetchingOnline.asStateFlow()

    private val _fetchProgressText = MutableStateFlow("")
    val fetchProgressText: StateFlow<String> = _fetchProgressText.asStateFlow()

    private fun bumpVersion() {
        _cacheVersion.value = _cacheVersion.value + 1L
    }

    fun libraryKey(mangaId: Long): String = "lib:$mangaId"
    fun onlineKey(sourceId: Long, url: String): String = "src:$sourceId:$url"

    private fun cacheFile(context: Context): File {
        return File(context.applicationContext.filesDir, CACHE_FILE_NAME)
    }

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val diskEntries = readFromDisk(context)
            _entries.value = diskEntries
            loaded = true
            if (diskEntries.isNotEmpty()) {
                bumpVersion()
            }
        }
    }

    fun getLibraryChapterCount(mangaId: Long, fallbackCount: Int = 0): Int {
        return _entries.value[libraryKey(mangaId)]?.chapterCount ?: fallbackCount
    }

    fun getOnlineChapterCount(sourceId: Long, url: String): Int? {
        return _entries.value[onlineKey(sourceId, url)]?.chapterCount
    }

    /**
     * Resolves the best cached chapter count for a library entry by comparing both
     * the library key (`lib:<id>`) and the online source key (`src:<sourceId>:<url>`).
     * Prefers a non-zero cached online count over a 0-chapter library entry, otherwise picks
     * whichever entry was updated most recently, falling back to [fallbackCount] if uncached.
     */
    fun getEffectiveChapterCount(
        mangaId: Long,
        sourceId: Long?,
        url: String?,
        fallbackCount: Int = 0,
    ): Int {
        val map = _entries.value
        val libEntry = map[libraryKey(mangaId)]
        val srcEntry = if (sourceId != null && !url.isNullOrBlank()) {
            map[onlineKey(sourceId, url)]
        } else {
            null
        }
        val chosen = when {
            libEntry == null -> srcEntry
            srcEntry == null -> libEntry
            libEntry.chapterCount == 0 && srcEntry.chapterCount > 0 -> srcEntry
            srcEntry.updatedAt > libEntry.updatedAt -> srcEntry
            else -> libEntry
        }
        return chosen?.chapterCount ?: fallbackCount
    }

    fun lastFullSyncMs(context: Context): Long {
        return context.applicationContext
            .getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_FULL_SYNC, 0L)
    }

    fun getDiskSizeBytes(context: Context): Long {
        return runCatching {
            val file = cacheFile(context)
            if (file.exists()) file.length() else 0L
        }.getOrDefault(0L)
    }

    fun isWeeklyRefreshDue(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val lastSync = lastFullSyncMs(context)
        return lastSync <= 0L || (nowMs - lastSync) >= WEEKLY_TTL_MS
    }

    fun isEntryStale(key: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val entry = _entries.value[key] ?: return true
        return (nowMs - entry.updatedAt) >= WEEKLY_TTL_MS
    }

    /**
     * Syncs the cache from the already-loaded local [libraryManga] list (zero network calls).
     * Refreshes entries that are missing, changed, or older than 7 days.
     */
    suspend fun syncFromLibrary(
        context: Context,
        libraryManga: List<LibraryManga>,
        force: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        ensureLoaded(context)
        if (libraryManga.isEmpty() && !force) {
            return@withContext
        }
        val now = System.currentTimeMillis()
        if (!force && !isWeeklyRefreshDue(context, now) && _entries.value.size >= libraryManga.size) {
            return@withContext
        }

        val sourceManager = runCatching { context.applicationContext.appGraph.sourceManager }.getOrNull()
        val updated = _entries.value.toMutableMap()
        var changed = false

        for (item in libraryManga) {
            val id = item.manga.id
            val count = item.totalChapters.toInt().coerceAtLeast(0)
            val title = item.manga.title
            val libKey = libraryKey(id)
            val srcKey = onlineKey(item.manga.source, item.manga.url)

            val existing = updated[libKey]
            val stale = existing == null || (now - existing.updatedAt) >= WEEKLY_TTL_MS
            val missingMeta = existing != null && (existing.isNovel == null || existing.sourceName.isNullOrBlank())
            if (force || stale || missingMeta || existing.chapterCount != count || existing.title != title) {
                val srcName = existing?.sourceName?.takeIf { it.isNotBlank() }
                    ?: runCatching { sourceManager?.getOrStub(item.manga.source)?.name }.getOrNull()
                val genreStr = item.manga.genre?.takeIf { it.isNotEmpty() }?.joinToString(", ")
                val entry = CachedChapterCountEntry(
                    key = libKey,
                    mangaId = id,
                    sourceId = item.manga.source,
                    sourceName = srcName,
                    isNovel = item.manga.isNovel,
                    url = item.manga.url,
                    title = title,
                    thumbnailUrl = item.manga.thumbnailUrl ?: existing?.thumbnailUrl,
                    genre = genreStr ?: existing?.genre,
                    chapterCount = count,
                    updatedAt = now,
                )
                updated[libKey] = entry

                // Keep a fresh non-zero online count intact if DB chapters haven't been fetched yet
                val srcExisting = updated[srcKey]
                val srcStale = srcExisting == null || (now - srcExisting.updatedAt) >= WEEKLY_TTL_MS
                if (count > 0 || srcExisting == null || srcStale || srcExisting.chapterCount == 0) {
                    updated[srcKey] = entry.copy(key = srcKey)
                }
                changed = true
            }
        }

        if (changed || force) {
            _entries.value = updated
            writeToDisk(context, updated)
            context.applicationContext
                .getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LAST_FULL_SYNC, now)
                .apply()
            bumpVersion()
        }
    }

    /**
     * Removes a single cached entry from memory and disk (offline action).
     */
    suspend fun deleteEntry(context: Context, key: String) = withContext(Dispatchers.IO) {
        ensureLoaded(context)
        val current = _entries.value
        if (key !in current) return@withContext
        val updated = current - key
        _entries.value = updated
        writeToDisk(context, updated)
        bumpVersion()
    }

    /**
     * Clears the entire chapter count cache from memory and disk (offline action).
     */
    suspend fun clearCache(context: Context) = withContext(Dispatchers.IO) {
        ensureLoaded(context)
        _entries.value = emptyMap()
        runCatching {
            val file = cacheFile(context)
            if (file.exists()) file.delete()
        }
        context.applicationContext
            .getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_LAST_FULL_SYNC)
            .apply()
        bumpVersion()
    }

    /**
     * Enqueues online/recommendation mangas & novels to have their chapter count fetched in the background
     * at a strict rate of **1 item per second** (1000ms between requests).
     * Entries already cached within the last 7 days are skipped automatically.
     */
    fun enqueueOnlineFetch(
        context: Context,
        items: List<Pair<Long, SManga>>,
    ) {
        val appContext = context.applicationContext
        ensureLoaded(appContext)
        val now = System.currentTimeMillis()

        val toFetch = items.filter { (sourceId, sManga) ->
            val key = onlineKey(sourceId, sManga.url)
            isEntryStale(key, now) && inFlightKeys.add(key)
        }
        if (toFetch.isEmpty()) return

        scope.launch {
            fetchMutex.withLock {
                val sourceManager = appContext.appGraph.sourceManager
                var pendingFlushCount = 0
                val total = toFetch.size
                _isFetchingOnline.value = true
                try {
                    for ((index, pair) in toFetch.withIndex()) {
                        val (sourceId, sManga) = pair
                        val key = onlineKey(sourceId, sManga.url)
                        _fetchProgressText.value = "Fetching ${index + 1}/$total (1/s)"
                        try {
                            if (!isEntryStale(key)) continue
                            val source = sourceManager.get(sourceId) ?: continue
                            val chapters = runCatching { source.getChapterList(sManga) }.getOrNull()
                            if (chapters != null) {
                                val updated = _entries.value.toMutableMap()
                                updated[key] = CachedChapterCountEntry(
                                    key = key,
                                    sourceId = sourceId,
                                    sourceName = source.name,
                                    isNovel = source.isNovelSource(),
                                    url = sManga.url,
                                    title = sManga.title,
                                    thumbnailUrl = sManga.thumbnail_url,
                                    genre = sManga.genre,
                                    chapterCount = chapters.size,
                                    updatedAt = System.currentTimeMillis(),
                                )
                                _entries.value = updated
                                bumpVersion()
                                pendingFlushCount++
                                if (pendingFlushCount >= DISK_FLUSH_BATCH_SIZE) {
                                    writeToDisk(appContext, updated)
                                    pendingFlushCount = 0
                                }
                            }
                        } finally {
                            inFlightKeys.remove(key)
                        }
                        // Strictly 1 item per second to prevent source rate-limiting / IP blocks
                        delay(FETCH_INTERVAL_MS)
                    }
                    if (pendingFlushCount > 0) {
                        writeToDisk(appContext, _entries.value)
                    }
                } finally {
                    _isFetchingOnline.value = false
                    _fetchProgressText.value = ""
                }
            }
        }
    }

    private fun readFromDisk(context: Context): Map<String, CachedChapterCountEntry> {
        return runCatching {
            val file = cacheFile(context)
            if (!file.exists()) return emptyMap()
            val arr = JSONArray(file.readText())
            val map = HashMap<String, CachedChapterCountEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val key = obj.optString("key", "")
                if (key.isNotBlank()) {
                    map[key] = CachedChapterCountEntry(
                        key = key,
                        mangaId = if (obj.has("mangaId") && !obj.isNull("mangaId")) obj.getLong("mangaId") else null,
                        sourceId = if (obj.has("sourceId") && !obj.isNull("sourceId")) obj.getLong("sourceId") else null,
                        sourceName = obj.optString("sourceName", "").ifBlank { null },
                        isNovel = if (obj.has("isNovel") && !obj.isNull("isNovel")) obj.getBoolean("isNovel") else null,
                        url = obj.optString("url", "").ifBlank { null },
                        title = obj.optString("title", ""),
                        thumbnailUrl = obj.optString("thumbnailUrl", "").ifBlank { null },
                        genre = obj.optString("genre", "").ifBlank { null },
                        chapterCount = obj.optInt("count", 0),
                        updatedAt = obj.optLong("updatedAt", 0L),
                    )
                }
            }
            map
        }.getOrDefault(emptyMap())
    }

    private fun writeToDisk(context: Context, map: Map<String, CachedChapterCountEntry>) {
        runCatching {
            val arr = JSONArray()
            for (entry in map.values) {
                val obj = JSONObject().apply {
                    put("key", entry.key)
                    if (entry.mangaId != null) put("mangaId", entry.mangaId)
                    if (entry.sourceId != null) put("sourceId", entry.sourceId)
                    if (!entry.sourceName.isNullOrBlank()) put("sourceName", entry.sourceName)
                    if (entry.isNovel != null) put("isNovel", entry.isNovel)
                    if (entry.url != null) put("url", entry.url)
                    put("title", entry.title)
                    if (!entry.thumbnailUrl.isNullOrBlank()) put("thumbnailUrl", entry.thumbnailUrl)
                    if (!entry.genre.isNullOrBlank()) put("genre", entry.genre)
                    put("count", entry.chapterCount)
                    put("updatedAt", entry.updatedAt)
                }
                arr.put(obj)
            }
            cacheFile(context).writeText(arr.toString())
        }
    }
}
