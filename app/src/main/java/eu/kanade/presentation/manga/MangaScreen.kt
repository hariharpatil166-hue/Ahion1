package eu.kanade.presentation.manga

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.SmallExtendedFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.util.fastAll
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastMap
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.manga.components.ChapterDownloadAction
import eu.kanade.presentation.manga.components.ChapterHeader
import eu.kanade.presentation.manga.components.ExpandableMangaDescription
import eu.kanade.presentation.manga.components.MangaSimilarRecommendationsSection
import eu.kanade.presentation.manga.components.MangaActionRow
import eu.kanade.presentation.manga.components.MangaBottomActionMenu
import eu.kanade.presentation.manga.components.MangaChapterListItem
import eu.kanade.presentation.manga.components.MangaInfoBox
import eu.kanade.presentation.manga.components.MangaToolbar
import eu.kanade.presentation.manga.components.MissingChapterCountListItem
import eu.kanade.presentation.util.chapterTitleOrNumber
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.source.getNameForMangaInfo
import eu.kanade.tachiyomi.ui.manga.ChapterList
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.ui.library.FilteredLibraryStore
import eu.kanade.tachiyomi.ui.library.statusLabel
import eu.kanade.tachiyomi.ui.manga.MangaViewModel
import eu.kanade.tachiyomi.ui.theme.AmbientEffectPickerDialog
import eu.kanade.tachiyomi.ui.theme.AmbientEffectStore
import eu.kanade.tachiyomi.ui.theme.AmbientEffectType
import eu.kanade.tachiyomi.ui.theme.AmbientEffectsOverlay
import eu.kanade.tachiyomi.ui.theme.CinematicUiStore
import eu.kanade.tachiyomi.ui.theme.GenreColorPalette
import eu.kanade.tachiyomi.ui.theme.MangaBackdropStore
import java.io.File
import eu.kanade.tachiyomi.util.chapter.getNextUnread
import eu.kanade.tachiyomi.util.system.copyToClipboard
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import mihon.app.di.appGraph
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.model.StubSource
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.components.TwoPanelBox
import tachiyomi.presentation.core.components.VerticalFastScroller
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.shouldExpandFAB
import tachiyomi.source.local.isLocal
import tachiyomi.source.local.isLocalNovel
import kotlin.time.Instant

@Composable
fun MangaScreen(
    state: MangaViewModel.State.Success,
    snackbarHostState: SnackbarHostState,
    nextUpdate: Instant?,
    isTabletUi: Boolean,
    chapterSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    chapterSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    navigateUp: () -> Unit,
    onChapterClicked: (Chapter) -> Unit,
    onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    downloadProgressProvider: (chapterId: Long) -> Int,
    onAddToLibraryClicked: () -> Unit,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onTrackingClicked: () -> Unit,

    // For tags menu
    onTagSearch: (String) -> Unit,

    onFilterButtonClicked: () -> Unit,
    onRefresh: () -> Unit,
    onForceRefresh: (() -> Unit)? = null,
    onContinueReading: () -> Unit,
    onSearch: (query: String, global: Boolean) -> Unit,

    // For cover dialog
    onCoverClicked: () -> Unit,

    // For top action menu
    onShareClicked: (() -> Unit)?,
    onDownloadActionClicked: ((DownloadAction) -> Unit)?,
    onCustomDownloadClicked: ((Int) -> Unit)? = null,
    onEditCategoryClicked: (() -> Unit)?,
    onEditFetchIntervalClicked: (() -> Unit)?,
    onMigrateClicked: (() -> Unit)?,
    onSimilarNovelsClicked: (() -> Unit)?,
    onFindDuplicatesClicked: (() -> Unit)?,
    onEditNotesClicked: () -> Unit,
    onEditClicked: (() -> Unit)? = null,
    onClearCustomInfoClicked: (() -> Unit)? = null,
    onTranslateClicked: (() -> Unit)? = null,
    onTranslateDownloadedClicked: (() -> Unit)? = null,
    onExportEpubClicked: (() -> Unit)? = null,
    onSearchChaptersClicked: (() -> Unit)? = null,
    onWordCountClicked: (() -> Unit)? = null,
    showSourceName: Boolean = true,
    onToggleSourceNameVisibility: (() -> Unit)? = null,

    // For bottom action menu
    onMultiBookmarkClicked: (List<Chapter>, bookmarked: Boolean) -> Unit,
    onMultiMarkAsReadClicked: (List<Chapter>, markAsRead: Boolean) -> Unit,
    onMarkPreviousAsReadClicked: (Chapter) -> Unit,
    onMultiDeleteClicked: ((List<Chapter>) -> Unit)?,
    onMultiRemoveFromDbClicked: (List<Chapter>) -> Unit,
    onMultiDeleteTranslationClicked: (List<Chapter>) -> Unit,
    onTranslateSelectedClicked: ((List<Chapter>) -> Unit)? = null,
    onRetranslateSelectedClicked: ((List<Chapter>) -> Unit)? = null,

    // For chapter swipe
    onChapterSwipe: (ChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,

    // Chapter selection
    onChapterSelected: (ChapterList.Item, Boolean, Boolean) -> Unit,
    onAllChapterSelected: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,
    onRecommendedMangaClicked: ((Long) -> Unit)? = null,
) {
    val context = LocalContext.current
    val onCopyTagToClipboard: (tag: String) -> Unit = {
        if (it.isNotEmpty()) {
            context.copyToClipboard(it, it)
        }
    }

    if (!isTabletUi) {
        MangaScreenSmallImpl(
            state = state,
            snackbarHostState = snackbarHostState,
            nextUpdate = nextUpdate,
            chapterSwipeStartAction = chapterSwipeStartAction,
            chapterSwipeEndAction = chapterSwipeEndAction,
            navigateUp = navigateUp,
            onChapterClicked = onChapterClicked,
            onDownloadChapter = onDownloadChapter,
            downloadProgressProvider = downloadProgressProvider,
            onAddToLibraryClicked = onAddToLibraryClicked,
            onWebViewClicked = onWebViewClicked,
            onWebViewLongClicked = onWebViewLongClicked,
            onTrackingClicked = onTrackingClicked,
            onTagSearch = onTagSearch,
            onCopyTagToClipboard = onCopyTagToClipboard,
            onFilterClicked = onFilterButtonClicked,
            onRefresh = onRefresh,
            onForceRefresh = onForceRefresh,
            onContinueReading = onContinueReading,
            onSearch = onSearch,
            onCoverClicked = onCoverClicked,
            onShareClicked = onShareClicked,
            onDownloadActionClicked = onDownloadActionClicked,
            onCustomDownloadClicked = onCustomDownloadClicked,
            onEditCategoryClicked = onEditCategoryClicked,
            onEditIntervalClicked = onEditFetchIntervalClicked,
            onMigrateClicked = onMigrateClicked,
            onSimilarNovelsClicked = onSimilarNovelsClicked,
            onFindDuplicatesClicked = onFindDuplicatesClicked,
            onEditNotesClicked = onEditNotesClicked,
            onEditClicked = onEditClicked,
            onClearCustomInfoClicked = onClearCustomInfoClicked,
            onTranslateClicked = onTranslateClicked,
            onTranslateDownloadedClicked = onTranslateDownloadedClicked,
            onExportEpubClicked = onExportEpubClicked,
            onSearchChaptersClicked = onSearchChaptersClicked,
            onWordCountClicked = onWordCountClicked,
            showSourceName = showSourceName,
            onToggleSourceNameVisibility = onToggleSourceNameVisibility,
            onMultiBookmarkClicked = onMultiBookmarkClicked,
            onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
            onMarkPreviousAsReadClicked = onMarkPreviousAsReadClicked,
            onMultiDeleteClicked = onMultiDeleteClicked,
            onMultiRemoveFromDbClicked = onMultiRemoveFromDbClicked,
            onMultiDeleteTranslationClicked = onMultiDeleteTranslationClicked,
            onTranslateSelectedClicked = onTranslateSelectedClicked,
            onRetranslateSelectedClicked = onRetranslateSelectedClicked,
            onChapterSwipe = onChapterSwipe,
            onChapterSelected = onChapterSelected,
            onAllChapterSelected = onAllChapterSelected,
            onInvertSelection = onInvertSelection,
            onRecommendedMangaClicked = onRecommendedMangaClicked,
        )
    } else {
        MangaScreenLargeImpl(
            state = state,
            snackbarHostState = snackbarHostState,
            chapterSwipeStartAction = chapterSwipeStartAction,
            chapterSwipeEndAction = chapterSwipeEndAction,
            nextUpdate = nextUpdate,
            navigateUp = navigateUp,
            onChapterClicked = onChapterClicked,
            onDownloadChapter = onDownloadChapter,
            downloadProgressProvider = downloadProgressProvider,
            onAddToLibraryClicked = onAddToLibraryClicked,
            onWebViewClicked = onWebViewClicked,
            onWebViewLongClicked = onWebViewLongClicked,
            onTrackingClicked = onTrackingClicked,
            onTagSearch = onTagSearch,
            onCopyTagToClipboard = onCopyTagToClipboard,
            onFilterButtonClicked = onFilterButtonClicked,
            onRefresh = onRefresh,
            onForceRefresh = onForceRefresh,
            onContinueReading = onContinueReading,
            onSearch = onSearch,
            onCoverClicked = onCoverClicked,
            onShareClicked = onShareClicked,
            onDownloadActionClicked = onDownloadActionClicked,
            onCustomDownloadClicked = onCustomDownloadClicked,
            onEditCategoryClicked = onEditCategoryClicked,
            onEditIntervalClicked = onEditFetchIntervalClicked,
            onMigrateClicked = onMigrateClicked,
            onSimilarNovelsClicked = onSimilarNovelsClicked,
            onFindDuplicatesClicked = onFindDuplicatesClicked,
            onEditNotesClicked = onEditNotesClicked,
            onEditClicked = onEditClicked,
            onClearCustomInfoClicked = onClearCustomInfoClicked,
            onTranslateClicked = onTranslateClicked,
            onTranslateDownloadedClicked = onTranslateDownloadedClicked,
            onExportEpubClicked = onExportEpubClicked,
            onSearchChaptersClicked = onSearchChaptersClicked,
            onWordCountClicked = onWordCountClicked,
            showSourceName = showSourceName,
            onToggleSourceNameVisibility = onToggleSourceNameVisibility,
            onMultiBookmarkClicked = onMultiBookmarkClicked,
            onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
            onMarkPreviousAsReadClicked = onMarkPreviousAsReadClicked,
            onMultiDeleteClicked = onMultiDeleteClicked,
            onMultiRemoveFromDbClicked = onMultiRemoveFromDbClicked,
            onMultiDeleteTranslationClicked = onMultiDeleteTranslationClicked,
            onTranslateSelectedClicked = onTranslateSelectedClicked,
            onRetranslateSelectedClicked = onRetranslateSelectedClicked,
            onChapterSwipe = onChapterSwipe,
            onChapterSelected = onChapterSelected,
            onAllChapterSelected = onAllChapterSelected,
            onInvertSelection = onInvertSelection,
            onRecommendedMangaClicked = onRecommendedMangaClicked,
        )
    }
}

@Composable
private fun MangaScreenSmallImpl(
    state: MangaViewModel.State.Success,
    snackbarHostState: SnackbarHostState,
    nextUpdate: Instant?,
    chapterSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    chapterSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    navigateUp: () -> Unit,
    onChapterClicked: (Chapter) -> Unit,
    onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    downloadProgressProvider: (chapterId: Long) -> Int,
    onAddToLibraryClicked: () -> Unit,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onTrackingClicked: () -> Unit,

    // For tags menu
    onTagSearch: (String) -> Unit,
    onCopyTagToClipboard: (tag: String) -> Unit,

    onFilterClicked: () -> Unit,
    onRefresh: () -> Unit,
    onForceRefresh: (() -> Unit)? = null,
    onContinueReading: () -> Unit,
    onSearch: (query: String, global: Boolean) -> Unit,

    // For cover dialog
    onCoverClicked: () -> Unit,

    // For top action menu
    onShareClicked: (() -> Unit)?,
    onDownloadActionClicked: ((DownloadAction) -> Unit)?,
    onCustomDownloadClicked: ((Int) -> Unit)? = null,
    onEditCategoryClicked: (() -> Unit)?,
    onEditIntervalClicked: (() -> Unit)?,
    onMigrateClicked: (() -> Unit)?,
    onSimilarNovelsClicked: (() -> Unit)?,
    onFindDuplicatesClicked: (() -> Unit)?,
    onEditNotesClicked: () -> Unit,
    onEditClicked: (() -> Unit)?,
    onClearCustomInfoClicked: (() -> Unit)?,
    onTranslateClicked: (() -> Unit)?,
    onTranslateDownloadedClicked: (() -> Unit)?,
    onExportEpubClicked: (() -> Unit)?,
    onSearchChaptersClicked: (() -> Unit)?,
    onWordCountClicked: (() -> Unit)?,
    showSourceName: Boolean,
    onToggleSourceNameVisibility: (() -> Unit)?,

    // For bottom action menu
    onMultiBookmarkClicked: (List<Chapter>, bookmarked: Boolean) -> Unit,
    onMultiMarkAsReadClicked: (List<Chapter>, markAsRead: Boolean) -> Unit,
    onMarkPreviousAsReadClicked: (Chapter) -> Unit,
    onMultiDeleteClicked: ((List<Chapter>) -> Unit)?,
    onMultiRemoveFromDbClicked: (List<Chapter>) -> Unit,
    onMultiDeleteTranslationClicked: (List<Chapter>) -> Unit,
    onTranslateSelectedClicked: ((List<Chapter>) -> Unit)? = null,
    onRetranslateSelectedClicked: ((List<Chapter>) -> Unit)? = null,

    // For chapter swipe
    onChapterSwipe: (ChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,

    // Chapter selection
    onChapterSelected: (ChapterList.Item, Boolean, Boolean) -> Unit,
    onAllChapterSelected: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,
    onRecommendedMangaClicked: ((Long) -> Unit)? = null,
) {
    val (chapters, listItem, isAnySelected) = remember(state) {
        Triple(
            first = state.processedChapters,
            second = state.chapterListItems,
            third = state.isAnySelected,
        )
    }

    val chapterListState = rememberLazyListState()
    val scrollScope = rememberCoroutineScope()
    val context = LocalContext.current
    val scrollActions = remember(listItem, state.chapters, state.manga) {
        chapterScrollActions(
            scope = scrollScope,
            listState = chapterListState,
            headerItems = ONE_PANE_HEADER_ITEMS,
            listItem = listItem,
            nextUnreadId = { state.chapters.getNextUnread(state.manga)?.id },
            onNoTarget = { context.toast(TDMR.strings.manga_no_unread_chapter) },
        )
    }

    BackHandler(enabled = isAnySelected) {
        onAllChapterSelected(false)
    }

    LaunchedEffect(Unit) {
        CinematicUiStore.ensureLoaded(context)
        FilteredLibraryStore.ensureLoaded(context)
        AmbientEffectStore.ensureLoaded(context)
        MangaBackdropStore.ensureLoaded(context)
    }
    val activeLibId by FilteredLibraryStore.activeLibrary.collectAsState()
    val libEffects by AmbientEffectStore.libraryEffects.collectAsState()
    val catEffects by AmbientEffectStore.categoryEffects.collectAsState()
    val mangaEffects by AmbientEffectStore.mangaEffects.collectAsState()
    val effectIntensity by AmbientEffectStore.intensity.collectAsState()
    val resolvedEffect = remember(activeLibId, state.categories, state.manga.id, libEffects, catEffects, mangaEffects) {
        AmbientEffectStore.resolveEffect(
            libraryId = activeLibId,
            categoryIds = state.categories.map { it.id },
            mangaId = state.manga.id,
            libMap = libEffects,
            catMap = catEffects,
            mangaMap = mangaEffects,
        )
    }

    val statusOverrides by FilteredLibraryStore.entryStatusOverrides.collectAsState()
    val manualStatus = statusOverrides[state.manga.id]
    val mangaEffectOverride = mangaEffects[state.manga.id]
    val customBackdrops by MangaBackdropStore.customBackdrops.collectAsState()
    val customBackdropPath = customBackdrops[state.manga.id]
    val allLibraries by FilteredLibraryStore.libraries.collectAsState()
    val excludedDefaultIds by FilteredLibraryStore.excludedFromDefaultIds.collectAsState()
    val customLibraryEntries by FilteredLibraryStore.customLibraryEntries.collectAsState()
    val unlockedSecret by FilteredLibraryStore.unlockedSecretSession.collectAsState()
    val membershipVersion by FilteredLibraryStore.membershipVersion.collectAsState()
    val visibleLibraries = remember(allLibraries, unlockedSecret) {
        if (unlockedSecret) allLibraries else allLibraries.filterNot { it.isSecret }
    }
    val assignedLibraryIds = remember(
        state.manga.id,
        excludedDefaultIds,
        customLibraryEntries,
        membershipVersion,
    ) {
        FilteredLibraryStore.getLibraryIdsForEntry(state.manga.id)
    }
    val assignedVisibleLibraries = remember(visibleLibraries, assignedLibraryIds) {
        visibleLibraries.filter { it.id in assignedLibraryIds }
    }
    val initialVisibleLibraryIds = remember(assignedVisibleLibraries) {
        assignedVisibleLibraries.mapTo(HashSet()) { it.id }
    }
    val libraryChipLabel = remember(state.manga.favorite, assignedVisibleLibraries) {
        when {
            !state.manga.favorite -> "Library"
            assignedVisibleLibraries.isEmpty() -> "Lib: None"
            assignedVisibleLibraries.size == 1 -> assignedVisibleLibraries.first().name
            else -> "${assignedVisibleLibraries.first().name} +${assignedVisibleLibraries.size - 1}"
        }
    }
    val categoryChipLabel = remember(state.manga.favorite, state.categories) {
        val userCats = state.categories.filterNot { it.isSystemCategory }
        when {
            !state.manga.favorite -> "Category"
            userCats.isEmpty() -> "Cat: Default"
            userCats.size == 1 -> userCats.first().name
            else -> "Cat: ${userCats.size}"
        }
    }
    val effectMenuLabel = when {
        mangaEffectOverride != null && resolvedEffect == AmbientEffectType.NONE -> "FX: Off"
        resolvedEffect != AmbientEffectType.NONE -> "FX: ${resolvedEffect.label}"
        else -> "FX: None"
    }
    val backdropMenuLabel = if (customBackdropPath != null) "BG: Custom" else "BG"

    var showStatusDialog by remember { mutableStateOf(false) }
    var showEffectDialog by remember { mutableStateOf(false) }
    var showBgDialog by remember { mutableStateOf(false) }
    var showLibraryDialog by remember { mutableStateOf(false) }
    val backdropScope = rememberCoroutineScope()
    val pickBackdropLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            backdropScope.launch {
                val ok = MangaBackdropStore.setCustomBackdrop(context, state.manga.id, uri)
                if (ok) context.toast("Background updated")
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        topBar = {
            val isFirstItemVisible by remember {
                derivedStateOf { chapterListState.firstVisibleItemIndex == 0 }
            }
            val isFirstItemScrolled by remember {
                derivedStateOf { chapterListState.firstVisibleItemScrollOffset > 0 }
            }
            val titleAlpha by animateFloatAsState(
                if (!isFirstItemVisible) 1f else 0f,
                label = "Top Bar Title",
            )
            val backgroundAlpha by animateFloatAsState(
                if (!isFirstItemVisible || isFirstItemScrolled) 1f else 0f,
                label = "Top Bar Background",
            )
            MangaToolbar(
                title = state.manga.title,
                hasFilters = state.filterActive,
                navigateUp = navigateUp,
                onClickFilter = onFilterClicked,
                onClickShare = onShareClicked,
                onClickDownload = onDownloadActionClicked,
                onClickCustomDownload = onCustomDownloadClicked,
                onClickEditCategory = onEditCategoryClicked,
                onClickRefresh = onRefresh,
                onClickMigrate = onMigrateClicked,
                onClickSimilarNovels = onSimilarNovelsClicked,
                onClickFindDuplicates = onFindDuplicatesClicked,
                onClickEditNotes = onEditNotesClicked,
                onClickEdit = onEditClicked,
                onClickClearCustomInfo = onClearCustomInfoClicked,
                onClickTranslate = onTranslateClicked,
                onClickTranslateDownloaded = onTranslateDownloadedClicked,
                onClickExportEpub = onExportEpubClicked,
                onClickSearchChapters = onSearchChaptersClicked,
                onClickWordCount = onWordCountClicked,
                onClickScrollToTop = scrollActions.toTop,
                onClickScrollToLastRead = scrollActions.toNextUnread,
                onClickScrollToBottom = scrollActions.toBottom,
                effectLabel = effectMenuLabel,
                onClickEffect = { showEffectDialog = true },
                backdropLabel = backdropMenuLabel,
                onClickBackdrop = { showBgDialog = true },
                actionModeCounter = state.selectedChapters.size,
                onCancelActionMode = { onAllChapterSelected(false) },
                onSelectAll = { onAllChapterSelected(true) },
                onInvertSelection = { onInvertSelection() },
                titleAlphaProvider = { titleAlpha },
                backgroundAlphaProvider = { backgroundAlpha },
            )
        },
        bottomBar = {
            SharedMangaBottomActionMenu(
                selected = state.selectedChapters,
                onMultiBookmarkClicked = onMultiBookmarkClicked,
                onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
                onMarkPreviousAsReadClicked = onMarkPreviousAsReadClicked,
                onDownloadChapter = onDownloadChapter,
                onMultiDeleteClicked = onMultiDeleteClicked,
                onMultiRemoveFromDbClicked = onMultiRemoveFromDbClicked,
                onDeleteRangeClicked = null, // TODO: Implement delete range dialog
                onMultiDeleteTranslationClicked = onMultiDeleteTranslationClicked,
                onTranslateSelectedClicked = onTranslateSelectedClicked,
                onRetranslateSelectedClicked = onRetranslateSelectedClicked,
                fillFraction = 1f,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            val isFABVisible = state.hasUnreadChapters && !isAnySelected
            SmallExtendedFloatingActionButton(
                text = {
                    Text(
                        text = stringResource(
                            if (state.hasReadChapters) MR.strings.action_resume else MR.strings.action_start,
                        ),
                    )
                },
                icon = { Icon(imageVector = MaterialSymbols.RoundedFilled.PlayArrow, contentDescription = null) },
                onClick = onContinueReading,
                expanded = chapterListState.shouldExpandFAB(),
                modifier = Modifier.animateFloatingActionButton(
                    visible = isFABVisible,
                    alignment = Alignment.BottomEnd,
                ),
            )
        },
    ) { contentPadding ->
        val topPadding = contentPadding.calculateTopPadding()
        val genreBlendEnabled by CinematicUiStore.genreBlendEnabled.collectAsState()
        val screenBg = MaterialTheme.colorScheme.background

        val collapseThresholdPx = with(LocalDensity.current) { 210.dp.toPx() }
        val collapseFraction by remember(chapterListState, collapseThresholdPx) {
            derivedStateOf {
                if (chapterListState.firstVisibleItemIndex > 0) {
                    1f
                } else {
                    (chapterListState.firstVisibleItemScrollOffset / collapseThresholdPx).coerceIn(0f, 1f)
                }
            }
        }

        val backdropModel: Any = remember(customBackdropPath, state.manga.id, state.manga.thumbnailUrl, state.manga.coverLastModified) {
            if (customBackdropPath != null) File(customBackdropPath) else state.manga
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(screenBg),
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(backdropModel)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(if (customBackdropPath != null) 2.dp else 4.dp)
                    .alpha(if (customBackdropPath != null) 0.34f else 0.28f),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (genreBlendEnabled) {
                            GenreColorPalette.composeBackdropBrush(
                                genres = state.manga.genre,
                                baseColor = screenBg.copy(alpha = 0.72f),
                                blendAlpha = 0.22f,
                            )
                        } else {
                            Brush.verticalGradient(
                                0f to screenBg.copy(alpha = 0.42f),
                                0.45f to screenBg.copy(alpha = 0.68f),
                                1f to screenBg.copy(alpha = 0.84f),
                            )
                        },
                    ),
            )

            PullRefresh(
                refreshing = state.isRefreshingData,
                onRefresh = onRefresh,
                onForceRefresh = onForceRefresh,
                enabled = !isAnySelected,
                indicatorPadding = PaddingValues(top = topPadding),
            ) {
                val layoutDirection = LocalLayoutDirection.current
                val listBgModifier = Modifier.fillMaxHeight()
            VerticalFastScroller(
                listState = chapterListState,
                topContentPadding = topPadding,
                endContentPadding = contentPadding.calculateEndPadding(layoutDirection),
            ) {
                LazyColumn(
                    modifier = listBgModifier,
                    state = chapterListState,
                    contentPadding = PaddingValues(
                        start = contentPadding.calculateStartPadding(layoutDirection),
                        end = contentPadding.calculateEndPadding(layoutDirection),
                        bottom = contentPadding.calculateBottomPadding(),
                    ),
                ) {
                    item(
                        key = MangaScreenItem.INFO_BOX,
                        contentType = MangaScreenItem.INFO_BOX,
                    ) {
                        val displayManga = remember(state.manga, manualStatus) {
                            if (manualStatus != null) state.manga.copy(status = manualStatus.toLong()) else state.manga
                        }

                        Column {
                            MangaInfoBox(
                                isTabletUi = false,
                                appBarPadding = topPadding,
                                manga = displayManga,
                                sourceName = if (showSourceName) remember { state.source.getNameForMangaInfo() } else "",
                                isStubSource = remember { state.source is StubSource },
                                categories = state.categories,
                                onCoverClick = onCoverClicked,
                                doSearch = onSearch,
                                collapseFraction = collapseFraction,
                                drawBackdrop = false,
                            )
                            MangaManualStatusRow(
                                websiteStatus = state.manga.status.toInt(),
                                manualStatus = manualStatus,
                                libraryLabel = libraryChipLabel,
                                categoryLabel = categoryChipLabel,
                                onStatusClick = { showStatusDialog = true },
                                onLibraryClick = {
                                    if (state.manga.favorite) {
                                        showLibraryDialog = true
                                    } else {
                                        context.toast("Add to library first")
                                    }
                                },
                                onCategoryClick = {
                                    if (onEditCategoryClicked != null) {
                                        onEditCategoryClicked()
                                    } else {
                                        context.toast("Add to library first")
                                    }
                                },
                            )
                        }
                    }

                    item(
                        key = MangaScreenItem.ACTION_ROW,
                        contentType = MangaScreenItem.ACTION_ROW,
                    ) {
                        MangaActionRow(
                            favorite = state.manga.favorite,
                            trackingCount = state.trackingCount,
                            nextUpdate = nextUpdate,
                            isUserIntervalMode = state.manga.fetchInterval < 0,
                            onAddToLibraryClicked = onAddToLibraryClicked,
                            onWebViewClicked = onWebViewClicked,
                            onWebViewLongClicked = onWebViewLongClicked,
                            onSearchChaptersClicked = onSearchChaptersClicked,
                            onTrackingClicked = onTrackingClicked,
                            onEditIntervalClicked = onEditIntervalClicked,
                            onEditCategory = onEditCategoryClicked,
                        )
                    }

                    item(
                        key = MangaScreenItem.DESCRIPTION_WITH_TAG,
                        contentType = MangaScreenItem.DESCRIPTION_WITH_TAG,
                    ) {
                        val libraryPreferences = remember { context.appGraph.libraryPreferences }
                        val sortMangaTags by libraryPreferences.sortMangaTags.changes().collectAsState(
                            initial = false,
                        )
                        ExpandableMangaDescription(
                            defaultExpandState = state.isFromSource,
                            description = state.manga.description,
                            tagsProvider = {
                                val tags = state.manga.genre
                                if (sortMangaTags && tags != null) {
                                    tags.sortedBy { it.lowercase() }
                                } else {
                                    tags
                                }
                            },
                            notes = state.manga.notes,
                            onTagSearch = onTagSearch,
                            onCopyTagToClipboard = onCopyTagToClipboard,
                            onEditNotes = onEditNotesClicked,
                        )
                    }

                    if (onRecommendedMangaClicked != null) {
                        item(
                            key = MangaScreenItem.RECOMMENDATIONS,
                            contentType = MangaScreenItem.RECOMMENDATIONS,
                        ) {
                            MangaSimilarRecommendationsSection(
                                manga = state.manga,
                                onClickManga = onRecommendedMangaClicked,
                                onDiscoverGenre = onTagSearch,
                            )
                        }
                    }

                    item(
                        key = MangaScreenItem.CHAPTER_HEADER,
                        contentType = MangaScreenItem.CHAPTER_HEADER,
                    ) {
                        ChapterHeader(
                            enabled = !isAnySelected,
                            chapterCount = chapters.size,
                            missingChapterCount = state.missingChapterCount,
                            onClick = onFilterClicked,
                        )
                    }

                    sharedChapterItems(
                        manga = state.manga,
                        chapters = listItem,
                        isAnyChapterSelected = state.selectedChapters.isNotEmpty(),
                        chapterSwipeStartAction = chapterSwipeStartAction,
                        chapterSwipeEndAction = chapterSwipeEndAction,
                        onChapterClicked = onChapterClicked,
                        onDownloadChapter = onDownloadChapter,
                        downloadProgressProvider = downloadProgressProvider,
                        onChapterSelected = onChapterSelected,
                        onChapterSwipe = onChapterSwipe,
                        isNovel = state.isNovel,
                    )
                }
            }
            }
        }
    }
    AmbientEffectsOverlay(
        effect = resolvedEffect,
        intensity = effectIntensity,
        modifier = Modifier.fillMaxSize(),
    )
    }
    if (showBgDialog) {
        MangaBackdropPickerDialog(
            hasCustomBackdrop = customBackdropPath != null,
            onPickImage = {
                showBgDialog = false
                pickBackdropLauncher.launch("image/*")
            },
            onResetDefault = {
                MangaBackdropStore.clearCustomBackdrop(context, state.manga.id)
                showBgDialog = false
                context.toast("Reset to default cover")
            },
            onDismiss = { showBgDialog = false },
        )
    }
    if (showStatusDialog) {
        MangaManualStatusDialog(
            websiteStatus = state.manga.status.toInt(),
            currentOverride = manualStatus,
            onDismiss = { showStatusDialog = false },
            onSelect = { chosen ->
                FilteredLibraryStore.setEntryStatusOverrides(context, setOf(state.manga.id), chosen)
                showStatusDialog = false
            },
        )
    }
    if (showEffectDialog) {
        AmbientEffectPickerDialog(
            title = "Ambient Effect",
            subtitle = state.manga.title,
            selected = mangaEffectOverride,
            allowInherit = true,
            onSelect = { chosen ->
                AmbientEffectStore.setMangaEffect(context, state.manga.id, chosen)
            },
            onDismiss = { showEffectDialog = false },
        )
    }
    if (showLibraryDialog) {
        MangaLibraryPickerDialog(
            libraries = visibleLibraries,
            initialSelectedIds = initialVisibleLibraryIds,
            onSave = { addIds, removeIds ->
                if (addIds.isNotEmpty() || removeIds.isNotEmpty()) {
                    FilteredLibraryStore.updateEntriesLibraries(
                        context = context,
                        ids = setOf(state.manga.id),
                        addLibraryIds = addIds,
                        removeLibraryIds = removeIds,
                    )
                    context.toast("Updated libraries")
                }
                showLibraryDialog = false
            },
            onDismiss = { showLibraryDialog = false },
        )
    }
}

@Composable
fun MangaScreenLargeImpl(
    state: MangaViewModel.State.Success,
    snackbarHostState: SnackbarHostState,
    nextUpdate: Instant?,
    chapterSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    chapterSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    navigateUp: () -> Unit,
    onChapterClicked: (Chapter) -> Unit,
    onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    downloadProgressProvider: (chapterId: Long) -> Int,
    onAddToLibraryClicked: () -> Unit,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onTrackingClicked: () -> Unit,

    // For tags menu
    onTagSearch: (String) -> Unit,
    onCopyTagToClipboard: (tag: String) -> Unit,

    onFilterButtonClicked: () -> Unit,
    onRefresh: () -> Unit,
    onForceRefresh: (() -> Unit)? = null,
    onContinueReading: () -> Unit,
    onSearch: (query: String, global: Boolean) -> Unit,

    // For cover dialog
    onCoverClicked: () -> Unit,

    // For top action menu
    onShareClicked: (() -> Unit)?,
    onDownloadActionClicked: ((DownloadAction) -> Unit)?,
    onCustomDownloadClicked: ((Int) -> Unit)? = null,
    onEditCategoryClicked: (() -> Unit)?,
    onEditIntervalClicked: (() -> Unit)?,
    onMigrateClicked: (() -> Unit)?,
    onSimilarNovelsClicked: (() -> Unit)?,
    onFindDuplicatesClicked: (() -> Unit)?,
    onEditNotesClicked: () -> Unit,
    onEditClicked: (() -> Unit)?,
    onClearCustomInfoClicked: (() -> Unit)?,
    onTranslateClicked: (() -> Unit)?,
    onTranslateDownloadedClicked: (() -> Unit)?,
    onExportEpubClicked: (() -> Unit)?,
    onSearchChaptersClicked: (() -> Unit)?,
    onWordCountClicked: (() -> Unit)?,
    showSourceName: Boolean,
    onToggleSourceNameVisibility: (() -> Unit)?,

    // For bottom action menu
    onMultiBookmarkClicked: (List<Chapter>, bookmarked: Boolean) -> Unit,
    onMultiMarkAsReadClicked: (List<Chapter>, markAsRead: Boolean) -> Unit,
    onMarkPreviousAsReadClicked: (Chapter) -> Unit,
    onMultiDeleteClicked: ((List<Chapter>) -> Unit)?,
    onMultiRemoveFromDbClicked: (List<Chapter>) -> Unit,
    onMultiDeleteTranslationClicked: (List<Chapter>) -> Unit,
    onTranslateSelectedClicked: ((List<Chapter>) -> Unit)? = null,
    onRetranslateSelectedClicked: ((List<Chapter>) -> Unit)? = null,

    // For swipe actions
    onChapterSwipe: (ChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,

    // Chapter selection
    onChapterSelected: (ChapterList.Item, Boolean, Boolean) -> Unit,
    onAllChapterSelected: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,
    onRecommendedMangaClicked: ((Long) -> Unit)? = null,
) {
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current

    val (chapters, listItem, isAnySelected) = remember(state) {
        Triple(
            first = state.processedChapters,
            second = state.chapterListItems,
            third = state.isAnySelected,
        )
    }

    val insetPadding = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).asPaddingValues()
    var topBarHeight by remember { mutableIntStateOf(0) }

    val chapterListState = rememberLazyListState()
    val scrollScope = rememberCoroutineScope()
    val context = LocalContext.current
    val scrollActions = remember(listItem, state.chapters, state.manga) {
        chapterScrollActions(
            scope = scrollScope,
            listState = chapterListState,
            headerItems = TWO_PANE_HEADER_ITEMS,
            listItem = listItem,
            nextUnreadId = { state.chapters.getNextUnread(state.manga)?.id },
            onNoTarget = { context.toast(TDMR.strings.manga_no_unread_chapter) },
        )
    }

    BackHandler(enabled = isAnySelected) {
        onAllChapterSelected(false)
    }

    LaunchedEffect(Unit) {
        CinematicUiStore.ensureLoaded(context)
        FilteredLibraryStore.ensureLoaded(context)
        AmbientEffectStore.ensureLoaded(context)
        MangaBackdropStore.ensureLoaded(context)
    }
    val activeLibId by FilteredLibraryStore.activeLibrary.collectAsState()
    val libEffects by AmbientEffectStore.libraryEffects.collectAsState()
    val catEffects by AmbientEffectStore.categoryEffects.collectAsState()
    val mangaEffects by AmbientEffectStore.mangaEffects.collectAsState()
    val effectIntensity by AmbientEffectStore.intensity.collectAsState()
    val resolvedEffect = remember(activeLibId, state.categories, state.manga.id, libEffects, catEffects, mangaEffects) {
        AmbientEffectStore.resolveEffect(
            libraryId = activeLibId,
            categoryIds = state.categories.map { it.id },
            mangaId = state.manga.id,
            libMap = libEffects,
            catMap = catEffects,
            mangaMap = mangaEffects,
        )
    }

    val statusOverrides by FilteredLibraryStore.entryStatusOverrides.collectAsState()
    val manualStatus = statusOverrides[state.manga.id]
    val mangaEffectOverride = mangaEffects[state.manga.id]
    val customBackdrops by MangaBackdropStore.customBackdrops.collectAsState()
    val customBackdropPath = customBackdrops[state.manga.id]
    val allLibraries by FilteredLibraryStore.libraries.collectAsState()
    val excludedDefaultIds by FilteredLibraryStore.excludedFromDefaultIds.collectAsState()
    val customLibraryEntries by FilteredLibraryStore.customLibraryEntries.collectAsState()
    val unlockedSecret by FilteredLibraryStore.unlockedSecretSession.collectAsState()
    val membershipVersion by FilteredLibraryStore.membershipVersion.collectAsState()
    val visibleLibraries = remember(allLibraries, unlockedSecret) {
        if (unlockedSecret) allLibraries else allLibraries.filterNot { it.isSecret }
    }
    val assignedLibraryIds = remember(
        state.manga.id,
        excludedDefaultIds,
        customLibraryEntries,
        membershipVersion,
    ) {
        FilteredLibraryStore.getLibraryIdsForEntry(state.manga.id)
    }
    val assignedVisibleLibraries = remember(visibleLibraries, assignedLibraryIds) {
        visibleLibraries.filter { it.id in assignedLibraryIds }
    }
    val initialVisibleLibraryIds = remember(assignedVisibleLibraries) {
        assignedVisibleLibraries.mapTo(HashSet()) { it.id }
    }
    val libraryChipLabel = remember(state.manga.favorite, assignedVisibleLibraries) {
        when {
            !state.manga.favorite -> "Library"
            assignedVisibleLibraries.isEmpty() -> "Lib: None"
            assignedVisibleLibraries.size == 1 -> assignedVisibleLibraries.first().name
            else -> "${assignedVisibleLibraries.first().name} +${assignedVisibleLibraries.size - 1}"
        }
    }
    val categoryChipLabel = remember(state.manga.favorite, state.categories) {
        val userCats = state.categories.filterNot { it.isSystemCategory }
        when {
            !state.manga.favorite -> "Category"
            userCats.isEmpty() -> "Cat: Default"
            userCats.size == 1 -> userCats.first().name
            else -> "Cat: ${userCats.size}"
        }
    }
    val effectMenuLabel = when {
        mangaEffectOverride != null && resolvedEffect == AmbientEffectType.NONE -> "FX: Off"
        resolvedEffect != AmbientEffectType.NONE -> "FX: ${resolvedEffect.label}"
        else -> "FX: None"
    }
    val backdropMenuLabel = if (customBackdropPath != null) "BG: Custom" else "BG"

    var showStatusDialog by remember { mutableStateOf(false) }
    var showEffectDialog by remember { mutableStateOf(false) }
    var showBgDialog by remember { mutableStateOf(false) }
    var showLibraryDialog by remember { mutableStateOf(false) }
    val backdropScope = rememberCoroutineScope()
    val pickBackdropLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            backdropScope.launch {
                val ok = MangaBackdropStore.setCustomBackdrop(context, state.manga.id, uri)
                if (ok) context.toast("Background updated")
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        topBar = {
            MangaToolbar(
                modifier = Modifier.onSizeChanged { topBarHeight = it.height },
                title = state.manga.title,
                hasFilters = state.filterActive,
                navigateUp = navigateUp,
                onClickFilter = onFilterButtonClicked,
                onClickShare = onShareClicked,
                onClickDownload = onDownloadActionClicked,
                onClickCustomDownload = onCustomDownloadClicked,
                onClickEditCategory = onEditCategoryClicked,
                onClickRefresh = onRefresh,
                onClickMigrate = onMigrateClicked,
                onClickSimilarNovels = onSimilarNovelsClicked,
                onClickFindDuplicates = onFindDuplicatesClicked,
                onClickEditNotes = onEditNotesClicked,
                onClickEdit = onEditClicked,
                onClickClearCustomInfo = onClearCustomInfoClicked,
                onClickTranslate = onTranslateClicked,
                onClickTranslateDownloaded = onTranslateDownloadedClicked,
                onClickExportEpub = onExportEpubClicked,
                onClickSearchChapters = onSearchChaptersClicked,
                onClickWordCount = onWordCountClicked,
                onClickScrollToTop = scrollActions.toTop,
                onClickScrollToLastRead = scrollActions.toNextUnread,
                onClickScrollToBottom = scrollActions.toBottom,
                effectLabel = effectMenuLabel,
                onClickEffect = { showEffectDialog = true },
                backdropLabel = backdropMenuLabel,
                onClickBackdrop = { showBgDialog = true },
                onCancelActionMode = { onAllChapterSelected(false) },
                actionModeCounter = state.selectedChapters.size,
                onSelectAll = { onAllChapterSelected(true) },
                onInvertSelection = { onInvertSelection() },
                titleAlphaProvider = { 1f },
                backgroundAlphaProvider = { 1f },
            )
        },
        bottomBar = {
            // Aligned by its own modifier: a wrapper would always be laid out, and the scaffold then drops the
            // navigation bar inset under the FAB
            SharedMangaBottomActionMenu(
                selected = state.selectedChapters,
                onMultiBookmarkClicked = onMultiBookmarkClicked,
                onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
                onMarkPreviousAsReadClicked = onMarkPreviousAsReadClicked,
                onDownloadChapter = onDownloadChapter,
                onMultiDeleteClicked = onMultiDeleteClicked,
                onMultiRemoveFromDbClicked = onMultiRemoveFromDbClicked,
                onDeleteRangeClicked = null,
                onMultiDeleteTranslationClicked = onMultiDeleteTranslationClicked,
                onTranslateSelectedClicked = onTranslateSelectedClicked,
                onRetranslateSelectedClicked = onRetranslateSelectedClicked,
                fillFraction = 0.5f,
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentWidth(Alignment.End),
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            val isFABVisible = state.hasUnreadChapters && !isAnySelected
            SmallExtendedFloatingActionButton(
                text = {
                    Text(
                        text = stringResource(
                            if (state.hasReadChapters) MR.strings.action_resume else MR.strings.action_start,
                        ),
                    )
                },
                icon = { Icon(imageVector = MaterialSymbols.RoundedFilled.PlayArrow, contentDescription = null) },
                onClick = onContinueReading,
                expanded = chapterListState.shouldExpandFAB(),
                modifier = Modifier.animateFloatingActionButton(
                    visible = isFABVisible,
                    alignment = Alignment.BottomEnd,
                ),
            )
        },
    ) { contentPadding ->
        val genreBlendEnabled by CinematicUiStore.genreBlendEnabled.collectAsState()
        val screenBg = MaterialTheme.colorScheme.background
        val backdropModel: Any = remember(customBackdropPath, state.manga.id, state.manga.thumbnailUrl, state.manga.coverLastModified) {
            if (customBackdropPath != null) File(customBackdropPath) else state.manga
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(screenBg),
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(backdropModel)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(if (customBackdropPath != null) 2.dp else 4.dp)
                    .alpha(if (customBackdropPath != null) 0.34f else 0.28f),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (genreBlendEnabled) {
                            GenreColorPalette.composeBackdropBrush(
                                genres = state.manga.genre,
                                baseColor = screenBg.copy(alpha = 0.72f),
                                blendAlpha = 0.22f,
                            )
                        } else {
                            Brush.verticalGradient(
                                0f to screenBg.copy(alpha = 0.42f),
                                0.45f to screenBg.copy(alpha = 0.68f),
                                1f to screenBg.copy(alpha = 0.84f),
                            )
                        },
                    ),
            )
            PullRefresh(
                refreshing = state.isRefreshingData,
                onRefresh = onRefresh,
                onForceRefresh = onForceRefresh,
                enabled = !isAnySelected,
                indicatorPadding = PaddingValues(
                    start = insetPadding.calculateStartPadding(layoutDirection),
                    top = with(density) { topBarHeight.toDp() },
                    end = insetPadding.calculateEndPadding(layoutDirection),
                ),
            ) {
            TwoPanelBox(
                modifier = Modifier.padding(
                    start = contentPadding.calculateStartPadding(layoutDirection),
                    end = contentPadding.calculateEndPadding(layoutDirection),
                ),
                startContent = {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = contentPadding.calculateBottomPadding()),
                    ) {
                        val displayManga = remember(state.manga, manualStatus) {
                            if (manualStatus != null) state.manga.copy(status = manualStatus.toLong()) else state.manga
                        }

                        MangaInfoBox(
                            isTabletUi = true,
                            appBarPadding = contentPadding.calculateTopPadding(),
                            manga = displayManga,
                            sourceName = if (showSourceName) remember { state.source.getNameForMangaInfo() } else "",
                            isStubSource = remember { state.source is StubSource },
                            categories = state.categories,
                            onCoverClick = onCoverClicked,
                            doSearch = onSearch,
                            drawBackdrop = false,
                        )
                        MangaManualStatusRow(
                            websiteStatus = state.manga.status.toInt(),
                            manualStatus = manualStatus,
                            libraryLabel = libraryChipLabel,
                            categoryLabel = categoryChipLabel,
                            onStatusClick = { showStatusDialog = true },
                            onLibraryClick = {
                                if (state.manga.favorite) {
                                    showLibraryDialog = true
                                } else {
                                    context.toast("Add to library first")
                                }
                            },
                            onCategoryClick = {
                                if (onEditCategoryClicked != null) {
                                    onEditCategoryClicked()
                                } else {
                                    context.toast("Add to library first")
                                }
                            },
                        )
                        MangaActionRow(
                            favorite = state.manga.favorite,
                            trackingCount = state.trackingCount,
                            nextUpdate = nextUpdate,
                            isUserIntervalMode = state.manga.fetchInterval < 0,
                            onAddToLibraryClicked = onAddToLibraryClicked,
                            onWebViewClicked = onWebViewClicked,
                            onWebViewLongClicked = onWebViewLongClicked,
                            onSearchChaptersClicked = onSearchChaptersClicked,
                            onTrackingClicked = onTrackingClicked,
                            onEditIntervalClicked = onEditIntervalClicked,
                            onEditCategory = onEditCategoryClicked,
                        )
                        val libraryPreferences = remember { context.appGraph.libraryPreferences }
                        val sortMangaTags by libraryPreferences.sortMangaTags.changes().collectAsState(
                            initial = false,
                        )
                        ExpandableMangaDescription(
                            defaultExpandState = true,
                            description = state.manga.description,
                            tagsProvider = {
                                val tags = state.manga.genre
                                if (sortMangaTags && tags != null) {
                                    tags.sortedBy { it.lowercase() }
                                } else {
                                    tags
                                }
                            },
                            notes = state.manga.notes,
                            onTagSearch = onTagSearch,
                            onCopyTagToClipboard = onCopyTagToClipboard,
                            onEditNotes = onEditNotesClicked,
                        )
                    }

                    if (onRecommendedMangaClicked != null) {
                        MangaSimilarRecommendationsSection(
                            manga = state.manga,
                            onClickManga = onRecommendedMangaClicked,
                            onDiscoverGenre = onTagSearch,
                        )
                    }
                },
                endContent = {
                    VerticalFastScroller(
                        listState = chapterListState,
                        topContentPadding = contentPadding.calculateTopPadding(),
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxHeight(),
                            state = chapterListState,
                            contentPadding = PaddingValues(
                                top = contentPadding.calculateTopPadding(),
                                bottom = contentPadding.calculateBottomPadding(),
                            ),
                        ) {
                            item(
                                key = MangaScreenItem.CHAPTER_HEADER,
                                contentType = MangaScreenItem.CHAPTER_HEADER,
                            ) {
                                ChapterHeader(
                                    enabled = !isAnySelected,
                                    chapterCount = chapters.size,
                                    missingChapterCount = state.missingChapterCount,
                                    onClick = onFilterButtonClicked,
                                )
                            }

                            sharedChapterItems(
                                manga = state.manga,
                                chapters = listItem,
                                isAnyChapterSelected = state.selectedChapters.isNotEmpty(),
                                chapterSwipeStartAction = chapterSwipeStartAction,
                                chapterSwipeEndAction = chapterSwipeEndAction,
                                onChapterClicked = onChapterClicked,
                                onDownloadChapter = onDownloadChapter,
                                downloadProgressProvider = downloadProgressProvider,
                                onChapterSelected = onChapterSelected,
                                onChapterSwipe = onChapterSwipe,
                                isNovel = state.isNovel,
                            )
                        }
                    }
                },
            )
            }
        }
    }
    AmbientEffectsOverlay(
        effect = resolvedEffect,
        intensity = effectIntensity,
        modifier = Modifier.fillMaxSize(),
    )
    }
    if (showBgDialog) {
        MangaBackdropPickerDialog(
            hasCustomBackdrop = customBackdropPath != null,
            onPickImage = {
                showBgDialog = false
                pickBackdropLauncher.launch("image/*")
            },
            onResetDefault = {
                MangaBackdropStore.clearCustomBackdrop(context, state.manga.id)
                showBgDialog = false
                context.toast("Reset to default cover")
            },
            onDismiss = { showBgDialog = false },
        )
    }
    if (showStatusDialog) {
        MangaManualStatusDialog(
            websiteStatus = state.manga.status.toInt(),
            currentOverride = manualStatus,
            onDismiss = { showStatusDialog = false },
            onSelect = { chosen ->
                FilteredLibraryStore.setEntryStatusOverrides(context, setOf(state.manga.id), chosen)
                showStatusDialog = false
            },
        )
    }
    if (showEffectDialog) {
        AmbientEffectPickerDialog(
            title = "Ambient Effect",
            subtitle = state.manga.title,
            selected = mangaEffectOverride,
            allowInherit = true,
            onSelect = { chosen ->
                AmbientEffectStore.setMangaEffect(context, state.manga.id, chosen)
            },
            onDismiss = { showEffectDialog = false },
        )
    }
    if (showLibraryDialog) {
        MangaLibraryPickerDialog(
            libraries = visibleLibraries,
            initialSelectedIds = initialVisibleLibraryIds,
            onSave = { addIds, removeIds ->
                if (addIds.isNotEmpty() || removeIds.isNotEmpty()) {
                    FilteredLibraryStore.updateEntriesLibraries(
                        context = context,
                        ids = setOf(state.manga.id),
                        addLibraryIds = addIds,
                        removeLibraryIds = removeIds,
                    )
                    context.toast("Updated libraries")
                }
                showLibraryDialog = false
            },
            onDismiss = { showLibraryDialog = false },
        )
    }
}

// Items each layout's LazyColumn shows before the chapter rows.
private const val ONE_PANE_HEADER_ITEMS = 4
private const val TWO_PANE_HEADER_ITEMS = 1

private class ChapterScrollActions(
    val toTop: () -> Unit,
    val toNextUnread: () -> Unit,
    val toBottom: () -> Unit,
)

private fun chapterScrollActions(
    scope: CoroutineScope,
    listState: LazyListState,
    headerItems: Int,
    listItem: List<ChapterList>,
    nextUnreadId: () -> Long?,
    onNoTarget: () -> Unit,
) = ChapterScrollActions(
    toTop = { scope.launch { listState.animateScrollToItem(0) } },
    toNextUnread = {
        val id = nextUnreadId()
        val index = listItem.indexOfFirst { it is ChapterList.Item && it.chapter.id == id }
        if (id == null || index < 0) {
            onNoTarget()
        } else {
            scope.launch {
                val halfHeight = listState.layoutInfo.viewportSize.height / 2
                listState.animateScrollToItem(headerItems + index, scrollOffset = -halfHeight)
            }
        }
    },
    toBottom = { scope.launch { listState.animateScrollToItem(headerItems + listItem.lastIndex) } },
)

@Composable
private fun SharedMangaBottomActionMenu(
    selected: List<ChapterList.Item>,
    onMultiBookmarkClicked: (List<Chapter>, bookmarked: Boolean) -> Unit,
    onMultiMarkAsReadClicked: (List<Chapter>, markAsRead: Boolean) -> Unit,
    onMarkPreviousAsReadClicked: (Chapter) -> Unit,
    onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    onMultiDeleteClicked: ((List<Chapter>) -> Unit)?,
    onMultiRemoveFromDbClicked: (List<Chapter>) -> Unit,
    onDeleteRangeClicked: (() -> Unit)?,
    onMultiDeleteTranslationClicked: ((List<Chapter>) -> Unit)? = null,
    onTranslateSelectedClicked: ((List<Chapter>) -> Unit)? = null,
    onRetranslateSelectedClicked: ((List<Chapter>) -> Unit)? = null,
    fillFraction: Float,
    modifier: Modifier = Modifier,
) {
    MangaBottomActionMenu(
        visible = selected.isNotEmpty(),
        modifier = modifier.fillMaxWidth(fillFraction),
        onBookmarkClicked = {
            onMultiBookmarkClicked.invoke(selected.fastMap { it.chapter }, true)
        }.takeIf { selected.fastAny { !it.chapter.bookmark } },
        onRemoveBookmarkClicked = {
            onMultiBookmarkClicked.invoke(selected.fastMap { it.chapter }, false)
        }.takeIf { selected.fastAll { it.chapter.bookmark } },
        onMarkAsReadClicked = {
            onMultiMarkAsReadClicked(selected.fastMap { it.chapter }, true)
        }.takeIf { selected.fastAny { !it.chapter.read } },
        onMarkAsUnreadClicked = {
            onMultiMarkAsReadClicked(selected.fastMap { it.chapter }, false)
        }.takeIf { selected.fastAny { it.chapter.read || it.chapter.lastPageRead > 0 } },
        onMarkPreviousAsReadClicked = {
            onMarkPreviousAsReadClicked(selected[0].chapter)
        }.takeIf { selected.size == 1 },
        onDownloadClicked = {
            onDownloadChapter!!(selected.toList(), ChapterDownloadAction.START)
        }.takeIf {
            onDownloadChapter != null && selected.fastAny { it.downloadState != Download.State.DOWNLOADED }
        },
        onDeleteClicked = onMultiDeleteClicked?.let { onDelete ->
            {
                onDelete(selected.fastMap { it.chapter })
            }.takeIf {
                selected.fastAny { it.downloadState == Download.State.DOWNLOADED }
            }
        },
        onRemoveFromDbClicked = {
            onMultiRemoveFromDbClicked(selected.fastMap { it.chapter })
        },
        onDeleteRangeClicked = onDeleteRangeClicked,
        onDeleteTranslationClicked = onMultiDeleteTranslationClicked?.let {
            {
                it(selected.fastMap { item -> item.chapter })
            }.takeIf {
                selected.fastAny { item -> item.hasTranslation }
            }
        },
        onTranslateClicked = onTranslateSelectedClicked?.let {
            {
                it(selected.fastMap { item -> item.chapter })
            }.takeIf {
                selected.fastAny { item -> item.downloadState == Download.State.DOWNLOADED }
            }
        },
        onRetranslateClicked = onRetranslateSelectedClicked?.let {
            {
                it(selected.fastMap { item -> item.chapter })
            }.takeIf {
                selected.fastAny { item -> item.hasTranslation }
            }
        },
    )
}

private fun LazyListScope.sharedChapterItems(
    manga: Manga,
    chapters: List<ChapterList>,
    isAnyChapterSelected: Boolean,
    chapterSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    chapterSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    onChapterClicked: (Chapter) -> Unit,
    onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    downloadProgressProvider: (chapterId: Long) -> Int,
    onChapterSelected: (ChapterList.Item, Boolean, Boolean) -> Unit,
    onChapterSwipe: (ChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,
    isNovel: Boolean = false,
) {
    items(
        items = chapters,
        key = { item ->
            when (item) {
                is ChapterList.MissingCount -> "missing-count-${item.id}"
                is ChapterList.Item -> "chapter-${item.id}"
            }
        },
        contentType = { MangaScreenItem.CHAPTER },
    ) { item ->
        val haptic = LocalHapticFeedback.current

        when (item) {
            is ChapterList.MissingCount -> {
                MissingChapterCountListItem(count = item.count)
            }
            is ChapterList.Item -> {
                MangaChapterListItem(
                    title = when (manga.displayMode) {
                        Manga.CHAPTER_DISPLAY_NUMBER -> stringResource(
                            MR.strings.display_mode_chapter,
                            formatChapterNumber(item.chapter.chapterNumber),
                        )
                        Manga.CHAPTER_DISPLAY_BOTH -> {
                            val chapterNum = stringResource(
                                MR.strings.display_mode_chapter,
                                formatChapterNumber(item.chapter.chapterNumber),
                            )
                            if (item.chapter.name.isNotBlank() &&
                                !item.chapter.name.equals(chapterNum, ignoreCase = true)
                            ) {
                                "$chapterNum - ${item.chapter.name}"
                            } else {
                                chapterNum
                            }
                        }
                        else -> LocalContext.current.chapterTitleOrNumber(
                            item.chapter.name,
                            item.chapter.chapterNumber,
                        )
                    },
                    date = item.chapter.dateUpload
                        ?.takeIf { it.toEpochMilliseconds() > 0L }
                        ?.let { relativeDateText(it) },
                    readProgress = item.chapter.lastPageRead
                        .takeIf { !item.chapter.read && it > 0L }
                        ?.let {
                            if (isNovel) {
                                // For novels, lastPageRead stores progress percentage (0-100)
                                stringResource(
                                    TDMR.strings.chapter_progress_novel,
                                    it.toInt(),
                                )
                            } else {
                                stringResource(
                                    MR.strings.chapter_progress,
                                    it + 1,
                                )
                            }
                        },
                    scanlator = item.chapter.scanlator.takeIf { !it.isNullOrBlank() },
                    read = item.chapter.read,
                    bookmark = item.chapter.bookmark,
                    hasTranslation = item.hasTranslation,
                    selected = item.selected,
                    downloadIndicatorEnabled = !isAnyChapterSelected && !manga.isLocal() && !manga.isLocalNovel(),
                    downloadStateProvider = { item.downloadState },
                    downloadProgressProvider = { downloadProgressProvider(item.id) },
                    chapterSwipeStartAction = chapterSwipeStartAction,
                    chapterSwipeEndAction = chapterSwipeEndAction,
                    onLongClick = {
                        onChapterSelected(item, !item.selected, true)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onClick = {
                        onChapterItemClick(
                            chapterItem = item,
                            isAnyChapterSelected = isAnyChapterSelected,
                            onToggleSelection = { onChapterSelected(item, !item.selected, false) },
                            onChapterClicked = onChapterClicked,
                        )
                    },
                    onDownloadClick = if (onDownloadChapter != null) {
                        { onDownloadChapter(listOf(item), it) }
                    } else {
                        null
                    },
                    onChapterSwipe = {
                        onChapterSwipe(item, it)
                    },
                )
            }
        }
    }
}

private fun onChapterItemClick(
    chapterItem: ChapterList.Item,
    isAnyChapterSelected: Boolean,
    onToggleSelection: (Boolean) -> Unit,
    onChapterClicked: (Chapter) -> Unit,
) {
    when {
        chapterItem.selected -> onToggleSelection(false)
        isAnyChapterSelected -> onToggleSelection(true)
        else -> onChapterClicked(chapterItem.chapter)
    }
}


@Composable
private fun MangaManualStatusRow(
    websiteStatus: Int,
    manualStatus: Int?,
    libraryLabel: String,
    categoryLabel: String,
    onStatusClick: () -> Unit,
    onLibraryClick: () -> Unit,
    onCategoryClick: () -> Unit,
) {
    val statusText = if (manualStatus != null) {
        "Status: ${statusLabel(manualStatus)}"
    } else {
        "Status: ${statusLabel(websiteStatus)}"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AssistChip(
            onClick = onStatusClick,
            label = {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
        AssistChip(
            onClick = onLibraryClick,
            label = {
                Text(
                    text = libraryLabel,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
        AssistChip(
            onClick = onCategoryClick,
            label = {
                Text(
                    text = categoryLabel,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
    }
}

@Composable
private fun MangaLibraryPickerDialog(
    libraries: List<eu.kanade.tachiyomi.ui.library.LibraryViewModel.CustomLibrary>,
    initialSelectedIds: Set<Int>,
    onSave: (addIds: Set<Int>, removeIds: Set<Int>) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedIds by remember(initialSelectedIds) { mutableStateOf(initialSelectedIds) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Assign Libraries") },
        text = {
            if (libraries.isEmpty()) {
                Text(
                    text = "No libraries available.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    libraries.forEach { lib ->
                        val checked = lib.id in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedIds = if (checked) selectedIds - lib.id else selectedIds + lib.id
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedIds = if (isChecked) selectedIds + lib.id else selectedIds - lib.id
                                },
                            )
                            Text(
                                text = if (lib.isSecret) "${lib.name} (Secret)" else lib.name,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val toAdd = selectedIds - initialSelectedIds
                    val toRemove = initialSelectedIds - selectedIds
                    onSave(toAdd, toRemove)
                },
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun MangaBackdropPickerDialog(
    hasCustomBackdrop: Boolean,
    onPickImage: () -> Unit,
    onResetDefault: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Background Image") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Choose any image from your device to use as the full-screen translucent background for this title.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onPickImage) {
                Text("Choose Image")
            }
        },
        dismissButton = {
            Row {
                if (hasCustomBackdrop) {
                    TextButton(onClick = onResetDefault) {
                        Text("Reset to Cover")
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
private fun MangaManualStatusDialog(
    websiteStatus: Int,
    currentOverride: Int?,
    onDismiss: () -> Unit,
    onSelect: (Int?) -> Unit,
) {
    val options: List<Pair<Int?, String>> = listOf(
        null to "Website (${statusLabel(websiteStatus)})",
        SManga.ONGOING to "Ongoing",
        SManga.COMPLETED to "Completed",
        SManga.ON_HIATUS to "On Hiatus",
        SManga.CANCELLED to "Cancelled",
        SManga.PUBLISHING_FINISHED to "Publishing Finished",
        SManga.LICENSED to "Licensed",
        SManga.UNKNOWN to "Unknown",
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set Status") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { (statusCode, title) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(statusCode) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = currentOverride == statusCode,
                            onClick = { onSelect(statusCode) },
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}
