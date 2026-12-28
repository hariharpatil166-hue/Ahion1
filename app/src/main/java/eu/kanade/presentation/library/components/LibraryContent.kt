package eu.kanade.presentation.library.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.core.preference.PreferenceMutableState
import eu.kanade.tachiyomi.ui.library.LibraryItem
import eu.kanade.tachiyomi.ui.theme.CinematicUiStore
import eu.kanade.tachiyomi.ui.theme.GenreColorPalette
import eu.kanade.tachiyomi.ui.theme.LibraryPresetCanvasDecoration
import eu.kanade.tachiyomi.ui.theme.LibraryPresetTabPosition
import eu.kanade.tachiyomi.ui.theme.LibraryUiPreset
import eu.kanade.tachiyomi.ui.theme.LibraryUiPresetStore
import eu.kanade.tachiyomi.ui.theme.LibraryUiPresetTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.presentation.core.components.material.PullRefresh
import kotlin.time.Duration.Companion.seconds

@Composable
fun LibraryContent(
    categories: List<Category>,
    searchQuery: String?,
    selection: Set<Long>,
    contentPadding: PaddingValues,
    currentPage: Int,
    hasActiveFilters: Boolean,
    isQueryRunning: Boolean,
    showPageTabs: Boolean,
    onChangeCurrentPage: (Int) -> Unit,
    onClickManga: (Long) -> Unit,
    onContinueReadingClicked: ((LibraryManga) -> Unit)?,
    onToggleSelection: (Category, LibraryManga) -> Unit,
    onToggleRangeSelection: (Category, LibraryManga) -> Unit,
    onRefresh: suspend () -> Boolean,
    onGlobalSearchClicked: () -> Unit,
    getItemCountForCategory: (Category) -> Int?,
    getDisplayMode: (Int) -> PreferenceMutableState<LibraryDisplayMode>,
    getColumnsForOrientation: (Boolean) -> PreferenceMutableState<Int>,
    getItemsForCategory: (Category) -> List<LibraryItem>,
    titleMaxLines: Int = 2,
    showUrlInList: Boolean = false,
    paging: LibraryPaging? = null,
    onSelectCinematicHub: (() -> Unit)? = null,
    presetLibraryPreferences: LibraryPreferences? = null,
    externalPagerState: PagerState? = null,
    hideCategoryTabs: Boolean = false,
) {
    val context = LocalContext.current
    remember(context) { LibraryUiPresetStore.ensureLoaded(context) }

    val globalPreset by LibraryUiPresetStore.globalPreset.collectAsState()
    val categoryPresets by LibraryUiPresetStore.categoryPresets.collectAsState()
    val showQuickBar by LibraryUiPresetStore.showQuickBar.collectAsState()
    val syncLayout by LibraryUiPresetStore.syncLayoutOnSelect.collectAsState()

    val isAppDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val internalPagerState = rememberPagerState(currentPage) { categories.size }
    val pagerState = externalPagerState ?: internalPagerState
    val scope = rememberCoroutineScope()
    var isRefreshing by remember(pagerState.currentPage) { mutableStateOf(false) }
    var showPresetDialog by remember { mutableStateOf(false) }

    val activeCategory = categories.getOrNull(pagerState.currentPage.coerceAtLeast(0))
    val hasCategoryOverride = activeCategory?.id?.let { categoryPresets.containsKey(it) } == true
    val activePreset = remember(activeCategory?.id, globalPreset, categoryPresets) {
        LibraryUiPresetStore.resolveForCategory(
            categoryId = activeCategory?.id,
            global = globalPreset,
            overrides = categoryPresets,
        )
    }
    val spec = activePreset.spec

    val colorAnimSpec = if (spec.disableAnimations) snap<Color>() else tween<Color>(durationMillis = 240)
    val classicTop = if (isAppDark) Color(0xFF0E1320) else MaterialTheme.colorScheme.background
    val classicBottom = if (isAppDark) GenreColorPalette.ObsidianBackground else MaterialTheme.colorScheme.background

    val canvasTop by animateColorAsState(
        targetValue = if (activePreset == LibraryUiPreset.CLASSIC) classicTop else spec.canvasTop,
        animationSpec = colorAnimSpec,
        label = "libraryCanvasTop",
    )
    val canvasBottom by animateColorAsState(
        targetValue = if (activePreset == LibraryUiPreset.CLASSIC) classicBottom else spec.canvasBottom,
        animationSpec = colorAnimSpec,
        label = "libraryCanvasBottom",
    )

    val canvasBrush = if (activePreset == LibraryUiPreset.CLASSIC && isAppDark) {
        Brush.verticalGradient(
            0f to canvasTop,
            0.28f to canvasBottom,
            1f to canvasBottom,
        )
    } else {
        Brush.verticalGradient(
            0f to canvasTop,
            1f to canvasBottom,
        )
    }

    val tabsVisible = !hideCategoryTabs &&
        showPageTabs &&
        categories.isNotEmpty() &&
        (categories.size > 1 || !categories.first().isSystemCategory)

    if (categories.isNotEmpty()) {
        LaunchedEffect(categories.size) {
            if (categories.size <= pagerState.currentPage) {
                pagerState.scrollToPage(categories.size - 1)
            }
        }
    }

    val handleQuickPresetSelect: (LibraryUiPreset) -> Unit = { chosen ->
        if (hasCategoryOverride && activeCategory != null && !chosen.isFullHub) {
            LibraryUiPresetStore.setCategoryPreset(context, activeCategory.id, chosen)
        } else {
            LibraryUiPresetStore.setGlobalPreset(context, chosen)
            if (chosen.isFullHub) {
                CinematicUiStore.setCinematicHubEnabled(context, true)
                onSelectCinematicHub?.invoke()
            } else {
                CinematicUiStore.setCinematicHubEnabled(context, false)
                if (syncLayout && presetLibraryPreferences != null) {
                    LibraryUiPresetStore.applyRecommendedLayout(chosen, presetLibraryPreferences)
                }
            }
        }
    }

    LibraryUiPresetTheme(preset = activePreset) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(canvasBrush),
        ) {
            LibraryPresetCanvasDecoration(
                preset = activePreset,
                modifier = Modifier.fillMaxSize(),
            )

            val dockBlock: @Composable () -> Unit = {
                if (tabsVisible) {
                    val tabSurfaceColor = if (activePreset == LibraryUiPreset.CLASSIC) {
                        if (isAppDark) Color(0xCC141823) else MaterialTheme.colorScheme.surface
                    } else {
                        spec.tabSurface
                    }
                    val tabBorderColor = if (activePreset == LibraryUiPreset.CLASSIC) {
                        if (isAppDark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    } else {
                        spec.tabBorder
                    }
                    Surface(
                        shape = RoundedCornerShape(spec.tabCornerDp.dp),
                        color = tabSurfaceColor,
                        border = BorderStroke(spec.tabBorderWidthDp.dp, tabBorderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = spec.tabHorizontalPaddingDp.dp,
                                vertical = spec.tabVerticalPaddingDp.dp,
                            ),
                    ) {
                        LibraryTabs(
                            categories = categories,
                            pagerState = pagerState,
                            getItemCountForCategory = getItemCountForCategory,
                            onTabItemClick = {
                                scope.launch {
                                    if (spec.disableAnimations) {
                                        pagerState.scrollToPage(it)
                                    } else {
                                        pagerState.animateScrollToPage(it)
                                    }
                                }
                            },
                        )
                    }
                }

                if (showQuickBar && selection.isEmpty()) {
                    LibraryPresetQuickBar(
                        activePreset = activePreset,
                        hasCategoryOverride = hasCategoryOverride,
                        allowCinematicHub = onSelectCinematicHub != null,
                        onSelectPreset = handleQuickPresetSelect,
                        onOpenPicker = { showPresetDialog = true },
                    )
                }

                if (spec.showHairlineDivider && (tabsVisible || (showQuickBar && selection.isEmpty()))) {
                    HorizontalDivider(
                        color = spec.tabBorder.copy(alpha = 0.55f),
                        thickness = 1.dp,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = contentPadding.calculateTopPadding(),
                        start = contentPadding.calculateStartPadding(LocalLayoutDirection.current),
                        end = contentPadding.calculateEndPadding(LocalLayoutDirection.current),
                    ),
            ) {
                if (spec.tabPosition == LibraryPresetTabPosition.TOP) {
                    dockBlock()
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    PullRefresh(
                        refreshing = isRefreshing,
                        enabled = selection.isEmpty(),
                        onRefresh = {
                            scope.launch {
                                if (!onRefresh()) return@launch
                                isRefreshing = true
                                delay(1.seconds)
                                isRefreshing = false
                            }
                        },
                    ) {
                        LibraryPager(
                            state = pagerState,
                            contentPadding = if (spec.tabPosition == LibraryPresetTabPosition.BOTTOM) {
                                PaddingValues(bottom = 0.dp)
                            } else {
                                PaddingValues(bottom = contentPadding.calculateBottomPadding())
                            },
                            hasActiveFilters = hasActiveFilters,
                            selection = selection,
                            searchQuery = searchQuery,
                            onGlobalSearchClicked = onGlobalSearchClicked,
                            getCategoryForPage = { page -> categories[page] },
                            getDisplayMode = getDisplayMode,
                            getColumnsForOrientation = getColumnsForOrientation,
                            getItemsForCategory = getItemsForCategory,
                            onClickManga = { category, manga ->
                                if (selection.isNotEmpty()) {
                                    onToggleSelection(category, manga)
                                } else {
                                    onClickManga(manga.manga.id)
                                }
                            },
                            onLongClickManga = onToggleRangeSelection,
                            onClickContinueReading = onContinueReadingClicked,
                            titleMaxLines = spec.overrideTitleMaxLines ?: titleMaxLines,
                            showUrlInList = spec.overrideShowUrlInList ?: showUrlInList,
                            paging = paging,
                        )
                    }
                }

                if (isQueryRunning && selection.isEmpty()) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (spec.tabPosition == LibraryPresetTabPosition.BOTTOM) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = contentPadding.calculateBottomPadding()),
                    ) {
                        dockBlock()
                    }
                }

                LaunchedEffect(pagerState.currentPage) {
                    onChangeCurrentPage(pagerState.currentPage)
                }
            }
        }
    }

    if (showPresetDialog) {
        LibraryPresetPickerDialog(
            onDismissRequest = { showPresetDialog = false },
            libraryPreferences = presetLibraryPreferences,
            activeCategory = activeCategory,
            allowCinematicHub = onSelectCinematicHub != null,
            onSelectCinematicHub = onSelectCinematicHub,
        )
    }
}
