package eu.kanade.presentation.library.components

import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import eu.kanade.tachiyomi.ui.theme.AmbientEffectStore
import eu.kanade.tachiyomi.ui.theme.AmbientEffectType
import eu.kanade.tachiyomi.ui.theme.LibraryUiExtrasStore
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import eu.kanade.tachiyomi.ui.library.FilteredLibraryStore
import eu.kanade.tachiyomi.ui.library.LibraryItem
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.MangaCover

@Composable
internal fun LibraryComfortableGrid(
    items: List<LibraryItem>,
    columns: Int,
    contentPadding: PaddingValues,
    selection: Set<Long>,
    onClick: (LibraryManga) -> Unit,
    onLongClick: (LibraryManga) -> Unit,
    onClickContinueReading: ((LibraryManga) -> Unit)?,
    searchQuery: String?,
    onGlobalSearchClicked: () -> Unit,
    titleMaxLines: Int = 2,
    isLoadingMore: Boolean = false,
    onRetryLoadMore: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    remember(context) {
        AmbientEffectStore.ensureLoaded(context)
        LibraryUiExtrasStore.ensureLoaded(context)
        LibraryRadialPrefs.ensureLoaded(context)
    }
    val entryRanks by FilteredLibraryStore.entryRanks.collectAsState()
    val libEffects by AmbientEffectStore.libraryEffects.collectAsState()
    val catEffects by AmbientEffectStore.categoryEffects.collectAsState()
    val mangaEffects by AmbientEffectStore.mangaEffects.collectAsState()
    val activeLibraryId by AmbientEffectStore.currentActiveLibraryId.collectAsState()
    val coverBorderEffectsEnabled by LibraryUiExtrasStore.coverBorderEffectsEnabled.collectAsState()
    val useRadialCircleUi by LibraryRadialPrefs.useRadialCircleUi.collectAsState()
    val circleScalePercent by LibraryRadialPrefs.circleScalePercent.collectAsState()
    val disabledRadialCategories by LibraryRadialPrefs.disabledCategoryIds.collectAsState()
    val activeRadialCategoryId by LibraryRadialPrefs.activeCategoryId.collectAsState()
    val radialEnabledHere = useRadialCircleUi && (activeRadialCategoryId == null || activeRadialCategoryId !in disabledRadialCategories)

    val gridState = rememberLazyGridState()
    val showRadialHero = radialEnabledHere && searchQuery.isNullOrEmpty() && items.size >= 2
    val radialSplit = remember(items, entryRanks, showRadialHero) {
        if (showRadialHero) {
            splitForRadialHero(items, entryRanks)
        } else {
            RadialLibrarySplit(null, emptyList(), items)
        }
    }
    val gridItems = remember(radialSplit.remainingItems, columns, entryRanks, useRadialCircleUi) {
        if (useRadialCircleUi) {
            radialSplit.remainingItems
        } else {
            arrangeCenterFeatured(radialSplit.remainingItems, columns, entryRanks)
        }
    }
    val collapseRangePx = with(LocalDensity.current) { 280.dp.toPx() }
    val collapseProgress by remember(collapseRangePx) {
        derivedStateOf {
            when {
                gridState.firstVisibleItemIndex > 0 -> 1f
                else -> (gridState.firstVisibleItemScrollOffset / collapseRangePx).coerceIn(0f, 1f)
            }
        }
    }

    LazyLibraryGrid(
        modifier = Modifier.fillMaxSize(),
        columns = columns,
        contentPadding = contentPadding,
        state = gridState,
    ) {
        globalSearchItem(searchQuery, onGlobalSearchClicked)

        radialSplit.centerItem?.let { centerItem ->
            item(
                key = "library_radial_hero",
                span = { GridItemSpan(maxLineSpan) },
                contentType = "library_radial_hero",
            ) {
                LibraryRadialHero(
                    centerItem = centerItem,
                    orbitItems = radialSplit.orbitItems,
                    entryRanks = entryRanks,
                    selection = selection,
                    collapseProgress = collapseProgress,
                    circleScalePercent = circleScalePercent,
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onDisableCircleUi = {
                        val catId = activeRadialCategoryId
                        if (catId != null) {
                            LibraryRadialPrefs.setCategoryRadialEnabled(context, catId, false)
                        } else {
                            LibraryRadialPrefs.setUseRadialCircleUi(context, false)
                        }
                    },
                )
            }
        }

        items(
            count = gridItems.size,
            key = { gridItems.libraryItemKey(it) },
            contentType = { "library_comfortable_grid_item" },
        ) { index ->
            val libraryItem = gridItems[index]
            val manga = libraryItem.libraryManga.manga
            val coverBorderEffect = if (coverBorderEffectsEnabled) {
                AmbientEffectStore.resolveEffect(
                    libraryId = activeLibraryId,
                    categoryIds = libraryItem.libraryManga.categories,
                    mangaId = manga.id,
                    libMap = libEffects,
                    catMap = catEffects,
                    mangaMap = mangaEffects,
                )
            } else {
                AmbientEffectType.NONE
            }
            MangaComfortableGridItem(
                isSelected = manga.id in selection,
                coverBorderEffect = coverBorderEffect,
                title = manga.title,
                coverData = MangaCover(
                    mangaId = manga.id,
                    sourceId = manga.source,
                    isMangaFavorite = manga.favorite,
                    url = manga.thumbnailUrl,
                    lastModified = manga.coverLastModified,
                ),
                coverBadgeStart = {
                    DownloadsBadge(count = libraryItem.badges.downloadCount)
                    UnreadBadge(count = libraryItem.badges.unreadCount)
                },
                coverBadgeEnd = {
                    entryRanks[manga.id]?.let { rank ->
                        RankBadge(rank = rank)
                    }
                    LanguageBadge(
                        isLocal = libraryItem.badges.isLocal,
                        sourceLanguage = libraryItem.badges.sourceLanguage,
                    )
                },
                onLongClick = { onLongClick(libraryItem.libraryManga) },
                onClick = { onClick(libraryItem.libraryManga) },
                onClickContinueReading = if (onClickContinueReading != null && libraryItem.unreadCount > 0) {
                    { onClickContinueReading(libraryItem.libraryManga) }
                } else {
                    null
                },
                titleMaxLines = titleMaxLines,
            )
        }

        loadMoreFooter(isLoadingMore, onRetryLoadMore)
    }
}
