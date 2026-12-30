package eu.kanade.presentation.manga.components

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton
import tachiyomi.domain.category.model.Category
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import eu.kanade.tachiyomi.data.cache.ChapterCountCache
import eu.kanade.tachiyomi.source.isNovelSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.ui.library.FilteredLibraryStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import mihon.app.di.appGraph
import mihon.domain.manga.model.toDomainManga
import org.json.JSONArray
import org.json.JSONObject
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaCover as MangaCoverModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * SharedPreferences-backed settings for recommendations:
 * - Global ON/OFF toggle for library recommendations
 * - Per-category disable list
 * - 18+ / NSFW filter (ON by default)
 * - Expand/collapse state of the Home carousel
 */
enum class SourceFilterMode {
    INCLUDE,
    EXCLUDE,
}

object RecommendationPrefs {
    private const val PREFS_NAME = "manga_recommendations_prefs"
    private const val KEY_HOME_EXPANDED = "home_recommendations_expanded"
    private const val KEY_LIBRARY_ENABLED = "library_recommendations_enabled"
    private const val KEY_DISABLED_CATEGORIES = "disabled_recommendation_categories"
    private const val KEY_HIDE_NSFW = "hide_nsfw_recommendations"
    private const val KEY_SELECTED_SOURCES = "selected_recommendation_sources"
    private const val KEY_EXCLUDED_SOURCES = "excluded_recommendation_sources"
    private const val KEY_SOURCE_FILTER_MODE = "recommendation_source_filter_mode"
    private const val KEY_MIN_CHAPTERS = "recommendation_min_chapters"

    private var loaded = false

    private val _homeExpanded = MutableStateFlow(true)
    val homeExpanded: StateFlow<Boolean> = _homeExpanded.asStateFlow()

    private val _libraryRecommendationsEnabled = MutableStateFlow(true)
    val libraryRecommendationsEnabled: StateFlow<Boolean> = _libraryRecommendationsEnabled.asStateFlow()

    private val _disabledCategoryIds = MutableStateFlow<Set<Long>>(emptySet())
    val disabledCategoryIds: StateFlow<Set<Long>> = _disabledCategoryIds.asStateFlow()

    private val _hideNsfwRecommendations = MutableStateFlow(true)
    val hideNsfwRecommendations: StateFlow<Boolean> = _hideNsfwRecommendations.asStateFlow()

    /** Empty set = all enabled online sources (in INCLUDE mode). Non-empty = only those selected source IDs. */
    private val _selectedSourceIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedSourceIds: StateFlow<Set<Long>> = _selectedSourceIds.asStateFlow()

    /** Sources explicitly hidden/excluded in EXCLUDE mode. */
    private val _excludedSourceIds = MutableStateFlow<Set<Long>>(emptySet())
    val excludedSourceIds: StateFlow<Set<Long>> = _excludedSourceIds.asStateFlow()

    private val _sourceFilterMode = MutableStateFlow(SourceFilterMode.EXCLUDE)
    val sourceFilterMode: StateFlow<SourceFilterMode> = _sourceFilterMode.asStateFlow()

    /** Minimum chapter count filter for recommendations (0 = Off). */
    private val _minChaptersFilter = MutableStateFlow(0)
    val minChaptersFilter: StateFlow<Int> = _minChaptersFilter.asStateFlow()

    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _homeExpanded.value = prefs.getBoolean(KEY_HOME_EXPANDED, true)
        _libraryRecommendationsEnabled.value = prefs.getBoolean(KEY_LIBRARY_ENABLED, true)
        _hideNsfwRecommendations.value = prefs.getBoolean(KEY_HIDE_NSFW, true)
        val rawSet = prefs.getStringSet(KEY_DISABLED_CATEGORIES, emptySet()).orEmpty()
        _disabledCategoryIds.value = rawSet.mapNotNull { it.toLongOrNull() }.toSet()
        val rawSources = prefs.getStringSet(KEY_SELECTED_SOURCES, emptySet()).orEmpty()
        _selectedSourceIds.value = rawSources.mapNotNull { it.toLongOrNull() }.toSet()
        val rawExcluded = prefs.getStringSet(KEY_EXCLUDED_SOURCES, emptySet()).orEmpty()
        _excludedSourceIds.value = rawExcluded.mapNotNull { it.toLongOrNull() }.toSet()
        val savedMode = prefs.getString(KEY_SOURCE_FILTER_MODE, null)
        _sourceFilterMode.value = when (savedMode) {
            SourceFilterMode.INCLUDE.name -> SourceFilterMode.INCLUDE
            SourceFilterMode.EXCLUDE.name -> SourceFilterMode.EXCLUDE
            else -> if (_selectedSourceIds.value.isNotEmpty()) SourceFilterMode.INCLUDE else SourceFilterMode.EXCLUDE
        }
        _minChaptersFilter.value = prefs.getInt(KEY_MIN_CHAPTERS, 0).coerceAtLeast(0)
    }

    fun toggleHomeExpanded(context: Context) {
        ensureLoaded(context)
        val next = !_homeExpanded.value
        _homeExpanded.value = next
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HOME_EXPANDED, next)
            .apply()
    }

    fun setLibraryRecommendationsEnabled(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        _libraryRecommendationsEnabled.value = enabled
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LIBRARY_ENABLED, enabled)
            .apply()
    }

    fun setHideNsfwRecommendations(context: Context, hide: Boolean) {
        ensureLoaded(context)
        _hideNsfwRecommendations.value = hide
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HIDE_NSFW, hide)
            .apply()
    }

    fun setSelectedSourceIds(context: Context, sourceIds: Set<Long>) {
        ensureLoaded(context)
        _selectedSourceIds.value = sourceIds
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_SELECTED_SOURCES, sourceIds.map { it.toString() }.toSet())
            .apply()
    }

    fun toggleSourceSelected(context: Context, sourceId: Long) {
        ensureLoaded(context)
        val updated = _selectedSourceIds.value.toMutableSet()
        if (sourceId in updated) {
            updated.remove(sourceId)
        } else {
            updated.add(sourceId)
        }
        setSelectedSourceIds(context, updated)
    }

    fun setExcludedSourceIds(context: Context, sourceIds: Set<Long>) {
        ensureLoaded(context)
        _excludedSourceIds.value = sourceIds
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_EXCLUDED_SOURCES, sourceIds.map { it.toString() }.toSet())
            .apply()
    }

    fun toggleSourceExcluded(context: Context, sourceId: Long) {
        ensureLoaded(context)
        val updated = _excludedSourceIds.value.toMutableSet()
        if (sourceId in updated) {
            updated.remove(sourceId)
        } else {
            updated.add(sourceId)
        }
        setExcludedSourceIds(context, updated)
    }

    fun setMinChaptersFilter(context: Context, minChapters: Int) {
        ensureLoaded(context)
        val clamped = minChapters.coerceAtLeast(0)
        _minChaptersFilter.value = clamped
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_MIN_CHAPTERS, clamped)
            .apply()
    }

    fun setSourceFilterMode(context: Context, mode: SourceFilterMode) {
        ensureLoaded(context)
        _sourceFilterMode.value = mode
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SOURCE_FILTER_MODE, mode.name)
            .apply()
    }

    fun isSourceAllowed(
        sourceId: Long,
        mode: SourceFilterMode = _sourceFilterMode.value,
        included: Set<Long> = _selectedSourceIds.value,
        excluded: Set<Long> = _excludedSourceIds.value,
    ): Boolean {
        return when (mode) {
            SourceFilterMode.INCLUDE -> included.isEmpty() || sourceId in included
            SourceFilterMode.EXCLUDE -> sourceId !in excluded
        }
    }

    fun sourceFilterCacheTag(
        mode: SourceFilterMode = _sourceFilterMode.value,
        included: Set<Long> = _selectedSourceIds.value,
        excluded: Set<Long> = _excludedSourceIds.value,
    ): String {
        val activeSet = if (mode == SourceFilterMode.INCLUDE) included else excluded
        if (activeSet.isEmpty()) return "all"
        val hash = activeSet.sorted().joinToString(",").hashCode().toUInt().toString(16)
        return "${mode.name.lowercase()}_$hash"
    }

    fun setCategoryRecommendationsEnabled(context: Context, categoryId: Long, enabled: Boolean) {
        ensureLoaded(context)
        val updated = _disabledCategoryIds.value.toMutableSet()
        if (enabled) {
            updated.remove(categoryId)
        } else {
            updated.add(categoryId)
        }
        _disabledCategoryIds.value = updated
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_DISABLED_CATEGORIES, updated.map { it.toString() }.toSet())
            .apply()
    }
}

/**
 * Filters out 18+ / NSFW sources and titles when the user enables the 18+ filter.
 */
object RecommendationNsfwFilter {

    private val nsfwGenres = setOf(
        "hentai",
        "adult",
        "erotica",
        "smut",
        "pornographic",
        "pornhwa",
        "18+",
        "r18",
        "r-18",
        "nsfw",
        "erotic",
        "xxx",
        "doujinshi",
        "netorare",
        "ntr",
        "incest",
        "ahegao",
    )

    private val nsfwSourceKeywords = listOf(
        "hentai",
        "nhentai",
        "e-hentai",
        "exhentai",
        "hitomi",
        "hanime",
        "pornhwa",
        "manytoon",
        "hiperdex",
        "toonily",
        "18+",
        "nsfw",
        "adult",
        "erotic",
        "xxx",
        "doujin",
        "pururin",
        "tsumino",
        "luscious",
        "fakku",
        "imhentai",
        "asmhentai",
        "9hentai",
        "3hentai",
        "hentaifox",
        "hentainexus",
        "toomics",
        "webtoon xyz",
    )

    private val nsfwTitleKeywords = listOf(
        "[18+]",
        "(18+)",
        "18+",
        "hentai",
        "nsfw",
        "r-18",
        "r18",
        "pornhwa",
        "uncensored",
        "milf",
        "stepmom",
        "step-mom",
        "sex ",
    )

    fun isNsfwSourceName(sourceName: String?): Boolean {
        val lower = sourceName?.trim()?.lowercase() ?: return false
        return nsfwSourceKeywords.any { lower.contains(it) }
    }

    fun isNsfwManga(manga: Manga): Boolean {
        val genres = manga.genre.orEmpty()
        if (genres.any { g ->
                val lower = g.trim().lowercase()
                lower in nsfwGenres || nsfwGenres.any { lower.contains(it) }
            }
        ) {
            return true
        }
        val titleLower = manga.title.lowercase()
        return nsfwTitleKeywords.any { titleLower.contains(it) }
    }

    fun isNsfwSManga(sManga: SManga, sourceName: String? = null): Boolean {
        if (isNsfwSourceName(sourceName)) return true
        val rawGenre = sManga.genre.orEmpty().lowercase()
        if (rawGenre.isNotBlank() && nsfwGenres.any { rawGenre.contains(it) }) {
            return true
        }
        val titleLower = sManga.title.lowercase()
        return nsfwTitleKeywords.any { titleLower.contains(it) }
    }
}

/**
 * Lightweight disk cache in [Context.getCacheDir] so Discover & Cinematic Hub recommendations
 * render immediately on open while fresh data loads in the background.
 */
object RecommendationCache {

    private fun cacheFile(context: Context, name: String): File {
        val dir = File(context.cacheDir, "scorpion_recs_cache")
        if (!dir.exists()) dir.mkdirs()
        val safeName = name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(dir, "$safeName.json")
    }

    fun saveOnlineRecommendations(
        context: Context,
        key: String,
        items: List<OnlineSourceRecommendation>,
    ) {
        runCatching {
            val arr = JSONArray()
            for (item in items) {
                val obj = JSONObject().apply {
                    put("sourceId", item.sourceId)
                    put("sourceName", item.sourceName)
                    put("isNovel", item.isNovel)
                    put("url", item.sManga.url)
                    put("title", item.sManga.title)
                    put("thumbnailUrl", item.sManga.thumbnail_url ?: "")
                    put("genre", item.sManga.genre ?: "")
                }
                arr.put(obj)
            }
            cacheFile(context, key).writeText(arr.toString())
        }
    }

    fun loadOnlineRecommendations(
        context: Context,
        key: String,
    ): List<OnlineSourceRecommendation> {
        return runCatching {
            val file = cacheFile(context, key)
            if (!file.exists()) return emptyList()
            val arr = JSONArray(file.readText())
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val sManga = SManga.create().apply {
                        url = obj.optString("url", "")
                        title = obj.optString("title", "")
                        thumbnail_url = obj.optString("thumbnailUrl", "").ifBlank { null }
                        genre = obj.optString("genre", "").ifBlank { null }
                    }
                    if (sManga.url.isNotBlank() && sManga.title.isNotBlank()) {
                        add(
                            OnlineSourceRecommendation(
                                sourceId = obj.getLong("sourceId"),
                                sourceName = obj.optString("sourceName", "Source"),
                                isNovel = obj.optBoolean("isNovel", false),
                                sManga = sManga,
                            ),
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    data class CachedRecommendationBucket(
        val key: String,
        val label: String,
        val itemCount: Int,
        val updatedAt: Long,
        val sizeBytes: Long,
        val items: List<OnlineSourceRecommendation>,
    )

    private fun cacheDir(context: Context): File {
        return File(context.cacheDir, "scorpion_recs_cache")
    }

    fun listCachedBuckets(context: Context): List<CachedRecommendationBucket> {
        return runCatching {
            val dir = cacheDir(context)
            if (!dir.exists()) return emptyList()
            val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".json") } ?: return emptyList()
            files.mapNotNull { file ->
                val rawKey = file.name.removeSuffix(".json")
                val parsed = loadOnlineRecommendations(context, rawKey)
                CachedRecommendationBucket(
                    key = rawKey,
                    label = formatBucketLabel(rawKey),
                    itemCount = parsed.size,
                    updatedAt = file.lastModified(),
                    sizeBytes = file.length(),
                    items = parsed,
                )
            }.sortedByDescending { it.updatedAt }
        }.getOrDefault(emptyList())
    }

    fun totalDiskSizeBytes(context: Context): Long {
        return runCatching {
            val dir = cacheDir(context)
            if (!dir.exists()) return 0L
            dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
                ?.sumOf { it.length() }
                ?: 0L
        }.getOrDefault(0L)
    }

    fun deleteBucket(context: Context, key: String) {
        runCatching {
            val file = cacheFile(context, key)
            if (file.exists()) file.delete()
        }
    }

    fun clearAll(context: Context) {
        runCatching {
            val dir = cacheDir(context)
            if (dir.exists()) {
                dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }?.forEach { it.delete() }
            }
        }
    }

    fun removeItemFromAllBuckets(context: Context, sourceId: Long, url: String) {
        runCatching {
            val dir = cacheDir(context)
            if (!dir.exists()) return
            val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".json") } ?: return
            for (file in files) {
                val rawKey = file.name.removeSuffix(".json")
                val existing = loadOnlineRecommendations(context, rawKey)
                val filtered = existing.filterNot { it.sourceId == sourceId && it.sManga.url == url }
                if (filtered.size != existing.size) {
                    if (filtered.isEmpty()) {
                        file.delete()
                    } else {
                        saveOnlineRecommendations(context, rawKey, filtered)
                    }
                }
            }
        }
    }

    private fun formatBucketLabel(rawKey: String): String {
        val parts = rawKey.split("_").filter { it.isNotBlank() }
        val mode = when {
            rawKey.startsWith("discover_tab") -> "Discover"
            rawKey.startsWith("cinematic") -> "Cinematic"
            else -> "Cache"
        }
        val rating = when {
            "_sfw" in rawKey -> "SFW"
            "_all" in rawKey -> "All"
            else -> null
        }
        val topic = if (rawKey.startsWith("cinematic") && parts.size >= 4) {
            parts.last().replaceFirstChar { it.uppercase() }
        } else {
            null
        }
        return buildString {
            append(mode)
            if (!topic.isNullOrBlank()) append(" • ").append(topic)
            if (rating != null) append(" (").append(rating).append(")")
        }
    }
}

data class RecommendedManga(
    val manga: Manga,
    val matchPercent: Int,
    val sharedGenres: List<String>,
)

data class OnlineSourceRecommendation(
    val sourceId: Long,
    val sourceName: String,
    val isNovel: Boolean,
    val sManga: SManga,
)

data class HomeRecommendationResult(
    val topGenres: List<String>,
    val items: List<RecommendedManga>,
)

/**
 * Lightweight, offline genre-matching recommendation engine.
 */
object MangaRecommendationEngine {

    private val genericTags = setOf(
        "manga",
        "manhwa",
        "manhua",
        "webtoon",
        "long strip",
        "full color",
        "official colored",
        "adaptation",
        "ongoing",
        "completed",
        "web comic",
        "novel",
        "light novel",
    )

    private fun normalizeGenres(raw: List<String>?): Map<String, String> {
        if (raw.isNullOrEmpty()) return emptyMap()
        val map = LinkedHashMap<String, String>()
        for (tag in raw) {
            val trimmed = tag.trim()
            if (trimmed.isNotEmpty()) {
                val key = trimmed.lowercase()
                map.putIfAbsent(key, trimmed)
            }
        }
        val filtered = map.filterKeys { it !in genericTags }
        return if (filtered.isNotEmpty()) filtered else map
    }

    fun recommendSimilarByGenre(
        target: Manga,
        candidates: List<Manga>,
        hideNsfw: Boolean = true,
        limit: Int = 12,
    ): List<RecommendedManga> {
        val targetGenres = normalizeGenres(target.genre)
        if (targetGenres.isEmpty()) return emptyList()

        val targetAuthor = target.author?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val targetArtist = target.artist?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }

        return candidates.asSequence()
            .filter { it.id != target.id && it.isNovel == target.isNovel }
            .filter { !hideNsfw || !RecommendationNsfwFilter.isNsfwManga(it) }
            .mapNotNull { candidate ->
                val candGenres = normalizeGenres(candidate.genre)
                if (candGenres.isEmpty()) return@mapNotNull null

                val sharedKeys = targetGenres.keys.intersect(candGenres.keys)
                if (sharedKeys.isEmpty()) return@mapNotNull null

                val unionSize = (targetGenres.size + candGenres.size - sharedKeys.size).coerceAtLeast(1)
                val jaccard = sharedKeys.size.toDouble() / unionSize.toDouble()
                val coverage = sharedKeys.size.toDouble() / targetGenres.size.toDouble()
                var score = (jaccard * 0.55) + (coverage * 0.45)

                val candAuthor = candidate.author?.trim()?.lowercase()
                val candArtist = candidate.artist?.trim()?.lowercase()
                if (targetAuthor != null && candAuthor == targetAuthor) score += 0.12
                if (targetArtist != null && candArtist == targetArtist) score += 0.08

                val matchPercent = (score * 100.0).roundToInt().coerceIn(25, 99)
                val displayShared = sharedKeys.mapNotNull { targetGenres[it] }.take(3)

                RecommendedManga(
                    manga = candidate,
                    matchPercent = matchPercent,
                    sharedGenres = displayShared,
                )
            }
            .sortedWith(
                compareByDescending<RecommendedManga> { it.matchPercent }
                    .thenByDescending { it.sharedGenres.size },
            )
            .take(limit)
            .toList()
    }

    fun recommendForHomeScreen(
        libraryManga: List<LibraryManga>,
        entryRanks: Map<Long, Int>,
        selectedGenre: String? = null,
        hideNsfw: Boolean = true,
        minChapters: Int = 0,
        limit: Int = 12,
    ): HomeRecommendationResult {
        val eligible = libraryManga.filter { item ->
            (!hideNsfw || !RecommendationNsfwFilter.isNsfwManga(item.manga)) &&
                (minChapters <= 0 || ChapterCountCache.getLibraryChapterCount(item.manga.id, item.totalChapters.toInt()) >= minChapters)
        }

        if (eligible.size < 2) {
            return HomeRecommendationResult(emptyList(), emptyList())
        }

        val genreWeights = mutableMapOf<String, Double>()
        val displayNames = mutableMapOf<String, String>()

        for (item in eligible) {
            val genres = normalizeGenres(item.manga.genre)
            if (genres.isEmpty()) continue

            val rank = entryRanks[item.manga.id]
            val rankBonus = when {
                rank != null && rank <= 3 -> 4.0
                rank != null && rank <= 10 -> 2.5
                rank != null -> 1.5
                else -> 0.0
            }
            val readBonus = when {
                item.lastRead != null -> 2.0
                item.readCount > 0L -> 1.5
                else -> 0.5
            }
            val weight = rankBonus + readBonus

            for ((key, display) in genres) {
                genreWeights[key] = (genreWeights[key] ?: 0.0) + weight
                displayNames.putIfAbsent(key, display)
            }
        }

        if (genreWeights.isEmpty()) {
            return HomeRecommendationResult(emptyList(), emptyList())
        }

        val topGenreKeys = genreWeights.entries
            .sortedByDescending { it.value }
            .take(6)
            .map { it.key }
        val topGenres = topGenreKeys.mapNotNull { displayNames[it] }
        val maxGenreWeight = genreWeights.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        val selectedKey = selectedGenre?.trim()?.lowercase()

        val scored = eligible.asSequence()
            .filter { it.unreadCount > 0 || it.totalChapters == 0L }
            .mapNotNull { item ->
                val genres = normalizeGenres(item.manga.genre)
                if (genres.isEmpty()) return@mapNotNull null

                if (selectedKey != null && selectedKey !in genres) {
                    return@mapNotNull null
                }

                val matchingKeys = genres.keys.filter { it in genreWeights }
                if (matchingKeys.isEmpty()) return@mapNotNull null

                val avgNormalized = matchingKeys
                    .map { (genreWeights[it] ?: 0.0) / maxGenreWeight }
                    .average()
                val breadthBonus = (matchingKeys.size.coerceAtMost(4) / 4.0) * 0.25
                val unstartedBonus = if (item.readCount == 0L) 0.12 else 0.0
                val score = (avgNormalized * 0.68) + breadthBonus + unstartedBonus
                val matchPercent = (score * 100.0).roundToInt().coerceIn(40, 99)

                val topMatched = matchingKeys
                    .sortedByDescending { genreWeights[it] ?: 0.0 }
                    .mapNotNull { displayNames[it] }
                    .take(2)

                RecommendedManga(
                    manga = item.manga,
                    matchPercent = matchPercent,
                    sharedGenres = topMatched,
                )
            }
            .sortedWith(
                compareByDescending<RecommendedManga> { it.matchPercent }
                    .thenByDescending { it.sharedGenres.size },
            )
            .take(limit)
            .toList()

        return HomeRecommendationResult(
            topGenres = topGenres,
            items = scored,
        )
    }
}

/**
 * Collapsible Obsidian-styled Home Screen recommendation carousel.
 */
@Composable
fun HomeRecommendationsSection(
    libraryManga: List<LibraryManga>,
    onClickManga: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        RecommendationPrefs.ensureLoaded(context)
        FilteredLibraryStore.ensureLoaded(context)
    }

    LaunchedEffect(libraryManga) {
        ChapterCountCache.syncFromLibrary(context, libraryManga)
    }
    val expanded by RecommendationPrefs.homeExpanded.collectAsState()
    val hideNsfw by RecommendationPrefs.hideNsfwRecommendations.collectAsState()
    val minChapters by RecommendationPrefs.minChaptersFilter.collectAsState()
    val entryRanks by FilteredLibraryStore.entryRanks.collectAsState()
    var selectedGenre by remember { mutableStateOf<String?>(null) }

    val result = remember(libraryManga, entryRanks, selectedGenre, hideNsfw, minChapters) {
        MangaRecommendationEngine.recommendForHomeScreen(
            libraryManga = libraryManga,
            entryRanks = entryRanks,
            selectedGenre = selectedGenre,
            hideNsfw = hideNsfw,
            minChapters = minChapters,
        )
    }

    if (result.topGenres.isEmpty() && result.items.isEmpty()) return

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF141823).copy(alpha = 0.88f) else MaterialTheme.colorScheme.surfaceContainerLow
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.10f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val accent = if (isDark) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { RecommendationPrefs.toggleHomeExpanded(context) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Recommended for You",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (result.topGenres.isNotEmpty()) {
                        Text(
                            text = "Based on ${result.topGenres.take(3).joinToString(" • ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Hide recommendations" else "Show recommendations",
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    if (result.topGenres.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            item {
                                GenreFilterPill(
                                    label = "For You",
                                    selected = selectedGenre == null,
                                    accent = accent,
                                    onClick = { selectedGenre = null },
                                )
                            }
                            items(result.topGenres) { genre ->
                                GenreFilterPill(
                                    label = genre,
                                    selected = selectedGenre.equals(genre, ignoreCase = true),
                                    accent = accent,
                                    onClick = {
                                        selectedGenre = if (selectedGenre.equals(genre, ignoreCase = true)) {
                                            null
                                        } else {
                                            genre
                                        }
                                    },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    if (result.items.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(
                                items = result.items,
                                key = { "home_rec_${it.manga.id}" },
                            ) { rec ->
                                RecommendationCoverCard(
                                    rec = rec,
                                    accent = accent,
                                    onClick = { onClickManga(rec.manga.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Genre-based "Similar by Genre" recommendations shown on an individual Manga's details screen.
 * Fetches offline library matches AND online recommendations from ALL enabled sources,
 * respecting the 18+ NSFW filter.
 */
@Composable
fun MangaSimilarRecommendationsSection(
    manga: Manga,
    onClickManga: (Long) -> Unit,
    onDiscoverGenre: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        RecommendationPrefs.ensureLoaded(context)
    }

    val hideNsfw by RecommendationPrefs.hideNsfwRecommendations.collectAsState()
    val selectedSourceIds by RecommendationPrefs.selectedSourceIds.collectAsState()
    val excludedSourceIds by RecommendationPrefs.excludedSourceIds.collectAsState()
    val sourceFilterMode by RecommendationPrefs.sourceFilterMode.collectAsState()
    val minChapters by RecommendationPrefs.minChaptersFilter.collectAsState()
    val chapterCache by ChapterCountCache.entries.collectAsState()
    var recommendations by remember(manga.id) { mutableStateOf<List<RecommendedManga>>(emptyList()) }
    var onlineRecommendations by remember(manga.id) { mutableStateOf<List<OnlineSourceRecommendation>>(emptyList()) }
    var loadingOnline by remember(manga.id) { mutableStateOf(true) }

    val primaryGenre = remember(manga.genre) {
        manga.genre?.firstOrNull { it.isNotBlank() }?.trim()
    }

    LaunchedEffect(manga.id, manga.genre, hideNsfw, sourceFilterMode, selectedSourceIds, excludedSourceIds) {
        val favorites = withContext(Dispatchers.IO) {
            runCatching { context.appGraph.getFavorites.await() }.getOrDefault(emptyList())
        }
        recommendations = MangaRecommendationEngine.recommendSimilarByGenre(
            target = manga,
            candidates = favorites,
            hideNsfw = hideNsfw,
            limit = 12,
        )

        loadingOnline = true
        onlineRecommendations = withContext(Dispatchers.IO) {
            val graph = context.appGraph
            val disabledIds = graph.sourcePreferences.disabledSources.get()
            val enabledLangs = graph.sourcePreferences.enabledLanguages.get()

            val allOnlineSources = runCatching { graph.sourceManager.getOnlineSources() }
                .getOrDefault(emptyList())
                .filter { src ->
                    src.id.toString() !in disabledIds &&
                        RecommendationPrefs.isSourceAllowed(src.id, sourceFilterMode, selectedSourceIds, excludedSourceIds) &&
                        src.isNovelSource() == manga.isNovel &&
                        (!hideNsfw || !RecommendationNsfwFilter.isNsfwSourceName(src.name)) &&
                        (enabledLangs.isEmpty() || src.lang in enabledLangs || src.lang == "all")
                }
                .sortedByDescending { it.id == manga.source }
                .take(8)

            val query = primaryGenre.orEmpty()
            val semaphore = Semaphore(3)
            val perSourceResults = coroutineScope {
                allOnlineSources.map { src ->
                    async {
                        semaphore.withPermit {
                            val fetched = runCatching {
                                if (query.isNotBlank()) {
                                    src.getSearchManga(1, query, FilterList()).mangas
                                } else {
                                    emptyList()
                                }
                            }.getOrDefault(emptyList()).ifEmpty {
                                runCatching { src.getPopularManga(1).mangas }.getOrDefault(emptyList())
                            }
                            fetched
                                .filter { sManga ->
                                    sManga.url != manga.url &&
                                        !sManga.title.equals(manga.title, ignoreCase = true) &&
                                        (!hideNsfw || !RecommendationNsfwFilter.isNsfwSManga(sManga, src.name))
                                }
                                .take(5)
                                .map { sManga ->
                                    OnlineSourceRecommendation(
                                        sourceId = src.id,
                                        sourceName = src.name,
                                        isNovel = src.isNovelSource(),
                                        sManga = sManga,
                                    )
                                }
                        }
                    }
                }.awaitAll().flatten()
            }

            val seenTitles = HashSet<String>()
            seenTitles.add(manga.title.trim().lowercase())
            perSourceResults.filter { rec ->
                seenTitles.add(rec.sManga.title.trim().lowercase())
            }.take(24)
        }
        if (onlineRecommendations.isNotEmpty()) {
            ChapterCountCache.enqueueOnlineFetch(
                context = context,
                items = onlineRecommendations.map { it.sourceId to it.sManga },
            )
        }
        loadingOnline = false
    }

    val visibleOnlineRecommendations = remember(onlineRecommendations, minChapters, chapterCache) {
        if (minChapters <= 0) {
            onlineRecommendations
        } else {
            onlineRecommendations.filter { rec ->
                val count = chapterCache[ChapterCountCache.onlineKey(rec.sourceId, rec.sManga.url)]?.chapterCount
                count == null || count >= minChapters
            }
        }
    }

    if (recommendations.isEmpty() && onlineRecommendations.isEmpty() && !loadingOnline && primaryGenre == null) return

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF141823).copy(alpha = 0.72f) else MaterialTheme.colorScheme.surfaceContainerLow
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.09f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val accent = if (isDark) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Similar by Genre",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (!manga.genre.isNullOrEmpty()) {
                        Text(
                            text = manga.genre!!.take(3).joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (primaryGenre != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onDiscoverGenre(primaryGenre) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "More $primaryGenre",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = accent,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            if (recommendations.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(
                        items = recommendations,
                        key = { "sim_rec_${it.manga.id}" },
                    ) { rec ->
                        RecommendationCoverCard(
                            rec = rec,
                            accent = accent,
                            onClick = { onClickManga(rec.manga.id) },
                        )
                    }
                }
            }

            if (visibleOnlineRecommendations.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Online from All Sources",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 14.dp),
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(
                        items = visibleOnlineRecommendations,
                        key = { "online_all_${it.sourceId}_${it.sManga.url}" },
                    ) { rec ->
                        OnlineRecommendationCoverCard(
                            rec = rec,
                            accent = accent,
                            onClick = {
                                scope.launch {
                                    val saved = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val domain = rec.sManga.toDomainManga(
                                                sourceId = rec.sourceId,
                                                isNovel = rec.isNovel,
                                            )
                                            context.appGraph.networkToLocalManga(domain)
                                        }.getOrNull()
                                    }
                                    if (saved != null) {
                                        onClickManga(saved.id)
                                    }
                                }
                            },
                        )
                    }
                }
            } else if (loadingOnline) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = accent,
                    )
                    Text(
                        text = "Searching recommendations across your sources...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Home Cinematic Media Hub "Discover" tab:
 * - Shows cached non-library recommendations immediately while fetching fresh ones in background
 * - Compact fixed top bar with genre pills on the left and 18+ filter + refresh in the right corner
 */
@Composable
fun CinematicNonLibraryRecommendationsTab(
    libraryManga: List<LibraryManga>,
    onClickManga: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        RecommendationPrefs.ensureLoaded(context)
        FilteredLibraryStore.ensureLoaded(context)
    }

    val hideNsfw by RecommendationPrefs.hideNsfwRecommendations.collectAsState()
    val selectedSourceIds by RecommendationPrefs.selectedSourceIds.collectAsState()
    val excludedSourceIds by RecommendationPrefs.excludedSourceIds.collectAsState()
    val sourceFilterMode by RecommendationPrefs.sourceFilterMode.collectAsState()
    val minChapters by RecommendationPrefs.minChaptersFilter.collectAsState()
    val chapterCache by ChapterCountCache.entries.collectAsState()
    val entryRanks by FilteredLibraryStore.entryRanks.collectAsState()
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showOfflineCacheDialog by remember { mutableStateOf(false) }
    val homeGenres = remember(libraryManga, entryRanks, hideNsfw) {
        MangaRecommendationEngine.recommendForHomeScreen(
            libraryManga = libraryManga,
            entryRanks = entryRanks,
            hideNsfw = hideNsfw,
        ).topGenres
    }

    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var isRefreshingInBg by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<OnlineSourceRecommendation>>(emptyList()) }

    val libraryTitles = remember(libraryManga) {
        libraryManga.map { it.manga.title.trim().lowercase() }.toSet()
    }
    val libraryUrls = remember(libraryManga) {
        libraryManga.map { it.manga.url }.toSet()
    }

    LaunchedEffect(selectedGenre, homeGenres, hideNsfw, sourceFilterMode, selectedSourceIds, excludedSourceIds, refreshKey) {
        val query = selectedGenre ?: homeGenres.firstOrNull().orEmpty()
        val srcTag = RecommendationPrefs.sourceFilterCacheTag(sourceFilterMode, selectedSourceIds, excludedSourceIds)
        val cacheKey = "cinematic_${if (hideNsfw) "sfw" else "all"}_${srcTag}_${query.ifBlank { "popular" }.lowercase()}"

        // 1. Immediately display cached data if available
        val cached = withContext(Dispatchers.IO) {
            RecommendationCache.loadOnlineRecommendations(context, cacheKey)
                .filter { rec ->
                    rec.sManga.url !in libraryUrls &&
                        rec.sManga.title.trim().lowercase() !in libraryTitles &&
                        RecommendationPrefs.isSourceAllowed(rec.sourceId, sourceFilterMode, selectedSourceIds, excludedSourceIds) &&
                        (!hideNsfw || !RecommendationNsfwFilter.isNsfwSManga(rec.sManga, rec.sourceName))
                }
        }
        if (cached.isNotEmpty()) {
            items = cached
        }

        // 2. Fetch fresh recommendations in background and update cache
        isRefreshingInBg = true
        val fresh = withContext(Dispatchers.IO) {
            val graph = context.appGraph
            val disabledIds = graph.sourcePreferences.disabledSources.get()
            val enabledLangs = graph.sourcePreferences.enabledLanguages.get()

            val onlineSources = runCatching { graph.sourceManager.getOnlineSources() }
                .getOrDefault(emptyList())
                .filter { src ->
                    src.id.toString() !in disabledIds &&
                        RecommendationPrefs.isSourceAllowed(src.id, sourceFilterMode, selectedSourceIds, excludedSourceIds) &&
                        (!hideNsfw || !RecommendationNsfwFilter.isNsfwSourceName(src.name)) &&
                        (enabledLangs.isEmpty() || src.lang in enabledLangs || src.lang == "all")
                }
                .take(8)

            val semaphore = Semaphore(3)
            val fetched = coroutineScope {
                onlineSources.map { src ->
                    async {
                        semaphore.withPermit {
                            val list = runCatching {
                                if (query.isNotBlank()) {
                                    src.getSearchManga(1, query, FilterList()).mangas
                                } else {
                                    src.getPopularManga(1).mangas
                                }
                            }.getOrDefault(emptyList()).ifEmpty {
                                runCatching { src.getPopularManga(1).mangas }.getOrDefault(emptyList())
                            }
                            list
                                .filter { sManga ->
                                    sManga.url !in libraryUrls &&
                                        sManga.title.trim().lowercase() !in libraryTitles &&
                                        (!hideNsfw || !RecommendationNsfwFilter.isNsfwSManga(sManga, src.name))
                                }
                                .take(6)
                                .map { sManga ->
                                    OnlineSourceRecommendation(
                                        sourceId = src.id,
                                        sourceName = src.name,
                                        isNovel = src.isNovelSource(),
                                        sManga = sManga,
                                    )
                                }
                        }
                    }
                }.awaitAll().flatten()
            }

            val seenTitles = HashSet<String>()
            val deduped = fetched.filter { seenTitles.add(it.sManga.title.trim().lowercase()) }.take(36)
            if (deduped.isNotEmpty()) {
                RecommendationCache.saveOnlineRecommendations(context, cacheKey, deduped)
            }
            deduped
        }

        if (fresh.isNotEmpty()) {
            items = fresh
        }
        if (items.isNotEmpty()) {
            ChapterCountCache.enqueueOnlineFetch(
                context = context,
                items = items.map { it.sourceId to it.sManga },
            )
        }
        isRefreshingInBg = false
    }

    val visibleItems = remember(items, minChapters, chapterCache) {
        if (minChapters <= 0) {
            items
        } else {
            items.filter { rec ->
                val count = chapterCache[ChapterCountCache.onlineKey(rec.sourceId, rec.sManga.url)]?.chapterCount
                count == null || count >= minChapters
            }
        }
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val accent = if (isDark) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary
    val topBarBg = if (isDark) Color(0xFF0D1017).copy(alpha = 0.94f) else MaterialTheme.colorScheme.surface
    val borderColor = if (isDark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)

    if (showSettingsDialog) {
        RecommendationSettingsDialog(
            activeCategory = null,
            onClickManga = onClickManga,
            onDismissRequest = { showSettingsDialog = false },
        )
    }

    if (showOfflineCacheDialog) {
        OfflineCacheViewerDialog(
            libraryManga = libraryManga,
            onClickManga = onClickManga,
            initialTab = 0,
            onDismissRequest = { showOfflineCacheDialog = false },
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Fixed compact top bar: genre pills on left, 18+ filter + refresh neatly in top-right corner
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(topBarBg),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 8.dp, top = 4.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item {
                        GenreFilterPill(
                            label = "Top Picks",
                            selected = selectedGenre == null,
                            accent = accent,
                            onClick = { selectedGenre = null },
                        )
                    }
                    items(homeGenres) { genre ->
                        GenreFilterPill(
                            label = genre,
                            selected = selectedGenre.equals(genre, ignoreCase = true),
                            accent = accent,
                            onClick = {
                                selectedGenre = if (selectedGenre.equals(genre, ignoreCase = true)) null else genre
                            },
                        )
                    }
                }

                // Corner cluster: 18+ Filter + Cache + Settings + Refresh
                NsfwFilterCornerPill(
                    hideNsfw = hideNsfw,
                    accent = accent,
                    onClick = { RecommendationPrefs.setHideNsfwRecommendations(context, !hideNsfw) },
                )

                CacheViewerCornerPill(
                    accent = accent,
                    onClick = { showOfflineCacheDialog = true },
                )

                IconButton(
                    onClick = { showSettingsDialog = true },
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Recommendation Settings",
                        tint = accent,
                        modifier = Modifier.size(17.dp),
                    )
                }

                IconButton(
                    onClick = { refreshKey++ },
                    modifier = Modifier.size(32.dp),
                ) {
                    if (isRefreshingInBg && items.isNotEmpty()) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = accent,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh",
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            if (isRefreshingInBg && items.isNotEmpty()) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = accent,
                    trackColor = Color.Transparent,
                )
            } else {
                HorizontalDivider(color = borderColor, thickness = 0.5.dp)
            }
        }

        when {
            isRefreshingInBg && items.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = accent)
                }
            }
            items.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No new non-library recommendations found right now. Tap Refresh to try again.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 104.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(
                        items = visibleItems,
                        key = { "cinematic_nonlib_${it.sourceId}_${it.sManga.url}" },
                    ) { rec ->
                        OnlineRecommendationCoverCard(
                            rec = rec,
                            accent = accent,
                            onClick = {
                                scope.launch {
                                    val saved = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val domain = rec.sManga.toDomainManga(
                                                sourceId = rec.sourceId,
                                                isNovel = rec.isNovel,
                                            )
                                            context.appGraph.networkToLocalManga(domain)
                                        }.getOrNull()
                                    }
                                    if (saved != null) {
                                        onClickManga(saved.id)
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NsfwFilterCornerPill(
    hideNsfw: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillColor = if (hideNsfw) accent.copy(alpha = 0.18f) else Color(0xFFEF4444).copy(alpha = 0.22f)
    val borderColor = if (hideNsfw) accent.copy(alpha = 0.55f) else Color(0xFFEF4444).copy(alpha = 0.65f)
    val textColor = if (hideNsfw) accent else Color(0xFFFCA5A5)

    Surface(
        shape = RoundedCornerShape(50),
        color = pillColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = if (hideNsfw) "SFW" else "18+",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = textColor,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun CacheViewerCornerPill(
    label: String = "Cache",
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val pillColor = if (isDark) Color(0xFF0D1017) else MaterialTheme.colorScheme.surfaceContainerHigh
    val borderColor = accent.copy(alpha = 0.55f)

    Surface(
        shape = RoundedCornerShape(50),
        color = pillColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun GenreFilterPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val unselectedBg = if (isDark) Color(0xFF0D1017) else MaterialTheme.colorScheme.surface
    val unselectedBorder = if (isDark) {
        Color.White.copy(alpha = 0.12f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) accent.copy(alpha = 0.22f) else unselectedBg,
        border = BorderStroke(1.dp, if (selected) accent.copy(alpha = 0.65f) else unselectedBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun OnlineRecommendationCoverCard(
    rec: OnlineSourceRecommendation,
    accent: Color,
    onClick: () -> Unit,
) {
    val chapterCache by ChapterCountCache.entries.collectAsState()
    val cachedChapters = chapterCache[ChapterCountCache.onlineKey(rec.sourceId, rec.sManga.url)]?.chapterCount
    Column(
        modifier = Modifier
            .width(98.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            AsyncImage(
                model = rec.sManga.thumbnail_url,
                contentDescription = rec.sManga.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                        ),
                    ),
            )
            if (cachedChapters != null) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xCC0D1017),
                    border = BorderStroke(0.75.dp, accent.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp),
                ) {
                    Text(
                        text = "$cachedChapters ch",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }
            Text(
                text = rec.sourceName,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 5.dp, vertical = 4.dp),
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = rec.sManga.title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 14.sp,
        )
    }
}

@Composable
private fun RecommendationCoverCard(
    rec: RecommendedManga,
    accent: Color,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            AsyncImage(
                model = MangaCoverModel(
                    mangaId = rec.manga.id,
                    sourceId = rec.manga.source,
                    isMangaFavorite = rec.manga.favorite,
                    url = rec.manga.thumbnailUrl,
                    lastModified = rec.manga.coverLastModified,
                ),
                contentDescription = rec.manga.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                        ),
                    ),
            )

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color(0xCC0D1017),
                border = BorderStroke(0.75.dp, accent.copy(alpha = 0.65f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp),
            ) {
                Text(
                    text = "${rec.matchPercent}%",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }

            rec.sharedGenres.firstOrNull()?.let { topGenre ->
                Text(
                    text = topGenre,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 5.dp, vertical = 4.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = rec.manga.title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 14.sp,
        )
    }
}


/**
 * Compact corner icon button placed in the top-right corner of each library category.
 * Tapping it opens an Obsidian-styled Recommendations dialog with genre filters and a Settings button.
 */
@Composable
fun CategoryRecommendationsCornerButton(
    category: Category?,
    libraryManga: List<LibraryManga>,
    onClickManga: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        RecommendationPrefs.ensureLoaded(context)
        FilteredLibraryStore.ensureLoaded(context)
    }

    var showRecsDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val accent = if (isDark) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary
    val bgColor = if (isDark) Color(0xDD141823) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
    val borderColor = if (isDark) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)

    Surface(
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 6.dp,
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable { showRecsDialog = true },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = "Recommendations",
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
        }
    }

    if (showRecsDialog) {
        CategoryRecommendationsDialog(
            category = category,
            libraryManga = libraryManga,
            onClickManga = { id ->
                showRecsDialog = false
                onClickManga(id)
            },
            onOpenSettings = {
                showRecsDialog = false
                showSettingsDialog = true
            },
            onDismissRequest = { showRecsDialog = false },
        )
    }

    if (showSettingsDialog) {
        RecommendationSettingsDialog(
            activeCategory = category,
            onClickManga = onClickManga,
            onDismissRequest = { showSettingsDialog = false },
        )
    }
}

@Composable
private fun CategoryRecommendationsDialog(
    category: Category?,
    libraryManga: List<LibraryManga>,
    onClickManga: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    val hideNsfw by RecommendationPrefs.hideNsfwRecommendations.collectAsState()
    val minChapters by RecommendationPrefs.minChaptersFilter.collectAsState()
    val entryRanks by FilteredLibraryStore.entryRanks.collectAsState()
    var selectedGenre by remember { mutableStateOf<String?>(null) }

    val result = remember(libraryManga, entryRanks, selectedGenre, hideNsfw, minChapters) {
        MangaRecommendationEngine.recommendForHomeScreen(
            libraryManga = libraryManga,
            entryRanks = entryRanks,
            selectedGenre = selectedGenre,
            hideNsfw = hideNsfw,
            minChapters = minChapters,
            limit = 18,
        )
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val accent = if (isDark) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary
    val titleText = if (category != null && !category.isSystemCategory) {
        "${category.name} Picks"
    } else {
        "Recommended for You"
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (result.topGenres.isNotEmpty()) {
                        Text(
                            text = "Based on ${result.topGenres.take(3).joinToString(" • ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Recommendation Settings",
                        tint = accent,
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (result.topGenres.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        item {
                            GenreFilterPill(
                                label = "For You",
                                selected = selectedGenre == null,
                                accent = accent,
                                onClick = { selectedGenre = null },
                            )
                        }
                        items(result.topGenres) { genre ->
                            GenreFilterPill(
                                label = genre,
                                selected = selectedGenre.equals(genre, ignoreCase = true),
                                accent = accent,
                                onClick = {
                                    selectedGenre = if (selectedGenre.equals(genre, ignoreCase = true)) {
                                        null
                                    } else {
                                        genre
                                    }
                                },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                if (result.items.isEmpty()) {
                    Text(
                        text = "No recommendations match the current filters in this category.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(
                            items = result.items,
                            key = { "cat_dlg_rec_${it.manga.id}" },
                        ) { rec ->
                            RecommendationCoverCard(
                                rec = rec,
                                accent = accent,
                                onClick = { onClickManga(rec.manga.id) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text("Close")
            }
        },
    )
}

/**
 * Full Recommendation Settings dialog:
 * - Global ON/OFF switch
 * - Per-category ON/OFF switch
 * - 18+ / SFW filter switch
 * - Source picker ("All Sources" or pick specific online sources)
 */
@Composable
fun RecommendationSettingsDialog(
    activeCategory: Category?,
    onClickManga: ((Long) -> Unit)? = null,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        RecommendationPrefs.ensureLoaded(context)
        ChapterCountCache.ensureLoaded(context)
    }

    val libraryRecsEnabled by RecommendationPrefs.libraryRecommendationsEnabled.collectAsState()
    val chapterCacheEntries by ChapterCountCache.entries.collectAsState()
    var showOfflineCacheDialog by remember { mutableStateOf(false) }
    val hideNsfw by RecommendationPrefs.hideNsfwRecommendations.collectAsState()
    val disabledCategories by RecommendationPrefs.disabledCategoryIds.collectAsState()
    val selectedSourceIds by RecommendationPrefs.selectedSourceIds.collectAsState()
    val excludedSourceIds by RecommendationPrefs.excludedSourceIds.collectAsState()
    val sourceFilterMode by RecommendationPrefs.sourceFilterMode.collectAsState()
    val minChapters by RecommendationPrefs.minChaptersFilter.collectAsState()

    val isCategoryEnabled = activeCategory == null || activeCategory.id !in disabledCategories

    var availableSources by remember { mutableStateOf<List<Pair<Long, String>>>(emptyList()) }
    LaunchedEffect(Unit) {
        availableSources = withContext(Dispatchers.IO) {
            val graph = context.appGraph
            val disabledIds = graph.sourcePreferences.disabledSources.get()
            runCatching { graph.sourceManager.getOnlineSources() }
                .getOrDefault(emptyList())
                .filter { it.id.toString() !in disabledIds }
                .sortedBy { it.name.lowercase() }
                .map { it.id to "${it.name} (${it.lang.uppercase()})" }
        }
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val accent = if (isDark) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(
                text = "Recommendation Settings",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { RecommendationPrefs.setLibraryRecommendationsEnabled(context, !libraryRecsEnabled) },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Library Recommendations", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = libraryRecsEnabled,
                        onCheckedChange = { RecommendationPrefs.setLibraryRecommendationsEnabled(context, it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = accent),
                    )
                }

                if (activeCategory != null && libraryRecsEnabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                RecommendationPrefs.setCategoryRecommendationsEnabled(
                                    context,
                                    activeCategory.id,
                                    !isCategoryEnabled,
                                )
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Show in ${activeCategory.name}",
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = isCategoryEnabled,
                            onCheckedChange = {
                                RecommendationPrefs.setCategoryRecommendationsEnabled(context, activeCategory.id, it)
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = accent),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { RecommendationPrefs.setHideNsfwRecommendations(context, !hideNsfw) },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Hide 18+ / NSFW", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = hideNsfw,
                        onCheckedChange = { RecommendationPrefs.setHideNsfwRecommendations(context, it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = accent),
                    )
                }

                HorizontalDivider()

                Text(
                    text = if (minChapters > 0) "Min Chapters: $minChapters+" else "Min Chapters: Off",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(listOf(0, 20, 50, 100, 200)) { preset ->
                        GenreFilterPill(
                            label = if (preset == 0) "Off" else "$preset+",
                            selected = minChapters == preset,
                            accent = accent,
                            onClick = { RecommendationPrefs.setMinChaptersFilter(context, preset) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Offline Cache",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Non-library manga & novels • ${chapterCacheEntries.size} ch cached",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { showOfflineCacheDialog = true }) {
                        Text("View", color = accent)
                    }
                }

                HorizontalDivider()

                val activeSet = if (sourceFilterMode == SourceFilterMode.INCLUDE) selectedSourceIds else excludedSourceIds
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (sourceFilterMode == SourceFilterMode.INCLUDE) {
                            "Include Sources (${if (selectedSourceIds.isEmpty()) "All" else selectedSourceIds.size})"
                        } else {
                            "Exclude Sources (${excludedSourceIds.size} hidden)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                    )
                    TextButton(
                        onClick = {
                            if (sourceFilterMode == SourceFilterMode.INCLUDE) {
                                RecommendationPrefs.setSelectedSourceIds(context, emptySet())
                            } else {
                                RecommendationPrefs.setExcludedSourceIds(context, emptySet())
                            }
                        },
                    ) {
                        Text(if (activeSet.isEmpty()) "All Active" else "Clear")
                    }
                }

                // Mode selector: Exclude selected sources OR Include only selected sources
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GenreFilterPill(
                        label = "Exclude Selected",
                        selected = sourceFilterMode == SourceFilterMode.EXCLUDE,
                        accent = Color(0xFFEF4444),
                        onClick = { RecommendationPrefs.setSourceFilterMode(context, SourceFilterMode.EXCLUDE) },
                    )
                    GenreFilterPill(
                        label = "Include Only",
                        selected = sourceFilterMode == SourceFilterMode.INCLUDE,
                        accent = accent,
                        onClick = { RecommendationPrefs.setSourceFilterMode(context, SourceFilterMode.INCLUDE) },
                    )
                }

                Text(
                    text = if (sourceFilterMode == SourceFilterMode.EXCLUDE) {
                        "Check one or more sources to hide them from recommendations."
                    } else {
                        "Check multiple sources to show recommendations only from them (none = all)."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (availableSources.isEmpty()) {
                    Text(
                        text = "No online sources installed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                    ) {
                        items(
                            items = availableSources,
                            key = { "rec_src_${it.first}" },
                        ) { (srcId, srcLabel) ->
                            val isChecked = if (sourceFilterMode == SourceFilterMode.INCLUDE) {
                                srcId in selectedSourceIds
                            } else {
                                srcId in excludedSourceIds
                            }
                            val toggle: () -> Unit = {
                                if (sourceFilterMode == SourceFilterMode.INCLUDE) {
                                    RecommendationPrefs.toggleSourceSelected(context, srcId)
                                } else {
                                    RecommendationPrefs.toggleSourceExcluded(context, srcId)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = toggle)
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { toggle() },
                                )
                                Text(
                                    text = srcLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (sourceFilterMode == SourceFilterMode.EXCLUDE && isChecked) {
                                        Color(0xFFEF4444)
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (sourceFilterMode == SourceFilterMode.EXCLUDE && isChecked) {
                                    Text(
                                        text = "Hidden",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFEF4444),
                                        modifier = Modifier.padding(end = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
                confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text("Done")
            }
        },
    )

    if (showOfflineCacheDialog) {
        OfflineCacheViewerDialog(
            onClickManga = onClickManga?.let { callback ->
                { id ->
                    showOfflineCacheDialog = false
                    onDismissRequest()
                    callback(id)
                }
            },
            initialTab = 0,
            onDismissRequest = { showOfflineCacheDialog = false },
        )
    }
}


private data class NonLibraryCachedItem(
    val key: String,
    val sourceId: Long,
    val sourceName: String,
    val isNovel: Boolean,
    val url: String,
    val title: String,
    val thumbnailUrl: String?,
    val genre: String?,
    val cachedChapterCount: Int?,
    val updatedAt: Long,
    val inChapterCache: Boolean,
    val inRecCache: Boolean,
)

/**
 * Offline viewer for cached entries:
 * 0. **Non-Library**: unified deduplicated view of every non-library manga & novel across both
 *    [ChapterCountCache] and [RecommendationCache], filterable by All / Manga / Novels
 * 1. **Chapters**: weekly chapter count cache with accurate Library vs Non-Lib + Manga / Novel filters
 * 2. **Saved Recs**: saved recommendation cache buckets with Non-Lib Only + Manga / Novel filters
 */
@Composable
fun OfflineCacheViewerDialog(
    libraryManga: List<LibraryManga> = emptyList(),
    onClickManga: ((Long) -> Unit)? = null,
    initialTab: Int = 0,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        ChapterCountCache.ensureLoaded(context)
    }

    val cacheEntries by ChapterCountCache.entries.collectAsState()
    val cacheVersion by ChapterCountCache.cacheVersion.collectAsState()
    val isFetchingOnline by ChapterCountCache.isFetchingOnline.collectAsState()
    val fetchProgressText by ChapterCountCache.fetchProgressText.collectAsState()

    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableIntStateOf(0) } // 0 = All, 1 = Manga, 2 = Novels
    var chapterScopeFilter by remember { mutableIntStateOf(0) } // 0 = All, 1 = Library, 2 = Non-Lib
    var recNonLibOnly by remember { mutableStateOf(true) }
    var confirmClearChapters by remember { mutableStateOf(false) }
    var confirmClearRecs by remember { mutableStateOf(false) }
    var isSyncingNow by remember { mutableStateOf(false) }
    var recRefreshToken by remember { mutableIntStateOf(0) }
    var expandedBucketKey by remember { mutableStateOf<String?>(null) }

    // Load real favorites list locally so Non-Library vs Library separation is accurate everywhere
    var favoriteIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var favoriteSourceUrls by remember { mutableStateOf<Set<String>>(emptySet()) }
    var favoriteTitles by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(libraryManga) {
        val seedIds = libraryManga.mapTo(HashSet()) { it.manga.id }
        val seedSourceUrls = libraryManga.mapTo(HashSet()) { "${it.manga.source}:${it.manga.url}" }
        val seedTitles = libraryManga.mapTo(HashSet()) { it.manga.title.trim().lowercase() }
        if (seedIds.isNotEmpty()) {
            favoriteIds = seedIds
            favoriteSourceUrls = seedSourceUrls
            favoriteTitles = seedTitles
        }
        val dbFavs = withContext(Dispatchers.IO) {
            runCatching { context.appGraph.getFavorites.await() }.getOrDefault(emptyList())
        }
        if (dbFavs.isNotEmpty()) {
            favoriteIds = seedIds + dbFavs.map { it.id }
            favoriteSourceUrls = seedSourceUrls + dbFavs.map { "${it.source}:${it.url}" }
            favoriteTitles = seedTitles + dbFavs.map { it.title.trim().lowercase() }
        }
    }

    var recBuckets by remember { mutableStateOf<List<RecommendationCache.CachedRecommendationBucket>>(emptyList()) }
    var recDiskBytes by remember { mutableStateOf(0L) }
    LaunchedEffect(recRefreshToken) {
        val loaded = withContext(Dispatchers.IO) {
            RecommendationCache.listCachedBuckets(context) to RecommendationCache.totalDiskSizeBytes(context)
        }
        recBuckets = loaded.first
        recDiskBytes = loaded.second
    }

    // Locally resolve source names & Manga/Novel types (zero network calls)
    var sourceMetaMap by remember { mutableStateOf<Map<Long, Pair<String, Boolean>>>(emptyMap()) }
    LaunchedEffect(cacheVersion, recBuckets) {
        val sourceIds = buildSet {
            cacheEntries.values.forEach { it.sourceId?.let(this::add) }
            recBuckets.forEach { b -> b.items.forEach { add(it.sourceId) } }
        }
        if (sourceIds.isNotEmpty()) {
            sourceMetaMap = withContext(Dispatchers.IO) {
                val sm = runCatching { context.appGraph.sourceManager }.getOrNull()
                sourceIds.associateWith { sid ->
                    val src = runCatching { sm?.getOrStub(sid) }.getOrNull()
                    (src?.name ?: "Source $sid") to (runCatching { src?.isNovelSource() }.getOrNull() ?: false)
                }
            }
        }
    }

    val lastSyncMs = remember(cacheVersion) { ChapterCountCache.lastFullSyncMs(context) }
    val chapterDiskBytes = remember(cacheVersion) { ChapterCountCache.getDiskSizeBytes(context) }

    fun isEntryInLibrary(entry: eu.kanade.tachiyomi.data.cache.CachedChapterCountEntry): Boolean {
        if (entry.key.startsWith("lib:")) return true
        if (entry.mangaId != null && entry.mangaId in favoriteIds) return true
        val srcUrl = if (entry.sourceId != null && !entry.url.isNullOrBlank()) {
            "${entry.sourceId}:${entry.url}"
        } else {
            null
        }
        if (srcUrl != null && srcUrl in favoriteSourceUrls) return true
        val normTitle = entry.title.trim().lowercase()
        return normTitle.isNotEmpty() && normTitle in favoriteTitles
    }

    fun isRecInLibrary(rec: OnlineSourceRecommendation): Boolean {
        if ("${rec.sourceId}:${rec.sManga.url}" in favoriteSourceUrls) return true
        val normTitle = rec.sManga.title.trim().lowercase()
        return normTitle.isNotEmpty() && normTitle in favoriteTitles
    }

    fun resolveEntryIsNovel(entry: eu.kanade.tachiyomi.data.cache.CachedChapterCountEntry): Boolean {
        return entry.isNovel ?: entry.sourceId?.let { sourceMetaMap[it]?.second } ?: false
    }

    fun resolveEntrySourceName(entry: eu.kanade.tachiyomi.data.cache.CachedChapterCountEntry): String {
        return entry.sourceName?.takeIf { it.isNotBlank() }
            ?: entry.sourceId?.let { sourceMetaMap[it]?.first }
            ?: "Unknown source"
    }

    // Unified deduplicated list of ALL cached non-library manga & novels
    val allNonLibraryItems = remember(cacheEntries, recBuckets, favoriteIds, favoriteSourceUrls, favoriteTitles, sourceMetaMap) {
        val merged = LinkedHashMap<String, NonLibraryCachedItem>()

        for (entry in cacheEntries.values) {
            if (!entry.key.startsWith("src:")) continue
            val srcId = entry.sourceId ?: continue
            val url = entry.url?.takeIf { it.isNotBlank() } ?: continue
            if (isEntryInLibrary(entry)) continue
            val normKey = "$srcId:$url"
            merged[normKey] = NonLibraryCachedItem(
                key = entry.key,
                sourceId = srcId,
                sourceName = resolveEntrySourceName(entry),
                isNovel = resolveEntryIsNovel(entry),
                url = url,
                title = entry.title,
                thumbnailUrl = entry.thumbnailUrl,
                genre = entry.genre,
                cachedChapterCount = entry.chapterCount,
                updatedAt = entry.updatedAt,
                inChapterCache = true,
                inRecCache = false,
            )
        }

        for (bucket in recBuckets) {
            for (rec in bucket.items) {
                if (isRecInLibrary(rec)) continue
                val normKey = "${rec.sourceId}:${rec.sManga.url}"
                val existing = merged[normKey]
                if (existing == null) {
                    val chEntry = cacheEntries[ChapterCountCache.onlineKey(rec.sourceId, rec.sManga.url)]
                    val resolvedNovel = rec.isNovel || (sourceMetaMap[rec.sourceId]?.second == true)
                    merged[normKey] = NonLibraryCachedItem(
                        key = ChapterCountCache.onlineKey(rec.sourceId, rec.sManga.url),
                        sourceId = rec.sourceId,
                        sourceName = rec.sourceName.ifBlank { sourceMetaMap[rec.sourceId]?.first ?: "Source ${rec.sourceId}" },
                        isNovel = resolvedNovel,
                        url = rec.sManga.url,
                        title = rec.sManga.title,
                        thumbnailUrl = rec.sManga.thumbnail_url,
                        genre = rec.sManga.genre,
                        cachedChapterCount = chEntry?.chapterCount,
                        updatedAt = maxOf(bucket.updatedAt, chEntry?.updatedAt ?: 0L),
                        inChapterCache = chEntry != null,
                        inRecCache = true,
                    )
                } else {
                    merged[normKey] = existing.copy(
                        sourceName = existing.sourceName.ifBlank { rec.sourceName },
                        isNovel = existing.isNovel || rec.isNovel,
                        thumbnailUrl = existing.thumbnailUrl ?: rec.sManga.thumbnail_url,
                        genre = existing.genre ?: rec.sManga.genre,
                        updatedAt = maxOf(existing.updatedAt, bucket.updatedAt),
                        inRecCache = true,
                    )
                }
            }
        }

        merged.values.sortedWith(
            compareByDescending<NonLibraryCachedItem> { it.updatedAt }
                .thenBy { it.title.lowercase() },
        )
    }

    val nonLibMangaCount = remember(allNonLibraryItems) { allNonLibraryItems.count { !it.isNovel } }
    val nonLibNovelCount = allNonLibraryItems.size - nonLibMangaCount

    val filteredNonLibraryItems = remember(allNonLibraryItems, typeFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        allNonLibraryItems.filter { item ->
            val typeOk = when (typeFilter) {
                1 -> !item.isNovel
                2 -> item.isNovel
                else -> true
            }
            val queryOk = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.sourceName.lowercase().contains(q) ||
                (item.genre?.lowercase()?.contains(q) == true)
            typeOk && queryOk
        }
    }

    val allEntriesSorted = remember(cacheEntries) {
        cacheEntries.values.sortedWith(
            compareByDescending<eu.kanade.tachiyomi.data.cache.CachedChapterCountEntry> { it.updatedAt }
                .thenBy { it.title.lowercase() },
        )
    }
    val libraryEntryCount = remember(allEntriesSorted, favoriteIds, favoriteSourceUrls, favoriteTitles) {
        allEntriesSorted.count { isEntryInLibrary(it) }
    }
    val nonLibChapterEntryCount = allEntriesSorted.size - libraryEntryCount

    val filteredChapterEntries = remember(allEntriesSorted, chapterScopeFilter, typeFilter, searchQuery, favoriteIds, favoriteSourceUrls, favoriteTitles, sourceMetaMap) {
        val q = searchQuery.trim().lowercase()
        allEntriesSorted.filter { entry ->
            val inLib = isEntryInLibrary(entry)
            val isNov = resolveEntryIsNovel(entry)
            val scopeOk = when (chapterScopeFilter) {
                1 -> inLib
                2 -> !inLib
                else -> true
            }
            val typeOk = when (typeFilter) {
                1 -> !isNov
                2 -> isNov
                else -> true
            }
            val queryOk = q.isEmpty() ||
                entry.title.lowercase().contains(q) ||
                resolveEntrySourceName(entry).lowercase().contains(q)
            scopeOk && typeOk && queryOk
        }
    }

    val openCachedOnline: (Long, Boolean, String, String, String?, String?) -> Unit = { sourceId, isNovel, url, title, thumb, genre ->
        if (onClickManga != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching {
                        val sManga = SManga.create().apply {
                            this.url = url
                            this.title = title
                            this.thumbnail_url = thumb
                            this.genre = genre
                        }
                        val domain = sManga.toDomainManga(
                            sourceId = sourceId,
                            isNovel = isNovel,
                        )
                        context.appGraph.networkToLocalManga(domain)
                    }.getOrNull()
                }
                if (saved != null) {
                    onDismissRequest()
                    onClickManga(saved.id)
                }
            }
        }
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val accent = if (isDark) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary
    val novelAccent = if (isDark) Color(0xFFC084FC) else MaterialTheme.colorScheme.tertiary
    val cardBg = if (isDark) Color(0xFF0D1017) else MaterialTheme.colorScheme.surfaceContainerLow
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.09f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Saved Offline Cache",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Offline snapshot • Zero network calls",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Top tabs: Non-Library | Chapters | Saved Recs
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item {
                        GenreFilterPill(
                            label = "Non-Library (${allNonLibraryItems.size})",
                            selected = activeTab == 0,
                            accent = accent,
                            onClick = {
                                activeTab = 0
                                confirmClearChapters = false
                                confirmClearRecs = false
                            },
                        )
                    }
                    item {
                        GenreFilterPill(
                            label = "Chapters (${allEntriesSorted.size})",
                            selected = activeTab == 1,
                            accent = accent,
                            onClick = {
                                activeTab = 1
                                confirmClearRecs = false
                            },
                        )
                    }
                    item {
                        GenreFilterPill(
                            label = "Saved Recs",
                            selected = activeTab == 2,
                            accent = accent,
                            onClick = {
                                activeTab = 2
                                confirmClearChapters = false
                            },
                        )
                    }
                }

                when (activeTab) {
                    0 -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "Manga: $nonLibMangaCount • Novels: $nonLibNovelCount • Total: ${allNonLibraryItems.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (onClickManga != null) {
                                        "Combined from chapter & rec caches • Tap to open offline"
                                    } else {
                                        "Combined from chapter & rec caches"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (isFetchingOnline && fetchProgressText.isNotBlank()) {
                                    Text(
                                        text = fetchProgressText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = accent,
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search title, source, or genre...", fontSize = 13.sp) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Clear,
                                            contentDescription = "Clear search",
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            GenreFilterPill(
                                label = "All (${allNonLibraryItems.size})",
                                selected = typeFilter == 0,
                                accent = accent,
                                onClick = { typeFilter = 0 },
                            )
                            GenreFilterPill(
                                label = "Manga ($nonLibMangaCount)",
                                selected = typeFilter == 1,
                                accent = accent,
                                onClick = { typeFilter = 1 },
                            )
                            GenreFilterPill(
                                label = "Novels ($nonLibNovelCount)",
                                selected = typeFilter == 2,
                                accent = novelAccent,
                                onClick = { typeFilter = 2 },
                            )
                        }

                        if (filteredNonLibraryItems.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (allNonLibraryItems.isEmpty()) {
                                        "No non-library manga or novels cached yet. Browse Discover or Recommendations to populate the cache."
                                    } else {
                                        "No cached non-library titles match your filter."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(240.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                items(
                                    items = filteredNonLibraryItems,
                                    key = { "nonlib_${it.sourceId}_${it.url}" },
                                ) { item ->
                                    val badgeAccent = if (item.isNovel) novelAccent else accent
                                    val originLabel = when {
                                        item.inChapterCache && item.inRecCache -> "Ch + Recs"
                                        item.inChapterCache -> "Chapters"
                                        else -> "Recs"
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = cardBg,
                                        border = BorderStroke(0.75.dp, cardBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(enabled = onClickManga != null) {
                                                openCachedOnline(
                                                    item.sourceId,
                                                    item.isNovel,
                                                    item.url,
                                                    item.title,
                                                    item.thumbnailUrl,
                                                    item.genre,
                                                )
                                            },
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(4.dp),
                                                        color = badgeAccent.copy(alpha = 0.16f),
                                                    ) {
                                                        Text(
                                                            text = if (item.isNovel) "Novel" else "Manga",
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = badgeAccent,
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                                        )
                                                    }
                                                    Text(
                                                        text = item.title.ifBlank { "(Untitled)" },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                }
                                                Text(
                                                    text = "${item.sourceName} • $originLabel • ${formatCacheDate(item.updatedAt)}",
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            if (item.cachedChapterCount != null) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = badgeAccent.copy(alpha = 0.16f),
                                                    border = BorderStroke(0.75.dp, badgeAccent.copy(alpha = 0.45f)),
                                                ) {
                                                    Text(
                                                        text = "${item.cachedChapterCount} ch",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = badgeAccent,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = {
                                                    scope.launch(Dispatchers.IO) {
                                                        if (item.inChapterCache) {
                                                            ChapterCountCache.deleteEntry(context, item.key)
                                                        }
                                                        if (item.inRecCache) {
                                                            RecommendationCache.removeItemFromAllBuckets(
                                                                context,
                                                                item.sourceId,
                                                                item.url,
                                                            )
                                                            recRefreshToken++
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.size(26.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Clear,
                                                    contentDescription = "Remove cached item",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = "Library: $libraryEntryCount • Non-Lib: $nonLibChapterEntryCount • ${formatCacheBytes(chapterDiskBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Last weekly sync: ${if (lastSyncMs > 0L) formatCacheDate(lastSyncMs) else "Not yet"} (7-day TTL)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (isFetchingOnline && fetchProgressText.isNotBlank()) {
                                    Text(
                                        text = fetchProgressText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = accent,
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search cached manga or novel...", fontSize = 13.sp) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Clear,
                                            contentDescription = "Clear search",
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            item {
                                GenreFilterPill(
                                    label = "All",
                                    selected = chapterScopeFilter == 0,
                                    accent = accent,
                                    onClick = { chapterScopeFilter = 0 },
                                )
                            }
                            item {
                                GenreFilterPill(
                                    label = "Library",
                                    selected = chapterScopeFilter == 1,
                                    accent = accent,
                                    onClick = { chapterScopeFilter = 1 },
                                )
                            }
                            item {
                                GenreFilterPill(
                                    label = "Non-Lib",
                                    selected = chapterScopeFilter == 2,
                                    accent = accent,
                                    onClick = { chapterScopeFilter = 2 },
                                )
                            }
                            item {
                                GenreFilterPill(
                                    label = "Manga",
                                    selected = typeFilter == 1,
                                    accent = accent,
                                    onClick = { typeFilter = if (typeFilter == 1) 0 else 1 },
                                )
                            }
                            item {
                                GenreFilterPill(
                                    label = "Novels",
                                    selected = typeFilter == 2,
                                    accent = novelAccent,
                                    onClick = { typeFilter = if (typeFilter == 2) 0 else 2 },
                                )
                            }
                        }

                        if (filteredChapterEntries.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (allEntriesSorted.isEmpty()) {
                                        "No chapter counts cached yet."
                                    } else {
                                        "No cached entries match your filter."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                items(
                                    items = filteredChapterEntries,
                                    key = { "offline_ch_${it.key}" },
                                ) { entry ->
                                    val isLibrary = isEntryInLibrary(entry)
                                    val isNov = resolveEntryIsNovel(entry)
                                    val badgeAccent = if (isNov) novelAccent else accent
                                    val canOpen = onClickManga != null && (entry.mangaId != null || (entry.sourceId != null && !entry.url.isNullOrBlank()))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = cardBg,
                                        border = BorderStroke(0.75.dp, cardBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(enabled = canOpen) {
                                                if (entry.mangaId != null && onClickManga != null) {
                                                    onDismissRequest()
                                                    onClickManga(entry.mangaId)
                                                } else if (entry.sourceId != null && !entry.url.isNullOrBlank()) {
                                                    openCachedOnline(
                                                        entry.sourceId,
                                                        isNov,
                                                        entry.url,
                                                        entry.title,
                                                        entry.thumbnailUrl,
                                                        entry.genre,
                                                    )
                                                }
                                            },
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = entry.title.ifBlank { "(Untitled)" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "${if (isNov) "Novel" else "Manga"} • ${if (isLibrary) "Library" else "Non-Lib"} • ${resolveEntrySourceName(entry)} • ${formatCacheDate(entry.updatedAt)}",
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = badgeAccent.copy(alpha = 0.16f),
                                                border = BorderStroke(0.75.dp, badgeAccent.copy(alpha = 0.45f)),
                                            ) {
                                                Text(
                                                    text = "${entry.chapterCount} ch",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = badgeAccent,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    scope.launch {
                                                        ChapterCountCache.deleteEntry(context, entry.key)
                                                    }
                                                },
                                                modifier = Modifier.size(26.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Clear,
                                                    contentDescription = "Remove entry",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (libraryManga.isNotEmpty()) {
                                TextButton(
                                    enabled = !isSyncingNow,
                                    onClick = {
                                        isSyncingNow = true
                                        scope.launch {
                                            ChapterCountCache.syncFromLibrary(context, libraryManga, force = true)
                                            isSyncingNow = false
                                        }
                                    },
                                ) {
                                    Text(if (isSyncingNow) "Syncing..." else "Sync Library")
                                }
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }

                            TextButton(
                                onClick = {
                                    if (!confirmClearChapters) {
                                        confirmClearChapters = true
                                    } else {
                                        confirmClearChapters = false
                                        scope.launch { ChapterCountCache.clearCache(context) }
                                    }
                                },
                            ) {
                                Text(
                                    text = if (confirmClearChapters) "Confirm Clear?" else "Clear Cache",
                                    color = Color(0xFFEF4444),
                                )
                            }
                        }
                    }

                    else -> {
                        val totalRecTitles = remember(recBuckets) { recBuckets.sumOf { it.itemCount } }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "Saved lists: ${recBuckets.size} • Titles: $totalRecTitles • ${formatCacheBytes(recDiskBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Tap a saved list to expand • Tap a title to open offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            item {
                                GenreFilterPill(
                                    label = "Non-Lib Only",
                                    selected = recNonLibOnly,
                                    accent = accent,
                                    onClick = { recNonLibOnly = !recNonLibOnly },
                                )
                            }
                            item {
                                GenreFilterPill(
                                    label = "All",
                                    selected = typeFilter == 0,
                                    accent = accent,
                                    onClick = { typeFilter = 0 },
                                )
                            }
                            item {
                                GenreFilterPill(
                                    label = "Manga",
                                    selected = typeFilter == 1,
                                    accent = accent,
                                    onClick = { typeFilter = 1 },
                                )
                            }
                            item {
                                GenreFilterPill(
                                    label = "Novels",
                                    selected = typeFilter == 2,
                                    accent = novelAccent,
                                    onClick = { typeFilter = 2 },
                                )
                            }
                        }

                        if (recBuckets.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "No recommendation lists cached yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(225.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                items(
                                    items = recBuckets,
                                    key = { "rec_bucket_${it.key}" },
                                ) { bucket ->
                                    val filteredBucketItems = remember(bucket.items, recNonLibOnly, typeFilter, favoriteSourceUrls, favoriteTitles, sourceMetaMap) {
                                        bucket.items.filter { rec ->
                                            val libOk = !recNonLibOnly || !isRecInLibrary(rec)
                                            val isNov = rec.isNovel || (sourceMetaMap[rec.sourceId]?.second == true)
                                            val typeOk = when (typeFilter) {
                                                1 -> !isNov
                                                2 -> isNov
                                                else -> true
                                            }
                                            libOk && typeOk
                                        }
                                    }
                                    val isExpanded = expandedBucketKey == bucket.key
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = cardBg,
                                        border = BorderStroke(0.75.dp, if (isExpanded) accent.copy(alpha = 0.55f) else cardBorder),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        expandedBucketKey = if (isExpanded) null else bucket.key
                                                    }
                                                    .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = bucket.label,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = "${filteredBucketItems.size}/${bucket.itemCount} shown • ${formatCacheBytes(bucket.sizeBytes)} • ${formatCacheDate(bucket.updatedAt)}",
                                                        fontSize = 10.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        scope.launch(Dispatchers.IO) {
                                                            RecommendationCache.deleteBucket(context, bucket.key)
                                                            recRefreshToken++
                                                        }
                                                    },
                                                    modifier = Modifier.size(26.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Delete,
                                                        contentDescription = "Delete cached list",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(15.dp),
                                                    )
                                                }
                                                Icon(
                                                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                                    contentDescription = null,
                                                    tint = accent,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }

                                            if (isExpanded) {
                                                HorizontalDivider(color = cardBorder, thickness = 0.5.dp)
                                                if (filteredBucketItems.isEmpty()) {
                                                    Text(
                                                        text = "No matching entries in this list.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                    )
                                                } else {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                                    ) {
                                                        filteredBucketItems.forEach { rec ->
                                                            val chCount = cacheEntries[ChapterCountCache.onlineKey(rec.sourceId, rec.sManga.url)]?.chapterCount
                                                            val isNov = rec.isNovel || (sourceMetaMap[rec.sourceId]?.second == true)
                                                            val badgeAccent = if (isNov) novelAccent else accent
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .clip(RoundedCornerShape(4.dp))
                                                                    .clickable(enabled = onClickManga != null) {
                                                                        openCachedOnline(
                                                                            rec.sourceId,
                                                                            isNov,
                                                                            rec.sManga.url,
                                                                            rec.sManga.title,
                                                                            rec.sManga.thumbnail_url,
                                                                            rec.sManga.genre,
                                                                        )
                                                                    }
                                                                    .padding(vertical = 2.dp),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically,
                                                            ) {
                                                                Text(
                                                                    text = "${if (isNov) "[N] " else ""}${rec.sManga.title}",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis,
                                                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                                                )
                                                                Text(
                                                                    text = buildString {
                                                                        append(rec.sourceName)
                                                                        if (chCount != null) append(" • ").append(chCount).append("ch")
                                                                    },
                                                                    fontSize = 10.sp,
                                                                    color = badgeAccent,
                                                                    maxLines = 1,
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(
                                onClick = {
                                    if (!confirmClearRecs) {
                                        confirmClearRecs = true
                                    } else {
                                        confirmClearRecs = false
                                        scope.launch(Dispatchers.IO) {
                                            RecommendationCache.clearAll(context)
                                            recRefreshToken++
                                        }
                                    }
                                },
                            ) {
                                Text(
                                    text = if (confirmClearRecs) "Confirm Clear?" else "Clear Rec Cache",
                                    color = Color(0xFFEF4444),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text("Close")
            }
        },
    )
}

private fun formatCacheBytes(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}

private fun formatCacheDate(timestampMs: Long): String {
    if (timestampMs <= 0L) return "Unknown"
    val diffMs = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
    val mins = diffMs / 60_000L
    val hours = mins / 60L
    val days = hours / 24L
    return when {
        mins < 2L -> "Just now"
        mins < 60L -> "${mins}m ago"
        hours < 24L -> "${hours}h ago"
        days == 1L -> "1d ago"
        days < 7L -> "${days}d ago"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestampMs))
    }
}
