@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.library

import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import eu.kanade.tachiyomi.ui.theme.LibraryTopBarStyle
import eu.kanade.presentation.library.components.CategoryBackgroundPickerDialog
import eu.kanade.presentation.library.components.CategoryBarStyleDialog
import eu.kanade.tachiyomi.ui.theme.CategoryBarStyleStore
import eu.kanade.presentation.library.components.LibraryPresetPickerDialog
import eu.kanade.tachiyomi.ui.theme.CategoryBackgroundStore
import eu.kanade.tachiyomi.ui.theme.CategoryBgMode
import tachiyomi.domain.library.model.LibraryManga
import eu.kanade.tachiyomi.ui.theme.LibraryUiExtrasStore
import eu.kanade.tachiyomi.ui.theme.LibraryUiPreset
import eu.kanade.tachiyomi.ui.theme.LibraryUiPresetStore
import tachiyomi.domain.library.service.LibraryPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.ui.theme.AmbientEffectPickerDialog
import eu.kanade.tachiyomi.ui.theme.AmbientEffectStore
import eu.kanade.tachiyomi.ui.theme.AmbientEffectType
import eu.kanade.tachiyomi.ui.theme.EffectIntensity
import kotlinx.coroutines.launch
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.domain.category.model.Category

internal fun resolveFilteredLibraryTitle(
    defaultTitle: String,
    activeLibrary: Int,
    libraries: List<LibraryViewModel.CustomLibrary>,
    crossLibraryCategoryId: Long? = null,
    allCategories: List<Category> = emptyList(),
): String {
    if (crossLibraryCategoryId != null) {
        val catName = allCategories.firstOrNull { it.id == crossLibraryCategoryId }?.let {
            if (it.isSystemCategory) "Default" else it.name
        } ?: "Category"
        return "All: $catName"
    }
    val active = libraries.firstOrNull { it.id == activeLibrary }
    return when {
        active == null -> defaultTitle
        active.id == 1 && active.name == "Library 1" -> defaultTitle
        else -> active.name
    }
}

@Composable
internal fun FilteredLibraryDrawer(
    drawerState: DrawerState,
    activeLibrary: Int,
    libraries: List<LibraryViewModel.CustomLibrary>,
    allCategories: List<Category>,
    libraryCategoryIds: Map<Int, Set<Long>>,
    crossLibraryCategoryId: Long?,
    sortByRank: Boolean,
    rankedOnly: Boolean,
    rankedCount: Int,
    statusFilter: Int? = null,
    hasSecretLibrary: Boolean = false,
    unlockedSecretSession: Boolean = false,
    hasSecretPin: Boolean = false,
    activeCategoryId: Long? = null,
    activeCategoryName: String? = null,
    gesturesEnabled: Boolean,
    onSelectLibrary: (Int) -> Unit,
    onAddLibrary: (String) -> Unit,
    onRenameLibrary: (Int, String) -> Unit,
    onDeleteLibrary: (Int) -> Unit,
    onSetLibraryCategories: (Int, Set<Long>?) -> Unit,
    onSelectCrossLibraryCategory: (Long?) -> Unit,
    onSelectStatusFilter: (Int?) -> Unit = {},
    onSetLibrarySecret: (Int, Boolean) -> Unit = { _, _ -> },
    onSetSecretPin: (String?) -> Unit = {},
    onUnlockSecretWithPin: (String) -> Boolean = { true },
    onLockSecretLibraries: () -> Unit = {},
    cinematicHubEnabled: Boolean = true,
    genreBlendEnabled: Boolean = true,
    onToggleCinematicHub: () -> Unit = {},
    onToggleGenreBlend: () -> Unit = {},
    onToggleSortByRank: () -> Unit,
    onToggleRankedOnly: () -> Unit,
    onOpenNavBarStyle: () -> Unit = {},
    presetLibraryPreferences: LibraryPreferences? = null,
    activeCategoryManga: List<LibraryManga> = emptyList(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        AmbientEffectStore.ensureLoaded(context)
        LibraryUiExtrasStore.ensureLoaded(context)
        LibraryUiPresetStore.ensureLoaded(context)
        CategoryBackgroundStore.ensureLoaded(context)
        CategoryBarStyleStore.ensureLoaded(context)
    }

    val libEffects by AmbientEffectStore.libraryEffects.collectAsState()
    val catEffects by AmbientEffectStore.categoryEffects.collectAsState()
    val effectIntensity by AmbientEffectStore.intensity.collectAsState()
    val topBarStyle by LibraryUiExtrasStore.topBarStyle.collectAsState()
    val coverBordersEnabled by LibraryUiExtrasStore.coverBorderEffectsEnabled.collectAsState()
    val globalPreset by LibraryUiPresetStore.globalPreset.collectAsState()
    val categoryPresets by LibraryUiPresetStore.categoryPresets.collectAsState()
    val showQuickBar by LibraryUiPresetStore.showQuickBar.collectAsState()
    val globalBg by CategoryBackgroundStore.globalConfig.collectAsState()
    val categoryBgs by CategoryBackgroundStore.categoryConfigs.collectAsState()
    val categoryBarCfg by CategoryBarStyleStore.config.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var renamingLibrary by remember { mutableStateOf<LibraryViewModel.CustomLibrary?>(null) }
    var deletingLibrary by remember { mutableStateOf<LibraryViewModel.CustomLibrary?>(null) }
    var editingCategoriesLibrary by remember { mutableStateOf<LibraryViewModel.CustomLibrary?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showCrossCategoryDialog by remember { mutableStateOf(false) }
    var showStatusFilterDialog by remember { mutableStateOf(false) }
    var showUnlockSecretDialog by remember { mutableStateOf(false) }
    var pendingSecretLibraryId by remember { mutableStateOf<Int?>(null) }
    var showSetPinDialog by remember { mutableStateOf(false) }
    var showLibraryEffectDialog by remember { mutableStateOf(false) }
    var categoryEffectTarget by remember { mutableStateOf<Category?>(null) }
    var showCategoryEffectChooser by remember { mutableStateOf(false) }
    var showPresetPickerDialog by remember { mutableStateOf(false) }
    var showTopBarStyleDialog by remember { mutableStateOf(false) }
    var showCategoryBgDialog by remember { mutableStateOf(false) }
    var showCategoryBarDialog by remember { mutableStateOf(false) }

    val activeCatObj = remember(allCategories, activeCategoryId) {
        activeCategoryId?.let { id -> allCategories.firstOrNull { it.id == id } }
    }
    val effectiveGlobalPreset = when {
        cinematicHubEnabled -> LibraryUiPreset.CINEMATIC_HUB
        globalPreset.isFullHub -> LibraryUiPreset.CLASSIC
        else -> globalPreset
    }
    val activeResolvedPreset = remember(activeCategoryId, effectiveGlobalPreset, categoryPresets) {
        LibraryUiPresetStore.resolveForCategory(
            categoryId = activeCategoryId,
            global = effectiveGlobalPreset,
            overrides = categoryPresets,
        )
    }
    val activePresetHasCatOverride = activeCategoryId?.let { categoryPresets.containsKey(it) } == true

    val activeLibObj = libraries.firstOrNull { it.id == activeLibrary }
    val activeLibLabel = activeLibObj?.name ?: "Library"
    val activeCatLabel = activeCategoryName ?: "Category"
    val activeCrossCatName = crossLibraryCategoryId?.let { id ->
        allCategories.firstOrNull { it.id == id }?.let {
            if (it.isSystemCategory) "Default" else it.name
        }
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val sheetBg = if (isDark) Color(0xFF0D1017) else MaterialTheme.colorScheme.surfaceContainerLow
    val cardBg = if (isDark) Color(0xFF151924) else MaterialTheme.colorScheme.surface
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val accentBlue = if (isDark) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = gesturesEnabled,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = sheetBg,
                modifier = Modifier.width(312.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = {},
                                onLongClick = {
                                    if (unlockedSecretSession) {
                                        onLockSecretLibraries()
                                    } else if (hasSecretLibrary) {
                                        if (hasSecretPin) {
                                            showUnlockSecretDialog = true
                                        } else {
                                            onUnlockSecretWithPin("")
                                        }
                                    }
                                },
                            )
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Libraries",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = activeLibObj?.name ?: "Library 1",
                                style = MaterialTheme.typography.labelMedium,
                                color = accentBlue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (unlockedSecretSession && hasSecretLibrary) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = accentBlue.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, accentBlue.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onLockSecretLibraries() },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LockOpen,
                                        contentDescription = "Lock Vault",
                                        tint = accentBlue,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "Vault",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = accentBlue,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(cardBg)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf("Libraries", "UI & Effects").forEachIndexed { idx, label ->
                            val isTabSelected = selectedTab == idx
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isTabSelected) accentBlue.copy(alpha = 0.20f) else Color.Transparent,
                                border = if (isTabSelected) BorderStroke(1.dp, accentBlue.copy(alpha = 0.55f)) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedTab = idx },
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isTabSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isTabSelected) accentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (selectedTab == 0) {
                                libraries.forEach { lib ->
                                    val isSelected = crossLibraryCategoryId == null && activeLibrary == lib.id
                                    val libEffect = libEffects[lib.id]
                                    val catCount = libraryCategoryIds[lib.id]?.size
                                    var menuExpanded by remember(lib.id) { mutableStateOf(false) }

                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isSelected) accentBlue.copy(alpha = 0.14f) else cardBg,
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (isSelected) accentBlue.copy(alpha = 0.65f) else cardBorder,
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                if (crossLibraryCategoryId != null) {
                                                    onSelectCrossLibraryCategory(null)
                                                }
                                                onSelectLibrary(lib.id)
                                                scope.launch { drawerState.close() }
                                            },
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(
                                                        if (isSelected) accentBlue.copy(alpha = 0.22f)
                                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                                    ),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = when {
                                                        lib.isSecret -> Icons.Outlined.Lock
                                                        isSelected -> Icons.Outlined.Check
                                                        else -> Icons.Outlined.Category
                                                    },
                                                    contentDescription = null,
                                                    tint = if (isSelected) accentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = if (lib.isSecret) "${lib.name} (Secret)" else lib.name,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                val metaParts = buildList {
                                                    add(if (catCount == null) "All categories" else "$catCount categories")
                                                    if (libEffect != null && libEffect != AmbientEffectType.NONE) {
                                                        add("FX: ${libEffect.label}")
                                                    }
                                                }
                                                Text(
                                                    text = metaParts.joinToString(" • "),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }

                                            Box {
                                                IconButton(onClick = { menuExpanded = true }) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.MoreVert,
                                                        contentDescription = "Library options",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                DropdownMenu(
                                                    expanded = menuExpanded,
                                                    onDismissRequest = { menuExpanded = false },
                                                ) {
                                                    DropdownMenuItem(
                                                        text = { Text("Rename") },
                                                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                                        onClick = {
                                                            menuExpanded = false
                                                            renamingLibrary = lib
                                                        },
                                                    )
                                                    DropdownMenuItem(
                                                        text = { Text("Categories") },
                                                        leadingIcon = { Icon(Icons.Outlined.Category, contentDescription = null) },
                                                        onClick = {
                                                            menuExpanded = false
                                                            editingCategoriesLibrary = lib
                                                        },
                                                    )
                                                    if (lib.id != 1) {
                                                        DropdownMenuItem(
                                                            text = { Text(if (lib.isSecret) "Make Normal" else "Make Secret") },
                                                            leadingIcon = {
                                                                Icon(
                                                                    imageVector = if (lib.isSecret) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                                                                    contentDescription = null,
                                                                )
                                                            },
                                                            onClick = {
                                                                menuExpanded = false
                                                                if (lib.isSecret) {
                                                                    onSetLibrarySecret(lib.id, false)
                                                                } else if (!hasSecretPin) {
                                                                    pendingSecretLibraryId = lib.id
                                                                    showSetPinDialog = true
                                                                } else {
                                                                    onSetLibrarySecret(lib.id, true)
                                                                }
                                                            },
                                                        )
                                                        DropdownMenuItem(
                                                            text = { Text("Delete") },
                                                            leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                                                            onClick = {
                                                                menuExpanded = false
                                                                deletingLibrary = lib
                                                            },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                OutlinedButton(
                                    onClick = { showAddDialog = true },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, accentBlue.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Add,
                                        contentDescription = null,
                                        tint = accentBlue,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Add Library",
                                        color = accentBlue,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }

                                if (unlockedSecretSession && hasSecretLibrary) {
                                    DrawerSectionCard(
                                        title = "SECRET VAULT",
                                        cardBg = cardBg,
                                        cardBorder = cardBorder,
                                        accentColor = accentBlue,
                                    ) {
                                        DrawerActionRow(
                                            icon = Icons.Outlined.Lock,
                                            title = "Lock Secret Libraries",
                                            subtitle = "Hide vault and return to Library 1",
                                            tint = Color(0xFFEF4444),
                                            onClick = {
                                                onLockSecretLibraries()
                                                scope.launch { drawerState.close() }
                                            },
                                        )
                                        HorizontalDivider(color = cardBorder)
                                        DrawerActionRow(
                                            icon = Icons.Outlined.Edit,
                                            title = if (hasSecretPin) "Change Secret PIN" else "Set Secret PIN",
                                            subtitle = "4-digit vault protection",
                                            tint = accentBlue,
                                            onClick = {
                                                pendingSecretLibraryId = null
                                                showSetPinDialog = true
                                            },
                                        )
                                    }
                                }

                                DrawerSectionCard(
                                    title = "QUICK FILTERS",
                                    cardBg = cardBg,
                                    cardBorder = cardBorder,
                                    accentColor = accentBlue,
                                ) {
                                    DrawerActionRow(
                                        icon = Icons.Outlined.Category,
                                        title = "Category Across Libraries",
                                        subtitle = activeCrossCatName ?: "Off (Active library only)",
                                        tint = accentBlue,
                                        onClick = { showCrossCategoryDialog = true },
                                    )
                                    HorizontalDivider(color = cardBorder)
                                    DrawerActionRow(
                                        icon = Icons.Outlined.Flag,
                                        title = "Filter by Status",
                                        subtitle = statusFilter?.let { statusLabel(it) } ?: "All statuses",
                                        tint = accentBlue,
                                        onClick = { showStatusFilterDialog = true },
                                    )
                                    HorizontalDivider(color = cardBorder)
                                    DrawerSwitchRow(
                                        title = "Sort by Rank",
                                        subtitle = if (rankedCount > 0) "$rankedCount ranked entries" else "Prioritize ranked titles",
                                        checked = sortByRank,
                                        onToggle = onToggleSortByRank,
                                    )
                                    HorizontalDivider(color = cardBorder)
                                    DrawerSwitchRow(
                                        title = "Ranked Only",
                                        subtitle = "Hide entries without a rank",
                                        checked = rankedOnly,
                                        onToggle = onToggleRankedOnly,
                                    )
                                }
                        } else {
                            val activeLibEffect = libEffects[activeLibrary] ?: AmbientEffectType.NONE
                            val activeCatEffect = activeCategoryId?.let { catEffects[it] }
                            val presetSubtitle = when {
                                cinematicHubEnabled -> "Cinematic Media Hub"
                                activePresetHasCatOverride -> "${activeResolvedPreset.displayName} (Cat)"
                                else -> activeResolvedPreset.displayName
                            }
                            val presetDot = if (cinematicHubEnabled) {
                                LibraryUiPreset.CINEMATIC_HUB.spec.primary
                            } else {
                                activeResolvedPreset.spec.primary
                            }

                            DrawerSectionCard(
                                title = "UI & LAYOUT",
                                cardBg = cardBg,
                                cardBorder = cardBorder,
                                accentColor = accentBlue,
                            ) {
                                DrawerEffectRow(
                                    title = "Library UI Presets",
                                    subtitle = presetSubtitle,
                                    dotColor = presetDot,
                                    onClick = { showPresetPickerDialog = true },
                                )
                                HorizontalDivider(color = cardBorder)
                                val resolvedDrawerBg = CategoryBackgroundStore.resolve(activeCategoryId, globalBg, categoryBgs)
                                val drawerBgActive = CategoryBackgroundStore.effectiveMode(resolvedDrawerBg, activeResolvedPreset) != CategoryBgMode.OFF
                                DrawerEffectRow(
                                    title = "Background & Transparency",
                                    subtitle = resolvedDrawerBg.summaryLabel(activeResolvedPreset),
                                    dotColor = if (drawerBgActive) accentBlue else Color(0xFF94A3B8),
                                    onClick = { showCategoryBgDialog = true },
                                )
                                HorizontalDivider(color = cardBorder)
                                DrawerSwitchRow(
                                    title = "Cinematic Media Hub",
                                    subtitle = "Showcase home & spotlight rows",
                                    checked = cinematicHubEnabled,
                                    onToggle = onToggleCinematicHub,
                                )
                                HorizontalDivider(color = cardBorder)
                                DrawerSwitchRow(
                                    title = "Genre Blend",
                                    subtitle = "Tint backdrops using entry genres",
                                    checked = genreBlendEnabled,
                                    onToggle = onToggleGenreBlend,
                                )
                                HorizontalDivider(color = cardBorder)
                                DrawerSwitchRow(
                                    title = "Quick Preset Bar",
                                    subtitle = "One-tap preset strip inside library",
                                    checked = showQuickBar,
                                    onToggle = { LibraryUiPresetStore.setShowQuickBar(context, !showQuickBar) },
                                )
                                HorizontalDivider(color = cardBorder)
                                DrawerActionRow(
                                    icon = Icons.Outlined.Category,
                                    title = "Category Bar Style",
                                    subtitle = categoryBarCfg.summaryLabel(),
                                    tint = accentBlue,
                                    onClick = { showCategoryBarDialog = true },
                                )
                                HorizontalDivider(color = cardBorder)
                                DrawerActionRow(
                                    icon = Icons.Outlined.FilterList,
                                    title = "Top Bar Style",
                                    subtitle = topBarStyle.label,
                                    tint = accentBlue,
                                    onClick = { showTopBarStyleDialog = true },
                                )
                                HorizontalDivider(color = cardBorder)
                                DrawerSwitchRow(
                                    title = "Cover Border Effects",
                                    subtitle = "Animated glow perimeter on cards",
                                    checked = coverBordersEnabled,
                                    onToggle = {
                                        LibraryUiExtrasStore.setCoverBorderEffectsEnabled(context, !coverBordersEnabled)
                                    },
                                )
                                HorizontalDivider(color = cardBorder)
                                DrawerActionRow(
                                    icon = Icons.Outlined.Edit,
                                    title = "Navigation Bar Style",
                                    subtitle = "Customize bottom / floating nav bar",
                                    tint = accentBlue,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        onOpenNavBarStyle()
                                    },
                                )
                            }

                            DrawerSectionCard(
                                title = "AMBIENT EFFECTS",
                                cardBg = cardBg,
                                cardBorder = cardBorder,
                                accentColor = activeLibEffect.accentColor,
                            ) {
                                DrawerEffectRow(
                                    title = "$activeLibLabel Effect",
                                    subtitle = activeLibEffect.label,
                                    dotColor = activeLibEffect.accentColor,
                                    onClick = { showLibraryEffectDialog = true },
                                )
                                HorizontalDivider(color = cardBorder)
                                val catEffectSubtitle = when {
                                    activeCatEffect != null -> "$activeCatLabel: ${activeCatEffect.label}"
                                    catEffects.isNotEmpty() -> "${catEffects.size} customized"
                                    else -> "Inherit from library"
                                }
                                DrawerEffectRow(
                                    title = "Category Effects",
                                    subtitle = catEffectSubtitle,
                                    dotColor = activeCatEffect?.accentColor ?: Color(0xFF94A3B8),
                                    onClick = { showCategoryEffectChooser = true },
                                )
                                HorizontalDivider(color = cardBorder)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Effect Intensity",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        EffectIntensity.entries.forEach { level ->
                                            val active = effectIntensity == level
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (active) accentBlue.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                                border = BorderStroke(
                                                    width = 1.dp,
                                                    color = if (active) accentBlue.copy(alpha = 0.7f) else Color.Transparent,
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { AmbientEffectStore.setIntensity(context, level) },
                                            ) {
                                                Box(
                                                    modifier = Modifier.padding(vertical = 8.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = level.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (active) accentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        content = content,
    )

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    if (showPresetPickerDialog) {
        LibraryPresetPickerDialog(
            onDismissRequest = { showPresetPickerDialog = false },
            libraryPreferences = presetLibraryPreferences,
            activeCategory = activeCatObj,
            allowCinematicHub = true,
            onSelectCinematicHub = {
                if (!cinematicHubEnabled) {
                    onToggleCinematicHub()
                }
            },
            onOpenBackgroundPicker = { showCategoryBgDialog = true },
        )
    }

    if (showCategoryBgDialog) {
        CategoryBackgroundPickerDialog(
            onDismissRequest = { showCategoryBgDialog = false },
            activeCategory = activeCatObj,
            categoryManga = activeCategoryManga,
            activePreset = activeResolvedPreset,
            genreBlendEnabled = genreBlendEnabled,
        )
    }

    if (showCategoryBarDialog) {
        CategoryBarStyleDialog(
            onDismissRequest = { showCategoryBarDialog = false },
            activePreset = activeResolvedPreset,
            activeCategoryId = activeCategoryId,
        )
    }

    if (showTopBarStyleDialog) {
        AlertDialog(
            onDismissRequest = { showTopBarStyleDialog = false },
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
                                    showTopBarStyleDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = topBarStyle == style,
                                onClick = {
                                    LibraryUiExtrasStore.setTopBarStyle(context, style)
                                    showTopBarStyleDialog = false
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
                TextButton(onClick = { showTopBarStyleDialog = false }) { Text("Close") }
            },
        )
    }

    if (showLibraryEffectDialog) {
        AmbientEffectPickerDialog(
            title = "$activeLibLabel Effect",
            subtitle = "Applies across this library (unless overridden by category or manga)",
            selected = libEffects[activeLibrary] ?: AmbientEffectType.NONE,
            allowInherit = false,
            onSelect = { chosen ->
                AmbientEffectStore.setLibraryEffect(context, activeLibrary, chosen ?: AmbientEffectType.NONE)
            },
            onDismiss = { showLibraryEffectDialog = false },
        )
    }

    if (showCategoryEffectChooser) {
        AlertDialog(
            onDismissRequest = { showCategoryEffectChooser = false },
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
                                        showCategoryEffectChooser = false
                                        categoryEffectTarget = cat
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
                TextButton(onClick = { showCategoryEffectChooser = false }) {
                    Text("Close")
                }
            },
        )
    }

    val targetCat = categoryEffectTarget
    if (targetCat != null) {
        val catTitle = if (targetCat.isSystemCategory) "Default" else targetCat.name
        AmbientEffectPickerDialog(
            title = "$catTitle Effect",
            subtitle = "Overrides library effect for this category",
            selected = catEffects[targetCat.id],
            allowInherit = true,
            inheritLabel = "Inherit from Library",
            onSelect = { chosen ->
                AmbientEffectStore.setCategoryEffect(context, targetCat.id, chosen)
            },
            onDismiss = { categoryEffectTarget = null },
        )
    }

    if (showAddDialog) {
        var newName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Library") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    placeholder = { Text("Library name") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAddLibrary(newName)
                        showAddDialog = false
                    },
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    val targetLibrary = renamingLibrary
    if (targetLibrary != null) {
        var draftName by remember(targetLibrary.id) { mutableStateOf(targetLibrary.name) }

        AlertDialog(
            onDismissRequest = { renamingLibrary = null },
            title = { Text("Rename ${targetLibrary.name}") },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    singleLine = true,
                    placeholder = { Text("Library ${targetLibrary.id}") },
                    supportingText = { Text("Leave blank to reset to default") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameLibrary(targetLibrary.id, draftName)
                        renamingLibrary = null
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingLibrary = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    val libraryToDelete = deletingLibrary
    if (libraryToDelete != null) {
        AlertDialog(
            onDismissRequest = { deletingLibrary = null },
            title = { Text("Delete ${libraryToDelete.name}?") },
            text = { Text("Entries inside this library will stay in your app and in any other libraries they belong to.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteLibrary(libraryToDelete.id)
                        deletingLibrary = null
                    },
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingLibrary = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    val catEditLib = editingCategoriesLibrary
    if (catEditLib != null) {
        val userCategories = allCategories.filter { !it.isSystemCategory }
        val existingSet = libraryCategoryIds[catEditLib.id]
        var selectedIds by remember(catEditLib.id, existingSet) {
            mutableStateOf(existingSet ?: userCategories.mapTo(HashSet()) { it.id })
        }

        AlertDialog(
            onDismissRequest = { editingCategoriesLibrary = null },
            title = { Text("${catEditLib.name} Categories") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (userCategories.isEmpty()) {
                        Text(
                            text = "No custom categories created yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        userCategories.forEach { cat ->
                            val checked = cat.id in selectedIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedIds = if (checked) selectedIds - cat.id else selectedIds + cat.id
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        selectedIds = if (checked) selectedIds - cat.id else selectedIds + cat.id
                                    },
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSetLibraryCategories(catEditLib.id, selectedIds)
                        editingCategoriesLibrary = null
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                Row {
                    if (existingSet != null) {
                        TextButton(
                            onClick = {
                                onSetLibraryCategories(catEditLib.id, null)
                                editingCategoriesLibrary = null
                            },
                        ) {
                            Text("Show All")
                        }
                    }
                    TextButton(onClick = { editingCategoriesLibrary = null }) {
                        Text("Cancel")
                    }
                }
            },
        )
    }

    if (showCrossCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showCrossCategoryDialog = false },
            title = { Text("Category Across All Libraries") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectCrossLibraryCategory(null)
                                showCrossCategoryDialog = false
                                scope.launch { drawerState.close() }
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = crossLibraryCategoryId == null,
                            onClick = {
                                onSelectCrossLibraryCategory(null)
                                showCrossCategoryDialog = false
                                scope.launch { drawerState.close() }
                            },
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Off (Active library only)",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    allCategories.forEach { cat ->
                        val label = if (cat.isSystemCategory) "Default" else cat.name
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectCrossLibraryCategory(cat.id)
                                    showCrossCategoryDialog = false
                                    scope.launch { drawerState.close() }
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = crossLibraryCategoryId == cat.id,
                                onClick = {
                                    onSelectCrossLibraryCategory(cat.id)
                                    showCrossCategoryDialog = false
                                    scope.launch { drawerState.close() }
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCrossCategoryDialog = false }) {
                    Text("Close")
                }
            },
        )
    }

    if (showStatusFilterDialog) {
        val statusOptions: List<Pair<Int?, String>> = listOf(
            null to "All statuses",
            SManga.ONGOING to "Ongoing",
            SManga.COMPLETED to "Completed",
            SManga.ON_HIATUS to "On Hiatus",
            SManga.CANCELLED to "Cancelled",
            SManga.PUBLISHING_FINISHED to "Publishing Finished",
            SManga.LICENSED to "Licensed",
            SManga.UNKNOWN to "Unknown",
        )
        AlertDialog(
            onDismissRequest = { showStatusFilterDialog = false },
            title = { Text("Filter by Status") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    statusOptions.forEach { (code, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectStatusFilter(code)
                                    showStatusFilterDialog = false
                                    scope.launch { drawerState.close() }
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = statusFilter == code,
                                onClick = {
                                    onSelectStatusFilter(code)
                                    showStatusFilterDialog = false
                                    scope.launch { drawerState.close() }
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStatusFilterDialog = false }) {
                    Text("Close")
                }
            },
        )
    }

    if (showUnlockSecretDialog) {
        var pinInput by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showUnlockSecretDialog = false },
            title = { Text("Unlock Secret Library") },
            text = {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { input ->
                        if (input.length <= 4 && input.all { it.isDigit() }) {
                            pinInput = input
                            pinError = false
                        }
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    placeholder = { Text("4-digit PIN") },
                    isError = pinError,
                    supportingText = {
                        if (pinError) Text("Incorrect PIN") else Text("Enter your 4-digit PIN")
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = pinInput.length == 4,
                    onClick = {
                        if (onUnlockSecretWithPin(pinInput)) {
                            showUnlockSecretDialog = false
                            scope.launch { drawerState.close() }
                        } else {
                            pinError = true
                            pinInput = ""
                        }
                    },
                ) {
                    Text("Unlock")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUnlockSecretDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showSetPinDialog) {
        var pin1 by remember { mutableStateOf("") }
        var pin2 by remember { mutableStateOf("") }
        val mismatch = pin2.length == 4 && pin1 != pin2
        val validPin = pin1.length == 4 && pin1 == pin2

        AlertDialog(
            onDismissRequest = {
                showSetPinDialog = false
                pendingSecretLibraryId = null
            },
            title = { Text(if (hasSecretPin) "Change Secret PIN" else "Set 4-Digit Secret PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pin1,
                        onValueChange = { input ->
                            if (input.length <= 4 && input.all { it.isDigit() }) pin1 = input
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        placeholder = { Text("Enter 4-digit PIN") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = pin2,
                        onValueChange = { input ->
                            if (input.length <= 4 && input.all { it.isDigit() }) pin2 = input
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        placeholder = { Text("Confirm 4-digit PIN") },
                        isError = mismatch,
                        supportingText = {
                            if (mismatch) {
                                Text("PINs do not match")
                            } else {
                                Text("Long-press the Libraries header or floating bubble to unlock.")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = validPin,
                    onClick = {
                        onSetSecretPin(pin1)
                        pendingSecretLibraryId?.let { libId ->
                            onSetLibrarySecret(libId, true)
                        }
                        pendingSecretLibraryId = null
                        showSetPinDialog = false
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingSecretLibraryId = null
                        showSetPinDialog = false
                    },
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun DrawerSectionCard(
    title: String,
    cardBg: Color,
    cardBorder: Color,
    accentColor: Color,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(12.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accentColor),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp,
                color = accentColor,
            )
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun DrawerActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun DrawerEffectRow(
    title: String,
    subtitle: String,
    dotColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(dotColor.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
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
private fun DrawerSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
        )
    }
}

@Composable
internal fun ChangeLibraryDialog(
    initialSelection: List<CheckboxState<LibraryViewModel.CustomLibrary>>,
    onDismissRequest: () -> Unit,
    onConfirm: (include: List<Int>, exclude: List<Int>) -> Unit,
) {
    var selection by remember(initialSelection) { mutableStateOf(initialSelection) }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text("Set Libraries") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                selection.forEachIndexed { index, checkboxState ->
                    val toggleableState = when (checkboxState) {
                        is CheckboxState.State.Checked -> ToggleableState.On
                        is CheckboxState.State.None -> ToggleableState.Off
                        is CheckboxState.TriState.Include -> ToggleableState.On
                        is CheckboxState.TriState.Exclude -> ToggleableState.Indeterminate
                        is CheckboxState.TriState.None -> ToggleableState.Off
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selection = selection.toMutableList().apply {
                                    this[index] = checkboxState.next()
                                }
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TriStateCheckbox(
                            state = toggleableState,
                            onClick = {
                                selection = selection.toMutableList().apply {
                                    this[index] = checkboxState.next()
                                }
                            },
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = checkboxState.value.name,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val include = selection
                        .filter { it is CheckboxState.State.Checked || it is CheckboxState.TriState.Include }
                        .map { it.value.id }
                    val exclude = selection
                        .filter { it is CheckboxState.State.None || it is CheckboxState.TriState.None }
                        .map { it.value.id }
                    onConfirm(include, exclude)
                    onDismissRequest()
                },
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text("Cancel")
            }
        },
    )
}

@Composable
internal fun FilteredLibraryTopBar(
    selectionMode: Boolean,
    selectedCount: Int,
    selectedCommonRank: Int?,
    hasAnySelectedRank: Boolean,
    selectedCommonStatus: Int? = null,
    hasAnySelectedStatus: Boolean = false,
    isSearching: Boolean,
    onOpenDrawer: () -> Unit,
    onSetLibraries: () -> Unit,
    onAssignRank: (Int?) -> Unit,
    onSetStatus: (Int?) -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenFilter: () -> Unit = {},
    onQuickRefresh: () -> Unit = {},
    hasActiveFilters: Boolean = false,
    activePreset: LibraryUiPreset = LibraryUiPreset.CLASSIC,
    inlineCategoryBar: (@Composable () -> Unit)? = null,
    barOpacity: Float? = null,
    forceInlineCapsule: Boolean = false,
    inlineIconsOnLeft: Boolean? = null,
    inlineCapsuleCornerDp: Int? = null,
    inlineShowBorder: Boolean = true,
    inlineNoContainer: Boolean = false,
    toolbar: @Composable () -> Unit,
) {
    val context = LocalContext.current
    remember(context) { LibraryUiExtrasStore.ensureLoaded(context) }
    val topBarStyle by LibraryUiExtrasStore.topBarStyle.collectAsState()

    var showRankDialog by remember { mutableStateOf(false) }
    var showStatusDialog by remember { mutableStateOf(false) }
    val isClassic = activePreset == LibraryUiPreset.CLASSIC || activePreset.isFullHub
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val baseGlass = if (isClassic) {
        if (isDark) Color(0xFF0D1017) else MaterialTheme.colorScheme.surface
    } else {
        activePreset.spec.tabSurface.copy(alpha = 1f)
    }
    val effectiveOpacity = (barOpacity ?: if (isClassic) if (isDark) 0.88f else 0.95f else activePreset.spec.tabSurface.alpha).coerceIn(0f, 1f)
    val borderScale = (0.25f + 0.75f * effectiveOpacity).coerceIn(0f, 1f)
    val topBarGlass = baseGlass.copy(alpha = effectiveOpacity)
    val rawBorder = if (isClassic) {
        if (isDark) Color(0xFF38BDF8).copy(alpha = 0.28f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.50f)
    } else {
        activePreset.spec.tabBorder
    }
    val topBarBorder = rawBorder.copy(alpha = rawBorder.alpha * borderScale)
    val accentBlue = if (isClassic) {
        if (isDark) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary
    } else {
        activePreset.spec.primary
    }
    val iconTint = if (isClassic) {
        if (isDark) Color.White else MaterialTheme.colorScheme.onSurface
    } else {
        activePreset.spec.onSurface
    }
    val capsuleCorner = (inlineCapsuleCornerDp ?: if (isClassic) 22 else activePreset.spec.tabCornerDp.coerceAtLeast(2)).dp
    val capsuleElevation = if (activePreset.spec.disableAnimations || effectiveOpacity < 0.12f) 0.dp else 6.dp
    val useInlineCapsule = !selectionMode && !isSearching && (
        forceInlineCapsule ||
            topBarStyle == LibraryTopBarStyle.CORNER_RIGHT ||
            topBarStyle == LibraryTopBarStyle.CORNER_LEFT
        )
    val iconsOnLeft = inlineIconsOnLeft ?: (topBarStyle == LibraryTopBarStyle.CORNER_LEFT)

    Column(modifier = Modifier.fillMaxWidth()) {
        if (useInlineCapsule) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val fourIconCapsule: @Composable () -> Unit = {
                    Surface(
                        shape = RoundedCornerShape(capsuleCorner),
                        color = topBarGlass,
                        border = if (inlineShowBorder) BorderStroke(1.dp, topBarBorder) else null,
                        shadowElevation = capsuleElevation,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = onOpenDrawer,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Menu,
                                    contentDescription = "Libraries",
                                    tint = accentBlue,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            IconButton(
                                onClick = onOpenSearch,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = "Search",
                                    tint = iconTint,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            IconButton(
                                onClick = onOpenFilter,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FilterList,
                                    contentDescription = "Filter",
                                    tint = if (hasActiveFilters) accentBlue else iconTint,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            IconButton(
                                onClick = onQuickRefresh,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Reload Library",
                                    tint = iconTint,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                    }
                }

                val categorySlot: @Composable () -> Unit = {
                    if (inlineCategoryBar != null) {
                        if (inlineNoContainer) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                inlineCategoryBar()
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(capsuleCorner),
                                color = topBarGlass,
                                border = if (inlineShowBorder) BorderStroke(1.dp, topBarBorder) else null,
                                shadowElevation = capsuleElevation,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    inlineCategoryBar()
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                if (iconsOnLeft) {
                    fourIconCapsule()
                    categorySlot()
                } else {
                    categorySlot()
                    fourIconCapsule()
                }
            }
        } else {
            val isFloating = topBarStyle == LibraryTopBarStyle.FLOATING || topBarStyle == LibraryTopBarStyle.FLOATING_CARD
            val barShape = when (topBarStyle) {
                LibraryTopBarStyle.FLOATING -> RoundedCornerShape(24.dp)
                LibraryTopBarStyle.FLOATING_CARD -> RoundedCornerShape(18.dp)
                else -> RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)
            }
            Surface(
                shape = barShape,
                color = if (topBarStyle == LibraryTopBarStyle.FLOATING_CARD && isDark) Color(0xFF141823).copy(alpha = effectiveOpacity) else topBarGlass,
                border = if (inlineShowBorder) BorderStroke(1.dp, topBarBorder) else null,
                shadowElevation = if (effectiveOpacity < 0.12f) 0.dp else if (isFloating) 10.dp else 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isFloating) Modifier.padding(horizontal = 12.dp, vertical = 4.dp) else Modifier),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    toolbar()
                    if (!selectionMode && !isSearching) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .width(160.dp)
                                .height(64.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onOpenDrawer,
                                ),
                        )
                    }
                }
            }
        }
        if (selectionMode) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isDark) Color(0xFF141823) else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, topBarBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TextButton(
                        onClick = onSetLibraries,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.DriveFileMove,
                            contentDescription = null,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Set Libraries",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(
                        onClick = { showRankDialog = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowUp,
                            contentDescription = null,
                        )
                        Spacer(Modifier.width(6.dp))
                        val rankLabel = if (selectedCommonRank != null) {
                            "Rank #$selectedCommonRank"
                        } else {
                            "Assign Rank"
                        }
                        Text(
                            text = rankLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(
                        onClick = { showStatusDialog = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Flag,
                            contentDescription = null,
                        )
                        Spacer(Modifier.width(4.dp))
                        val statusBtnLabel = if (selectedCommonStatus != null) {
                            statusLabel(selectedCommonStatus)
                        } else {
                            "Status"
                        }
                        Text(
                            text = statusBtnLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    if (showRankDialog) {
        var rankText by remember(selectedCommonRank, selectedCount) {
            mutableStateOf(selectedCommonRank?.toString().orEmpty())
        }
        val parsedRank = rankText.trim().toIntOrNull()
        val isInputValid = rankText.isBlank() || (parsedRank != null && parsedRank >= 0)

        AlertDialog(
            onDismissRequest = { showRankDialog = false },
            title = {
                Text(
                    if (selectedCount == 1) "Assign Rank" else "Assign Rank ($selectedCount selected)",
                )
            },
            text = {
                OutlinedTextField(
                    value = rankText,
                    onValueChange = { input ->
                        if (input.length <= 7 && input.all { it.isDigit() }) {
                            rankText = input
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    placeholder = { Text("1, 2, 3...") },
                    supportingText = {
                        Text("Lower rank appears higher (e.g. 1 is top). Leave blank to remove rank.")
                    },
                    isError = !isInputValid,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = isInputValid,
                    onClick = {
                        onAssignRank(if (rankText.isBlank()) null else parsedRank)
                        showRankDialog = false
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                Row {
                    if (hasAnySelectedRank) {
                        TextButton(
                            onClick = {
                                onAssignRank(null)
                                showRankDialog = false
                            },
                        ) {
                            Text("Clear")
                        }
                    }
                    TextButton(onClick = { showRankDialog = false }) {
                        Text("Cancel")
                    }
                }
            },
        )
    }

    if (showStatusDialog) {
        val statusOptions: List<Pair<Int?, String>> = listOf(
            null to "Website (Automatic)",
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
            title = {
                Text(
                    if (selectedCount == 1) "Set Status" else "Set Status ($selectedCount selected)",
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    statusOptions.forEach { (code, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSetStatus(code)
                                    showStatusDialog = false
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = (code == null && !hasAnySelectedStatus) || (code != null && selectedCommonStatus == code),
                                onClick = {
                                    onSetStatus(code)
                                    showStatusDialog = false
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStatusDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}
