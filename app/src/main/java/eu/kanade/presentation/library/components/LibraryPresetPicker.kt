@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.presentation.library.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.tachiyomi.ui.theme.AmbientEffectPickerDialog
import eu.kanade.tachiyomi.ui.theme.AmbientEffectStore
import eu.kanade.tachiyomi.ui.theme.AmbientEffectType
import eu.kanade.tachiyomi.ui.theme.CategoryBackgroundStore
import eu.kanade.tachiyomi.ui.theme.CategoryBarStyleStore
import eu.kanade.tachiyomi.ui.theme.CategoryBgMode
import kotlin.math.roundToInt
import eu.kanade.tachiyomi.ui.theme.CinematicUiStore
import eu.kanade.tachiyomi.ui.theme.EffectIntensity
import eu.kanade.tachiyomi.ui.theme.LibraryPresetCanvasDecoration
import eu.kanade.tachiyomi.ui.theme.LibraryPresetTabPosition
import eu.kanade.tachiyomi.ui.theme.LibraryTopBarStyle
import eu.kanade.tachiyomi.ui.theme.LibraryUiExtrasStore
import eu.kanade.tachiyomi.ui.theme.LibraryUiPreset
import eu.kanade.tachiyomi.ui.theme.LibraryUiPresetStore
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.library.service.LibraryPreferences

@Composable
fun LibraryPresetQuickBar(
    activePreset: LibraryUiPreset,
    hasCategoryOverride: Boolean,
    allowCinematicHub: Boolean,
    onSelectPreset: (LibraryUiPreset) -> Unit,
    onOpenPicker: () -> Unit,
    modifier: Modifier = Modifier,
    hasCustomBackground: Boolean = false,
    onOpenBackgroundPicker: (() -> Unit)? = null,
    onOpenCategoryBarPicker: (() -> Unit)? = null,
    barOpacity: Float = 0.80f,
) {
    val spec = activePreset.spec
    val clampedOpacity = barOpacity.coerceIn(0f, 1f)
    val borderScale = (0.25f + 0.75f * clampedOpacity).coerceIn(0f, 1f)
    val isCommuter = activePreset == LibraryUiPreset.COMMUTER_EXPRESS
    val pillHeight = if (isCommuter) 38.dp else 30.dp
    val cornerRadius = when (activePreset) {
        LibraryUiPreset.EINK_MINIMAL -> 2.dp
        LibraryUiPreset.WEBTOON_STREAM -> 4.dp
        else -> 999.dp
    }
    val presets = remember(allowCinematicHub) {
        if (allowCinematicHub) LibraryUiPreset.entries else LibraryUiPreset.entries.filterNot { it.isFullHub }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(
                horizontal = if (activePreset == LibraryUiPreset.WEBTOON_STREAM) 8.dp else 12.dp,
                vertical = if (isCommuter) 6.dp else 4.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(cornerRadius),
            color = spec.primary.copy(alpha = if (spec.isDark) 0.18f else 0.14f),
            border = BorderStroke(1.dp, spec.primary.copy(alpha = 0.55f)),
            modifier = Modifier
                .height(pillHeight)
                .clip(RoundedCornerShape(cornerRadius))
                .clickable(onClick = onOpenPicker),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(spec.primary),
                )
                Text(
                    text = if (hasCategoryOverride) "UI · Cat" else "UI Presets",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = spec.onSurface,
                    maxLines = 1,
                )
            }
        }

        if (onOpenBackgroundPicker != null) {
            Surface(
                shape = RoundedCornerShape(cornerRadius),
                color = if (hasCustomBackground) {
                    spec.primary.copy(alpha = (if (spec.isDark) 0.20f else 0.14f) * (0.4f + 0.6f * clampedOpacity))
                } else {
                    spec.tabSurface.copy(alpha = clampedOpacity)
                },
                border = BorderStroke(
                    1.dp,
                    if (hasCustomBackground) spec.primary.copy(alpha = 0.7f) else spec.tabBorder.copy(alpha = spec.tabBorder.alpha * borderScale),
                ),
                modifier = Modifier
                    .height(pillHeight)
                    .clip(RoundedCornerShape(cornerRadius))
                    .clickable(onClick = onOpenBackgroundPicker),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (hasCustomBackground) "BG •" else "BG",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (hasCustomBackground) spec.primary else spec.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }

        if (onOpenCategoryBarPicker != null) {
            Surface(
                shape = RoundedCornerShape(cornerRadius),
                color = spec.tabSurface.copy(alpha = clampedOpacity),
                border = BorderStroke(1.dp, spec.tabBorder.copy(alpha = spec.tabBorder.alpha * borderScale)),
                modifier = Modifier
                    .height(pillHeight)
                    .clip(RoundedCornerShape(cornerRadius))
                    .clickable(onClick = onOpenCategoryBarPicker),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Tabs",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = spec.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }

        presets.forEach { preset ->
            val selected = preset == activePreset
            Surface(
                shape = RoundedCornerShape(cornerRadius),
                color = if (selected) spec.primary else spec.tabSurface.copy(alpha = clampedOpacity),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) spec.primary else spec.tabBorder.copy(alpha = spec.tabBorder.alpha * borderScale),
                ),
                modifier = Modifier
                    .height(pillHeight)
                    .clip(RoundedCornerShape(cornerRadius))
                    .clickable { onSelectPreset(preset) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (!selected) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(preset.spec.primary),
                        )
                    }
                    Text(
                        text = preset.shortName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) spec.onPrimary else spec.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun LibraryPresetPickerDialog(
    onDismissRequest: () -> Unit,
    libraryPreferences: LibraryPreferences? = null,
    activeCategory: Category? = null,
    allowCinematicHub: Boolean = true,
    onSelectCinematicHub: (() -> Unit)? = null,
    onOpenBackgroundPicker: (() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(
                text = "Library UI Presets",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LibraryPresetSettingsSection(
                        libraryPreferences = libraryPreferences,
                        activeCategory = activeCategory,
                        allowCinematicHub = allowCinematicHub,
                        onSelectCinematicHub = {
                            onSelectCinematicHub?.invoke()
                            onDismissRequest()
                        },
                        onOpenBackgroundPicker = onOpenBackgroundPicker?.let { open ->
                            {
                                onDismissRequest()
                                open()
                            }
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text("Done")
            }
        },
    )
}

@Composable
fun LibraryPresetSettingsSection(
    libraryPreferences: LibraryPreferences?,
    activeCategory: Category?,
    allowCinematicHub: Boolean = true,
    onSelectCinematicHub: (() -> Unit)? = null,
    onOpenBackgroundPicker: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    remember(context) {
        LibraryUiPresetStore.ensureLoaded(context)
        CinematicUiStore.ensureLoaded(context)
    }

    val globalPreset by LibraryUiPresetStore.globalPreset.collectAsState()
    val cinematicHubEnabled by CinematicUiStore.cinematicHubEnabled.collectAsState()
    val categoryPresets by LibraryUiPresetStore.categoryPresets.collectAsState()
    val showQuickBar by LibraryUiPresetStore.showQuickBar.collectAsState()
    val syncLayout by LibraryUiPresetStore.syncLayoutOnSelect.collectAsState()

    val effectiveGlobalPreset = when {
        cinematicHubEnabled && allowCinematicHub -> LibraryUiPreset.CINEMATIC_HUB
        globalPreset.isFullHub -> LibraryUiPreset.CLASSIC
        else -> globalPreset
    }

    var editingCategoryScope by remember(activeCategory?.id) {
        mutableStateOf(activeCategory != null && categoryPresets.containsKey(activeCategory.id))
    }
    val isCategoryMode = editingCategoryScope && activeCategory != null
    val activeCategoryOverride = activeCategory?.let { categoryPresets[it.id] }
    val selectedPreset = if (isCategoryMode) {
        activeCategoryOverride ?: LibraryUiPresetStore.resolveForCategory(activeCategory?.id, effectiveGlobalPreset, categoryPresets)
    } else {
        effectiveGlobalPreset
    }

    val availablePresets = remember(isCategoryMode, allowCinematicHub) {
        LibraryUiPreset.entries.filter { preset ->
            when {
                isCategoryMode && preset.isFullHub -> false
                !allowCinematicHub && preset.isFullHub -> false
                else -> true
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (activeCategory != null) {
            val catName = if (activeCategory.isSystemCategory) "Default" else activeCategory.name
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = !isCategoryMode,
                    onClick = { editingCategoryScope = false },
                    label = { Text("All Categories", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
                FilterChip(
                    selected = isCategoryMode,
                    onClick = { editingCategoryScope = true },
                    label = { Text(catName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
            if (isCategoryMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (activeCategoryOverride != null) {
                            "Custom preset for \"$catName\""
                        } else {
                            "Inheriting global (${effectiveGlobalPreset.shortName})"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (activeCategoryOverride != null) {
                        TextButton(
                            onClick = { LibraryUiPresetStore.setCategoryPreset(context, activeCategory.id, null) },
                        ) {
                            Text("Reset")
                        }
                    }
                }
                Text(
                    text = "Cinematic Media Hub is global-only because it replaces all categories.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            availablePresets.chunked(2).forEach { rowPresets ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowPresets.forEach { preset ->
                        val isSelected = if (isCategoryMode) {
                            activeCategoryOverride == preset || (activeCategoryOverride == null && selectedPreset == preset)
                        } else {
                            effectiveGlobalPreset == preset
                        }
                        LibraryPresetMiniPreview(
                            preset = preset,
                            selected = isSelected,
                            onClick = {
                                if (isCategoryMode && activeCategory != null) {
                                    LibraryUiPresetStore.setCategoryPreset(context, activeCategory.id, preset)
                                } else {
                                    LibraryUiPresetStore.setGlobalPreset(context, preset)
                                    if (preset.isFullHub) {
                                        CinematicUiStore.setCinematicHubEnabled(context, true)
                                        onSelectCinematicHub?.invoke()
                                    } else {
                                        CinematicUiStore.setCinematicHubEnabled(context, false)
                                        if (syncLayout && libraryPreferences != null) {
                                            LibraryUiPresetStore.applyRecommendedLayout(preset, libraryPreferences)
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowPresets.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        if (onOpenBackgroundPicker != null) {
            val bgContext = LocalContext.current
            remember(bgContext) { CategoryBackgroundStore.ensureLoaded(bgContext) }
            val globalBg by CategoryBackgroundStore.globalConfig.collectAsState()
            val catBgs by CategoryBackgroundStore.categoryConfigs.collectAsState()
            val resolvedBg = CategoryBackgroundStore.resolve(activeCategory?.id, globalBg, catBgs)
            val isActive = CategoryBackgroundStore.effectiveMode(resolvedBg, selectedPreset) != CategoryBgMode.OFF
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (isActive) selectedPreset.spec.primary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenBackgroundPicker),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Category Background / Slideshow",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = resolvedBg.summaryLabel(selectedPreset),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isActive) selectedPreset.spec.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        if (libraryPreferences != null && selectedPreset != LibraryUiPreset.CLASSIC && !selectedPreset.isFullHub) {
            TextButton(
                onClick = { LibraryUiPresetStore.applyRecommendedLayout(selectedPreset, libraryPreferences) },
                modifier = Modifier.align(Alignment.End),
            ) {
                Text("Apply ${selectedPreset.shortName} layout & badges")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Show quick preset bar", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "One-tap switcher inside the library",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = showQuickBar,
                onCheckedChange = { LibraryUiPresetStore.setShowQuickBar(context, it) },
            )
        }

        if (libraryPreferences != null && !isCategoryMode) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sync layout & badges", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Also switch grid/list, columns & badges on select",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = syncLayout,
                    onCheckedChange = { LibraryUiPresetStore.setSyncLayoutOnSelect(context, it) },
                )
            }
        }
    }
}

@Composable
fun LibraryQuickEffectsSection(
    activeLibraryId: Int,
    activeLibraryName: String,
    allCategories: List<Category>,
    activeCategory: Category? = null,
    activeCategoryManga: List<LibraryManga> = emptyList(),
    cinematicHubEnabled: Boolean? = null,
    genreBlendEnabled: Boolean? = null,
    onToggleCinematicHub: (() -> Unit)? = null,
    onToggleGenreBlend: (() -> Unit)? = null,
    onOpenNavBarStyle: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    LaunchedEffect(context) {
        AmbientEffectStore.ensureLoaded(context)
        LibraryUiExtrasStore.ensureLoaded(context)
        CinematicUiStore.ensureLoaded(context)
        CategoryBackgroundStore.ensureLoaded(context)
        LibraryUiPresetStore.ensureLoaded(context)
        CategoryBarStyleStore.ensureLoaded(context)
    }
    val globalBg by CategoryBackgroundStore.globalConfig.collectAsState()
    val catBgs by CategoryBackgroundStore.categoryConfigs.collectAsState()
    val globalPreset by LibraryUiPresetStore.globalPreset.collectAsState()
    val catPresets by LibraryUiPresetStore.categoryPresets.collectAsState()
    val categoryBarCfg by CategoryBarStyleStore.config.collectAsState()
    val activePresetForBg = remember(activeCategory?.id, globalPreset, catPresets) {
        LibraryUiPresetStore.resolveForCategory(activeCategory?.id, globalPreset, catPresets)
    }
    val resolvedBg = CategoryBackgroundStore.resolve(activeCategory?.id, globalBg, catBgs)
    var showCategoryBgDialog by remember { mutableStateOf(false) }
    var showCategoryBarDialog by remember { mutableStateOf(false) }

    val storeHubEnabled by CinematicUiStore.cinematicHubEnabled.collectAsState()
    val storeGenreBlend by CinematicUiStore.genreBlendEnabled.collectAsState()
    val topBarStyle by LibraryUiExtrasStore.topBarStyle.collectAsState()
    val coverBordersEnabled by LibraryUiExtrasStore.coverBorderEffectsEnabled.collectAsState()
    val libEffects by AmbientEffectStore.libraryEffects.collectAsState()
    val catEffects by AmbientEffectStore.categoryEffects.collectAsState()
    val effectIntensity by AmbientEffectStore.intensity.collectAsState()

    val isHubOn = cinematicHubEnabled ?: storeHubEnabled
    val isGenreOn = genreBlendEnabled ?: storeGenreBlend
    val currentLibEffect = libEffects[activeLibraryId] ?: AmbientEffectType.NONE
    val activeCatEffect = activeCategory?.let { catEffects[it.id] }
    val customizedCatCount = catEffects.size
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val accent = if (isDark) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary

    var showTopBarDialog by remember { mutableStateOf(false) }
    var showLibEffectDialog by remember { mutableStateOf(false) }
    var showCatChooser by remember { mutableStateOf(false) }
    var targetCategory by remember { mutableStateOf<Category?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "QUICK UI & EFFECTS",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.0.sp,
            color = accent,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        )

        QuickSwitchRow(
            title = "Cinematic Media Hub",
            subtitle = "Full showcase & spotlight rows",
            checked = isHubOn,
            onToggle = {
                if (onToggleCinematicHub != null) {
                    onToggleCinematicHub()
                } else {
                    val enabling = !isHubOn
                    CinematicUiStore.setCinematicHubEnabled(context, enabling)
                    if (enabling) {
                        LibraryUiPresetStore.setGlobalPreset(context, LibraryUiPreset.CINEMATIC_HUB)
                    } else if (LibraryUiPresetStore.globalPreset.value == LibraryUiPreset.CINEMATIC_HUB) {
                        LibraryUiPresetStore.restoreLastNonHubPreset(context)
                    }
                }
            },
        )

        QuickSwitchRow(
            title = "Genre Blend",
            subtitle = "Dynamic backdrop tinted by genres",
            checked = isGenreOn,
            onToggle = {
                if (onToggleGenreBlend != null) {
                    onToggleGenreBlend()
                } else {
                    CinematicUiStore.setGenreBlendEnabled(context, !isGenreOn)
                }
            },
        )

        QuickSwitchRow(
            title = "Cover Border Effects",
            subtitle = "Animated glow border on cards",
            checked = coverBordersEnabled,
            onToggle = {
                LibraryUiExtrasStore.setCoverBorderEffectsEnabled(context, !coverBordersEnabled)
            },
        )

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
            modifier = Modifier.padding(vertical = 2.dp),
        )

        QuickClickRow(
            title = "Background & Transparency",
            subtitle = resolvedBg.summaryLabel(activePresetForBg),
            dotColor = if (CategoryBackgroundStore.effectiveMode(resolvedBg, activePresetForBg) != CategoryBgMode.OFF) {
                accent
            } else {
                Color(0xFF94A3B8)
            },
            onClick = { showCategoryBgDialog = true },
        )

        QuickClickRow(
            title = "Category Bar Style",
            subtitle = categoryBarCfg.summaryLabel(),
            dotColor = accent,
            onClick = { showCategoryBarDialog = true },
        )

        QuickClickRow(
            title = "Top Bar Style",
            subtitle = topBarStyle.label,
            dotColor = accent,
            onClick = { showTopBarDialog = true },
        )

        if (onOpenNavBarStyle != null) {
            QuickClickRow(
                title = "Navigation Bar Style",
                subtitle = "Switch floating / bottom nav layout",
                dotColor = accent,
                onClick = onOpenNavBarStyle,
            )
        }

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
            modifier = Modifier.padding(vertical = 2.dp),
        )

        QuickClickRow(
            title = "$activeLibraryName Effect",
            subtitle = currentLibEffect.label,
            dotColor = currentLibEffect.accentColor,
            onClick = { showLibEffectDialog = true },
        )

        val catSubtitle = when {
            activeCatEffect != null && activeCategory != null -> {
                val nm = if (activeCategory.isSystemCategory) "Default" else activeCategory.name
                "$nm: ${activeCatEffect.label}"
            }
            customizedCatCount > 0 -> "$customizedCatCount customized"
            else -> "Inherit from library"
        }
        QuickClickRow(
            title = "Category Effects",
            subtitle = catSubtitle,
            dotColor = activeCatEffect?.accentColor ?: Color(0xFF94A3B8),
            onClick = { showCatChooser = true },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Effect Intensity",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EffectIntensity.entries.forEach { level ->
                    FilterChip(
                        selected = effectIntensity == level,
                        onClick = { AmbientEffectStore.setIntensity(context, level) },
                        label = {
                            Text(
                                text = level.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    if (showCategoryBgDialog) {
        CategoryBackgroundPickerDialog(
            onDismissRequest = { showCategoryBgDialog = false },
            activeCategory = activeCategory,
            categoryManga = activeCategoryManga,
            activePreset = activePresetForBg,
            genreBlendEnabled = isGenreOn,
        )
    }

    if (showCategoryBarDialog) {
        CategoryBarStyleDialog(
            onDismissRequest = { showCategoryBarDialog = false },
            activePreset = activePresetForBg,
            activeCategoryId = activeCategory?.id,
        )
    }

    if (showTopBarDialog) {
        AlertDialog(
            onDismissRequest = { showTopBarDialog = false },
            title = { Text("Top Bar Style") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    LibraryTopBarStyle.entries.forEach { style ->
                        val note = if (style == LibraryTopBarStyle.CORNER_RIGHT || style == LibraryTopBarStyle.CORNER_LEFT) {
                            "${style.subtitle} + inline category bar"
                        } else {
                            style.subtitle
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    LibraryUiExtrasStore.setTopBarStyle(context, style)
                                    showTopBarDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = topBarStyle == style,
                                onClick = {
                                    LibraryUiExtrasStore.setTopBarStyle(context, style)
                                    showTopBarDialog = false
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (topBarStyle == style) FontWeight.SemiBold else FontWeight.Normal,
                                )
                                Text(
                                    text = note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTopBarDialog = false }) { Text("Close") }
            },
        )
    }

    if (showLibEffectDialog) {
        AmbientEffectPickerDialog(
            title = "$activeLibraryName Effect",
            subtitle = "Applies across this library (unless overridden by category or manga)",
            selected = currentLibEffect,
            allowInherit = false,
            onSelect = { chosen ->
                AmbientEffectStore.setLibraryEffect(context, activeLibraryId, chosen ?: AmbientEffectType.NONE)
            },
            onDismiss = { showLibEffectDialog = false },
        )
    }

    if (showCatChooser) {
        AlertDialog(
            onDismissRequest = { showCatChooser = false },
            title = { Text("Category Effects") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (allCategories.isEmpty()) {
                        Text(
                            text = "No categories available.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        allCategories.forEach { cat ->
                            val label = if (cat.isSystemCategory) "Default" else cat.name
                            val eff = catEffects[cat.id]
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        showCatChooser = false
                                        targetCategory = cat
                                    },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = eff?.label ?: "Inherit",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = eff?.accentColor ?: MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCatChooser = false }) { Text("Close") }
            },
        )
    }

    val chosenCat = targetCategory
    if (chosenCat != null) {
        val catTitle = if (chosenCat.isSystemCategory) "Default" else chosenCat.name
        AmbientEffectPickerDialog(
            title = "$catTitle Effect",
            subtitle = "Overrides library effect for this category",
            selected = catEffects[chosenCat.id],
            allowInherit = true,
            inheritLabel = "Inherit from Library",
            onSelect = { chosen ->
                AmbientEffectStore.setCategoryEffect(context, chosenCat.id, chosen)
            },
            onDismiss = { targetCategory = null },
        )
    }
}

@Composable
private fun QuickSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}

@Composable
private fun QuickClickRow(
    title: String,
    subtitle: String,
    dotColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = dotColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun LibraryPresetMiniPreview(
    preset: LibraryUiPreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = preset.spec
    val cardShape = RoundedCornerShape(12.dp)
    val previewShape = RoundedCornerShape(spec.cardCornerDp.coerceAtMost(10).dp)

    Surface(
        shape = cardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) spec.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        ),
        modifier = modifier
            .clip(cardShape)
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(6.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(previewShape)
                    .background(Brush.verticalGradient(listOf(spec.canvasTop, spec.canvasBottom)))
                    .border(1.dp, spec.tabBorder, previewShape),
            ) {
                LibraryPresetCanvasDecoration(preset = preset, modifier = Modifier.fillMaxSize())

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(5.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (spec.tabPosition == LibraryPresetTabPosition.TOP) {
                        MiniTabBar(spec.tabSurface, spec.primary, spec.onSurfaceVariant)
                    }

                    if (spec.recommendedDisplayMode == LibraryDisplayMode.List) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            repeat(3) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(spec.primary.copy(alpha = 0.45f)),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(spec.onSurface.copy(alpha = 0.35f)),
                                    )
                                }
                            }
                        }
                    } else {
                        val tileCount = if (spec.recommendedPortraitColumns >= 3) 4 else 3
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            repeat(tileCount) { i ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(spec.cardCornerDp.coerceAtMost(5).dp))
                                        .background(
                                            if (i == 0) spec.primary.copy(alpha = 0.42f) else spec.surfaceContainerHighest,
                                        )
                                        .border(
                                            0.5.dp,
                                            spec.outline.copy(alpha = 0.5f),
                                            RoundedCornerShape(spec.cardCornerDp.coerceAtMost(5).dp),
                                        ),
                                )
                            }
                        }
                    }

                    if (spec.tabPosition == LibraryPresetTabPosition.BOTTOM) {
                        MiniTabBar(spec.tabSurface, spec.primary, spec.onSurfaceVariant)
                    }
                }

                if (preset.isFullHub || preset.spec.autoCoverBackdrop) {
                    Text(
                        text = if (preset.isFullHub) "HUB" else "GLASS",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = spec.onPrimary,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(spec.primary)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }

                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(spec.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = spec.onPrimary,
                            modifier = Modifier.size(11.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = preset.displayName,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = preset.subtitle,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MiniTabBar(
    surfaceColor: Color,
    accent: Color,
    muted: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(9.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(surfaceColor)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(18.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent),
        )
        Box(
            modifier = Modifier
                .width(14.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(muted.copy(alpha = 0.5f)),
        )
        Box(
            modifier = Modifier
                .width(12.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(muted.copy(alpha = 0.35f)),
        )
    }
}
