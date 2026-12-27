@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.presentation.library.components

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
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.ui.library.FilteredLibraryStore
import eu.kanade.tachiyomi.ui.library.LibraryViewModel
import eu.kanade.tachiyomi.ui.theme.GenreColorPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.MangaCover as MangaCoverModel
import tachiyomi.presentation.core.components.material.PullRefresh
import kotlin.time.Duration.Companion.seconds

private fun cinematicItemComparator(entryRanks: Map<Long, Int>): Comparator<LibraryManga> = Comparator { a, b ->
    val rankCmp = (entryRanks[a.id] ?: Int.MAX_VALUE).compareTo(entryRanks[b.id] ?: Int.MAX_VALUE)
    if (rankCmp != 0) return@Comparator rankCmp
    val readCmp = compareValues(b.lastRead, a.lastRead)
    if (readCmp != 0) return@Comparator readCmp
    compareValues(b.chapterFetchedAt, a.chapterFetchedAt)
}

@Composable
internal fun CinematicLibraryHub(
    allLibraryManga: List<LibraryManga>,
    libraries: List<LibraryViewModel.CustomLibrary>,
    activeLibraryId: Int,
    entryRanks: Map<Long, Int>,
    genreBlendEnabled: Boolean,
    contentPadding: PaddingValues,
    onClickManga: (Long) -> Unit,
    onContinueReading: (LibraryManga) -> Unit,
    onSeeAllLibrary: (Int) -> Unit,
    onSwitchToGrid: () -> Unit,
    onRefresh: suspend () -> Boolean,
) {
    val layoutDirection = LocalLayoutDirection.current
    val scope = rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }
    val membershipVersion by FilteredLibraryStore.membershipVersion.collectAsState()
    val unlockedSecret by FilteredLibraryStore.unlockedSecretSession.collectAsState()

    val itemComparator = remember(entryRanks) { cinematicItemComparator(entryRanks) }

    val activeItems = remember(allLibraryManga, activeLibraryId, libraries, entryRanks, membershipVersion) {
        allLibraryManga
            .filter { FilteredLibraryStore.isEntryInLibrary(it.id, activeLibraryId) }
            .sortedWith(itemComparator)
    }

    val spotlight = remember(activeItems, allLibraryManga, entryRanks, membershipVersion) {
        activeItems.firstOrNull { it.id in entryRanks }
            ?: activeItems.firstOrNull { it.unreadCount > 0L }
            ?: activeItems.firstOrNull()
            ?: allLibraryManga.firstOrNull { FilteredLibraryStore.isEntryInActiveLibrary(it.id) }
    }

    val topRanked = remember(allLibraryManga, entryRanks, unlockedSecret, membershipVersion) {
        allLibraryManga
            .filter { item ->
                item.id in entryRanks &&
                    (!FilteredLibraryStore.isEntryInAnySecretLibrary(item.id) || unlockedSecret)
            }
            .sortedBy { entryRanks[it.id] ?: Int.MAX_VALUE }
            .take(20)
    }

    val libraryLanes = remember(allLibraryManga, libraries, entryRanks, membershipVersion) {
        libraries.mapNotNull { lib ->
            val items = allLibraryManga
                .filter { FilteredLibraryStore.isEntryInLibrary(it.id, lib.id) }
                .sortedWith(itemComparator)
            if (items.isEmpty()) null else lib to items
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GenreColorPalette.ObsidianBackground)
            .padding(
                top = contentPadding.calculateTopPadding(),
                start = contentPadding.calculateStartPadding(layoutDirection),
                end = contentPadding.calculateEndPadding(layoutDirection),
            ),
    ) {
        PullRefresh(
            refreshing = isRefreshing,
            enabled = true,
            onRefresh = {
                scope.launch {
                    if (!onRefresh()) return@launch
                    isRefreshing = true
                    delay(1.seconds)
                    isRefreshing = false
                }
            },
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = 8.dp,
                    bottom = contentPadding.calculateBottomPadding() + 88.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item(key = "hub_mode_bar") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "MEDIA HUB",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp,
                            color = Color.White.copy(alpha = 0.65f),
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = GenreColorPalette.ObsidianGlass,
                            border = BorderStroke(1.dp, GenreColorPalette.ObsidianBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onSwitchToGrid),
                        ) {
                            Text(
                                text = "Grid View",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                if (spotlight != null) {
                    item(key = "hero_spotlight_${spotlight.id}") {
                        HeroSpotlightCard(
                            item = spotlight,
                            rank = entryRanks[spotlight.id],
                            genreBlendEnabled = genreBlendEnabled,
                            onClickDetails = { onClickManga(spotlight.id) },
                            onClickResume = { onContinueReading(spotlight) },
                        )
                    }
                }

                if (topRanked.isNotEmpty()) {
                    item(key = "lane_top_ranked") {
                        CinematicSwimlane(
                            title = "Top Ranked",
                            subtitle = "${topRanked.size} ranked",
                            items = topRanked,
                            entryRanks = entryRanks,
                            onClickManga = onClickManga,
                            onSeeAll = null,
                        )
                    }
                }

                libraryLanes.forEach { (lib, items) ->
                    item(key = "lane_lib_${lib.id}") {
                        CinematicSwimlane(
                            title = if (lib.isSecret) "${lib.name} (Secret)" else lib.name,
                            subtitle = "${items.size} titles",
                            items = items.take(24),
                            entryRanks = entryRanks,
                            onClickManga = onClickManga,
                            onSeeAll = { onSeeAllLibrary(lib.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroSpotlightCard(
    item: LibraryManga,
    rank: Int?,
    genreBlendEnabled: Boolean,
    onClickDetails: () -> Unit,
    onClickResume: () -> Unit,
) {
    val manga = item.manga
    val accent = remember(manga.genre) { GenreColorPalette.primaryAccent(manga.genre) }
    val backdropBrush = remember(manga.genre, genreBlendEnabled) {
        if (genreBlendEnabled) {
            GenreColorPalette.composeBackdropBrush(
                genres = manga.genre,
                baseColor = GenreColorPalette.ObsidianSurface,
                blendAlpha = 0.36f,
            )
        } else {
            Brush.verticalGradient(
                listOf(Color(0xFF1A1E2E), GenreColorPalette.ObsidianSurface),
            )
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = GenreColorPalette.ObsidianSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        shadowElevation = 10.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(216.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClickDetails),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(backdropBrush),
            )

            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(manga)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(12.dp)
                    .alpha(0.28f),
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to GenreColorPalette.ObsidianBackground.copy(alpha = 0.88f),
                            0.65f to GenreColorPalette.ObsidianBackground.copy(alpha = 0.62f),
                            1f to GenreColorPalette.ObsidianBackground.copy(alpha = 0.30f),
                        ),
                    ),
            )

            if (rank != null) {
                val formattedRank = "#${rank.toString().padStart(2, '0')}"
                Text(
                    text = formattedRank,
                    fontSize = 108.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-4).sp,
                    color = Color.White.copy(alpha = 0.11f),
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 10.dp, top = 0.dp),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(108.dp)
                        .aspectRatio(MangaCover.Book.ratio)
                        .clip(RoundedCornerShape(12.dp)),
                ) {
                    MangaCover.Book(
                        modifier = Modifier.fillMaxSize(),
                        data = MangaCoverModel(
                            mangaId = manga.id,
                            sourceId = manga.source,
                            isMangaFavorite = manga.favorite,
                            url = manga.thumbnailUrl,
                            lastModified = manga.coverLastModified,
                        ),
                    )
                    if (rank != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp),
                        ) {
                            RankBadge(rank = rank)
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (rank != null) "RANK #$rank SPOTLIGHT" else "FEATURED SPOTLIGHT",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            color = accent.copy(alpha = 0.95f),
                            maxLines = 1,
                        )
                        Text(
                            text = manga.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val genrePreview = manga.genre
                            ?.take(3)
                            ?.joinToString(" • ")
                            ?.takeIf { it.isNotBlank() }
                        if (genrePreview != null) {
                            Text(
                                text = genrePreview,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (item.unreadCount > 0L) {
                            Text(
                                text = "${item.unreadCount} unread chapters",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF7DD3FC),
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = onClickResume,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = GenreColorPalette.ObsidianBackground,
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Icon(
                                imageVector = MaterialSymbols.RoundedFilled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Resume",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        OutlinedButton(
                            onClick = onClickDetails,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = Color.White,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Text(
                                text = "Details",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CinematicSwimlane(
    title: String,
    subtitle: String,
    items: List<LibraryManga>,
    entryRanks: Map<Long, Int>,
    onClickManga: (Long) -> Unit,
    onSeeAll: (() -> Unit)?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.55f),
                )
            }
            if (onSeeAll != null) {
                TextButton(onClick = onSeeAll) {
                    Text(
                        text = "See All →",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(
                items = items,
                key = { "${title}_${it.id}" },
            ) { libManga ->
                val manga = libManga.manga
                val rank = entryRanks[manga.id]
                Column(
                    modifier = Modifier
                        .width(114.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onClickManga(manga.id) },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(MangaCover.Book.ratio)
                            .clip(RoundedCornerShape(12.dp)),
                    ) {
                        MangaCover.Book(
                            modifier = Modifier.fillMaxSize(),
                            data = MangaCoverModel(
                                mangaId = manga.id,
                                sourceId = manga.source,
                                isMangaFavorite = manga.favorite,
                                url = manga.thumbnailUrl,
                                lastModified = manga.coverLastModified,
                            ),
                        )
                        if (libManga.unreadCount > 0L) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFF38BDF8),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(5.dp),
                            ) {
                                Text(
                                    text = libManga.unreadCount.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF07131E),
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                        if (rank != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(5.dp),
                            ) {
                                RankBadge(rank = rank)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = manga.title,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.92f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 16.sp,
                    )
                }
            }
        }
    }
}
