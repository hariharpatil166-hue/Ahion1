package eu.kanade.tachiyomi.ui.discover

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.TabOptions
import coil3.compose.AsyncImage
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.manga.components.CacheViewerCornerPill
import eu.kanade.presentation.manga.components.NsfwFilterCornerPill
import eu.kanade.presentation.manga.components.OfflineCacheViewerDialog
import eu.kanade.presentation.manga.components.OnlineSourceRecommendation
import eu.kanade.presentation.manga.components.RecommendationCache
import eu.kanade.presentation.manga.components.RecommendationNsfwFilter
import eu.kanade.presentation.manga.components.RecommendationPrefs
import eu.kanade.presentation.manga.components.RecommendationSettingsDialog
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.data.cache.ChapterCountCache
import eu.kanade.tachiyomi.source.isNovelSource
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import mihon.app.di.appGraph
import mihon.domain.manga.model.toDomainManga
import tachiyomi.presentation.core.components.material.Scaffold

private data class DiscoverSourceGroup(
    val sourceId: Long,
    val sourceName: String,
    val isNovel: Boolean,
    val mangas: List<SManga>,
)

data object DiscoverTab : Tab {

    override val options: TabOptions
        @Composable
        get() {
            val icon = rememberVectorPainter(Icons.Filled.Explore)
            return TabOptions(
                index = 6u,
                title = "Discover",
                icon = icon,
            )
        }

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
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
        var showSettingsDialog by remember { mutableStateOf(false) }
        var showCacheViewerDialog by remember { mutableStateOf(false) }
        var refreshKey by remember { mutableIntStateOf(0) }
        var isRefreshingInBg by remember { mutableStateOf(false) }
        var sections by remember { mutableStateOf<List<DiscoverSourceGroup>>(emptyList()) }

        LaunchedEffect(hideNsfw, sourceFilterMode, selectedSourceIds, excludedSourceIds, refreshKey) {
            val srcTag = RecommendationPrefs.sourceFilterCacheTag(sourceFilterMode, selectedSourceIds, excludedSourceIds)
            val cacheKey = "discover_tab_${if (hideNsfw) "sfw" else "all"}_$srcTag"

            // 1. Show cached popular manga immediately
            val cachedFlat = withContext(Dispatchers.IO) {
                RecommendationCache.loadOnlineRecommendations(context, cacheKey)
                    .filter {
                        RecommendationPrefs.isSourceAllowed(it.sourceId, sourceFilterMode, selectedSourceIds, excludedSourceIds) &&
                            (!hideNsfw || !RecommendationNsfwFilter.isNsfwSManga(it.sManga, it.sourceName))
                    }
            }
            if (cachedFlat.isNotEmpty()) {
                sections = cachedFlat
                    .groupBy { it.sourceId }
                    .map { (sourceId, list) ->
                        DiscoverSourceGroup(
                            sourceId = sourceId,
                            sourceName = list.first().sourceName,
                            isNovel = list.first().isNovel,
                            mangas = list.map { it.sManga },
                        )
                    }
            }

            // 2. Refresh in background & update cache
            isRefreshingInBg = true
            val freshFlat = withContext(Dispatchers.IO) {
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
                    .take(10)

                val semaphore = Semaphore(3)
                val fetched = coroutineScope {
                    onlineSources.map { source ->
                        async {
                            semaphore.withPermit {
                                val mangas = runCatching {
                                    source.getPopularManga(1).mangas
                                        .filter { !hideNsfw || !RecommendationNsfwFilter.isNsfwSManga(it, source.name) }
                                        .take(15)
                                }.getOrDefault(emptyList())
                                mangas.map { sManga ->
                                    OnlineSourceRecommendation(
                                        sourceId = source.id,
                                        sourceName = source.name,
                                        isNovel = source.isNovelSource(),
                                        sManga = sManga,
                                    )
                                }
                            }
                        }
                    }.awaitAll().flatten()
                }
                if (fetched.isNotEmpty()) {
                    RecommendationCache.saveOnlineRecommendations(context, cacheKey, fetched)
                }
                fetched
            }

            if (freshFlat.isNotEmpty()) {
                sections = freshFlat
                    .groupBy { it.sourceId }
                    .map { (sourceId, list) ->
                        DiscoverSourceGroup(
                            sourceId = sourceId,
                            sourceName = list.first().sourceName,
                            isNovel = list.first().isNovel,
                            mangas = list.map { it.sManga },
                        )
                    }
            }
            val toCache = sections.flatMap { grp -> grp.mangas.map { grp.sourceId to it } }
            if (toCache.isNotEmpty()) {
                ChapterCountCache.enqueueOnlineFetch(context, toCache)
            }
            isRefreshingInBg = false
        }

        val visibleSections = remember(sections, minChapters, chapterCache) {
            if (minChapters <= 0) {
                sections
            } else {
                sections.mapNotNull { grp ->
                    val filtered = grp.mangas.filter { sManga ->
                        val count = chapterCache[ChapterCountCache.onlineKey(grp.sourceId, sManga.url)]?.chapterCount
                        count == null || count >= minChapters
                    }
                    if (filtered.isEmpty()) null else grp.copy(mangas = filtered)
                }
            }
        }

        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        val accent = if (isDark) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary
        val cardBg = if (isDark) Color(0xFF141823).copy(alpha = 0.85f) else MaterialTheme.colorScheme.surfaceContainerLow
        val cardBorder = if (isDark) Color.White.copy(alpha = 0.09f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

        if (showSettingsDialog) {
            RecommendationSettingsDialog(
                activeCategory = null,
                onClickManga = { id -> navigator.push(MangaScreen(id, fromSource = true)) },
                onDismissRequest = { showSettingsDialog = false },
            )
        }

        if (showCacheViewerDialog) {
            OfflineCacheViewerDialog(
                onClickManga = { id -> navigator.push(MangaScreen(id, fromSource = true)) },
                initialTab = 0,
                onDismissRequest = { showCacheViewerDialog = false },
            )
        }

        Scaffold(
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AppBar(
                        title = "Discover",
                        subtitle = "Popular from your sources",
                        actions = {
                            NsfwFilterCornerPill(
                                hideNsfw = hideNsfw,
                                accent = accent,
                                onClick = { RecommendationPrefs.setHideNsfwRecommendations(context, !hideNsfw) },
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            CacheViewerCornerPill(
                                accent = accent,
                                onClick = { showCacheViewerDialog = true },
                            )
                            IconButton(onClick = { showSettingsDialog = true }) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = "Recommendation Settings",
                                )
                            }
                            IconButton(onClick = { refreshKey++ }) {
                                if (isRefreshingInBg && sections.isNotEmpty()) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = accent,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "Refresh",
                                    )
                                }
                            }
                        },
                    )
                    if (isRefreshingInBg && sections.isNotEmpty()) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp),
                            color = accent,
                            trackColor = Color.Transparent,
                        )
                    }
                }
            },
        ) { contentPadding ->
            when {
                isRefreshingInBg && sections.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(contentPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(color = accent)
                            Text(
                                text = "Loading popular manga from your sources...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                sections.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(contentPadding)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No online sources returned popular manga. Check your installed extensions or internet connection, then tap Refresh.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = contentPadding.calculateTopPadding() + 8.dp,
                            bottom = contentPadding.calculateBottomPadding() + 96.dp,
                            start = 12.dp,
                            end = 12.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(
                            items = visibleSections,
                            key = { "discover_src_${it.sourceId}" },
                        ) { section ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = cardBg,
                                border = BorderStroke(1.dp, cardBorder),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                ) {
                                    Text(
                                        text = section.sourceName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                    )

                                    Spacer(modifier = Modifier.height(10.dp))

                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        items(
                                            items = section.mangas,
                                            key = { "${section.sourceId}_${it.url}" },
                                        ) { sManga ->
                                            DiscoverOnlineMangaCard(
                                                sManga = sManga,
                                                onClick = {
                                                    scope.launch {
                                                        val saved = withContext(Dispatchers.IO) {
                                                            runCatching {
                                                                val domain = sManga.toDomainManga(
                                                                    sourceId = section.sourceId,
                                                                    isNovel = section.isNovel,
                                                                )
                                                                context.appGraph.networkToLocalManga(domain)
                                                            }.getOrNull()
                                                        }
                                                        if (saved != null) {
                                                            navigator.push(MangaScreen(saved.id, fromSource = true))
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
                }
            }
        }
    }
}

@Composable
private fun DiscoverOnlineMangaCard(
    sManga: SManga,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(102.dp)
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
                model = sManga.thumbnail_url,
                contentDescription = sManga.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)),
                        ),
                    ),
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = sManga.title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 14.sp,
        )
    }
}
