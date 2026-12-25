@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.browse.source.browse

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import eu.kanade.presentation.manga.components.MangaCover
import kotlinx.coroutines.flow.StateFlow
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.ArrowDownward
import mihon.icons.materialsymbols.rounded.ArrowUpward
import tachiyomi.domain.manga.model.Manga
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.selectedBackground

enum class ChapterSortMode(val label: String, val subtitle: String) {
    NONE("Off (Default order)", "Keep the source's original order"),
    DECREASING("Decreasing (Most first)", "Highest chapter count appears at the top"),
    INCREASING("Increasing (Fewest first)", "Lowest chapter count appears at the top"),
}

@androidx.compose.runtime.Immutable
data class ChapterFilterState(
    val sortMode: ChapterSortMode = ChapterSortMode.NONE,
    val minChapters: Int? = null,
    val maxChapters: Int? = null,
) {
    val isActive: Boolean
        get() = sortMode != ChapterSortMode.NONE || minChapters != null || maxChapters != null

    fun chipLabel(): String {
        val dir = when (sortMode) {
            ChapterSortMode.DECREASING -> " ↓"
            ChapterSortMode.INCREASING -> " ↑"
            ChapterSortMode.NONE -> ""
        }
        val range = when {
            minChapters != null && maxChapters != null -> " ($minChapters-$maxChapters)"
            minChapters != null -> " ($minChapters+)"
            maxChapters != null -> " (<=$maxChapters)"
            else -> ""
        }
        return "Chapters$dir$range"
    }
}

@Composable
internal fun ChapterCountFilterDialog(
    current: ChapterFilterState,
    onDismiss: () -> Unit,
    onReset: () -> Unit,
    onApply: (ChapterSortMode, Int?, Int?) -> Unit,
) {
    var selectedSort by remember(current) { mutableStateOf(current.sortMode) }
    var minText by remember(current) { mutableStateOf(current.minChapters?.toString().orEmpty()) }
    var maxText by remember(current) { mutableStateOf(current.maxChapters?.toString().orEmpty()) }

    val parsedMin = minText.trim().toIntOrNull()
    val parsedMax = maxText.trim().toIntOrNull()
    val rangeValid = (minText.isBlank() || (parsedMin != null && parsedMin >= 0)) &&
        (maxText.isBlank() || (parsedMax != null && parsedMax >= 0)) &&
        (parsedMin == null || parsedMax == null || parsedMin <= parsedMax)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chapter Count Sort & Filter") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Fetches chapter counts for loaded titles in this source so you can sort or filter by length.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                ChapterSortMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedSort = mode }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selectedSort == mode,
                            onClick = null,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = mode.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = minText,
                        onValueChange = { input ->
                            if (input.length <= 6 && input.all { it.isDigit() }) {
                                minText = input
                            }
                        },
                        label = { Text("Min ch") },
                        placeholder = { Text("Any") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = maxText,
                        onValueChange = { input ->
                            if (input.length <= 6 && input.all { it.isDigit() }) {
                                maxText = input
                            }
                        },
                        label = { Text("Max ch") },
                        placeholder = { Text("Any") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }

                if (!rangeValid) {
                    Text(
                        text = "Min chapters must be less than or equal to Max chapters.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = rangeValid,
                onClick = {
                    onApply(
                        selectedSort,
                        if (minText.isBlank()) null else parsedMin,
                        if (maxText.isBlank()) null else parsedMax,
                    )
                    onDismiss()
                },
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            Row {
                if (current.isActive) {
                    TextButton(
                        onClick = {
                            onReset()
                            onDismiss()
                        },
                    ) {
                        Text("Reset")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
    )
}

@Composable
internal fun ChapterSortedSourceContent(
    mangaList: LazyPagingItems<StateFlow<Manga>>,
    chapterFilter: ChapterFilterState,
    chapterCounts: Map<String, Int>,
    failedChapterUrls: Set<String>,
    isScanning: Boolean,
    scanCompleted: Int,
    scanTotal: Int,
    contentPadding: PaddingValues,
    selectionMode: Boolean,
    selection: Set<Manga>,
    translateTitles: Boolean,
    translatedTitles: Map<Long, String>,
    titleMaxLines: Int,
    skipCoverLoading: Boolean,
    onTranslateManga: (Manga) -> Unit,
    onMangaClick: (Manga) -> Unit,
    onMangaLongClick: (Manga) -> Unit,
    onToggleSortDirection: () -> Unit,
    onStopScan: () -> Unit,
    onRetryFailed: () -> Unit,
    onLoadMorePage: () -> Unit,
    onClearFilter: () -> Unit,
) {
    if (mangaList.itemCount == 0 && mangaList.loadState.refresh is LoadState.Loading) {
        LoadingScreen(Modifier.padding(contentPadding))
        return
    }

    val snapshotFlows = mangaList.itemSnapshotList.items
    val resolvedEntries = snapshotFlows.map { flow ->
        val manga by flow.collectAsState()
        manga
    }

    val displayed = remember(resolvedEntries, chapterFilter, chapterCounts) {
        val minCh = chapterFilter.minChapters
        val maxCh = chapterFilter.maxChapters
        val filtered = resolvedEntries.filter { manga ->
            val count = chapterCounts[manga.url]
            when {
                minCh == null && maxCh == null -> true
                count == null -> false
                minCh != null && count < minCh -> false
                maxCh != null && count > maxCh -> false
                else -> true
            }
        }
        when (chapterFilter.sortMode) {
            ChapterSortMode.INCREASING -> filtered.sortedWith(
                compareBy<Manga> { chapterCounts[it.url] == null }
                    .thenBy { chapterCounts[it.url] ?: Int.MAX_VALUE },
            )
            ChapterSortMode.DECREASING -> filtered.sortedWith(
                compareBy<Manga> { chapterCounts[it.url] == null }
                    .thenByDescending { chapterCounts[it.url] ?: Int.MIN_VALUE },
            )
            ChapterSortMode.NONE -> filtered
        }
    }

    val failedInLoaded = remember(resolvedEntries, failedChapterUrls) {
        resolvedEntries.count { it.url in failedChapterUrls }
    }
    val countedInLoaded = remember(resolvedEntries, chapterCounts) {
        resolvedEntries.count { it.url in chapterCounts }
    }
    val isAppending = mangaList.loadState.append is LoadState.Loading
    val canLoadMore = !mangaList.loadState.append.endOfPaginationReached && mangaList.itemCount > 0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 88.dp,
            start = 12.dp,
            end = 12.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "chapter-filter-status") {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isScanning) {
                                    "Scanning chapters: $scanCompleted / $scanTotal"
                                } else {
                                    "Showing ${displayed.size} of ${resolvedEntries.size} loaded ($countedInLoaded counted)"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            if (failedInLoaded > 0 && !isScanning) {
                                Text(
                                    text = "$failedInLoaded failed to fetch chapter list",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }

                        if (isScanning) {
                            TextButton(onClick = onStopScan) {
                                Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Stop")
                            }
                        } else {
                            TextButton(onClick = onClearFilter) {
                                Text("Exit")
                            }
                        }
                    }

                    if (isScanning && scanTotal > 0) {
                        LinearProgressIndicator(
                            progress = { (scanCompleted.toFloat() / scanTotal.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilledTonalButton(
                            onClick = onToggleSortDirection,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Icon(
                                imageVector = if (chapterFilter.sortMode == ChapterSortMode.INCREASING) {
                                    MaterialSymbols.Rounded.ArrowUpward
                                } else {
                                    MaterialSymbols.Rounded.ArrowDownward
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = when (chapterFilter.sortMode) {
                                    ChapterSortMode.INCREASING -> "Increasing"
                                    ChapterSortMode.DECREASING -> "Decreasing"
                                    ChapterSortMode.NONE -> "Sort by Ch."
                                },
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }

                        if (failedInLoaded > 0 && !isScanning) {
                            OutlinedButton(
                                onClick = onRetryFailed,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retry ($failedInLoaded)", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        if (canLoadMore) {
                            OutlinedButton(
                                onClick = onLoadMorePage,
                                enabled = !isAppending,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                if (isAppending) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Loading...", style = MaterialTheme.typography.labelMedium)
                                } else {
                                    Text("Load more", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (displayed.isEmpty()) {
            item(key = "chapter-filter-empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (isScanning) {
                            "Checking chapter counts for loaded titles..."
                        } else {
                            "No loaded titles match your chapter count filter. Try tapping Load more or adjusting Min/Max."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(
                items = displayed,
                key = { manga -> "ch-sorted-${manga.source}-${manga.url}" },
            ) { manga ->
                if (translateTitles) {
                    LaunchedEffect(manga.id, translateTitles) {
                        onTranslateManga(manga)
                    }
                }

                val displayTitle = if (translateTitles) {
                    translatedTitles[manga.id]?.takeIf { it.isNotBlank() } ?: manga.title
                } else {
                    manga.title
                }
                val isSelected = selectionMode && manga in selection
                val chapterCount = chapterCounts[manga.url]
                val isFailed = manga.url in failedChapterUrls

                ChapterSortedMangaCard(
                    manga = manga,
                    displayTitle = displayTitle,
                    chapterCount = chapterCount,
                    isFailed = isFailed,
                    isSelected = isSelected,
                    titleMaxLines = titleMaxLines,
                    skipCoverLoading = skipCoverLoading,
                    onClick = { onMangaClick(manga) },
                    onLongClick = { onMangaLongClick(manga) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun ChapterSortedMangaCard(
    manga: Manga,
    displayTitle: String,
    chapterCount: Int?,
    isFailed: Boolean,
    isSelected: Boolean,
    titleMaxLines: Int,
    skipCoverLoading: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(14.dp)
    Surface(
        shape = cardShape,
        color = MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .selectedBackground(isSelected)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MangaCover.Book(
                data = if (skipCoverLoading) null else manga.thumbnailUrl,
                contentDescription = displayTitle,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.width(52.dp),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = titleMaxLines.coerceAtLeast(1),
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val badgeBg = when {
                        chapterCount != null -> MaterialTheme.colorScheme.primaryContainer
                        isFailed -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                    val badgeFg = when {
                        chapterCount != null -> MaterialTheme.colorScheme.onPrimaryContainer
                        isFailed -> MaterialTheme.colorScheme.onErrorContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val badgeText = when {
                        chapterCount != null -> "$chapterCount ch"
                        isFailed -> "Failed"
                        else -> "Checking..."
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = badgeBg,
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }

                    if (manga.favorite) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = "In library",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
