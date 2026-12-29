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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import eu.kanade.tachiyomi.source.CatalogueSource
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
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaCover as MangaCoverModel
import kotlin.math.roundToInt

/**
 * SharedPreferences-backed settings for Home/Library recommendations:
 * - Global ON/OFF toggle for the entire library
 * - Per-category disable list
 * - Expand/collapse state of the Home carousel
 */
object RecommendationPrefs {
    private const val PREFS_NAME = "manga_recommendations_prefs"
    private const val KEY_HOME_EXPANDED = "home_recommendations_expanded"
    private const val KEY_LIBRARY_ENABLED = "library_recommendations_enabled"
    private const val KEY_DISABLED_CATEGORIES = "disabled_recommendation_categories"

    private var loaded = false

    private val _homeExpanded = MutableStateFlow(true)
    val homeExpanded: StateFlow<Boolean> = _homeExpanded.asStateFlow()

    private val _libraryRecommendationsEnabled = MutableStateFlow(true)
    val libraryRecommendationsEnabled: StateFlow<Boolean> = _libraryRecommendationsEnabled.asStateFlow()

    private val _disabledCategoryIds = MutableStateFlow<Set<Long>>(emptySet())
    val disabledCategoryIds: StateFlow<Set<Long>> = _disabledCategoryIds.asStateFlow()

    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _homeExpanded.value = prefs.getBoolean(KEY_HOME_EXPANDED, true)
        _libraryRecommendationsEnabled.value = prefs.getBoolean(KEY_LIBRARY_ENABLED, true)
        val rawSet = prefs.getStringSet(KEY_DISABLED_CATEGORIES, emptySet()).orEmpty()
        _disabledCategoryIds.value = rawSet.mapNotNull { it.toLongOrNull() }.toSet()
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

    /**
     * Recommends similar manga from [candidates] based on genre overlap with [target].
     */
    fun recommendSimilarByGenre(
        target: Manga,
        candidates: List<Manga>,
        limit: Int = 12,
    ): List<RecommendedManga> {
        val targetGenres = normalizeGenres(target.genre)
        if (targetGenres.isEmpty()) return emptyList()

        val targetAuthor = target.author?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val targetArtist = target.artist?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }

        return candidates.asSequence()
            .filter { it.id != target.id && it.isNovel == target.isNovel }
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

    /**
     * Builds Home Screen recommendations from the user's library based on their
     * top-ranked and most recently read genres.
     */
    fun recommendForHomeScreen(
        libraryManga: List<LibraryManga>,
        entryRanks: Map<Long, Int>,
        selectedGenre: String? = null,
        limit: Int = 12,
    ): HomeRecommendationResult {
        if (libraryManga.size < 2) {
            return HomeRecommendationResult(emptyList(), emptyList())
        }

        val genreWeights = mutableMapOf<String, Double>()
        val displayNames = mutableMapOf<String, String>()

        for (item in libraryManga) {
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

        val scored = libraryManga.asSequence()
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

    val expanded by RecommendationPrefs.homeExpanded.collectAsState()
    val entryRanks by FilteredLibraryStore.entryRanks.collectAsState()
    var selectedGenre by remember { mutableStateOf<String?>(null) }

    val result = remember(libraryManga, entryRanks, selectedGenre) {
        MangaRecommendationEngine.recommendForHomeScreen(
            libraryManga = libraryManga,
            entryRanks = entryRanks,
            selectedGenre = selectedGenre,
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
 * Fetches offline library matches AND online recommendations from ALL enabled sources.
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
    var recommendations by remember(manga.id) { mutableStateOf<List<RecommendedManga>>(emptyList()) }
    var onlineRecommendations by remember(manga.id) { mutableStateOf<List<OnlineSourceRecommendation>>(emptyList()) }
    var loadingOnline by remember(manga.id) { mutableStateOf(true) }

    val primaryGenre = remember(manga.genre) {
        manga.genre?.firstOrNull { it.isNotBlank() }?.trim()
    }

    LaunchedEffect(manga.id, manga.genre) {
        val favorites = withContext(Dispatchers.IO) {
            runCatching { context.appGraph.getFavorites.await() }.getOrDefault(emptyList())
        }
        recommendations = MangaRecommendationEngine.recommendSimilarByGenre(
            target = manga,
            candidates = favorites,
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
                        src.isNovelSource() == manga.isNovel &&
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
                                .filter {
                                    it.url != manga.url && !it.title.equals(manga.title, ignoreCase = true)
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

            // Deduplicate by title across sources so the user sees diverse titles
            val seenTitles = HashSet<String>()
            seenTitles.add(manga.title.trim().lowercase())
            perSourceResults.filter { rec ->
                seenTitles.add(rec.sManga.title.trim().lowercase())
            }.take(24)
        }
        loadingOnline = false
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

            if (onlineRecommendations.isNotEmpty()) {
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
                        items = onlineRecommendations,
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
 * Ready-to-use tab content for the Home Cinematic Media Hub:
 * Shows online recommendations of NON-LIBRARY manga from all enabled sources
 * based on the user's top library genres.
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
        FilteredLibraryStore.ensureLoaded(context)
    }

    val entryRanks by FilteredLibraryStore.entryRanks.collectAsState()
    val homeGenres = remember(libraryManga, entryRanks) {
        MangaRecommendationEngine.recommendForHomeScreen(libraryManga, entryRanks).topGenres
    }

    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var items by remember { mutableStateOf<List<OnlineSourceRecommendation>>(emptyList()) }

    val libraryTitles = remember(libraryManga) {
        libraryManga.map { it.manga.title.trim().lowercase() }.toSet()
    }
    val libraryUrls = remember(libraryManga) {
        libraryManga.map { it.manga.url }.toSet()
    }

    LaunchedEffect(selectedGenre, homeGenres, refreshKey) {
        isLoading = true
        val query = selectedGenre ?: homeGenres.firstOrNull().orEmpty()
        items = withContext(Dispatchers.IO) {
            val graph = context.appGraph
            val disabledIds = graph.sourcePreferences.disabledSources.get()
            val enabledLangs = graph.sourcePreferences.enabledLanguages.get()

            val onlineSources = runCatching { graph.sourceManager.getOnlineSources() }
                .getOrDefault(emptyList())
                .filter { src ->
                    src.id.toString() !in disabledIds &&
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
                                        sManga.title.trim().lowercase() !in libraryTitles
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
            fetched.filter { seenTitles.add(it.sManga.title.trim().lowercase()) }.take(36)
        }
        isLoading = false
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val accent = if (isDark) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "New to Discover",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Non-library picks across all sources",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { refreshKey++ }) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Refresh",
                    tint = accent,
                )
            }
        }

        if (homeGenres.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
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
            Spacer(modifier = Modifier.height(8.dp))
        }

        when {
            isLoading && items.isEmpty() -> {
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
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(
                        items = items,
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
