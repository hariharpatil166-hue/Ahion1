package eu.kanade.tachiyomi.data.cache

import android.content.Context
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
    val url: String? = null,
    val title: String,
    val chapterCount: Int,
    val updatedAt: Long,
)

/**
 * Inbuilt local cache storing manga name + chapter count on disk with:
 * - Weekly (7-day) refresh window so sources are never spammed
 * - Strict 1 manga per second (1000ms) rate-limited background fetcher
 * - Support for both library manga (by mangaId) and online/recommendation manga (by sourceId + url)
 */
object ChapterCountCache {

    private const val CACHE_FILE_NAME = "scorpion_chapter_count_cache_v2.json"
    private const val META_PREFS = "scorpion_chapter_count_cache_meta"
    private const val KEY_LAST_FULL_SYNC = "last_full_sync_ms"

    /** 7 days in milliseconds (weekly update window). */
    val WEEKLY_TTL_MS: Long = TimeUnit.DAYS.toMillis(7)

    /** Strict rate limit: 1 manga per second across all sources. */
    const val FETCH_INTERVAL_MS: Long = 1_000L

    @Volatile
    private var loaded = false

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fetchMutex = Mutex()
    private val inFlightKeys = ConcurrentHashMap.newKeySet<String>()

    private val _entries = MutableStateFlow<Map<String, CachedChapterCountEntry>>(emptyMap())
    val entries: StateFlow<Map<String, CachedChapterCountEntry>> = _entries.asStateFlow()

    fun libraryKey(mangaId: Long): String = "lib:$mangaId"
    fun onlineKey(sourceId: Long, url: String): String = "src:$sourceId:$url"

    private fun cacheFile(context: Context): File {
        return File(context.applicationContext.filesDir, CACHE_FILE_NAME)
    }

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            _entries.value = readFromDisk(context)
            loaded = true
        }
    }

    fun getLibraryChapterCount(mangaId: Long, fallbackCount: Int = 0): Int {
        return _entries.value[libraryKey(mangaId)]?.chapterCount ?: fallbackCount
    }

    fun getOnlineChapterCount(sourceId: Long, url: String): Int? {
        return _entries.value[onlineKey(sourceId, url)]?.chapterCount
    }

    fun isWeeklyRefreshDue(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)
        val lastSync = prefs.getLong(KEY_LAST_FULL_SYNC, 0L)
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
        val now = System.currentTimeMillis()
        if (!force && !isWeeklyRefreshDue(context, now) && _entries.value.size >= libraryManga.size) {
            return@withContext
        }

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
            if (force || stale || existing.chapterCount != count || existing.title != title) {
                val entry = CachedChapterCountEntry(
                    key = libKey,
                    mangaId = id,
                    sourceId = item.manga.source,
                    url = item.manga.url,
                    title = title,
                    chapterCount = count,
                    updatedAt = now,
                )
                updated[libKey] = entry
                updated[srcKey] = entry.copy(key = srcKey)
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
        }
    }

    /**
     * Enqueues online/recommendation mangas to have their chapter count fetched in the background
     * at a strict rate of **1 manga per second** (1000ms between requests).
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
                var dirty = false
                for ((sourceId, sManga) in toFetch) {
                    val key = onlineKey(sourceId, sManga.url)
                    try {
                        if (!isEntryStale(key)) continue
                        val source = sourceManager.get(sourceId) ?: continue
                        val chapters = runCatching { source.getChapterList(sManga) }.getOrNull()
                        if (chapters != null) {
                            val updated = _entries.value.toMutableMap()
                            updated[key] = CachedChapterCountEntry(
                                key = key,
                                sourceId = sourceId,
                                url = sManga.url,
                                title = sManga.title,
                                chapterCount = chapters.size,
                                updatedAt = System.currentTimeMillis(),
                            )
                            _entries.value = updated
                            dirty = true
                        }
                    } finally {
                        inFlightKeys.remove(key)
                    }
                    // Strictly 1 manga per second to prevent source rate-limiting / IP blocks
                    delay(FETCH_INTERVAL_MS)
                }
                if (dirty) {
                    writeToDisk(appContext, _entries.value)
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
                        url = obj.optString("url", "").ifBlank { null },
                        title = obj.optString("title", ""),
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
                    if (entry.url != null) put("url", entry.url)
                    put("title", entry.title)
                    put("count", entry.chapterCount)
                    put("updatedAt", entry.updatedAt)
                }
                arr.put(obj)
            }
            cacheFile(context).writeText(arr.toString())
        }
    }
}
