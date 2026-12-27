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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.MangaCover as MangaCoverModel
import tachiyomi.presentation.core.components.material.PullRefresh
import kotlin.time.Duration.Companion.seconds

private val HubCardBg = Color(0xFF141823)
private val HubCardBorder = Color.White.copy(alpha = 0.08f)
private val HubAccentBlue = Color(0xFF38BDF8)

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
    allCategories: List<Category>,
    libraryCategoryIds: Map<Int, Set<Long>>,
    activeLibraryId: Int,
    entryRanks: Map<Long, Int>,
    genreBlendEnabled: Boolean,
    contentPadding: PaddingValues,
    onClickManga: (Long) -> Unit,
    onContinueReading: (LibraryManga) -> Unit,
    onSelectLibrary: (Int) -> Unit,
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

    val totalPages = 1 + libraries.size
    val pagerState = rememberPagerState(initialPage = 0) { totalPages }

    LaunchedEffect(pagerState, libraries) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                if (page > 0) {
                    val lib = libraries.getOrNull(page - 1)
                    if (lib != null && lib.id != activeLibraryId) {
                        onSelectLibrary(lib.id)
                    }
                }
            }
    }

    val visibleAllManga = remember(allLibraryManga, unlockedSecret, membershipVersion) {
        allLibraryManga.filter { item ->
            !FilteredLibraryStore.isEntryInAnySecretLibrary(item.id) || unlockedSecret
        }
    }

    val lastSeenItem = remember(visibleAllManga) {
        visibleAllManga
            .filter { it.lastRead != null }
            .maxByOrNull { it.lastRead!! }
            ?: visibleAllManga.firstOrNull { it.unreadCount > 0L }
            ?: visibleAllManga.firstOrNull()
    }

    val firstRankedItem = remember(visibleAllManga, entryRanks) {
        visibleAllManga
            .filter { it.id in entryRanks }
            .minByOrNull { entryRanks[it.id] ?: Int.MAX_VALUE }
    }

    val libraryLanes = remember(allLibraryManga, libraries, entryRanks, membershipVersion) {
        libraries.map { lib ->
            val items = allLibraryManga
                .filter { FilteredLibraryStore.isEntryInLibrary(it.id, lib.id) }
                .sortedWith(itemComparator)
            lib to items
        }
    }

    val sortedCategories = remember(allCategories) {
        allCategories.sortedWith(compareBy<Category>({ it.isSystemCategory }, { it.order }, { it.id }))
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
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "pill_home") {
                        HubTabPill(
                            label = "Home",
                            selected = pagerState.currentPage == 0,
                            onClick = { scope.launch { pagerState.animateScrollToPage(0) } },
                        )
                    }
                    items(
                        items = libraries,
                        key = { "pill_lib_${it.id}" },
                    ) { lib ->
                        val targetPage = libraries.indexOfFirst { it.id == lib.id } + 1
                        HubTabPill(
                            label = if (lib.isSecret) "${lib.name} (Secret)" else lib.name,
                            selected = pagerState.currentPage == targetPage,
                            onClick = {
                                if (targetPage in 1 until totalPages) {
                                    scope.launch { pagerState.animateScrollToPage(targetPage) }
                                }
                            },
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = HubCardBg,
                    border = BorderStroke(1.dp, HubCardBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onSwitchToGrid),
                ) {
                    Text(
                        text = "Grid",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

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
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 1,
                ) { pageIndex ->
                    if (pageIndex == 0) {
                        HomeHubPage(
                            lastSeenItem = lastSeenItem,
                            firstRankedItem = firstRankedItem,
                            libraryLanes = libraryLanes,
                            categories = sortedCategories,
                            visibleAllManga = visibleAllManga,
                            entryRanks = entryRanks,
                            genreBlendEnabled = genreBlendEnabled,
                            bottomPadding = contentPadding.calculateBottomPadding() + 92.dp,
                            onClickManga = onClickManga,
                            onContinueReading = onContinueReading,
                            onJumpToLibraryPage = { libId ->
                                val idx = libraries.indexOfFirst { it.id == libId }
                                if (idx >= 0) {
                                    scope.launch { pagerState.animateScrollToPage(idx + 1) }
                                }
                            },
                        )
                    } else {
                        val libPair = libraryLanes.getOrNull(pageIndex - 1)
                        if (libPair != null) {
                            val (lib, libItems) = libPair
                            val allowedCatIds = libraryCategoryIds[lib.id]
                            val libCategories = remember(sortedCategories, allowedCatIds) {
                                if (allowedCatIds == null) {
                                    sortedCategories
                                } else {
                                    sortedCategories.filter { it.isSystemCategory || it.id in allowedCatIds }
                                }
                            }
                            SingleLibraryHubPage(
                                library = lib,
                                items = libItems,
                                categories = libCategories,
                                entryRanks = entryRanks,
                                genreBlendEnabled = genreBlendEnabled,
                                bottomPadding = contentPadding.calculateBottomPadding() + 92.dp,
                                onClickManga = onClickManga,
                                onContinueReading = onContinueReading,
                                onOpenGridForLibrary = { onSeeAllLibrary(lib.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HubTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) HubAccentBlue.copy(alpha = 0.22f) else HubCardBg,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) HubAccentBlue.copy(alpha = 0.75f) else HubCardBorder,
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) HubAccentBlue else Color.White.copy(alpha = 0.75f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun HomeHubPage(
    lastSeenItem: LibraryManga?,
    firstRankedItem: LibraryManga?,
    libraryLanes: List<Pair<LibraryViewModel.CustomLibrary, List<LibraryManga>>>,
    categories: List<Category>,
    visibleAllManga: List<LibraryManga>,
    entryRanks: Map<Long, Int>,
    genreBlendEnabled: Boolean,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onClickManga: (Long) -> Unit,
    onContinueReading: (LibraryManga) -> Unit,
    onJumpToLibraryPage: (Int) -> Unit,
) {
    val itemComparator = remember(entryRanks) { cinematicItemComparator(entryRanks) }

    val categoryGroups = remember(visibleAllManga, categories, entryRanks) {
        categories.mapNotNull { cat ->
            val catItems = visibleAllManga
                .filter { cat.id in it.categories || (cat.isSystemCategory && it.categories.isEmpty()) }
                .sortedWith(itemComparator)
            if (catItems.isEmpty()) null else cat to catItems
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (lastSeenItem != null) {
            item(key = "home_last_seen_${lastSeenItem.id}") {
                HeroSpotlightCard(
                    item = lastSeenItem,
                    badgeLabel = "LAST SEEN",
                    rank = entryRanks[lastSeenItem.id],
                    genreBlendEnabled = genreBlendEnabled,
                    onClickDetails = { onClickManga(lastSeenItem.id) },
                    onClickResume = { onContinueReading(lastSeenItem) },
                )
            }
        }

        if (firstRankedItem != null && firstRankedItem.id != lastSeenItem?.id) {
            item(key = "home_first_ranked_${firstRankedItem.id}") {
                val r = entryRanks[firstRankedItem.id]
                HeroSpotlightCard(
                    item = firstRankedItem,
                    badgeLabel = if (r != null) "RANK #$r SPOTLIGHT" else "TOP RANKED",
                    rank = r,
                    genreBlendEnabled = genreBlendEnabled,
                    onClickDetails = { onClickManga(firstRankedItem.id) },
                    onClickResume = { onContinueReading(firstRankedItem) },
                )
            }
        }

        val nonEmptyLibs = libraryLanes.filter { it.second.isNotEmpty() }
        if (nonEmptyLibs.isNotEmpty()) {
            item(key = "home_libs_header") {
                HubSectionHeader(
                    title = "LIBRARIES (SWIPE SIDEWAYS)",
                    accent = HubAccentBlue,
                )
            }
            nonEmptyLibs.forEach { (lib, items) ->
                item(key = "home_lib_card_${lib.id}") {
                    ObsidianSwimlaneCard(
                        title = if (lib.isSecret) "${lib.name} (Secret)" else lib.name,
                        subtitle = "${items.size} titles",
                        accent = HubAccentBlue,
                        items = items.take(24),
                        entryRanks = entryRanks,
                        onClickManga = onClickManga,
                        onSeeAll = { onJumpToLibraryPage(lib.id) },
                    )
                }
            }
        }

        if (categoryGroups.isNotEmpty()) {
            item(key = "home_cats_header") {
                HubSectionHeader(
                    title = "CATEGORIES IN ORDER",
                    accent = Color(0xFFA855F7),
                )
            }
            categoryGroups.forEach { (cat, items) ->
                val catName = if (cat.isSystemCategory) "Default" else cat.name
                item(key = "home_cat_card_${cat.id}") {
                    ObsidianSwimlaneCard(
                        title = catName,
                        subtitle = "${items.size} titles",
                        accent = Color(0xFFA855F7),
                        items = items.take(24),
                        entryRanks = entryRanks,
                        onClickManga = onClickManga,
                        onSeeAll = null,
                    )
                }
            }
        }
    }
}

@Composable
private fun SingleLibraryHubPage(
    library: LibraryViewModel.CustomLibrary,
    items: List<LibraryManga>,
    categories: List<Category>,
    entryRanks: Map<Long, Int>,
    genreBlendEnabled: Boolean,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onClickManga: (Long) -> Unit,
    onContinueReading: (LibraryManga) -> Unit,
    onOpenGridForLibrary: () -> Unit,
) {
    val spotlight = remember(items, entryRanks) {
        items.firstOrNull { it.id in entryRanks }
            ?: items.filter { it.lastRead != null }.maxByOrNull { it.lastRead!! }
            ?: items.firstOrNull()
    }

    val categoryGroups = remember(items, categories) {
        categories.mapNotNull { cat ->
            val catItems = items.filter {
                cat.id in it.categories || (cat.isSystemCategory && it.categories.isEmpty())
            }
            if (catItems.isEmpty()) null else cat to catItems
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (spotlight != null) {
            item(key = "lib_${library.id}_spotlight_${spotlight.id}") {
                val r = entryRanks[spotlight.id]
                HeroSpotlightCard(
                    item = spotlight,
                    badgeLabel = if (r != null) "${library.name.uppercase()} • #$r" else library.name.uppercase(),
                    rank = r,
                    genreBlendEnabled = genreBlendEnabled,
                    onClickDetails = { onClickManga(spotlight.id) },
                    onClickResume = { onContinueReading(spotlight) },
                )
            }
        }

        if (categoryGroups.isNotEmpty()) {
            item(key = "lib_${library.id}_cats_header") {
                HubSectionHeader(
                    title = "${library.name.uppercase()} CATEGORIES",
                    accent = HubAccentBlue,
                )
            }
            categoryGroups.forEach { (cat, catItems) ->
                val catName = if (cat.isSystemCategory) "Default" else cat.name
                item(key = "lib_${library.id}_cat_${cat.id}") {
                    ObsidianSwimlaneCard(
                        title = catName,
                        subtitle = "${catItems.size} titles",
                        accent = HubAccentBlue,
                        items = catItems.take(30),
                        entryRanks = entryRanks,
                        onClickManga = onClickManga,
                        onSeeAll = onOpenGridForLibrary,
                    )
                }
            }
        } else if (items.isNotEmpty()) {
            item(key = "lib_${library.id}_all_card") {
                ObsidianSwimlaneCard(
                    title = library.name,
                    subtitle = "${items.size} titles",
                    accent = HubAccentBlue,
                    items = items.take(30),
                    entryRanks = entryRanks,
                    onClickManga = onClickManga,
                    onSeeAll = onOpenGridForLibrary,
                )
            }
        } else {
            item(key = "lib_${library.id}_empty") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = HubCardBg,
                    border = BorderStroke(1.dp, HubCardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp, horizontal = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No titles in ${library.name} yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.65f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HubSectionHeader(
    title: String,
    accent: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(13.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.1.sp,
            color = accent,
        )
    }
}

@Composable
private fun HeroSpotlightCard(
    item: LibraryManga,
    badgeLabel: String,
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
        shape = RoundedCornerShape(22.dp),
        color = HubCardBg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        shadowElevation = 10.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(220.dp)
            .clip(RoundedCornerShape(22.dp))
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
                    .alpha(0.30f),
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
                        .padding(end = 10.dp),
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
                        .width(110.dp)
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
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            color = accent.copy(alpha = 0.95f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
private fun ObsidianSwimlaneCard(
    title: String,
    subtitle: String,
    accent: Color,
    items: List<LibraryManga>,
    entryRanks: Map<Long, Int>,
    onClickManga: (Long) -> Unit,
    onSeeAll: (() -> Unit)?,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = HubCardBg,
        border = BorderStroke(1.dp, HubCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(22.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(accent),
                    )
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
                }
                if (onSeeAll != null) {
                    TextButton(onClick = onSeeAll) {
                        Text(
                            text = "See All →",
                            style = MaterialTheme.typography.labelLarge,
                            color = HubAccentBlue,
                        )
                    }
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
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
                            .width(112.dp)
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
                                    color = HubAccentBlue,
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
}
