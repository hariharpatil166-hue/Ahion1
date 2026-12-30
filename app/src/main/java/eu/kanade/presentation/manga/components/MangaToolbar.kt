package eu.kanade.presentation.manga.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.components.DownloadDropdownMenu
import eu.kanade.presentation.manga.DownloadAction
import mihon.app.di.appGraph
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.ArrowDownward
import mihon.icons.materialsymbols.rounded.ArrowUpward
import mihon.icons.materialsymbols.rounded.Bookmark
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.FlipToBack
import mihon.icons.materialsymbols.rounded.SelectAll
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.active
import tachiyomi.presentation.core.util.collectAsState

@Composable
fun MangaToolbar(
    title: String,
    hasFilters: Boolean,
    navigateUp: () -> Unit,
    onClickFilter: () -> Unit,
    onClickShare: (() -> Unit)?,
    onClickDownload: ((DownloadAction) -> Unit)?,
    onClickCustomDownload: ((Int) -> Unit)? = null,
    onClickEditCategory: (() -> Unit)?,
    onClickRefresh: () -> Unit,
    onClickMigrate: (() -> Unit)?,
    onClickSimilarNovels: (() -> Unit)?,
    onClickFindDuplicates: (() -> Unit)?,
    onClickEditNotes: () -> Unit,
    onClickEdit: (() -> Unit)?,
    onClickClearCustomInfo: (() -> Unit)? = null,
    onClickTranslate: (() -> Unit)? = null,
    onClickTranslateDownloaded: (() -> Unit)? = null,
    onClickExportEpub: (() -> Unit)? = null,
    onClickSearchChapters: (() -> Unit)? = null,
    onClickWordCount: (() -> Unit)? = null,
    onClickScrollToTop: (() -> Unit)? = null,
    onClickScrollToLastRead: (() -> Unit)? = null,
    onClickScrollToBottom: (() -> Unit)? = null,
    effectLabel: String = "FX",
    onClickEffect: (() -> Unit)? = null,
    backdropLabel: String = "BG",
    onClickBackdrop: (() -> Unit)? = null,

    // For action mode
    actionModeCounter: Int,
    onCancelActionMode: () -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,

    titleAlphaProvider: () -> Float,
    backgroundAlphaProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val isActionMode = actionModeCounter > 0
    val context = LocalContext.current
    val scrollActionsInOverflow by remember { context.appGraph.uiPreferences.mangaScrollActionsInOverflow }
        .collectAsState()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val rawAlpha = if (isActionMode) 0.96f else backgroundAlphaProvider().coerceIn(0.18f, 0.88f)
    val glassBg = if (isDark) {
        Color(0xFF0D1017).copy(alpha = rawAlpha)
    } else {
        MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp).copy(alpha = rawAlpha)
    }
    val glassBorder = if (isDark) {
        Color(0xFF38BDF8).copy(alpha = 0.22f * rawAlpha)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f * rawAlpha)
    }

    Surface(
        shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
        color = glassBg,
        border = BorderStroke(1.dp, glassBorder),
        modifier = modifier,
    ) {
    AppBar(
        titleContent = {
            if (isActionMode) {
                AppBarTitle(actionModeCounter.toString())
            } else {
                AppBarTitle(title, modifier = Modifier.alpha(titleAlphaProvider()))
            }
        },
        backgroundColor = Color.Transparent,
        navigateUp = navigateUp,
        actions = {
            var downloadExpanded by remember { mutableStateOf(false) }
            if (onClickDownload != null) {
                val onDismissRequest = { downloadExpanded = false }
                DownloadDropdownMenu(
                    expanded = downloadExpanded,
                    onDismissRequest = onDismissRequest,
                    onDownloadClicked = onClickDownload,
                    onCustomDownloadClicked = onClickCustomDownload,
                )
            }

            val filterTint = if (hasFilters) MaterialTheme.colorScheme.active else LocalContentColor.current
            AppBarActions(
                actions = buildList {
                    if (isActionMode) {
                        add(
                            AppBar.Action(
                                title = stringResource(MR.strings.action_select_all),
                                icon = MaterialSymbols.Rounded.SelectAll,
                                onClick = onSelectAll,
                            ),
                        )
                        add(
                            AppBar.Action(
                                title = stringResource(MR.strings.action_select_inverse),
                                icon = MaterialSymbols.Rounded.FlipToBack,
                                onClick = onInvertSelection,
                            ),
                        )
                        return@buildList
                    }
                    if (onClickDownload != null) {
                        add(
                            AppBar.Action(
                                title = stringResource(MR.strings.manga_download),
                                icon = MaterialSymbols.Rounded.Download,
                                onClick = { downloadExpanded = !downloadExpanded },
                            ),
                        )
                    }

                    if (!scrollActionsInOverflow) {
                        if (onClickScrollToTop != null) {
                            add(
                                AppBar.Action(
                                    title = stringResource(TDMR.strings.action_scroll_to_top),
                                    icon = MaterialSymbols.Rounded.ArrowUpward,
                                    onClick = onClickScrollToTop,
                                ),
                            )
                        }
                        if (onClickScrollToLastRead != null) {
                            add(
                                AppBar.Action(
                                    title = stringResource(TDMR.strings.action_scroll_to_next_unread),
                                    icon = MaterialSymbols.Rounded.Bookmark,
                                    onClick = onClickScrollToLastRead,
                                ),
                            )
                        }
                        if (onClickScrollToBottom != null) {
                            add(
                                AppBar.Action(
                                    title = stringResource(TDMR.strings.action_scroll_to_bottom),
                                    icon = MaterialSymbols.Rounded.ArrowDownward,
                                    onClick = onClickScrollToBottom,
                                ),
                            )
                        }
                    }

                    add(
                        AppBar.Action(
                            title = stringResource(MR.strings.action_filter),
                            icon = MaterialSymbols.Rounded.FilterList,
                            iconTint = filterTint,
                            onClick = onClickFilter,
                        ),
                    )
                    add(
                        AppBar.OverflowAction(
                            title = stringResource(MR.strings.action_webview_refresh),
                            onClick = onClickRefresh,
                        ),
                    )
                    if (onClickEditCategory != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_edit_categories),
                                onClick = onClickEditCategory,
                            ),
                        )
                    }
                    if (onClickEffect != null) {
                        add(
                            AppBar.OverflowAction(
                                title = effectLabel,
                                onClick = onClickEffect,
                            ),
                        )
                    }
                    if (onClickBackdrop != null) {
                        add(
                            AppBar.OverflowAction(
                                title = backdropLabel,
                                onClick = onClickBackdrop,
                            ),
                        )
                    }
                    if (onClickMigrate != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_migrate),
                                onClick = onClickMigrate,
                            ),
                        )
                    }
                    if (onClickSimilarNovels != null) {
                        add(
                            AppBar.OverflowAction(
                                title = "Similar Novels",
                                onClick = onClickSimilarNovels,
                            ),
                        )
                    }
                    if (onClickEdit != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_edit),
                                onClick = onClickEdit,
                            ),
                        )
                    }
                    if (onClickClearCustomInfo != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(TDMR.strings.action_clear_custom_metadata),
                                onClick = onClickClearCustomInfo,
                            ),
                        )
                    }
                    if (onClickFindDuplicates != null) {
                        add(
                            AppBar.OverflowAction(
                                title = "Find Duplicates",
                                onClick = onClickFindDuplicates,
                            ),
                        )
                    }
                    if (onClickShare != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_share),
                                onClick = onClickShare,
                            ),
                        )
                    }
                    if (onClickTranslate != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(TDMR.strings.action_translate),
                                onClick = onClickTranslate,
                            ),
                        )
                    }
                    if (onClickTranslateDownloaded != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(TDMR.strings.action_translate_downloaded),
                                onClick = onClickTranslateDownloaded,
                            ),
                        )
                    }
                    if (onClickSearchChapters != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(TDMR.strings.action_search_chapters),
                                onClick = onClickSearchChapters,
                            ),
                        )
                    }
                    if (onClickExportEpub != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(TDMR.strings.action_export_epub),
                                onClick = onClickExportEpub,
                            ),
                        )
                    }
                    if (onClickWordCount != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(TDMR.strings.action_word_count),
                                onClick = onClickWordCount,
                            ),
                        )
                    }
                    add(
                        AppBar.OverflowAction(
                            title = stringResource(MR.strings.action_notes),
                            onClick = onClickEditNotes,
                        ),
                    )
                    if (scrollActionsInOverflow) {
                        if (onClickScrollToTop != null) {
                            add(
                                AppBar.OverflowAction(
                                    title = stringResource(TDMR.strings.action_scroll_to_top),
                                    onClick = onClickScrollToTop,
                                ),
                            )
                        }
                        if (onClickScrollToLastRead != null) {
                            add(
                                AppBar.OverflowAction(
                                    title = stringResource(TDMR.strings.action_scroll_to_next_unread),
                                    onClick = onClickScrollToLastRead,
                                ),
                            )
                        }
                        if (onClickScrollToBottom != null) {
                            add(
                                AppBar.OverflowAction(
                                    title = stringResource(TDMR.strings.action_scroll_to_bottom),
                                    onClick = onClickScrollToBottom,
                                ),
                            )
                        }
                    }
                },
            )
        },
        isActionMode = isActionMode,
        onCancelActionMode = onCancelActionMode,
    )
    }
}
