package eu.kanade.presentation.library.components

import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import eu.kanade.tachiyomi.ui.theme.AmbientEffectStore
import eu.kanade.tachiyomi.ui.theme.AmbientEffectType
import eu.kanade.tachiyomi.ui.theme.LibraryUiExtrasStore
import androidx.compose.foundation.layout.PaddingValues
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
    }
    val entryRanks by FilteredLibraryStore.entryRanks.collectAsState()
    val libEffects by AmbientEffectStore.libraryEffects.collectAsState()
    val catEffects by AmbientEffectStore.categoryEffects.collectAsState()
    val mangaEffects by AmbientEffectStore.mangaEffects.collectAsState()
    val activeLibraryId by AmbientEffectStore.currentActiveLibraryId.collectAsState()
    val coverBorderEffectsEnabled by LibraryUiExtrasStore.coverBorderEffectsEnabled.collectAsState()
    LazyLibraryGrid(
        modifier = Modifier.fillMaxSize(),
        columns = columns,
        contentPadding = contentPadding,
    ) {
        globalSearchItem(searchQuery, onGlobalSearchClicked)

        items(
            count = items.size,
            key = { items.libraryItemKey(it) },
            contentType = { "library_comfortable_grid_item" },
        ) { index ->
            val libraryItem = items[index]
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
