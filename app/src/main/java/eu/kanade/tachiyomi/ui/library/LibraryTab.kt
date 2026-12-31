package eu.kanade.tachiyomi.ui.library

import androidx.activity.compose.BackHandler
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastAll
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.library.DeleteLibraryMangaDialog
import eu.kanade.presentation.library.LibrarySettingsDialog
import eu.kanade.presentation.library.MarkReadConfirmationDialog
import eu.kanade.presentation.library.UpdateSelectedDialog
import eu.kanade.presentation.library.components.CinematicLibraryHub
import eu.kanade.presentation.library.components.CompactInlineCategoryTabs
import eu.kanade.presentation.library.components.LibraryContent
import eu.kanade.presentation.library.components.LibraryPaging
import eu.kanade.presentation.library.components.LibraryToolbar
import eu.kanade.presentation.library.components.MassImportDialog
import eu.kanade.presentation.manga.components.LibraryBottomActionMenu
import eu.kanade.presentation.more.onboarding.GETTING_STARTED_URL
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.library.LibraryUpdateWorker
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.category.CategoryScreen
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.library.duplicate.DuplicateDetectionScreen
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.theme.AmbientEffectStore
import eu.kanade.tachiyomi.ui.theme.AmbientEffectsOverlay
import eu.kanade.tachiyomi.ui.theme.CategoryBackgroundStore
import eu.kanade.tachiyomi.ui.theme.CategoryBarCountMode
import eu.kanade.tachiyomi.ui.theme.CategoryBarInlineSide
import eu.kanade.tachiyomi.ui.theme.CategoryBarPosition
import eu.kanade.tachiyomi.ui.theme.CategoryBarStyleStore
import eu.kanade.tachiyomi.ui.theme.CinematicUiStore
import eu.kanade.tachiyomi.ui.theme.LibraryTopBarStyle
import eu.kanade.tachiyomi.ui.theme.LibraryUiExtrasStore
import eu.kanade.tachiyomi.ui.theme.LibraryUiPreset
import eu.kanade.tachiyomi.ui.theme.LibraryUiPresetStore
import eu.kanade.tachiyomi.ui.theme.LibraryUiPresetTheme
import eu.kanade.tachiyomi.util.system.copyToClipboard
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mihon.feature.migration.config.MigrationConfigScreen
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.Help
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.source.local.isLocal

data object LibraryTab : Tab {

    override val options: TabOptions
        @Composable
        get() {
            val isSelected = LocalTabNavigator.current.current.key == key
            val image = AnimatedImageVector.animatedVectorResource(R.drawable.animated_library)
            return TabOptions(
                index = 1u,
                title = stringResource(TDMR.strings.label_manga),
                icon = rememberAnimatedVectorPainter(image, isSelected),
            )
        }

    override suspend fun onReselect(navigator: Navigator) {
        requestOpenSettingsSheet()
    }

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val haptic = LocalHapticFeedback.current

        val viewModel = assistedMetroViewModel<LibraryViewModel, LibraryViewModel.Factory> {
            create(LibraryViewModel.LibraryType.Manga)
        }
        val settingsViewModel = assistedMetroViewModel<LibrarySettingsViewModel, LibrarySettingsViewModel.Factory> {
            create(LibraryViewModel.LibraryType.Manga)
        }
        val state by viewModel.state.collectAsStateWithLifecycle()

        if (viewModel.paginationEnabled) {
            LifecycleStartEffect(viewModel) {
                viewModel.setPagedActive(true)
                onStopOrDispose { viewModel.setPagedActive(false) }
            }
        }
        val titleMaxLines by settingsViewModel.libraryPreferences.titleMaxLines.changes().collectAsState(
            settingsViewModel.libraryPreferences.titleMaxLines.get(),
        )
        val showUrlInList by settingsViewModel.libraryPreferences.showUrlInList.changes().collectAsState(
            settingsViewModel.libraryPreferences.showUrlInList.get(),
        )

        val snackbarHostState = remember { SnackbarHostState() }
        val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
        remember(context) {
            CinematicUiStore.ensureLoaded(context)
            AmbientEffectStore.ensureLoaded(context)
            LibraryUiExtrasStore.ensureLoaded(context)
            LibraryUiPresetStore.ensureLoaded(context)
            CategoryBackgroundStore.ensureLoaded(context)
            CategoryBarStyleStore.ensureLoaded(context)
        }
        val cinematicHubEnabled by CinematicUiStore.cinematicHubEnabled.collectAsState()
        val genreBlendEnabled by CinematicUiStore.genreBlendEnabled.collectAsState()
        val topBarStyle by LibraryUiExtrasStore.topBarStyle.collectAsState()
        val globalPreset by LibraryUiPresetStore.globalPreset.collectAsState()
        val categoryPresets by LibraryUiPresetStore.categoryPresets.collectAsState()
        val categoryBarCfg by CategoryBarStyleStore.config.collectAsState()
        val globalBg by CategoryBackgroundStore.globalConfig.collectAsState()
        val categoryBgs by CategoryBackgroundStore.categoryConfigs.collectAsState()
        val resolvedActiveBg = remember(state.activeCategory?.id, globalBg, categoryBgs) {
            CategoryBackgroundStore.resolve(state.activeCategory?.id, globalBg, categoryBgs)
        }
        val activeScaffoldPreset = remember(state.activeCategory?.id, globalPreset, categoryPresets, cinematicHubEnabled) {
            if (cinematicHubEnabled) {
                LibraryUiPreset.CINEMATIC_HUB
            } else {
                LibraryUiPresetStore.resolveForCategory(
                    categoryId = state.activeCategory?.id,
                    global = globalPreset,
                    overrides = categoryPresets,
                )
            }
        }
        val activateCinematicHub: () -> Unit = {
            LibraryUiPresetStore.setGlobalPreset(context, LibraryUiPreset.CINEMATIC_HUB)
            CinematicUiStore.setCinematicHubEnabled(context, true)
        }
        val toggleCinematicHub: () -> Unit = {
            val enabling = !cinematicHubEnabled
            CinematicUiStore.setCinematicHubEnabled(context, enabling)
            if (enabling) {
                LibraryUiPresetStore.setGlobalPreset(context, LibraryUiPreset.CINEMATIC_HUB)
            } else if (globalPreset == LibraryUiPreset.CINEMATIC_HUB) {
                LibraryUiPresetStore.restoreLastNonHubPreset(context)
            }
        }
        val libraryPagerState = rememberPagerState(
            initialPage = state.coercedActiveCategoryIndex,
            pageCount = { state.displayedCategories.size },
        )
        val restoredInitialPage = remember { mutableStateOf(false) }
        LaunchedEffect(state.isLoading, state.displayedCategories.size) {
            val count = state.displayedCategories.size
            if (!state.isLoading && count > 0) {
                if (!restoredInitialPage.value) {
                    restoredInitialPage.value = true
                    val target = state.coercedActiveCategoryIndex.coerceIn(0, count - 1)
                    if (libraryPagerState.currentPage != target) {
                        libraryPagerState.scrollToPage(target)
                    }
                } else if (libraryPagerState.currentPage >= count) {
                    libraryPagerState.scrollToPage(count - 1)
                }
            }
        }
        val showingCinematicHub = cinematicHubEnabled &&
            !state.selectionMode &&
            state.searchQuery.isNullOrEmpty() &&
            !state.hasActiveFilters &&
            state.crossLibraryCategoryId == null &&
            state.statusFilter == null &&
            !state.rankedOnly &&
            state.hubLibraryManga.isNotEmpty()
        val categoryMangaFor: (Category) -> List<LibraryManga> = remember(
            state.libraryData,
            state.hubLibraryManga,
            state.displayedCategories,
            state.activeLibrary,
            state.crossLibraryCategoryId,
            state.unlockedSecretSession,
        ) {
            { cat ->
                state.getItemsForCategory(cat)
                    .map { it.libraryManga }
                    .ifEmpty {
                        state.hubLibraryManga.filter { m ->
                            val libOk = if (state.crossLibraryCategoryId != null) {
                                !FilteredLibraryStore.isEntryInAnySecretLibrary(m.id) || state.unlockedSecretSession
                            } else {
                                FilteredLibraryStore.isEntryInLibrary(m.id, state.activeLibrary, state.unlockedSecretSession)
                            }
                            libOk && (cat.id in m.categories || (cat.isSystemCategory && m.categories.isEmpty()))
                        }
                    }
            }
        }
        val activeCategoryMangaList = remember(state.activeCategory, state.libraryData, state.hubLibraryManga, state.displayedCategories) {
            state.activeCategory?.let(categoryMangaFor).orEmpty()
        }
        val isCornerTopBar = topBarStyle == LibraryTopBarStyle.CORNER_RIGHT ||
            topBarStyle == LibraryTopBarStyle.CORNER_LEFT
        val forceInlineTopBar = categoryBarCfg.position == CategoryBarPosition.BESIDE_TOP_ICONS
        val inlineIconsOnLeft = when (categoryBarCfg.inlineSide) {
            CategoryBarInlineSide.ICONS_LEFT -> true
            CategoryBarInlineSide.ICONS_RIGHT -> false
            CategoryBarInlineSide.AUTO -> topBarStyle == LibraryTopBarStyle.CORNER_LEFT
        }
        val canShowInlineTabs = when (categoryBarCfg.position) {
            CategoryBarPosition.BESIDE_TOP_ICONS -> true
            CategoryBarPosition.AUTO -> isCornerTopBar
            CategoryBarPosition.TOP,
            CategoryBarPosition.BOTTOM,
            -> false
        }
        val showInlineCategoryBar = canShowInlineTabs &&
            !showingCinematicHub &&
            !state.isLoading &&
            !(state.searchQuery.isNullOrEmpty() && !state.hasActiveFilters && state.isLibraryEmpty) &&
            (state.showCategoryTabs || !state.searchQuery.isNullOrEmpty()) &&
            state.displayedCategories.isNotEmpty() &&
            (state.displayedCategories.size > 1 || !state.displayedCategories.first().isSystemCategory)
        val libEffects by AmbientEffectStore.libraryEffects.collectAsState()
        val catEffects by AmbientEffectStore.categoryEffects.collectAsState()
        val effectIntensity by AmbientEffectStore.intensity.collectAsState()
        LaunchedEffect(state.activeLibrary) {
            AmbientEffectStore.currentActiveLibraryId.value = state.activeLibrary
        }
        val activeAmbientEffect = remember(state.activeLibrary, state.activeCategory, libEffects, catEffects) {
            AmbientEffectStore.resolveEffect(
                libraryId = state.activeLibrary,
                categoryIds = listOfNotNull(state.activeCategory?.id),
                mangaId = null,
                libMap = libEffects,
                catMap = catEffects,
            )
        }

        val onClickRefresh: suspend (Category?) -> Boolean = { category ->
            val targetCustomLib = if (state.crossLibraryCategoryId == null) state.activeLibrary else null
            val started = LibraryUpdateWorker.startNow(
                workManager = context.workManager,
                category = category,
                restrictToNovel = false,
                customLibraryId = targetCustomLib,
            )
            scope.launch {
                val msgRes = when {
                    !started -> MR.strings.update_already_running
                    category != null -> MR.strings.updating_category
                    else -> MR.strings.updating_library
                }
                snackbarHostState.showSnackbar(context.stringResource(msgRes))
            }
            started
        }

        FilteredLibraryDrawer(
            drawerState = drawerState,
            activeLibrary = state.activeLibrary,
            libraries = state.visibleLibraries,
            allCategories = state.allTypeCategories,
            libraryCategoryIds = state.libraryCategoryIds,
            crossLibraryCategoryId = state.crossLibraryCategoryId,
            sortByRank = state.sortByRank,
            rankedOnly = state.rankedOnly,
            rankedCount = state.entryRanks.size,
            statusFilter = state.statusFilter,
            hasSecretLibrary = state.hasSecretLibrary,
            unlockedSecretSession = state.unlockedSecretSession,
            hasSecretPin = state.hasSecretPin,
            activeCategoryId = state.activeCategory?.id,
            activeCategoryName = state.activeCategory?.let { if (it.isSystemCategory) "Default" else it.name },
            gesturesEnabled = !state.selectionMode && state.toolbarQuery == null,
            onSelectLibrary = viewModel::switchLibrary,
            onAddLibrary = { name -> viewModel.addLibrary(name) },
            onRenameLibrary = viewModel::renameLibrary,
            onDeleteLibrary = viewModel::deleteLibrary,
            onSetLibraryCategories = viewModel::setLibraryCategories,
            onSelectCrossLibraryCategory = viewModel::setCrossLibraryCategoryFilter,
            onSelectStatusFilter = viewModel::setStatusFilter,
            onSetLibrarySecret = viewModel::setLibrarySecret,
            onSetSecretPin = viewModel::setSecretPin,
            onUnlockSecretWithPin = viewModel::unlockSecretLibrariesWithPin,
            onLockSecretLibraries = viewModel::lockSecretLibraries,
            cinematicHubEnabled = cinematicHubEnabled,
            genreBlendEnabled = genreBlendEnabled,
            onToggleCinematicHub = toggleCinematicHub,
            onToggleGenreBlend = { CinematicUiStore.setGenreBlendEnabled(context, !genreBlendEnabled) },
            onToggleSortByRank = viewModel::toggleSortByRank,
            onToggleRankedOnly = viewModel::toggleRankedOnly,
            onOpenNavBarStyle = HomeScreen::openNavBarStyleDialog,
            presetLibraryPreferences = settingsViewModel.libraryPreferences,
            activeCategoryManga = activeCategoryMangaList,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
            LibraryUiPresetTheme(preset = activeScaffoldPreset) {
            Scaffold(
                topBar = { scrollBehavior ->
                    val title = state.getToolbarTitle(
                        defaultTitle = resolveFilteredLibraryTitle(
                            defaultTitle = stringResource(TDMR.strings.label_manga),
                            activeLibrary = state.activeLibrary,
                            libraries = state.libraries,
                            crossLibraryCategoryId = state.crossLibraryCategoryId,
                            allCategories = state.allTypeCategories,
                        ),
                        defaultCategoryTitle = stringResource(MR.strings.label_default),
                        page = state.coercedActiveCategoryIndex,
                    )
                    FilteredLibraryTopBar(
                        selectionMode = state.selectionMode,
                        selectedCount = state.selection.size,
                        selectedCommonRank = state.selectedCommonRank,
                        hasAnySelectedRank = state.hasAnySelectedRank,
                        selectedCommonStatus = state.selectedCommonStatusOverride,
                        hasAnySelectedStatus = state.hasAnySelectedStatusOverride,
                        isSearching = state.toolbarQuery != null,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onSetLibraries = viewModel::openChangeLibraryDialog,
                        onAssignRank = { rank ->
                            val result = viewModel.assignRankToSelection(rank)
                            if (result is RankApplyResult.Applied) {
                                scope.launch {
                                    val msg = if (rank != null) {
                                        "Assigned rank #${rank.coerceAtLeast(0)}"
                                    } else {
                                        "Cleared rank"
                                    }
                                    snackbarHostState.showSnackbar(msg)
                                }
                            }
                        },
                        onSetStatus = { status ->
                            viewModel.setStatusOverrideForSelection(status)
                            scope.launch {
                                val msg = if (status != null) {
                                    "Status set to ${statusLabel(status)}"
                                } else {
                                    "Status reset to Website"
                                }
                                snackbarHostState.showSnackbar(msg)
                            }
                        },
                        onOpenSearch = { viewModel.search("") },
                        onOpenFilter = viewModel::showSettingsDialog,
                        onQuickRefresh = { viewModel.reloadLibraryFromDB() },
                        hasActiveFilters = state.hasActiveFilters || state.crossLibraryCategoryId != null || state.statusFilter != null || state.rankedOnly,
                        activePreset = activeScaffoldPreset,
                        barOpacity = resolvedActiveBg.glassBarOpacity,
                        forceInlineCapsule = forceInlineTopBar,
                        inlineIconsOnLeft = inlineIconsOnLeft,
                        inlineCapsuleCornerDp = categoryBarCfg.resolveCornerDp(
                            if (activeScaffoldPreset == LibraryUiPreset.CLASSIC || activeScaffoldPreset.isFullHub) 22 else activeScaffoldPreset.spec.tabCornerDp,
                        ),
                        inlineShowBorder = categoryBarCfg.showBorder,
                        inlineNoContainer = categoryBarCfg.hasNoOuterContainer(),
                        inlineCategoryBar = if (showInlineCategoryBar) {
                            {
                                val isClassic = activeScaffoldPreset == LibraryUiPreset.CLASSIC || activeScaffoldPreset.isFullHub
                                val isDarkBar = MaterialTheme.colorScheme.background.luminance() < 0.5f
                                val tabAccent = if (isClassic) {
                                    if (isDarkBar) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary
                                } else {
                                    activeScaffoldPreset.spec.primary
                                }
                                val tabOnSurface = if (isClassic) {
                                    if (isDarkBar) Color.White else MaterialTheme.colorScheme.onSurface
                                } else {
                                    activeScaffoldPreset.spec.onSurface
                                }
                                val chipSurface = if (isClassic) {
                                    if (isDarkBar) Color(0xFF0D1017) else MaterialTheme.colorScheme.surface
                                } else {
                                    activeScaffoldPreset.spec.tabSurface.copy(alpha = 1f)
                                }
                                val chipBorder = if (isClassic) {
                                    if (isDarkBar) Color(0xFF38BDF8).copy(alpha = 0.28f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                } else {
                                    activeScaffoldPreset.spec.tabBorder
                                }
                                val tabCorner = categoryBarCfg.resolveCornerDp(
                                    if (isClassic) 18 else activeScaffoldPreset.spec.tabCornerDp.coerceAtLeast(2),
                                ).dp
                                val inlineCountProvider: (Category) -> Int? = when (categoryBarCfg.countMode) {
                                    CategoryBarCountMode.HIDE -> { _ -> null }
                                    CategoryBarCountMode.SHOW -> { cat -> state.getItemCountForCategory(cat) ?: categoryMangaFor(cat).size }
                                    CategoryBarCountMode.AUTO -> { cat -> state.getItemCountForCategory(cat) }
                                }
                                CompactInlineCategoryTabs(
                                    categories = state.displayedCategories,
                                    pagerState = libraryPagerState,
                                    getItemCountForCategory = inlineCountProvider,
                                    onTabItemClick = { index ->
                                        scope.launch {
                                            if (activeScaffoldPreset.spec.disableAnimations) {
                                                libraryPagerState.scrollToPage(index)
                                            } else {
                                                libraryPagerState.animateScrollToPage(index)
                                            }
                                        }
                                    },
                                    accentColor = tabAccent,
                                    onSurfaceColor = tabOnSurface,
                                    cornerRadius = tabCorner,
                                    disableAnimations = activeScaffoldPreset.spec.disableAnimations,
                                    barStyle = categoryBarCfg.style,
                                    pillHeightDp = categoryBarCfg.density.heightDp.dp,
                                    fontSizeSp = categoryBarCfg.density.fontSizeSp,
                                    itemHPadDp = categoryBarCfg.density.hPadDp.dp,
                                    showBorder = categoryBarCfg.showBorder,
                                    chipSurfaceColor = chipSurface,
                                    chipBorderColor = chipBorder,
                                    barOpacity = resolvedActiveBg.glassBarOpacity,
                                )
                            }
                        } else {
                            null
                        },
                    ) {
                        LibraryToolbar(
                        hasActiveFilters = state.hasActiveFilters,
                        selectedCount = state.selection.size,
                        title = title,
                        onClickUnselectAll = viewModel::clearSelection,
                        onClickSelectAll = viewModel::selectAll,
                        onClickInvertSelection = viewModel::invertSelection,
                        onClickFilter = viewModel::showSettingsDialog,
                        onClickRefresh = { viewModel.reloadLibraryFromDB() },
                        onClickGlobalUpdate = { scope.launch { onClickRefresh(null) } },
                        onClickOpenRandomManga = {
                            scope.launch {
                                val randomItem = viewModel.getRandomLibraryItemForCurrentCategory()
                                if (randomItem != null) {
                                    navigator.push(MangaScreen(randomItem.libraryManga.manga.id))
                                } else {
                                    snackbarHostState.showSnackbar(
                                        context.stringResource(MR.strings.information_no_entries_found),
                                    )
                                }
                            }
                        },
                        searchQuery = state.toolbarQuery,
                        onSearchQueryChange = viewModel::search,
                        onSearch = viewModel::commitSearch,
                        onSearchClear = viewModel::clearSearch,
                        // For scroll overlay when no tab
                        scrollBehavior = scrollBehavior.takeIf { !state.showCategoryTabs },
                        onClickMassImport = viewModel::openMassImportDialog,
                        onClickFindDuplicates = { navigator.push(DuplicateDetectionScreen()) },
                        onClickCategoryActions = {
                            state.activeCategory?.let(viewModel::openCategoryActionsDialog)
                        },
                    )
                    }
                },
            bottomBar = {
                LibraryBottomActionMenu(
                    visible = state.selectionMode,
                    onChangeCategoryClicked = viewModel::openChangeCategoryDialog,
                    onMarkAsReadClicked = { viewModel.showMarkReadConfirmation(true) },
                    onMarkAsUnreadClicked = { viewModel.showMarkReadConfirmation(false) },
                    onDownloadClicked = viewModel::performDownloadAction
                        .takeIf { state.selectedManga.fastAll { !it.isLocal() } },
                    onDeleteClicked = viewModel::openDeleteMangaDialog,
                    onUpdateClicked = viewModel::openUpdateSelectedDialog,
                    onMigrateClicked = {
                        val selection = state.selection
                        viewModel.clearSelection()
                        navigator.push(MigrationConfigScreen(selection))
                    },
                    onCopyLinksClicked = {
                        scope.launch {
                            val urls = viewModel.getSelectedMangaUrls()
                            if (urls.isNotEmpty()) {
                                context.copyToClipboard("Manga Links", urls.joinToString("\n"))
                            }
                            viewModel.clearSelection()
                        }
                    },
                    onTranslateClicked = viewModel::translateSelectedNovels,
                )
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { contentPadding ->
            when {
                state.isLoading -> {
                    LoadingScreen(Modifier.padding(contentPadding))
                }
                state.searchQuery.isNullOrEmpty() && !state.hasActiveFilters && state.isLibraryEmpty -> {
                    val handler = LocalUriHandler.current
                    EmptyScreen(
                        stringRes = MR.strings.information_empty_library,
                        modifier = Modifier.padding(contentPadding),
                        actions = listOf(
                            EmptyScreenAction(
                                stringRes = MR.strings.getting_started_guide,
                                icon = MaterialSymbols.AutoMirroredRounded.Help,
                                onClick = { handler.openUri(GETTING_STARTED_URL) },
                            ),
                        ),
                    )
                }
                showingCinematicHub -> {
                    CinematicLibraryHub(
                        allLibraryManga = state.hubLibraryManga,
                        libraries = state.visibleLibraries,
                        allCategories = state.allTypeCategories,
                        libraryCategoryIds = state.libraryCategoryIds,
                        activeLibraryId = state.activeLibrary,
                        entryRanks = state.entryRanks,
                        genreBlendEnabled = genreBlendEnabled,
                        contentPadding = contentPadding,
                        onClickManga = { navigator.push(MangaScreen(it)) },
                        onContinueReading = { libManga ->
                            scope.launch {
                                val chapter = viewModel.getNextUnreadChapter(libManga.manga)
                                if (chapter != null) {
                                    context.startActivity(
                                        ReaderActivity.newIntent(context, chapter.mangaId, chapter.id),
                                    )
                                } else {
                                    navigator.push(MangaScreen(libManga.id))
                                }
                            }
                        },
                        onSelectLibrary = viewModel::switchLibrary,
                        onSeeAllLibrary = { libId ->
                            viewModel.switchLibrary(libId)
                            CinematicUiStore.setCinematicHubEnabled(context, false)
                            if (globalPreset == LibraryUiPreset.CINEMATIC_HUB) {
                                LibraryUiPresetStore.restoreLastNonHubPreset(context)
                            }
                        },
                        onSwitchToGrid = {
                            CinematicUiStore.setCinematicHubEnabled(context, false)
                            if (globalPreset == LibraryUiPreset.CINEMATIC_HUB) {
                                LibraryUiPresetStore.restoreLastNonHubPreset(context)
                            }
                        },
                        onRefresh = { onClickRefresh(null) },
                    )
                }
                else -> {
                    LibraryContent(
                        categories = state.displayedCategories,
                        searchQuery = state.searchQuery,
                        selection = state.selection,
                        contentPadding = contentPadding,
                        currentPage = state.coercedActiveCategoryIndex,
                        hasActiveFilters = state.hasActiveFilters,
                        isQueryRunning = state.isQueryRunning,
                        showPageTabs = state.showCategoryTabs || !state.searchQuery.isNullOrEmpty(),
                        onChangeCurrentPage = viewModel::updateActiveCategoryIndex,
                        onClickManga = { navigator.push(MangaScreen(it)) },
                        onContinueReadingClicked = { it: LibraryManga ->
                            scope.launch {
                                val chapter = viewModel.getNextUnreadChapter(it.manga)
                                if (chapter != null) {
                                    context.startActivity(
                                        ReaderActivity.newIntent(context, chapter.mangaId, chapter.id),
                                    )
                                } else {
                                    snackbarHostState.showSnackbar(context.stringResource(MR.strings.no_next_chapter))
                                }
                            }
                            Unit
                        }.takeIf { state.showMangaContinueButton },
                        onToggleSelection = viewModel::toggleSelection,
                        onToggleRangeSelection = { category, manga ->
                            viewModel.toggleRangeSelection(category, manga)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onRefresh = { onClickRefresh(state.activeCategory) },
                        onGlobalSearchClicked = {
                            navigator.push(GlobalSearchScreen(viewModel.state.value.searchQuery ?: ""))
                        },
                        getItemCountForCategory = { state.getItemCountForCategory(it) },
                        getDisplayMode = { viewModel.getDisplayMode() },
                        getColumnsForOrientation = { viewModel.getColumnsForOrientation(it) },
                        getItemsForCategory = { state.getItemsForCategory(it) },
                        titleMaxLines = titleMaxLines,
                        showUrlInList = showUrlInList,
                        paging = if (viewModel.paginationEnabled) {
                            LibraryPaging(
                                items = viewModel::pagedItems,
                                wholeCategoryNotice = { state.pagedPlans[it.id]?.wholeCategoryNotice },
                                toItem = viewModel::pagedItem,
                                badgeVersion = state.pagedBadgeVersion,
                                buildingIndexes = state.pagedBuildingIndexes,
                                onLongClick = { category, manga, loaded ->
                                    viewModel.toggleRangeSelection(category, manga, loaded)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                            )
                        } else {
                            null
                        },
                        onSelectCinematicHub = activateCinematicHub,
                        presetLibraryPreferences = settingsViewModel.libraryPreferences,
                        externalPagerState = libraryPagerState,
                        hideCategoryTabs = showInlineCategoryBar,
                        categoryMangaProvider = categoryMangaFor,
                        genreBlendEnabled = genreBlendEnabled,
                        categoryItemCountFallback = { cat -> categoryMangaFor(cat).size },
                    )
                }
            }
        }
            }
            AmbientEffectsOverlay(
                effect = activeAmbientEffect,
                intensity = effectIntensity,
                modifier = Modifier.fillMaxSize(),
            )
            }
        }

        val onDismissRequest = viewModel::closeDialog
        when (val dialog = state.dialog) {
            is LibraryViewModel.Dialog.SettingsSheet -> run {
                LibrarySettingsDialog(
                    onDismissRequest = onDismissRequest,
                    viewModel = settingsViewModel,
                    category = state.activeCategory,
                    allCategories = state.allTypeCategories,
                    crossLibraryCategoryId = state.crossLibraryCategoryId,
                    statusFilter = state.statusFilter,
                    sortByRank = state.sortByRank,
                    rankedOnly = state.rankedOnly,
                    onSelectCrossLibraryCategory = viewModel::setCrossLibraryCategoryFilter,
                    onSelectStatusFilter = viewModel::setStatusFilter,
                    onToggleSortByRank = viewModel::toggleSortByRank,
                    onToggleRankedOnly = viewModel::toggleRankedOnly,
                    onSelectCinematicHub = activateCinematicHub,
                    activeLibraryId = state.activeLibrary,
                    activeLibraryName = state.libraries.firstOrNull { it.id == state.activeLibrary }?.name ?: "Library",
                    cinematicHubEnabled = cinematicHubEnabled,
                    genreBlendEnabled = genreBlendEnabled,
                    onToggleCinematicHub = toggleCinematicHub,
                    onToggleGenreBlend = { CinematicUiStore.setGenreBlendEnabled(context, !genreBlendEnabled) },
                    onOpenNavBarStyle = HomeScreen::openNavBarStyleDialog,
                    activeCategoryManga = activeCategoryMangaList,
                    allLibraryManga = state.hubLibraryManga,
                    onClickManga = { navigator.push(MangaScreen(it)) },
                )
            }
            is LibraryViewModel.Dialog.ChangeLibrary -> {
                ChangeLibraryDialog(
                    initialSelection = dialog.initialSelection,
                    onDismissRequest = onDismissRequest,
                    onConfirm = { include, exclude ->
                        viewModel.setMangaLibraries(dialog.manga, include, exclude)
                        scope.launch {
                            snackbarHostState.showSnackbar("Updated libraries")
                        }
                    },
                )
            }
            is LibraryViewModel.Dialog.ChangeCategory -> {
                ChangeCategoryDialog(
                    initialSelection = dialog.initialSelection,
                    onDismissRequest = onDismissRequest,
                    onEditCategories = {
                        viewModel.clearSelection()
                        navigator.push(CategoryScreen())
                    },
                    onConfirm = { include, exclude ->
                        viewModel.clearSelection()
                        viewModel.setMangaCategories(dialog.manga, include, exclude)
                    },
                )
            }
            is LibraryViewModel.Dialog.UpdateSelected -> {
                UpdateSelectedDialog(
                    onDismissRequest = onDismissRequest,
                    onConfirm = { fetchChapters, fetchDetails, ignoreSkipRecentlyUpdated ->
                        viewModel.updateSelected(
                            dialog.manga,
                            fetchChapters,
                            fetchDetails,
                            ignoreSkipRecentlyUpdated,
                        )
                    },
                )
            }
            is LibraryViewModel.Dialog.DeleteManga -> {
                DeleteLibraryMangaDialog(
                    containsLocalManga = dialog.manga.any(Manga::isLocal),
                    onDismissRequest = onDismissRequest,
                    onConfirm = {
                            deleteManga,
                            deleteChapter,
                            clearChaptersFromDb,
                            deleteTranslations,
                            clearCovers,
                            clearDescriptions,
                            clearTags,
                        ->
                        viewModel.removeMangas(
                            dialog.manga,
                            deleteManga,
                            deleteChapter,
                            clearChaptersFromDb,
                            deleteTranslations,
                            clearCovers,
                            clearDescriptions,
                            clearTags,
                        )
                        viewModel.clearSelection()
                    },
                )
            }
            is LibraryViewModel.Dialog.CategoryAction -> {
                DeleteLibraryMangaDialog(
                    containsLocalManga = false,
                    onDismissRequest = onDismissRequest,
                    onConfirm = {
                            deleteManga,
                            deleteChapter,
                            clearChaptersFromDb,
                            deleteTranslations,
                            clearCovers,
                            clearDescriptions,
                            clearTags,
                        ->
                        viewModel.removeCategoryMangas(
                            categoryId = dialog.category.id,
                            deleteFromLibrary = deleteManga,
                            deleteChapters = deleteChapter,
                            clearChaptersFromDb = clearChaptersFromDb,
                            deleteTranslations = deleteTranslations,
                            clearCovers = clearCovers,
                            clearDescriptions = clearDescriptions,
                            clearTags = clearTags,
                        )
                    },
                )
            }
            is LibraryViewModel.Dialog.MarkReadConfirmation -> {
                MarkReadConfirmationDialog(
                    read = dialog.read,
                    onDismissRequest = onDismissRequest,
                    onConfirm = {
                        viewModel.markReadSelection(dialog.read)
                    },
                )
            }
            is LibraryViewModel.Dialog.MassImport -> {
                MassImportDialog(
                    onDismissRequest = onDismissRequest,
                    isNovelMode = false, // Manga mode for LibraryTab
                )
            }
            is LibraryViewModel.Dialog.ImportEpub -> {
                // Import EPUB is only used in NovelsTab, not here
            }
            is LibraryViewModel.Dialog.ExportEpub -> {
                // Export EPUB is only used in NovelsTab, not here
            }
            is LibraryViewModel.Dialog.DuplicateDetection -> {
                // Navigate to DuplicateDetectionScreen instead of showing dialog
                onDismissRequest()
            }
            is LibraryViewModel.Dialog.RankConflict -> {
                val targetLabel = remember(dialog.mangaIds, state.hubLibraryManga, state.pagedSelection) {
                    val singleId = dialog.mangaIds.singleOrNull()
                    if (singleId != null) {
                        val title = state.hubLibraryManga.firstOrNull { it.id == singleId }?.manga?.title
                            ?: state.pagedSelection[singleId]?.title
                        if (title != null) "\"$title\"" else "this entry"
                    } else {
                        "${dialog.mangaIds.size} selected entries"
                    }
                }

                RankConflictDialog(
                    targetLabel = targetLabel,
                    targetRank = dialog.targetRank,
                    conflictingTitles = dialog.conflictingTitles,
                    onDismissRequest = onDismissRequest,
                    onJoinRank = {
                        viewModel.resolveRankConflict(
                            mangaIds = dialog.mangaIds,
                            targetRank = dialog.targetRank,
                            choice = RankConflictChoice.JOIN_RANK,
                        )
                        scope.launch {
                            snackbarHostState.showSnackbar("Joined rank #${dialog.targetRank}")
                        }
                    },
                    onTakeAndShift = {
                        val shifted = viewModel.resolveRankConflict(
                            mangaIds = dialog.mangaIds,
                            targetRank = dialog.targetRank,
                            choice = RankConflictChoice.TAKE_AND_SHIFT,
                        )
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                "Upgraded to rank #${dialog.targetRank} (shifted $shifted down)",
                            )
                        }
                    },
                )
            }
            null -> {}
        }

        BackHandler(enabled = state.selectionMode || state.toolbarQuery != null) {
            when {
                state.selectionMode -> viewModel.clearSelection()
                state.toolbarQuery != null -> viewModel.clearSearch()
            }
        }

        LaunchedEffect(state.selectionMode, state.dialog) {
            HomeScreen.showBottomNav(!state.selectionMode)
        }

        LaunchedEffect(state.isLoading) {
            if (!state.isLoading) {
                (context as? MainActivity)?.ready = true
            }
        }
        // Lets startup be measured up to the library, not just its loading screen
        ReportDrawnWhen { !state.isLoading }

        LaunchedEffect(Unit) {
            launch { queryEvent.receiveAsFlow().collect(viewModel::search) }
            launch { requestSettingsSheetEvent.receiveAsFlow().collectLatest { viewModel.showSettingsDialog() } }
        }
    }

    // For invoking search from other screen
    private val queryEvent = Channel<String>()
    suspend fun search(query: String) = queryEvent.send(query)

    // For opening settings sheet in LibraryController
    private val requestSettingsSheetEvent = Channel<Unit>()
    private suspend fun requestOpenSettingsSheet() = requestSettingsSheetEvent.send(Unit)
}
