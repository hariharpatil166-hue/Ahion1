package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.browse.components.BrowseSourceLoadingItem
import eu.kanade.tachiyomi.ui.library.LibraryItem
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.FastScrollLazyVerticalGrid
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.plus

@Composable
internal fun LazyLibraryGrid(
    modifier: Modifier = Modifier,
    columns: Int,
    contentPadding: PaddingValues,
    state: LazyGridState = rememberLazyGridState(),
    content: LazyGridScope.() -> Unit,
) {
    FastScrollLazyVerticalGrid(
        columns = if (columns == 0) GridCells.Adaptive(128.dp) else GridCells.Fixed(columns),
        modifier = modifier,
        state = state,
        contentPadding = contentPadding + PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

internal fun LazyGridScope.loadMoreFooter(isLoading: Boolean, onRetry: (() -> Unit)?) {
    if (!isLoading && onRetry == null) return
    item(
        span = { GridItemSpan(maxLineSpan) },
        contentType = "library_load_more_footer",
    ) {
        LoadMoreFooterItem(isLoading, onRetry)
    }
}

internal fun LazyListScope.loadMoreFooter(isLoading: Boolean, onRetry: (() -> Unit)?) {
    if (!isLoading && onRetry == null) return
    item(contentType = "library_load_more_footer") {
        LoadMoreFooterItem(isLoading, onRetry)
    }
}

@Composable
private fun LoadMoreFooterItem(isLoading: Boolean, onRetry: (() -> Unit)?) {
    if (isLoading || onRetry == null) {
        BrowseSourceLoadingItem()
        return
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
    ) {
        TextButton(onClick = onRetry) {
            Text(stringResource(MR.strings.action_retry))
        }
    }
}

internal fun LazyGridScope.globalSearchItem(
    searchQuery: String?,
    onGlobalSearchClicked: () -> Unit,
) {
    if (!searchQuery.isNullOrEmpty()) {
        item(
            span = { GridItemSpan(maxLineSpan) },
            contentType = "library_global_search_item",
        ) {
            GlobalSearchItem(
                searchQuery = searchQuery,
                onClick = onGlobalSearchClicked,
            )
        }
    }
}

/**
 * Arranges each grid row so the highest-ranked manga (lowest rank number in [entryRanks])
 * or, if unranked, the most recently read/seen manga (`lastRead`) sits in the center slot.
 */
internal fun arrangeCenterFeatured(
    items: List<LibraryItem>,
    columns: Int,
    entryRanks: Map<Long, Int>,
): List<LibraryItem> {
    if (items.size <= 2) return items
    val effectiveCols = if (columns <= 0) 3 else columns
    if (effectiveCols < 3) return items

    val centerIndex = effectiveCols / 2
    val result = ArrayList<LibraryItem>(items.size)

    var i = 0
    while (i < items.size) {
        val end = minOf(i + effectiveCols, items.size)
        val row = items.subList(i, end)
        if (row.size < 3) {
            result.addAll(row)
        } else {
            val featuredIdx = row.indices.minWith(
                compareBy<Int> { idx ->
                    entryRanks[row[idx].libraryManga.manga.id] ?: Int.MAX_VALUE
                }.thenByDescending { idx ->
                    row[idx].libraryManga.lastRead?.toEpochMilliseconds() ?: Long.MIN_VALUE
                },
            )
            val featured = row[featuredIdx]
            val others = row.filterIndexed { idx, _ -> idx != featuredIdx }
            val targetCenter = minOf(centerIndex, row.lastIndex)
            val arranged = ArrayList<LibraryItem>(row.size)
            var otherCursor = 0
            for (slot in row.indices) {
                if (slot == targetCenter) {
                    arranged.add(featured)
                } else {
                    arranged.add(others[otherCursor++])
                }
            }
            result.addAll(arranged)
        }
        i = end
    }
    return result
}
