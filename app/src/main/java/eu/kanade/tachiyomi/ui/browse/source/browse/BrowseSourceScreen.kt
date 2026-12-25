package eu.kanade.tachiyomi.ui.browse.source.browse

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.browse.BrowseSourceContent
import eu.kanade.presentation.browse.MissingSourceScreen
import eu.kanade.presentation.browse.components.BrowseSourceSelectionBar
import eu.kanade.presentation.browse.components.BrowseSourceToolbar
import eu.kanade.presentation.browse.components.RemoveMangaDialog
import eu.kanade.presentation.browse.components.SelectionBarAction
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.library.components.MassImportDialog
import eu.kanade.presentation.manga.DuplicateMangaDialog
import eu.kanade.presentation.util.AssistContentScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.source.isNovelSource
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.browse.extension.details.SourcePreferencesScreen
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceViewModel.Listing
import eu.kanade.tachiyomi.ui.category.CategoryScreen
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.webview.WebViewScreen
import eu.kanade.tachiyomi.util.source.resolveRelativeUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mihon.app.di.appGraph
import mihon.feature.migration.dialog.MigrateMangaDialog
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.ArrowDownward
import mihon.icons.materialsymbols.rounded.ArrowUpward
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.Verified
import mihon.icons.materialsymbols.roundedfilled.Favorite
import mihon.presentation.core.util.collectAsLazyPagingItems
import tachiyomi.core.common.Constants
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.source.model.StubSource
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.source.local.LocalNovelSource
import tachiyomi.source.local.LocalSource

data class BrowseSourceScreen(
    val sourceId: Long,
    private val listingQuery: String?,
) : Screen(), AssistContentScreen {

    private var assistUrl: String? = null

    override fun onProvideAssistUrl() = assistUrl

    @Composable
    override fun Content() {
        val viewModel =
            assistedMetroViewModel<BrowseSourceViewModel, BrowseSourceViewModel.Factory> {
                create(sourceId = sourceId, listingQuery = listingQuery)
            }
        val state by viewModel.state.collectAsState()
        val source = state.source

        val navigator = LocalNavigator.currentOrThrow

        // Back confirmation state
        val appContext = LocalContext.current
        val sourcePreferences: SourcePreferences = remember { appContext.appGraph.sourcePreferences }
        val confirmBackAfterPages by sourcePreferences.confirmBackAfterPages.changes().collectAsState(initial = 0)
        val showPageNumber by sourcePreferences.showPageNumber.changes().collectAsState(initial = false)
        val skipCoverLoading by sourcePreferences.skipCoverLoading.changes().collectAsState(initial = false)
        val currentPage by viewModel.currentPage.collectAsState()
        var showBackConfirmDialog by remember { mutableStateOf(false) }

        val navigateUp: () -> Unit = {
            when {
                state.selectionMode -> viewModel.toggleSelectionMode()
                !state.isUserQuery && state.toolbarQuery != null -> viewModel.setToolbarQuery(null)
                // Check if we should show confirmation before going back
                source?.isNovelSource() == true && confirmBackAfterPages > 0 && currentPage > confirmBackAfterPages -> {
                    showBackConfirmDialog = true
                }
                else -> navigator.pop()
            }
        }

        // Intercept system back button with the same threshold logic
        BackHandler(enabled = true) {
            navigateUp()
        }

        if (source == null) {
            LoadingScreen()
            return
        }

        if (source is StubSource) {
            MissingSourceScreen(
                source = source,
                navigateUp = navigateUp,
            )
            return
        }

        val scope = rememberCoroutineScope()
        val context = LocalContext.current
        val haptic = LocalHapticFeedback.current
        val uriHandler = LocalUriHandler.current
        val snackbarHostState = remember { SnackbarHostState() }
        var showMassImportDialog by remember { mutableStateOf(false) }
        var lastImportResult by remember { mutableStateOf<Triple<Int, Int, Int>?>(null) }

        val mangaList = viewModel.mangaPagerFlowFlow.collectAsLazyPagingItems()

        LaunchedEffect(state.chapterFilter, mangaList.itemCount, state.listing, state.filters) {
            if (state.chapterFilter.isActive && mangaList.itemCount > 0) {
                viewModel.scanChapterCounts(mangaList.itemSnapshotList.items.map { it.value })
            }
        }

        // Auto-load pages when page range loading is active
        val targetEndPage by viewModel.targetEndPage.collectAsState()
        LaunchedEffect(currentPage, targetEndPage, mangaList.loadState.append) {
            val endPage = targetEndPage
            if (endPage != null && currentPage < endPage) {
                // Wait for current page to finish loading
                if (mangaList.loadState.append is androidx.paging.LoadState.NotLoading) {
                    // Small delay between page loads to avoid overwhelming the source
                    kotlinx.coroutines.delay(500)
                    // Trigger next page load by accessing beyond current items
                    if (mangaList.itemCount > 0) {
                        // Access the last item to trigger append
                        mangaList[mangaList.itemCount - 1]
                    }
                }
            } else if (endPage != null && currentPage >= endPage) {
                // Range loading complete
                viewModel.clearTargetEndPage()
                snackbarHostState.showSnackbar(
                    message = "Finished loading pages up to $endPage",
                    duration = SnackbarDuration.Short,
                )
            }
        }

        // Show snackbar when import completes
        LaunchedEffect(lastImportResult) {
            lastImportResult?.let { (added, skipped, errored) ->
                snackbarHostState.showSnackbar(
                    message = "Imported: $added added, $skipped skipped, $errored errors",
                    duration = SnackbarDuration.Short,
                )
            }
        }

        val onHelpClick = {
            val url = if (source is LocalNovelSource) LocalNovelSource.HELP_URL else LocalSource.HELP_URL
            uriHandler.openUri(url)
        }
        val onOpenFolderClick = {
            val localNovelSource = source as? LocalNovelSource
            val dirUri = localNovelSource?.getLocalSourceDir()
            if (dirUri != null) {
                val intent = Intent(Intent.ACTION_VIEW, dirUri).apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching { context.startActivity(intent) }.onFailure {
                    scope.launch(Dispatchers.IO) {
                        snackbarHostState.showSnackbar(
                            context.stringResource(TDMR.strings.local_novel_source_open_folder_error),
                        )
                    }
                }
            }
        }
        val onWebViewClick = f@{
            val url: String
            val name: String
            val id: Long

            when (source) {
                is HttpSource -> {
                    url = source.getHomeUrl()
                    name = source.name
                    id = source.id
                }
                is eu.kanade.tachiyomi.jsplugin.source.JsSource -> {
                    url = source.baseUrl
                    name = source.name
                    id = source.id
                }
                else -> return@f
            }

            navigator.push(
                WebViewScreen(
                    url = url,
                    initialTitle = name,
                    sourceId = id,
                ),
            )
        }

        LaunchedEffect(source) {
            assistUrl = (source as? HttpSource)?.getHomeUrl()
        }

        val overflowActions = buildList {
            add(
                AppBar.OverflowAction(
                    title = stringResource(TDMR.strings.action_translate),
                    onClick = viewModel::toggleTranslateTitles,
                    isChecked = state.translateTitles,
                ),
            )
            add(
                AppBar.OverflowAction(
                    title = stringResource(TDMR.strings.action_select),
                    onClick = viewModel::toggleSelectionMode,
                    isChecked = state.selectionMode,
                ),
            )
        }

        val selectionActions = buildList {
            if (source is LocalNovelSource) {
                add(
                    SelectionBarAction(
                        title = stringResource(TDMR.strings.local_novel_source_add_to_library),
                        icon = Icons.Outlined.BookmarkAdd,
                        onClick = viewModel::showBulkAddLocalNovelsDialog,
                    ),
                )
                add(
                    SelectionBarAction(
                        title = stringResource(TDMR.strings.local_novel_source_refresh_covers),
                        icon = Icons.Outlined.Image,
                        onClick = {
                            viewModel.refreshLocalNovelCovers(state.selection) { count ->
                                scope.launch(Dispatchers.IO) {
                                    snackbarHostState.showSnackbar(
                                        context.stringResource(TDMR.strings.local_novel_source_covers_refreshed, count),
                                        duration = SnackbarDuration.Short,
                                    )
                                }
                            }
                        },
                    ),
                )
                add(
                    SelectionBarAction(
                        title = stringResource(MR.strings.action_delete),
                        icon = Icons.Outlined.Delete,
                        onClick = viewModel::showDeleteLocalNovelsDialog,
                    ),
                )
            } else {
                add(
                    SelectionBarAction(
                        title = stringResource(MR.strings.add_to_library),
                        icon = Icons.Outlined.BookmarkAdd,
                        onClick = { showMassImportDialog = true },
                    ),
                )
            }
        }
        val presets by viewModel.filterPresets.collectAsState()
        val favoritePresets = presets.filter { it.isFavorite }

        Scaffold(
            topBar = {
                Column(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surface)
                        .pointerInput(Unit) {},
                ) {
                    if (state.selectionMode) {
                        val selectableItems = {
                            viewModel.filterAndSortByChapters(mangaList.itemSnapshotList.items.map { it.value })
                        }
                        AppBar(
                            titleContent = { AppBarTitle(state.selection.size.toString()) },
                            actions = {
                                AppBarActions(
                                    listOf(
                                        AppBar.Action(
                                            title = stringResource(MR.strings.action_select_all),
                                            icon = Icons.Outlined.SelectAll,
                                            onClick = { viewModel.selectAll(selectableItems()) },
                                        ),
                                        AppBar.Action(
                                            title = stringResource(MR.strings.action_select_inverse),
                                            icon = Icons.Outlined.FlipToBack,
                                            onClick = { viewModel.invertSelection(selectableItems()) },
                                        ),
                                    ),
                                )
                            },
                            isActionMode = true,
                            onCancelActionMode = viewModel::toggleSelectionMode,
                        )
                    } else {
                        BrowseSourceToolbar(
                            searchQuery = state.toolbarQuery,
                            onSearchQueryChange = viewModel::setToolbarQuery,
                            source = source,
                            displayMode = viewModel.displayMode,
                            onDisplayModeChange = { viewModel.displayMode = it },
                            navigateUp = navigateUp,
                            onWebViewClick = onWebViewClick,
                            showPageNumber = showPageNumber,
                            currentPage = currentPage,
                            onPageJump = { targetPage ->
                                viewModel.jumpToPage(targetPage)
                                scope.launch(Dispatchers.IO) {
                                    snackbarHostState.showSnackbar(
                                        message = "Jumping to page $targetPage...",
                                        duration = SnackbarDuration.Short,
                                    )
                                }
                            },
                            onPageRangeLoad = { startPage, endPage ->
                                viewModel.loadPageRange(startPage, endPage)
                                scope.launch(Dispatchers.IO) {
                                    snackbarHostState.showSnackbar(
                                        message = "Loading pages $startPage to $endPage...",
                                        duration = SnackbarDuration.Short,
                                    )
                                }
                            },
                            onHelpClick = onHelpClick,
                            onSettingsClick = { navigator.push(SourcePreferencesScreen(sourceId)) },
                            onSearch = viewModel::search,
                            overflowActions = overflowActions,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = MaterialTheme.padding.small),
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                    ) {
                        FilterChip(
                            selected = state.listing == Listing.Popular,
                            onClick = {
                                viewModel.resetFilters()
                                viewModel.setListing(Listing.Popular)
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = MaterialSymbols.RoundedFilled.Favorite,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(FilterChipDefaults.IconSize),
                                )
                            },
                            label = {
                                Text(text = stringResource(MR.strings.popular))
                            },
                        )
                        if (source.supportsLatest) {
                            FilterChip(
                                selected = state.listing == Listing.Latest,
                                onClick = {
                                    viewModel.resetFilters()
                                    viewModel.setListing(Listing.Late