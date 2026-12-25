@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

internal fun resolveFilteredLibraryTitle(
    defaultTitle: String,
    activeLibrary: Int,
    library1Name: String,
    library2Name: String,
): String {
    return when (activeLibrary) {
        2 -> library2Name
        else -> if (library1Name != "Library 1") library1Name else defaultTitle
    }
}

@Composable
internal fun FilteredLibraryDrawer(
    drawerState: DrawerState,
    activeLibrary: Int,
    library1Name: String,
    library2Name: String,
    gesturesEnabled: Boolean,
    onSelectLibrary: (Int) -> Unit,
    onRenameLibrary: (Int, String) -> Unit,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var renamingLibrary by remember { mutableStateOf<Int?>(null) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = gesturesEnabled,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(280.dp),
            ) {
                Text(
                    text = "Libraries",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                )
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))

                NavigationDrawerItem(
                    label = {
                        Text(
                            text = library1Name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    selected = activeLibrary == 1,
                    onClick = {
                        onSelectLibrary(1)
                        scope.launch { drawerState.close() }
                    },
                    icon = if (activeLibrary == 1) {
                        { Icon(Icons.Outlined.Check, contentDescription = null) }
                    } else {
                        null
                    },
                    badge = {
                        IconButton(onClick = { renamingLibrary = 1 }) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Rename Library 1",
                            )
                        }
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                )

                NavigationDrawerItem(
                    label = {
                        Text(
                            text = library2Name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    selected = activeLibrary == 2,
                    onClick = {
                        onSelectLibrary(2)
                        scope.launch { drawerState.close() }
                    },
                    icon = if (activeLibrary == 2) {
                        { Icon(Icons.Outlined.Check, contentDescription = null) }
                    } else {
                        null
                    },
                    badge = {
                        IconButton(onClick = { renamingLibrary = 2 }) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Rename Library 2",
                            )
                        }
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                )

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Swipe from the left edge or tap the title to open this drawer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
        },
        content = content,
    )

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    val targetLibrary = renamingLibrary
    if (targetLibrary != null) {
        val currentName = if (targetLibrary == 1) library1Name else library2Name
        var draftName by remember(targetLibrary) { mutableStateOf(currentName) }

        AlertDialog(
            onDismissRequest = { renamingLibrary = null },
            title = { Text("Rename Library $targetLibrary") },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    singleLine = true,
                    placeholder = { Text("Library $targetLibrary") },
                    supportingText = { Text("Leave blank to reset to default") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameLibrary(targetLibrary, draftName)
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
}

@Composable
internal fun FilteredLibraryTopBar(
    selectionMode: Boolean,
    selectedCount: Int,
    isSearching: Boolean,
    targetLibraryName: String,
    onOpenDrawer: () -> Unit,
    onMoveSelection: () -> Unit,
    toolbar: @Composable () -> Unit,
) {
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
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onMoveSelection,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.DriveFileMove,
                            contentDescription = null,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Move $selectedCount selected to $targetLibraryName",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
