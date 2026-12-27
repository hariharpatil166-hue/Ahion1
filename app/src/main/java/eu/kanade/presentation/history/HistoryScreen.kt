@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.presentation.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.history.components.HistoryItem
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.util.rememberIs24HourSystem
import eu.kanade.tachiyomi.ui.history.HistoryFilter
import eu.kanade.tachiyomi.ui.history.HistoryViewModel
import kotlinx.datetime.LocalDate
import mihon.app.di.appGraph
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.DeleteSweep
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.components.FastScrollLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.collectAsState

@Composable
fun HistoryScreen(
    state: HistoryViewModel.State,
    snackbarHostState: SnackbarHostState,
    showFilterChips: Boolean = true,
    onSearchQueryChange: (String?) -> Unit,
    onClickCover: (mangaId: Long) -> Unit,
    onClickResume: (mangaId: Long, chapterId: Long) -> Unit,
    onClickFavorite: (mangaId: Long) -> Unit,
    onDialogChange: (HistoryViewModel.Dialog?) -> Unit,
    onFilterSelected: (HistoryFilter) -> Unit,
    onGroupByNovelChanged: (Boolean) -> Unit,
    onLoadNextPage: () -> Unit,
    showAllFilter: Boolean = true,
    showMangaFilter: Boolean = true,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val screenBg = if (isDark) Color(0xFF0B0C10) else Color(0xFFF3F5F9)

    Scaffold(
        topBar = { scrollBehavior ->
            SearchToolbar(
                titleContent = { AppBarTitle(stringResource(MR.strings.history)) },
                searchQuery = state.searchQuery,
                onChangeSearchQuery = onSearchQueryChange,
                actions = {
                    AppBarActions(
                        listOf(
                            AppBar.Action(
                                title = if (state.groupByNovel) "List View" else "Last only",
                                icon = if (state.groupByNovel) Icons.Outlined.ViewList else Icons.Outlined.GridView,
                                onClick = { onGroupByNovelChanged(!state.groupByNovel) },
                            ),
                            AppBar.Action(
                                title = stringResource(MR.strings.pref_clear_history),
                                icon = MaterialSymbols.Rounded.DeleteSweep,
                                onClick = {
                                    onDialogChange(HistoryViewModel.Dialog.DeleteAll)
                                },
                            ),
                        ),
                    )
                },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = screenBg,
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(screenBg)
                .padding(contentPadding),
        ) {
            if (showFilterChips) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (showAllFilter) {
                        FilterChip(
                            selected = state.filter == HistoryFilter.ALL,
                            onClick = { onFilterSelected(HistoryFilter.ALL) },
                            label = { Text(stringResource(MR.strings.all)) },
                        )
                    }
                    if (showMangaFilter) {
                        FilterChip(
                            selected = state.filter == HistoryFilter.MANGA,
                            onClick = { onFilterSelected(HistoryFilter.MANGA) },
                            label = { Text(stringResource(TDMR.strings.label_manga)) },
                        )
                    }
                    FilterChip(
                        selected = state.filter == HistoryFilter.NOVELS,
                        onClick = { onFilterSelected(HistoryFilter.NOVELS) },
                        label = { Text(stringResource(TDMR.strings.label_novels)) },
                    )
                }
            }

            state.list.let {
                if (it == null) {
                    LoadingScreen()
                } else if (it.isEmpty()) {
                    val msg = if (!state.searchQuery.isNullOrEmpty()) {
                        MR.strings.no_results_found
                    } else {
                        MR.strings.information_no_recent_manga
                    }
                    EmptyScreen(
                        stringRes = msg,
                    )
                } else {
                    HistoryScreenContent(
                        history = it,
                        onClickCover = { history -> onClickCover(history.mangaId) },
                        onClickResume = { history -> onClickResume(history.mangaId, history.chapterId) },
                        onClickDelete = { item -> onDialogChange(HistoryViewModel.Dialog.Delete(item)) },
                        onClickFavorite = { history -> onClickFavorite(history.mangaId) },
                        onLoadNextPage = onLoadNextPage,
                    )
                }
            }
        }
    }
}

private data class HistoryDateSection(
    val date: LocalDate?,
    val items: List<HistoryWithRelations>,
)

@Composable
private fun HistoryScreenContent(
    history: List<HistoryUiModel>,
    onClickCover: (HistoryWithRelations) -> Unit,
    onClickResume: (HistoryWithRelations) -> Unit,
    onClickDelete: (HistoryWithRelations) -> Unit,
    onClickFavorite: (HistoryWithRelations) -> Unit,
    onLoadNextPage: () -> Unit,
) {
    val context = LocalContext.current
    val locale = LocalLocale.current
    val is24HourSystem = rememberIs24HourSystem()
    val timeFormat by remember { context.appGraph.uiPreferences.timeFormat }.collectAsState()
    val timeFormatter = remember(timeFormat, locale, is24HourSystem) {
        UiPreferences.timeFormat(timeFormat, locale.platformLocale, is24HourSystem)
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF141823) else MaterialTheme.colorScheme.surface
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.06f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val accent = if (isDark) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary

    val sections = remember(history) {
        val result = mutableListOf<HistoryDateSection>()
        var currentDate: LocalDate? = null
        var currentList = mutableListOf<HistoryWithRelations>()
        for (model in history) {
            when (model) {
                is HistoryUiModel.Header -> {
                    if (currentList.isNotEmpty()) {
                        result.add(HistoryDateSection(currentDate, currentList))
                        currentList = mutableListOf()
                    }
                    currentDate = model.date
                }
                is HistoryUiModel.Item -> {
                    currentList.add(model.item)
                }
            }
        }
        if (currentList.isNotEmpty()) {
            result.add(HistoryDateSection(currentDate, currentList))
        }
        result
    }

    FastScrollLazyColumn(
        contentPadding = PaddingValues(top = 4.dp, bottom = 92.dp),
    ) {
        sections.forEachIndexed { secIdx, section ->
            if (section.date != null) {
                item(key = "history-header-${section.date}-$secIdx") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(13.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(accent),
                        )
                        Text(
                            text = relativeDateText(section.date).uppercase(),
                            color = accent,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.0.sp,
                        )
                    }
                }
            }

            item(key = "history-card-${section.date}-$secIdx") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        section.items.forEachIndexed { idx, value ->
                            HistoryItem(
                                history = value,
                                timeFormatter = timeFormatter,
                                onClickCover = { onClickCover(value) },
                                onClickResume = { onClickResume(value) },
                                onClickDelete = { onClickDelete(value) },
                                onClickFavorite = { onClickFavorite(value) },
                            )
                            if (idx < section.items.lastIndex) {
                                HorizontalDivider(
                                    color = dividerColor,
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
        item(key = "history-load-more") {
            LaunchedEffect(Unit) {
                onLoadNextPage()
            }
        }
    }
}

sealed interface HistoryUiModel {
    data class Header(val date: LocalDate) : HistoryUiModel
    data class Item(val item: HistoryWithRelations) : HistoryUiModel
}

@PreviewLightDark
@Composable
internal fun HistoryScreenPreviews(
    @PreviewParameter(HistoryviewModelStateProvider::class)
    historyState: HistoryViewModel.State,
) {
    TachiyomiPreviewTheme {
        HistoryScreen(
            state = historyState,
            snackbarHostState = SnackbarHostState(),
            onSearchQueryChange = {},
            onClickCover = {},
            onClickResume = { _, _ -> run {} },
            onDialogChange = {},
            onClickFavorite = {},
            onFilterSelected = {},
            onGroupByNovelChanged = {},
            onLoadNextPage = {},
            showMangaFilter = true,
        )
    }
}
