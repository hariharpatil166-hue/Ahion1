@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DrawerState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.source.model.SManga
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
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var renamingLibrary by remember { mutableStateOf<LibraryViewModel.CustomLibrary?>(null) }
    var deletingLibrary by remember { mutableStateOf<LibraryViewModel.CustomLibrary?>(null) }
    var editingCategoriesLibrary by remember { mutableStateOf<LibraryViewModel.CustomLibrary?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showCrossCategoryDialog by remember { mutableStateOf(false) }
    var showStatusFilterDialog by remember { mutableStateOf(false) }
    var showUnlockSecretDialog by remember { mutableStateOf(false) }
    var pendingSecretLibraryId by remember { mutableStateOf<Int?>(null) }
    var showSetPinDialog by remember { mutableStateOf(false) }

    val activeLibObj = libraries.firstOrNull { it.id == activeLibrary }
    val activeCrossCatName = crossLibraryCategoryId?.let { id ->
        allCategories.firstOrNull { it.id == id }?.let {
            if (it.isSystemCategory) "Default" else it.name
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = gesturesEnabled,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(280.dp),
            ) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = "Libraries",
                        style = MaterialTheme.typography.titleMedium,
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
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                    )
                    HorizontalDivider()
                    Spacer(Modifier.height(8.dp))

                    libraries.forEach { lib ->
                        NavigationDrawerItem(
                            label = {
                                Text(
                                    text = if (lib.isSecret) "${lib.name} (Secret)" else lib.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            selected = crossLibraryCategoryId == null && activeLibrary == lib.id,
                            onClick = {
                                if (crossLibraryCategoryId != null) {
                                    onSelectCrossLibraryCategory(null)
                                }
                                onSelectLibrary(lib.id)
                                scope.launch { drawerState.close() }
                            },
                            icon = if (crossLibraryCategoryId == null && activeLibrary == lib.id) {
                                { Icon(Icons.Outlined.Check, contentDescription = null) }
                            } else {
                                null
                            },
                            badge = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { renamingLibrary = lib }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "Rename ${lib.name}",
                                        )
                                    }
                                    if (lib.id != 1) {
                                        IconButton(
                                            onClick = {
                                                if (lib.isSecret) {
                                                    onSetLibrarySecret(lib.id, false)
                                                } else if (!hasSecretPin) {
                                                    pendingSecretLibraryId = lib.id
                                                    showSetPinDialog = true
                                                } else {
                                                    onSetLibrarySecret(lib.id, true)
                                                }
                                            },
                                        ) {
                                            Icon(
                                                imageVector = if (lib.isSecret) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                                                contentDescription = if (lib.isSecret) "Make Normal" else "Make Secret",
                                            )
                                        }
                                        IconButton(onClick = { deletingLibrary = lib }) {
                                            Icon(
                                                imageVector = Icons.Outlined.Delete,
                                                contentDescription = "Delete ${lib.name}",
                                            )
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                        )
                    }

                    NavigationDrawerItem(
                        label = { Text("Add Library") },
                        selected = false,
                        onClick = { showAddDialog = true },
                        icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    )

                    if (activeLibObj != null) {
                        val assignedCount = libraryCategoryIds[activeLibObj.id]?.size
                        val catSubtitle = if (assignedCount == null) "All" else "$assignedCount selected"
                        NavigationDrawerItem(
                            label = {
                                Column {
                                    Text(
                                        text = "${activeLibObj.name} Categories",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = catSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            selected = false,
                            onClick = { editingCategoriesLibrary = activeLibObj },
                            icon = { Icon(Icons.Outlined.Category, contentDescription = null) },
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(8.dp))

                    NavigationDrawerItem(
                        label = {
                            Column {
                                Text(
                                    text = "Category Across All Libraries",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = activeCrossCatName ?: "Off (Active library only)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (activeCrossCatName != null) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        },
                        selected = crossLibraryCategoryId != null,
                        onClick = { showCrossCategoryDialog = true },
                        icon = { Icon(Icons.Outlined.FilterList, contentDescription = null) },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    )

                    NavigationDrawerItem(
                        label = {
                            Column {
                                Text(
                                    text = "Filter by Status",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = statusFilter?.let { statusLabel(it) } ?: "All statuses",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (statusFilter != null) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        },
                        selected = statusFilter != null,
                        onClick = { showStatusFilterDialog = true },
                        icon = { Icon(Icons.Outlined.Flag, contentDescription = null) },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    )

                    if (unlockedSecretSession && hasSecretLibrary) {
                        Spacer(Modifier.height(4.dp))
                        NavigationDrawerItem(
                            label = { Text("Lock Secret Libraries") },
                            selected = false,
                            onClick = {
                                onLockSecretLibraries()
                                scope.launch { drawerState.close() }
                            },
                            icon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                        )
                        NavigationDrawerItem(
                            label = { Text(if (hasSecretPin) "Change Secret PIN" else "Set Secret PIN") },
                            selected = false,
                            onClick = {
                                pendingSecretLibraryId = null
                                showSetPinDialog = true
                            },
                            icon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider()

                    Text(
                        text = "Custom Ranking ($rankedCount ranked)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleSortByRank() }
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Sort by Rank",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = "Lower rank appears higher",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = sortByRank,
                            onCheckedChange = { onToggleSortByRank() },
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleRankedOnly() }
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Ranked Only",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = "Hide unranked entries",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = rankedOnly,
                            onCheckedChange = { onToggleRankedOnly() },
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = "Cinematic Experience",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleCinematicHub() }
                            .padding(horizontal = 24.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Cinematic Media Hub",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = "Obsidian spotlight & library swimlanes",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = cinematicHubEnabled,
                            onCheckedChange = { onToggleCinematicHub() },
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleGenreBlend() }
                            .padding(horizontal = 24.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Genre-Blended Backdrops",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = "Ambient genre colors in Details & Reader",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = genreBlendEnabled,
                            onCheckedChange = { onToggleGenreBlend() },
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    NavigationDrawerItem(
                        label = { Text("Navigation Bar Style") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onOpenNavBarStyle()
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    )

                    Text(
                        text = "Long-press any entry to assign rank or set libraries. Long-press any nav icon to change bar layout.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    )
                }
            }
        },
        content = content,
    )

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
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
                                Text("Long-press the \"Libraries\" header to unlock after locking.")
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
    toolbar: @Composable () -> Unit,
) {
    var showRankDialog by remember { mutableStateOf(false) }
    var showStatusDialog by remember { mutableStateOf(false) }

    Column {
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
        if (selectionMode) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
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
