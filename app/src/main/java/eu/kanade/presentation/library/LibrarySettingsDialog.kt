@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.presentation.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.ui.library.statusLabel
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import android.content.res.Configuration
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.TabbedDialog
import eu.kanade.presentation.components.TabbedDialogPaddings
import eu.kanade.presentation.components.toTabTitles
import eu.kanade.presentation.library.components.LibraryPresetSettingsSection
import eu.kanade.presentation.library.components.CategoryBackgroundPickerDialog
import eu.kanade.presentation.library.components.LibraryQuickEffectsSection
import eu.kanade.presentation.library.components.LibraryRadialPrefs
import eu.kanade.presentation.manga.components.RecommendationPrefs
import eu.kanade.presentation.manga.components.OfflineCacheViewerDialog
import eu.kanade.presentation.manga.components.RecommendationSettingsDialog
import eu.kanade.tachiyomi.data.cache.ChapterCountCache
import eu.kanade.tachiyomi.ui.theme.LibraryUiPresetStore
import tachiyomi.domain.library.model.LibraryManga
import eu.kanade.tachiyomi.ui.library.LibrarySettingsViewModel
import eu.kanade.tachiyomi.util.system.isReleaseBuildType
import kotlinx.coroutines.delay
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Refresh
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibrarySort
import tachiyomi.domain.library.model.sort
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.components.BaseSortItem
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.components.HeadingItem
import tachiyomi.presentation.core.components.SettingsChipRow
import tachiyomi.presentation.core.components.SliderItem
import tachiyomi.presentation.core.components.SortItem
import tachiyomi.presentation.core.components.TriStateItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

@Composable
fun LibrarySettingsDialog(
    onDismissRequest: () -> Unit,
    viewModel: LibrarySettingsViewModel,
    category: Category?,
    allCategories: List<Category> = emptyList(),
    crossLibraryCategoryId: Long? = null,
    statusFilter: Int? = null,
    sortByRank: Boolean = false,
    rankedOnly: Boolean = false,
    onSelectCrossLibraryCategory: ((Long?) -> Unit)? = null,
    onSelectStatusFilter: ((Int?) -> Unit)? = null,
    onToggleSortByRank: (() -> Unit)? = null,
    onToggleRankedOnly: (() -> Unit)? = null,
    onSelectCinematicHub: (() -> Unit)? = null,
    activeLibraryId: Int = 1,
    activeLibraryName: String = "Library",
    cinematicHubEnabled: Boolean? = null,
    genreBlendEnabled: Boolean? = null,
    onToggleCinematicHub: (() -> Unit)? = null,
    onToggleGenreBlend: (() -> Unit)? = null,
    onOpenNavBarStyle: (() -> Unit)? = null,
    activeCategoryManga: List<LibraryManga> = emptyList(),
    allLibraryManga: List<LibraryManga> = activeCategoryManga,
    onClickManga: ((Long) -> Unit)? = null,
) {
    TabbedDialog(
        onDismissRequest = onDismissRequest,
        tabTitles = listOf(
            stringResource(MR.strings.action_filter),
            stringResource(MR.strings.action_sort),
            stringResource(MR.strings.action_display),
            "Tags",
            "Extensions",
            "UI & FX",
        ).toTabTitles(),
    ) { page ->
        val sectionTitle = when (page) {
            0 -> "LIBRARY FILTERS"
            1 -> "SORT ORDER"
            2 -> "DISPLAY & BADGES"
            3 -> "TAG FILTERS"
            4 -> "EXTENSION FILTERS"
            else -> "UI PRESETS & EFFECTS"
        }
        val sectionAccent = when (page) {
            0 -> Color(0xFF38BDF8)
            1 -> Color(0xFFF59E0B)
            2 -> Color(0xFFA855F7)
            3 -> Color(0xFFEC4899)
            4 -> Color(0xFF10B981)
            else -> Color(0xFF38BDF8)
        }
        if (page == 3) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                LibrarySheetSectionCard(
                    title = sectionTitle,
                    accent = sectionAccent,
                ) {
                    TagsPage(viewModel = viewModel)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                LibrarySheetSectionCard(
                    title = sectionTitle,
                    accent = sectionAccent,
                ) {
                    when (page) {
                        0 -> FilterPage(
                            category = category,
                            viewModel = viewModel,
                            allLibraryManga = allLibraryManga,
                            onClickManga = onClickManga?.let { cb ->
                                { id ->
                                    onDismissRequest()
                                    cb(id)
                                }
                            },
                            allCategories = allCategories,
                            crossLibraryCategoryId = crossLibraryCategoryId,
                            statusFilter = statusFilter,
                            sortByRank = sortByRank,
                            rankedOnly = rankedOnly,
                            onSelectCrossLibraryCategory = onSelectCrossLibraryCategory,
                            onSelectStatusFilter = onSelectStatusFilter,
                            onToggleSortByRank = onToggleSortByRank,
                            onToggleRankedOnly = onToggleRankedOnly,
                        )
                        1 -> SortPage(
                            category = category,
                            viewModel = viewModel,
                        )
                        2 -> DisplayPage(
                            category = category,
                            viewModel = viewModel,
                            onClickManga = onClickManga?.let { cb ->
                                { id ->
                                    onDismissRequest()
                                    cb(id)
                                }
                            },
                        )
                        3 -> TagsPage(
                            viewModel = viewModel,
                        )
                        4 -> ExtensionsPage(
                            viewModel = viewModel,
                        )
                        5 -> {
                            var showBgPickerFromSettings by remember { mutableStateOf(false) }
                            val globalPresetForBg by LibraryUiPresetStore.globalPreset.collectAsState()
                            val catPresetsForBg by LibraryUiPresetStore.categoryPresets.collectAsState()
                            val presetForBg = remember(category?.id, globalPresetForBg, catPresetsForBg) {
                                LibraryUiPresetStore.resolveForCategory(category?.id, globalPresetForBg, catPresetsForBg)
                            }
                            LibraryPresetSettingsSection(
                                libraryPreferences = viewModel.libraryPreferences,
                                activeCategory = category,
                                allowCinematicHub = onSelectCinematicHub != null,
                                onSelectCinematicHub = {
                                    onSelectCinematicHub?.invoke()
                                    onDismissRequest()
                                },
                                onOpenBackgroundPicker = { showBgPickerFromSettings = true },
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                            LibraryQuickEffectsSection(
                                activeLibraryId = activeLibraryId,
                                activeLibraryName = activeLibraryName,
                                allCategories = allCategories,
                                activeCategory = category,
                                activeCategoryManga = activeCategoryManga,
                                cinematicHubEnabled = cinematicHubEnabled,
                                genreBlendEnabled = genreBlendEnabled,
                                onToggleCinematicHub = onToggleCinematicHub,
                                onToggleGenreBlend = onToggleGenreBlend,
                                onOpenNavBarStyle = onOpenNavBarStyle?.let { open ->
                                    {
                                        onDismissRequest()
                                        open()
                                    }
                                },
                            )
                            if (showBgPickerFromSettings) {
                                CategoryBackgroundPickerDialog(
                                    onDismissRequest = { showBgPickerFromSettings = false },
                                    activeCategory = category,
                                    categoryManga = activeCategoryManga,
                                    activePreset = presetForBg,
                                    genreBlendEnabled = genreBlendEnabled ?: true,
                                )
                            }

                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.FilterPage(
    category: Category? = null,
    viewModel: LibrarySettingsViewModel,
    allLibraryManga: List<LibraryManga> = emptyList(),
    onClickManga: ((Long) -> Unit)? = null,
    allCategories: List<Category> = emptyList(),
    crossLibraryCategoryId: Long? = null,
    statusFilter: Int? = null,
    sortByRank: Boolean = false,
    rankedOnly: Boolean = false,
    onSelectCrossLibraryCategory: ((Long?) -> Unit)? = null,
    onSelectStatusFilter: ((Int?) -> Unit)? = null,
    onToggleSortByRank: (() -> Unit)? = null,
    onToggleRankedOnly: (() -> Unit)? = null,
) {
    val radialContext = LocalContext.current
    LaunchedEffect(Unit) {
        LibraryRadialPrefs.ensureLoaded(radialContext)
    }
    val useRadialCircleUi by LibraryRadialPrefs.useRadialCircleUi.collectAsState()
    val circleScalePercent by LibraryRadialPrefs.circleScalePercent.collectAsState()
    val disabledRadialCategories by LibraryRadialPrefs.disabledCategoryIds.collectAsState()
    val isRadialEnabledForCategory = category == null || category.id !in disabledRadialCategories
    val isDarkDialog = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val switchAccent = if (isDarkDialog) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { LibraryRadialPrefs.setUseRadialCircleUi(radialContext, !useRadialCircleUi) }
            .padding(horizontal = TabbedDialogPaddings.Horizontal, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = "Circular Manga UI",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = if (useRadialCircleUi) "Showing circular manga hero above grid" else "Off (using normal grid)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = useRadialCircleUi,
            onCheckedChange = { LibraryRadialPrefs.setUseRadialCircleUi(radialContext, it) },
            colors = SwitchDefaults.colors(
                checkedThumbColor = if (isDarkDialog) Color(0xFF0D1017) else MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = switchAccent,
            ),
        )
    }

    if (useRadialCircleUi && category != null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    LibraryRadialPrefs.setCategoryRadialEnabled(
                        radialContext,
                        category.id,
                        !isRadialEnabledForCategory,
                    )
                }
                .padding(horizontal = TabbedDialogPaddings.Horizontal, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = "Circle in ${category.name}",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isRadialEnabledForCategory) "Enabled for this category" else "Off for this category",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = isRadialEnabledForCategory,
                onCheckedChange = {
                    LibraryRadialPrefs.setCategoryRadialEnabled(radialContext, category.id, it)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = if (isDarkDialog) Color(0xFF0D1017) else MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = switchAccent,
                ),
            )
        }
    }

    if (useRadialCircleUi) {
        SliderItem(
            value = circleScalePercent,
            valueRange = LibraryRadialPrefs.MIN_SCALE_PERCENT..LibraryRadialPrefs.MAX_SCALE_PERCENT,
            label = "Circle Size",
            valueString = "$circleScalePercent%",
            onChange = { LibraryRadialPrefs.setCircleScalePercent(radialContext, it) },
            pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    }

    val filterDownloaded by viewModel.libraryPreferences.filterDownloaded.collectAsState()
    val downloadedOnly by viewModel.preferences.downloadedOnly.collectAsState()
    val autoUpdateMangaRestrictions by viewModel.libraryPreferences.autoUpdateMangaRestrictions.collectAsState()

    TriStateItem(
        label = stringResource(MR.strings.label_downloaded),
        state = if (downloadedOnly) {
            TriState.ENABLED_IS
        } else {
            filterDownloaded
        },
        enabled = !downloadedOnly,
        onClick = { viewModel.toggleFilter(LibraryPreferences::filterDownloaded) },
    )
    val filterUnread by viewModel.libraryPreferences.filterUnread.collectAsState()
    TriStateItem(
        label = stringResource(MR.strings.action_filter_unread),
        state = filterUnread,
        onClick = { viewModel.toggleFilter(LibraryPreferences::filterUnread) },
    )
    val filterStarted by viewModel.libraryPreferences.filterStarted.collectAsState()
    TriStateItem(
        label = stringResource(MR.strings.label_started),
        state = filterStarted,
        onClick = { viewModel.toggleFilter(LibraryPreferences::filterStarted) },
    )
    val filterBookmarked by viewModel.libraryPreferences.filterBookmarked.collectAsState()
    TriStateItem(
        label = stringResource(MR.strings.action_filter_bookmarked),
        state = filterBookmarked,
        onClick = { viewModel.toggleFilter(LibraryPreferences::filterBookmarked) },
    )
    val filterCompleted by viewModel.libraryPreferences.filterCompleted.collectAsState()
    TriStateItem(
        label = stringResource(MR.strings.completed),
        state = filterCompleted,
        onClick = { viewModel.toggleFilter(LibraryPreferences::filterCompleted) },
    )
    val filterNovel by viewModel.libraryPreferences.filterNovel().collectAsState()
    TriStateItem(
        label = "Novel",
        state = filterNovel,
        onClick = { viewModel.toggleFilter(LibraryPreferences::filterNovel) },
    )

    LaunchedEffect(Unit) {
        ChapterCountCache.ensureLoaded(radialContext)
    }
    val filterChapterCount by viewModel.libraryPreferences.filterChapterCount().collectAsState()
    val chapterCountThreshold by viewModel.libraryPreferences.filterChapterCountThreshold.collectAsState()
    val chapterCacheEntries by ChapterCountCache.entries.collectAsState()
    val chapterCacheFetching by ChapterCountCache.isFetchingOnline.collectAsState()
    val chapterCacheProgress by ChapterCountCache.fetchProgressText.collectAsState()
    var thresholdText by remember { mutableStateOf(chapterCountThreshold.toString()) }
    LaunchedEffect(chapterCountThreshold) {
        if (thresholdText.toIntOrNull() != chapterCountThreshold) {
            thresholdText = chapterCountThreshold.toString()
        }
    }
    var showOfflineCacheDialog by remember { mutableStateOf(false) }
    var offlineCacheInitialTab by remember { mutableStateOf(0) }

    TriStateItem(
        label = when (filterChapterCount) {
            TriState.ENABLED_IS -> "Chapters ≥ $chapterCountThreshold"
            TriState.ENABLED_NOT -> "Chapters < $chapterCountThreshold"
            else -> "Chapter count"
        },
        state = filterChapterCount,
        onClick = { viewModel.toggleFilter(LibraryPreferences::filterChapterCount) },
    )
    if (filterChapterCount != TriState.DISABLED) {
        OutlinedTextField(
            value = thresholdText,
            onValueChange = { value ->
                thresholdText = value
                value.toIntOrNull()?.takeIf { it >= 0 }?.let {
                    viewModel.libraryPreferences.filterChapterCountThreshold.set(it)
                }
            },
            label = { Text("Threshold") },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = TabbedDialogPaddings.Horizontal, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = false,
            onClick = {
                offlineCacheInitialTab = 0
                showOfflineCacheDialog = true
            },
            label = {
                Text("Non-Lib Cache")
            },
        )
        FilterChip(
            selected = false,
            onClick = {
                offlineCacheInitialTab = 1
                showOfflineCacheDialog = true
            },
            label = {
                Text("Chapters (${chapterCacheEntries.size})")
            },
        )
        Text(
            text = if (chapterCacheFetching && chapterCacheProgress.isNotBlank()) {
                chapterCacheProgress
            } else {
                "7-day weekly • 1/s"
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (chapterCacheFetching) switchAccent else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    if (showOfflineCacheDialog) {
        OfflineCacheViewerDialog(
            libraryManga = allLibraryManga,
            onClickManga = onClickManga,
            initialTab = offlineCacheInitialTab,
            onDismissRequest = { showOfflineCacheDialog = false },
        )
    }

    // TODO: re-enable when custom intervals are ready for stable
    if ((!isReleaseBuildType) && LibraryPreferences.MANGA_OUTSIDE_RELEASE_PERIOD in autoUpdateMangaRestrictions) {
        val filterIntervalCustom by viewModel.libraryPreferences.filterIntervalCustom().collectAsState()
        TriStateItem(
            label = stringResource(MR.strings.action_filter_interval_custom),
            state = filterIntervalCustom,
            onClick = { viewModel.toggleFilter(LibraryPreferences::filterIntervalCustom) },
        )
    }

    val trackers by viewModel.trackersFlow.collectAsState()
    when (trackers.size) {
        0 -> {
            // No trackers
        }
        1 -> {
            val service = trackers[0]
            val filterTracker by viewModel.libraryPreferences.filterTracking(service.id.toInt()).collectAsState()
            TriStateItem(
                label = stringResource(MR.strings.action_filter_tracked),
                state = filterTracker,
                onClick = { viewModel.toggleTracker(service.id.toInt()) },
            )
        }
        else -> {
            HeadingItem(MR.strings.action_filter_tracked)
            trackers.map { service ->
                val filterTracker by viewModel.libraryPreferences.filterTracking(service.id.toInt()).collectAsState()
                TriStateItem(
                    label = service.name,
                    state = filterTracker,
                    onClick = { viewModel.toggleTracker(service.id.toInt()) },
                )
            }
        }
    }

    // Search options section
    HeadingItem("Search Options")
    CheckboxItem(
        label = "Search chapter names",
        pref = viewModel.libraryPreferences.searchChapterNames,
    )
    CheckboxItem(
        label = "Search novel descriptions and tags",
        pref = viewModel.libraryPreferences.searchChapterContent,
    )
    CheckboxItem(
        label = "Search alternative titles",
        pref = viewModel.libraryPreferences.searchAlternativeTitles,
    )
    CheckboxItem(
        label = "Search by URL",
        pref = viewModel.libraryPreferences.searchByUrl,
    )
    CheckboxItem(
        label = "Use regex search",
        pref = viewModel.libraryPreferences.useRegexSearch,
    )

    if (onSelectCrossLibraryCategory != null || onSelectStatusFilter != null || onToggleSortByRank != null || onToggleRankedOnly != null) {
        var showCrossCatDialog by remember { mutableStateOf(false) }
        var showStatusDialog by remember { mutableStateOf(false) }
        val activeCrossCatName = crossLibraryCategoryId?.let { id ->
            allCategories.firstOrNull { it.id == id }?.let { if (it.isSystemCategory) "Default" else it.name }
        }

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )

        if (onSelectCrossLibraryCategory != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showCrossCatDialog = true }
                    .padding(horizontal = TabbedDialogPaddings.Horizontal, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Category Across All Libraries",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = activeCrossCatName ?: "Off (Active library only)",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (activeCrossCatName != null) Color(0xFF38BDF8) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (onSelectStatusFilter != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showStatusDialog = true }
                    .padding(horizontal = TabbedDialogPaddings.Horizontal, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Filter by Status",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = statusFilter?.let { statusLabel(it) } ?: "All Statuses",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (statusFilter != null) Color(0xFF38BDF8) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (onToggleSortByRank != null) {
            TriStateItem(
                label = "Sort by Rank",
                state = if (sortByRank) TriState.ENABLED_IS else TriState.DISABLED,
                onClick = { onToggleSortByRank() },
            )
        }

        if (onToggleRankedOnly != null) {
            TriStateItem(
                label = "Ranked Only",
                state = if (rankedOnly) TriState.ENABLED_IS else TriState.DISABLED,
                onClick = { onToggleRankedOnly() },
            )
        }

        if (showCrossCatDialog && onSelectCrossLibraryCategory != null) {
            AlertDialog(
                onDismissRequest = { showCrossCatDialog = false },
                title = { Text("Category Across All Libraries") },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectCrossLibraryCategory(null)
                                    showCrossCatDialog = false
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = crossLibraryCategoryId == null, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Off (Active library only)")
                        }
                        allCategories.forEach { cat ->
                            val label = if (cat.isSystemCategory) "Default" else cat.name
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectCrossLibraryCategory(cat.id)
                                        showCrossCatDialog = false
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = crossLibraryCategoryId == cat.id, onClick = null)
                                Spacer(Modifier.width(8.dp))
                                Text(label)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showCrossCatDialog = false }) { Text("Close") }
                },
            )
        }

        if (showStatusDialog && onSelectStatusFilter != null) {
            val statusOptions = listOf(
                null to "All Statuses",
                SManga.ONGOING to "Ongoing",
                SManga.COMPLETED to "Completed",
                SManga.ON_HIATUS to "On Hiatus",
                SManga.CANCELLED to "Cancelled",
                SManga.PUBLISHING_FINISHED to "Publishing Finished",
                SManga.LICENSED to "Licensed",
                SManga.UNKNOWN to "Unknown",
            )
            AlertDialog(
                onDismissRequest = { showStatusDialog = false },
                title = { Text("Filter by Status") },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        statusOptions.forEach { (code, label) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectStatusFilter(code)
                                        showStatusDialog = false
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = statusFilter == code, onClick = null)
                                Spacer(Modifier.width(8.dp))
                                Text(label)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showStatusDialog = false }) { Text("Close") }
                },
            )
        }
    }
}

@Composable
private fun ColumnScope.SortPage(
    category: Category?,
    viewModel: LibrarySettingsViewModel,
) {
    val trackers by viewModel.trackersFlow.collectAsState()
    val sortingMode = category.sort.type
    val sortDescending = !category.sort.isAscending

    val options = remember(trackers.isEmpty()) {
        val trackerMeanPair = if (trackers.isNotEmpty()) {
            MR.strings.action_sort_tracker_score to LibrarySort.Type.TrackerMean
        } else {
            null
        }
        listOfNotNull(
            MR.strings.action_sort_alpha to LibrarySort.Type.Alphabetical,
            MR.strings.action_sort_total to LibrarySort.Type.TotalChapters,
            MR.strings.downloaded_chapters to LibrarySort.Type.DownloadedChapters,
            MR.strings.action_sort_last_read to LibrarySort.Type.LastRead,
            MR.strings.action_sort_last_manga_update to LibrarySort.Type.LastUpdate,
            MR.strings.action_sort_unread_count to LibrarySort.Type.UnreadCount,
            MR.strings.action_sort_latest_chapter to LibrarySort.Type.LatestChapter,
            MR.strings.action_sort_chapter_fetch_date to LibrarySort.Type.ChapterFetchDate,
            MR.strings.action_sort_date_added to LibrarySort.Type.DateAdded,
            TDMR.strings.action_sort_source_name to LibrarySort.Type.SourceName,
            trackerMeanPair,
            MR.strings.action_sort_random to LibrarySort.Type.Random,
        )
    }

    options.map { (titleRes, mode) ->
        if (mode == LibrarySort.Type.Random) {
            BaseSortItem(
                label = stringResource(titleRes),
                icon = MaterialSymbols.Rounded.Refresh
                    .takeIf { sortingMode == LibrarySort.Type.Random },
                onClick = {
                    viewModel.setSort(category, mode, LibrarySort.Direction.Ascending)
                },
            )
            return@map
        }
        SortItem(
            label = stringResource(titleRes),
            sortDescending = sortDescending.takeIf { sortingMode == mode },
            onClick = {
                val isTogglingDirection = sortingMode == mode
                val direction = when {
                    isTogglingDirection -> if (sortDescending) {
                        LibrarySort.Direction.Ascending
                    } else {
                        LibrarySort.Direction.Descending
                    }
                    else -> if (sortDescending) {
                        LibrarySort.Direction.Descending
                    } else {
                        LibrarySort.Direction.Ascending
                    }
                }
                viewModel.setSort(category, mode, direction)
            },
        )
    }
}

private val displayModes = listOf(
    MR.strings.action_display_grid to LibraryDisplayMode.CompactGrid,
    MR.strings.action_display_comfortable_grid to LibraryDisplayMode.ComfortableGrid,
    MR.strings.action_display_cover_only_grid to LibraryDisplayMode.CoverOnlyGrid,
    MR.strings.action_display_list to LibraryDisplayMode.List,
)

@Composable
private fun ColumnScope.DisplayPage(
    category: Category?,
    viewModel: LibrarySettingsViewModel,
    onClickManga: ((Long) -> Unit)? = null,
) {
    val displayMode by viewModel.libraryPreferences.displayMode.collectAsState()
    SettingsChipRow(MR.strings.action_display_mode) {
        displayModes.map { (titleRes, mode) ->
            FilterChip(
                selected = displayMode == mode,
                onClick = { viewModel.setDisplayMode(mode) },
                label = { Text(stringResource(titleRes)) },
            )
        }
    }

    if (displayMode != LibraryDisplayMode.List) {
        val configuration = LocalConfiguration.current
        val columnPreference = remember {
            if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                viewModel.libraryPreferences.landscapeColumns
            } else {
                viewModel.libraryPreferences.portraitColumns
            }
        }

        val columns by columnPreference.collectAsState()
        SliderItem(
            value = columns,
            valueRange = 0..15,
            label = stringResource(MR.strings.pref_library_columns),
            valueString = if (columns > 0) {
                columns.toString()
            } else {
                stringResource(MR.strings.label_auto)
            },
            onChange = columnPreference::set,
            pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )


    }

    HeadingItem(MR.strings.overlay_header)
    CheckboxItem(
        label = stringResource(MR.strings.action_display_download_badge),
        pref = viewModel.libraryPreferences.downloadBadge,
    )
    CheckboxItem(
        label = stringResource(MR.strings.action_display_unread_badge),
        pref = viewModel.libraryPreferences.unreadBadge,
    )
    CheckboxItem(
        label = stringResource(MR.strings.action_display_local_badge),
        pref = viewModel.libraryPreferences.localBadge,
    )
    CheckboxItem(
        label = stringResource(MR.strings.action_display_language_badge),
        pref = viewModel.libraryPreferences.languageBadge,
    )
    CheckboxItem(
        label = stringResource(MR.strings.action_display_show_continue_reading_button),
        pref = viewModel.libraryPreferences.showContinueReadingButton,
    )
    CheckboxItem(
        label = "Show URL in list view",
        pref = viewModel.libraryPreferences.showUrlInList,
    )

    val titleMaxLines by viewModel.libraryPreferences.titleMaxLines.collectAsState()
    SliderItem(
        value = titleMaxLines,
        valueRange = 1..15,
        label = "Title Max Lines",
        valueString = titleMaxLines.toString(),
        onChange = viewModel.libraryPreferences.titleMaxLines::set,
        pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    )

    HeadingItem(MR.strings.tabs_header)
    CheckboxItem(
        label = stringResource(MR.strings.action_display_show_tabs),
        pref = viewModel.libraryPreferences.categoryTabs,
    )
    CheckboxItem(
        label = stringResource(MR.strings.action_display_show_number_of_items),
        pref = viewModel.libraryPreferences.categoryNumberOfItems,
    )

    val recContext = LocalContext.current
    LaunchedEffect(Unit) {
        RecommendationPrefs.ensureLoaded(recContext)
    }
    val libraryRecsEnabled by RecommendationPrefs.libraryRecommendationsEnabled.collectAsState()
    val hideNsfwRecs by RecommendationPrefs.hideNsfwRecommendations.collectAsState()
    val disabledRecCategories by RecommendationPrefs.disabledCategoryIds.collectAsState()
    val isCurrentCategoryEnabled = category == null || category.id !in disabledRecCategories

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TabbedDialogPaddings.Horizontal, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = libraryRecsEnabled,
            onClick = { RecommendationPrefs.setLibraryRecommendationsEnabled(recContext, !libraryRecsEnabled) },
            label = { Text(if (libraryRecsEnabled) "Recommendations: ON" else "Recommendations: OFF") },
        )
        if (category != null && libraryRecsEnabled) {
            FilterChip(
                selected = isCurrentCategoryEnabled,
                onClick = {
                    RecommendationPrefs.setCategoryRecommendationsEnabled(
                        recContext,
                        category.id,
                        !isCurrentCategoryEnabled,
                    )
                },
                label = {
                    Text(
                        text = if (isCurrentCategoryEnabled) "Show in ${category.name}" else "Hidden in ${category.name}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TabbedDialogPaddings.Horizontal, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        var showRecSourcesDialog by remember { mutableStateOf(false) }
        FilterChip(
            selected = hideNsfwRecs,
            onClick = { RecommendationPrefs.setHideNsfwRecommendations(recContext, !hideNsfwRecs) },
            label = { Text(if (hideNsfwRecs) "18+ Filter: ON (SFW)" else "18+ Filter: OFF") },
        )
        FilterChip(
            selected = false,
            onClick = { showRecSourcesDialog = true },
            label = { Text("Rec Sources") },
        )
        if (showRecSourcesDialog) {
            RecommendationSettingsDialog(
                activeCategory = category,
                onClickManga = onClickManga,
                onDismissRequest = { showRecSourcesDialog = false },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.TagsPage(
    viewModel: LibrarySettingsViewModel,
) {
    val tags by viewModel.tagsFlow.collectAsState()
    val includedTags by viewModel.libraryPreferences.includedTags.collectAsState()
    val excludedTags by viewModel.libraryPreferences.excludedTags.collectAsState()
    val filterNoTags by viewModel.libraryPreferences.filterNoTags().collectAsState()
    val noTagsCount by viewModel.noTagsCountFlow.collectAsState()
    val isLoading by viewModel.tagsLoading.collectAsState()

    // Tag options
    val tagIncludeModeAnd by viewModel.libraryPreferences.tagIncludeMode.collectAsState()
    val tagExcludeModeAnd by viewModel.libraryPreferences.tagExcludeMode.collectAsState()
    val tagSortByName by viewModel.libraryPreferences.tagSortByName.collectAsState()
    val tagSortAscending by viewModel.libraryPreferences.tagSortAscending.collectAsState()
    val tagCaseSensitive by viewModel.libraryPreferences.tagCaseSensitive.collectAsState()

    // Tag search state
    val tagSearchQuery by viewModel.tagSearchQuery.collectAsState()
    val committedTagQuery by viewModel.committedTagQuery.collectAsState()

    // Options expanded state
    val optionsExpanded by viewModel.tagOptionsExpanded.collectAsState()
    var showRefreshCompleted by remember { mutableStateOf(false) }
    var wasLoading by remember { mutableStateOf(false) }

    // Load data when first entering this page (only if empty)
    LaunchedEffect(Unit) {
        if (tags.isEmpty()) {
            viewModel.refreshTags()
        }
    }

    LaunchedEffect(isLoading) {
        if (isLoading) {
            wasLoading = true
            showRefreshCompleted = false
        } else if (wasLoading) {
            wasLoading = false
            showRefreshCompleted = true
            delay(900)
            showRefreshCompleted = false
        }
    }

    // Header row with refresh and options toggle
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = { viewModel.toggleTagOptions() }) {
            Icon(
                imageVector = if (optionsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (optionsExpanded) "Collapse options" else "Expand options",
            )
            Spacer(Modifier.width(4.dp))
            Text("Options")
        }
        TextButton(
            onClick = { viewModel.refreshTags(forceRefresh = true) },
            enabled = !isLoading,
        ) {
            Crossfade(
                targetState = when {
                    isLoading -> "loading"
                    showRefreshCompleted -> "done"
                    else -> "idle"
                },
            ) { state ->
                when (state) {
                    "loading" -> CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    "done" -> Icon(Icons.Default.Done, contentDescription = "Refreshed")
                    else -> Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
            }
            Spacer(Modifier.width(4.dp))
            Text(if (showRefreshCompleted) "Refreshed" else "Refresh")
        }
    }

    // Collapsible options section
    if (optionsExpanded) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = TabbedDialogPaddings.Horizontal, vertical = 4.dp),
        ) {
            // Include mode toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Include tags mode:", style = MaterialTheme.typography.bodyMedium)
                Row {
                    FilterChip(
                        selected = !tagIncludeModeAnd,
                        onClick = { viewModel.libraryPreferences.tagIncludeMode.set(false) },
                        label = { Text("OR") },
                    )
                    Spacer(Modifier.width(8.dp))
                    FilterChip(
                        selected = tagIncludeModeAnd,
                        onClick = { viewModel.libraryPreferences.tagIncludeMode.set(true) },
                        label = { Text("AND") },
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Exclude mode toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Exclude tags mode:", style = MaterialTheme.typography.bodyMedium)
                Row {
                    FilterChip(
                        selected = !tagExcludeModeAnd,
                        onClick = { viewModel.libraryPreferences.tagExcludeMode.set(false) },
                        label = { Text("OR") },
                    )
                    Spacer(Modifier.width(8.dp))
                    FilterChip(
                        selected = tagExcludeModeAnd,
                        onClick = { viewModel.libraryPreferences.tagExcludeMode.set(true) },
                        label = { Text("AND") },
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Sort options
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Sort by:", style = MaterialTheme.typography.bodyMedium)
                Row {
                    FilterChip(
                        selected = !tagSortByName,
                        onClick = { viewModel.libraryPreferences.tagSortByName.set(false) },
                        label = { Text("Count") },
                    )
                    Spacer(Modifier.width(8.dp))
                    FilterChip(
                        selected = tagSortByName,
                        onClick = { viewModel.libraryPreferences.tagSortByName.set(true) },
                        label = { Text("Name") },
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Sort direction
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Sort order:", style = MaterialTheme.typography.bodyMedium)
                Row {
                    FilterChip(
                        selected = !tagSortAscending,
                        onClick = { viewModel.libraryPreferences.tagSortAscending.set(false) },
                        label = { Text("Desc") },
                    )
                    Spacer(Modifier.width(8.dp))
                    FilterChip(
                        selected = tagSortAscending,
                        onClick = { viewModel.libraryPreferences.tagSortAscending.set(true) },
                        label = { Text("Asc") },
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Case sensitivity toggle
            CheckboxItem(
                label = "Case sensitive matching",
                pref = viewModel.libraryPreferences.tagCaseSensitive,
            )
        }
    }

    // Clear All button
    if (includedTags.isNotEmpty() || excludedTags.isNotEmpty() || filterNoTags != TriState.DISABLED) {
        TextButton(
            onClick = { viewModel.clearAllTagFilters() },
            modifier = Modifier.padding(horizontal = TabbedDialogPaddings.Horizontal),
        ) {
            Icon(Icons.Default.Clear, contentDescription = "Clear all")
            Spacer(Modifier.width(4.dp))
            Text("Clear All Filters")
        }
    }

    // No tags filter
    TriStateItem(
        label = "No tags ($noTagsCount)",
        state = filterNoTags,
        onClick = { viewModel.toggleNoTagsFilter() },
    )

    // Tag search input
    val keyboardController = LocalSoftwareKeyboardController.current
    OutlinedTextField(
        value = tagSearchQuery,
        onValueChange = { viewModel.setTagSearchQuery(it) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TabbedDialogPaddings.Horizontal, vertical = 8.dp),
        placeholder = { Text("Search tags... (press Enter)") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
        trailingIcon = if (tagSearchQuery.isNotEmpty()) {
            {
                IconButton(onClick = { viewModel.clearTagSearch() }) {
                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                }
            }
        } else {
            null
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                viewModel.commitTagSearch()
                keyboardController?.hide()
            },
        ),
    )

    // Sort and filter tags. Active (included/excluded) tags missing from the library's loaded tags
    // are surfaced as count-0 entries so cross-type or stale filters stay visible and clearable;
    // these prefs are shared across the manga/novel/all libraries, so a tag included on one type
    // would otherwise silently filter another to empty while nothing appears selected. They land in
    // the active partition below, pinned to the top.
    val sortedTags =
        remember(
            tags,
            tagSortByName,
            tagSortAscending,
            committedTagQuery,
            includedTags,
            excludedTags,
            tagCaseSensitive,
        ) {
            val loadedKeys = if (tagCaseSensitive) {
                tags.mapTo(HashSet()) { it.first }
            } else {
                tags.mapTo(HashSet()) { it.first.lowercase() }
            }
            fun isLoaded(tag: String) =
                if (tagCaseSensitive) tag in loadedKeys else tag.lowercase() in loadedKeys
            val phantomActive = (includedTags + excludedTags)
                .filterNot { isLoaded(it) }
                .map { it to 0 }
            val allTags = phantomActive + tags

            val filtered = if (committedTagQuery.isBlank()) {
                allTags
            } else {
                val query = if (tagCaseSensitive) committedTagQuery else committedTagQuery.lowercase()
                allTags.filter { (tag, _) ->
                    val tagToMatch = if (tagCaseSensitive) tag else tag.lowercase()
                    tagToMatch.contains(query)
                }
            }

            val (activeTags, inactiveTags) = filtered.partition { (tag, _) ->
                tag in includedTags || tag in excludedTags
            }

            val sortComparator: Comparator<Pair<String, Int>> = if (tagSortByName) {
                if (tagSortAscending) {
                    compareBy { it.first.lowercase() }
                } else {
                    compareByDescending { it.first.lowercase() }
                }
            } else {
                if (tagSortAscending) {
                    compareBy { it.second }
                } else {
                    compareByDescending { it.second }
                }
            }

            activeTags.sortedWith(sortComparator) + inactiveTags.sortedWith(sortComparator)
        }

    if (sortedTags.isEmpty() && !isLoading) {
        Text(
            text = "No tags found in library",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = TabbedDialogPaddings.Horizontal, vertical = 8.dp),
        )
    } else if (isLoading && sortedTags.isEmpty()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(8.dp))
            Text("Loading tags...")
        }
    } else {
        Text(
            text = "Tap to include, tap again to exclude, tap again to clear",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = TabbedDialogPaddings.Horizontal, vertical = 4.dp),
        )

        Text(
            text = "${sortedTags.size} tags",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = TabbedDialogPaddings.Horizontal, vertical = 2.dp),
        )

        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(minSize = 100.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = TabbedDialogPaddings.Horizontal, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalItemSpacing = 8.dp,
        ) {
            items(sortedTags.size, key = { sortedTags[it].first }) { index ->
                val (tag, count) = sortedTags[index]
                val isIncluded = tag in includedTags
                val isExcluded = tag in excludedTags

                FilterChip(
                    selected = isIncluded || isExcluded,
                    onClick = { viewModel.toggleTagIncluded(tag) },
                    label = { Text("$tag ($count)") },
                    leadingIcon = {
                        when {
                            isIncluded -> Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(FilterChipDefaults.IconSize),
                            )

                            isExcluded -> Icon(
                                imageVector = Icons.Filled.Clear,
                                contentDescription = null,
                                modifier = Modifier.size(FilterChipDefaults.IconSize),
                            )
                        }
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = if (isExcluded) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        selectedLabelColor = if (isExcluded) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                    ),
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.ExtensionsPage(
    viewModel: LibrarySettingsViewModel,
) {
    val excludedExtensions by viewModel.libraryPreferences.excludedExtensions.collectAsState()
    val availableExtensions by viewModel.extensionsFlow.collectAsState()
    val isLoading by viewModel.extensionsLoading.collectAsState()
    var showRefreshCompleted by remember { mutableStateOf(false) }
    var wasLoading by remember { mutableStateOf(false) }

    LaunchedEffect(isLoading) {
        if (isLoading) {
            wasLoading = true
            showRefreshCompleted = false
        } else if (wasLoading) {
            wasLoading = false
            showRefreshCompleted = true
            delay(900)
            showRefreshCompleted = false
        }
    }

    // Extensions are now auto-loaded in the ViewModel's init block
    // No need for LaunchedEffect here

    HeadingItem(MR.strings.label_extensions)

    // Compact action row: refresh/check/uncheck
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TabbedDialogPaddings.Horizontal, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TextButton(
            onClick = {
                viewModel.refreshExtensions(forceRefresh = true)
            },
            enabled = !isLoading,
            modifier = Modifier.weight(1f),
        ) {
            Crossfade(
                targetState = when {
                    isLoading -> "loading"
                    showRefreshCompleted -> "done"
                    else -> "idle"
                },
            ) { state ->
                when (state) {
                    "loading" -> CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    "done" -> Icon(Icons.Default.Done, contentDescription = "Refreshed")
                    else -> Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (showRefreshCompleted) "Refreshed" else "Refresh",
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }

        TextButton(
            onClick = { viewModel.checkAllExtensions() },
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Default.Check, contentDescription = "Check all")
            Spacer(Modifier.width(4.dp))
            Text(
                text = "All",
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }

        TextButton(
            onClick = { viewModel.uncheckAllExtensions() },
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Default.Clear, contentDescription = "Uncheck all")
            Spacer(Modifier.width(4.dp))
            Text(
                text = "None",
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    if (availableExtensions.isEmpty() && !isLoading) {
        Text(
            text = "No extensions with library entries",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = TabbedDialogPaddings.Horizontal),
        )
    } else if (isLoading && availableExtensions.isEmpty()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(8.dp))
            Text("Loading extensions...")
        }
    } else {
        // Show count of missing sources
        val stubCount = availableExtensions.count { it.isStub }
        if (stubCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = TabbedDialogPaddings.Horizontal, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "$stubCount source(s) with missing extensions",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        // Separate manga and novel sources when showing "All" type
        val mangaSources = if (viewModel.type == eu.kanade.tachiyomi.ui.library.LibraryViewModel.LibraryType.All) {
            availableExtensions.filter { !it.isNovel }
        } else {
            emptyList()
        }
        val novelSources = if (viewModel.type == eu.kanade.tachiyomi.ui.library.LibraryViewModel.LibraryType.All) {
            availableExtensions.filter { it.isNovel }
        } else {
            emptyList()
        }
        val showSeparator = viewModel.type == eu.kanade.tachiyomi.ui.library.LibraryViewModel.LibraryType.All &&
            mangaSources.isNotEmpty() && novelSources.isNotEmpty()

        val sourcesToShow = if (viewModel.type == eu.kanade.tachiyomi.ui.library.LibraryViewModel.LibraryType.All) {
            mangaSources + novelSources
        } else {
            availableExtensions
        }

        sourcesToShow.forEachIndexed { index, extensionInfo ->
            // Add divider between manga and novel sections
            if (showSeparator && index == mangaSources.size) {
                Spacer(modifier = Modifier.height(8.dp))
                androidx.compose.material3.HorizontalDivider(
                    modifier = Modifier.padding(horizontal = TabbedDialogPaddings.Horizontal),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                Text(
                    text = "Novel Sources",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = TabbedDialogPaddings.Horizontal, vertical = 4.dp),
                )
            }

            // Extension is checked if it's NOT in the excluded set
            val isChecked = extensionInfo.sourceId.toString() !in excludedExtensions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (extensionInfo.isStub) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = "Missing source",
                        modifier = Modifier
                            .padding(start = TabbedDialogPaddings.Horizontal)
                            .size(16.dp),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
                CheckboxItem(
                    label = if (extensionInfo.isStub) "${extensionInfo.sourceName} (Missing)" else extensionInfo.sourceName,
                    checked = isChecked,
                    onClick = {
                        viewModel.toggleExtensionFilter(extensionInfo.sourceId.toString(), !isChecked)
                    },
                )
            }
        }
    }
}


@Composable
private fun LibrarySheetSectionCard(
    title: String,
    accent: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF141823) else MaterialTheme.colorScheme.surface
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(12.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.0.sp,
                color = accent,
            )
        }
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                content = content,
            )
        }
    }
}
