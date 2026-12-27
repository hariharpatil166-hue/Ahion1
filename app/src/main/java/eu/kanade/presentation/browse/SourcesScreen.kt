@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.presentation.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.sp
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.browse.components.BaseSourceItem
import eu.kanade.presentation.browse.components.SourceIcon
import eu.kanade.presentation.browse.components.SourceTypeBadge
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.ui.browse.source.SourcesViewModel
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceViewModel.Listing
import eu.kanade.tachiyomi.util.system.LocaleHelper
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.Label
import mihon.icons.materialsymbols.rounded.Delete
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.Keep
import mihon.icons.materialsymbols.roundedfilled.Keep
import tachiyomi.domain.source.model.Pin
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.SECONDARY_ALPHA
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.components.material.topSmallPaddingValues
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.theme.header
import tachiyomi.presentation.core.util.plus
import tachiyomi.source.local.isLocal

private enum class SourcesLayoutMode(val label: String) {
    CARDS("Cards"),
    GRID("Grid"),
    COMPACT("Compact"),
}

private object BrowseUiPrefs {
    private const val PREFS_NAME = "tsundoku_browse_ui"
    private const val KEY_LAYOUT = "sources_layout"

    fun getLayout(context: Context): SourcesLayoutMode {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAYOUT, null)
        return SourcesLayoutMode.entries.firstOrNull { it.name == raw } ?: SourcesLayoutMode.CARDS
    }

    fun setLayout(context: Context, mode: SourcesLayoutMode) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAYOUT, mode.name)
            .apply()
    }
}

private data class SourceSection(
    val header: SourceUiModel.Header?,
    val items: List<SourceUiModel.Item>,
)

private fun buildSourceSections(
    items: List<SourceUiModel>,
    query: String,
    context: Context,
): List<SourceSection> {
    val trimmed = query.trim()
    val sections = mutableListOf<SourceSection>()
    var currentHeader: SourceUiModel.Header? = null
    var currentItems = mutableListOf<SourceUiModel.Item>()

    fun flush() {
        if (currentItems.isNotEmpty()) {
            sections.add(SourceSection(currentHeader, currentItems.toList()))
            currentItems = mutableListOf()
        }
    }

    for (model in items) {
        when (model) {
            is SourceUiModel.Header -> {
                flush()
                currentHeader = model
            }
            is SourceUiModel.Item -> {
                if (trimmed.isEmpty()) {
                    currentItems.add(model)
                } else {
                    val langDisplay = LocaleHelper.getSourceDisplayName(model.source.lang, context)
                    val matches = model.source.name.contains(trimmed, ignoreCase = true) ||
                        model.source.visualName.contains(trimmed, ignoreCase = true) ||
                        langDisplay.contains(trimmed, ignoreCase = true) ||
                        model.sectionKey.contains(trimmed, ignoreCase = true)
                    if (matches) {
                        currentItems.add(model)
                    }
                }
            }
        }
    }
    flush()
    return sections
}

@Composable
fun SourcesScreen(
    state: SourcesViewModel.State,
    contentPadding: PaddingValues,
    onClickItem: (Source, Listing) -> Unit,
    onClickPin: (Source) -> Unit,
    onLongClickPin: (Source) -> Unit,
    onRemoveFromGroup: (Source, String) -> Unit,
    onLongClickItem: (Source) -> Unit,
) {
    val context = LocalContext.current
    var layoutMode by remember { mutableStateOf(BrowseUiPrefs.getLayout(context)) }
    var quickFilter by remember { mutableStateOf("") }

    when {
        state.isLoading -> LoadingScreen(Modifier.padding(contentPadding))
        state.isEmpty -> EmptyScreen(
            stringRes = MR.strings.source_empty_screen,
            modifier = Modifier.padding(contentPadding),
        )
        else -> {
            val sections = remember(state.items, quickFilter) {
                buildSourceSections(state.items, quickFilter, context)
            }

            val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            val screenBg = if (isDark) Color(0xFF0B0C10) else Color(0xFFF3F5F9)
            val cardBg = if (isDark) Color(0xFF141823) else MaterialTheme.colorScheme.surface
            val cardBorder = if (isDark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

            ScrollbarLazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(screenBg),
                contentPadding = contentPadding + topSmallPaddingValues + PaddingValues(bottom = 92.dp),
            ) {
                item(key = "sources-ui-controls", contentType = "controls") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = quickFilter,
                            onValueChange = { quickFilter = it },
                            placeholder = { Text("Quick filter sources...") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            trailingIcon = {
                                if (quickFilter.isNotEmpty()) {
                                    IconButton(onClick = { quickFilter = "" }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Clear filter",
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SourcesLayoutMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = layoutMode == mode,
                                    onClick = {
                                        layoutMode = mode
                                        BrowseUiPrefs.setLayout(context, mode)
                                    },
                                    leadingIcon = when (mode) {
                                        SourcesLayoutMode.GRID -> {
                                            { Icon(Icons.Outlined.GridView, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        }
                                        SourcesLayoutMode.COMPACT -> {
                                            { Icon(Icons.Outlined.ViewList, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        }
                                        SourcesLayoutMode.CARDS -> null
                                    },
                                    label = { Text(mode.label) },
                                )
                            }
                        }
                    }
                    }
                }

                if (sections.isEmpty()) {
                    item(key = "sources-empty-filter") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No sources match \"$quickFilter\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    sections.forEachIndexed { sectionIndex, section ->
                        section.header?.let { header ->
                            item(
                                key = "header-$sectionIndex-${header.language}-${header.isGroup}",
                                contentType = "header",
                            ) {
                                SourceHeader(
                                    modifier = Modifier.animateItem(),
                                    language = header.language,
                                    isGroup = header.isGroup,
                                    count = section.items.size,
                                )
                            }
                        }

                        when (layoutMode) {
                            SourcesLayoutMode.CARDS -> {
                                items(
                                    items = section.items,
                                    contentType = { "card-item" },
                                    key = { "source-card-$sectionIndex-${it.sectionKey}-${it.source.key()}" },
                                ) { model ->
                                    SourceCardItem(
                                        modifier = Modifier.animateItem(),
                                        source = model.source,
                                        hasDefaultPreset = model.hasDefaultPreset,
                                        groupSection = model.sectionKey.ifEmpty { null },
                                        onClickItem = onClickItem,
                                        onLongClickItem = onLongClickItem,
                                        onClickPin = onClickPin,
                                        onLongClickPin = onLongClickPin,
                                        onRemoveFromGroup = onRemoveFromGroup,
                                    )
                                }
                            }

                            SourcesLayoutMode.GRID -> {
                                val rows = section.items.chunked(2)
                                items(
                                    items = rows,
                                    contentType = { "grid-row" },
                                    key = { pair ->
                                        "source-grid-$sectionIndex-" + pair.joinToString("_") { "${it.sectionKey}-${it.source.key()}" }
                                    },
                                ) { rowItems ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 4.dp)
                                            .animateItem(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        rowItems.forEach { model ->
                                            SourceGridCard(
                                                source = model.source,
                                                hasDefaultPreset = model.hasDefaultPreset,
                                                groupSection = model.sectionKey.ifEmpty { null },
                                                onClickItem = onClickItem,
                                                onLongClickItem = onLongClickItem,
                                                onClickPin = onClickPin,
                                                onLongClickPin = onLongClickPin,
                                                onRemoveFromGroup = onRemoveFromGroup,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        if (rowItems.size == 1) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }

                            SourcesLayoutMode.COMPACT -> {
                                items(
                                    items = section.items,
                                    contentType = { "compact-item" },
                                    key = { "source-compact-$sectionIndex-${it.sectionKey}-${it.source.key()}" },
                                ) { model ->
                                    SourceItem(
                                        modifier = Modifier.animateItem(),
                                        source = model.source,
                                        hasDefaultPreset = model.hasDefaultPreset,
                                        groupSection = model.sectionKey.ifEmpty { null },
                                        onClickItem = onClickItem,
                                        onLongClickItem = onLongClickItem,
                                        onClickPin = onClickPin,
                                        onLongClickPin = onLongClickPin,
                                        onRemoveFromGroup = onRemoveFromGroup,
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

@Composable
private fun SourceHeader(
    language: String,
    modifier: Modifier = Modifier,
    isGroup: Boolean = false,
    count: Int? = null,
) {
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val accent = if (isDark) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary
    val label = if (isGroup) language else LocaleHelper.getSourceDisplayName(language, context)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(13.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent),
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.0.sp,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (count != null) {
            Surface(
                shape = RoundedCornerShape(50),
                color = accent.copy(alpha = 0.16f),
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun SourceCardItem(
    source: Source,
    hasDefaultPreset: Boolean,
    groupSection: String?,
    onClickItem: (Source, Listing) -> Unit,
    onLongClickItem: (Source) -> Unit,
    onClickPin: (Source) -> Unit,
    onLongClickPin: (Source) -> Unit,
    onRemoveFromGroup: (Source, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val shape = RoundedCornerShape(18.dp)

    Surface(
        shape = shape,
        color = if (isDark) Color(0xFF141823) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (isDark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(shape)
            .combinedClickable(
                onClick = { onClickItem(source, Listing.Popular) },
                onLongClick = { onLongClickItem(source) },
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SourceIcon(
                source = source,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp)),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = source.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    SourceTypeBadge(source = source)
                }
                if (source.lang.isNotEmpty()) {
                    Text(
                        text = LocaleHelper.getSourceDisplayName(source.lang, context),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (hasDefaultPreset) {
                IconButton(
                    onClick = { onClickItem(source, Listing.Search(query = null, filters = FilterList())) },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.FilterList,
                        tint = MaterialTheme.colorScheme.primary,
                        contentDescription = stringResource(MR.strings.action_filter),
                    )
                }
            }

            if (source.supportsLatest) {
                FilledTonalButton(
                    onClick = { onClickItem(source, Listing.Latest) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(32.dp),
                ) {
                    Text(
                        text = stringResource(MR.strings.latest),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            SourcePinButton(
                source = source,
                groupSection = groupSection,
                onClickPin = onClickPin,
                onLongClickPin = onLongClickPin,
                onRemoveFromGroup = onRemoveFromGroup,
            )
        }
    }
}

@Composable
private fun SourceGridCard(
    source: Source,
    hasDefaultPreset: Boolean,
    groupSection: String?,
    onClickItem: (Source, Listing) -> Unit,
    onLongClickItem: (Source) -> Unit,
    onClickPin: (Source) -> Unit,
    onLongClickPin: (Source) -> Unit,
    onRemoveFromGroup: (Source, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val shape = RoundedCornerShape(18.dp)

    Surface(
        shape = shape,
        color = if (isDark) Color(0xFF141823) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (isDark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        ),
        modifier = modifier
            .clip(shape)
            .combinedClickable(
                onClick = { onClickItem(source, Listing.Popular) },
                onLongClick = { onLongClickItem(source) },
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SourceIcon(
                    source = source,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
                SourcePinButton(
                    source = source,
                    groupSection = groupSection,
                    onClickPin = onClickPin,
                    onLongClickPin = onLongClickPin,
                    onRemoveFromGroup = onRemoveFromGroup,
                )
            }

            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = source.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    SourceTypeBadge(source = source)
                }
                if (source.lang.isNotEmpty()) {
                    Text(
                        text = LocaleHelper.getSourceDisplayName(source.lang, context),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (source.supportsLatest) {
                    FilledTonalButton(
                        onClick = { onClickItem(source, Listing.Latest) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(30.dp),
                    ) {
                        Text(
                            text = stringResource(MR.strings.latest),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    }
                } else {
                    Spacer(Modifier.height(30.dp).weight(1f))
                }

                if (hasDefaultPreset) {
                    IconButton(
                        onClick = { onClickItem(source, Listing.Search(query = null, filters = FilterList())) },
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.FilterList,
                            tint = MaterialTheme.colorScheme.primary,
                            contentDescription = stringResource(MR.strings.action_filter),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceItem(
    source: Source,
    hasDefaultPreset: Boolean,
    groupSection: String?,
    onClickItem: (Source, Listing) -> Unit,
    onLongClickItem: (Source) -> Unit,
    onClickPin: (Source) -> Unit,
    onLongClickPin: (Source) -> Unit,
    onRemoveFromGroup: (Source, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BaseSourceItem(
        modifier = modifier,
        source = source,
        onClickItem = { onClickItem(source, Listing.Popular) },
        onLongClickItem = { onLongClickItem(source) },
        action = {
            if (hasDefaultPreset) {
                IconButton(onClick = { onClickItem(source, Listing.Search(query = null, filters = FilterList())) }) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.FilterList,
                        tint = MaterialTheme.colorScheme.primary,
                        contentDescription = stringResource(MR.strings.action_filter),
                    )
                }
            }
            if (source.supportsLatest) {
                TextButton(onClick = { onClickItem(source, Listing.Latest) }) {
                    Text(
                        text = stringResource(MR.strings.latest),
                        style = LocalTextStyle.current.copy(
                            color = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
            }
            SourcePinButton(
                source = source,
                groupSection = groupSection,
                onClickPin = onClickPin,
                onLongClickPin = onLongClickPin,
                onRemoveFromGroup = onRemoveFromGroup,
            )
        },
    )
}

@Composable
private fun SourcePinButton(
    source: Source,
    groupSection: String?,
    onClickPin: (Source) -> Unit,
    onLongClickPin: (Source) -> Unit,
    onRemoveFromGroup: (Source, String) -> Unit,
) {
    val isPinned = Pin.Pinned in source.pin
    val isInGroup = source.pinnedGroups.isNotEmpty()
    val showGroupIcon = groupSection != null || (isInGroup && !isPinned)

    val icon = when {
        showGroupIcon -> MaterialSymbols.AutoMirroredRounded.Label
        isPinned -> MaterialSymbols.RoundedFilled.Keep
        else -> MaterialSymbols.Rounded.Keep
    }
    val tint = when {
        showGroupIcon -> MaterialTheme.colorScheme.secondary
        isPinned -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onBackground.copy(alpha = SECONDARY_ALPHA)
    }
    val description = when {
        groupSection != null -> MR.strings.action_remove
        showGroupIcon -> TDMR.strings.action_pin_groups
        isPinned -> MR.strings.action_unpin
        else -> MR.strings.action_pin
    }
    // In a group section: remove from that group; grouped elsewhere: open dialog; else: toggle pin.
    val onClick: () -> Unit = when {
        groupSection != null -> {
            { onRemoveFromGroup(source, groupSection) }
        }
        showGroupIcon -> {
            { onLongClickPin(source) }
        }
        else -> {
            { onClickPin(source) }
        }
    }

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .combinedClickable(
                onClick = onClick,
                onLongClick = { onLongClickPin(source) },
                role = androidx.compose.ui.semantics.Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 24.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            tint = tint,
            contentDescription = stringResource(description),
        )
    }
}

@Composable
fun SourceOptionsDialog(
    source: Source,
    onClickPin: () -> Unit,
    onClickPinGroups: () -> Unit,
    onClickDisable: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        title = {
            Text(text = source.visualName)
        },
        text = {
            Column {
                val textId = if (Pin.Pinned in source.pin) MR.strings.action_unpin else MR.strings.action_pin
                Text(
                    text = stringResource(textId),
                    modifier = Modifier
                        .clickable(onClick = onClickPin)
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                )
                Text(
                    text = stringResource(TDMR.strings.action_pin_groups),
                    modifier = Modifier
                        .clickable(onClick = onClickPinGroups)
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                )
                if (!source.isLocal()) {
                    Text(
                        text = stringResource(MR.strings.action_disable),
                        modifier = Modifier
                            .clickable(onClick = onClickDisable)
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                    )
                }
            }
        },
        onDismissRequest = onDismiss,
        confirmButton = {},
    )
}

@Composable
fun SourcePinGroupsDialog(
    source: Source,
    pinGroups: Pair<List<String>, List<Boolean>>,
    isPinned: Boolean,
    onTogglePin: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val (initialGroups, initialSelections) = pinGroups
    val groups = remember {
        mutableStateListOf<String>().apply { addAll(initialGroups) }
    }
    val selectedIndices = remember {
        mutableStateListOf<Boolean>().apply { addAll(initialSelections) }
    }
    var pinned by remember { mutableStateOf(isPinned) }
    var newGroupName by remember { mutableStateOf("") }
    var createNewGroup by remember { mutableStateOf(false) }
    var groupPendingDelete by remember { mutableStateOf<String?>(null) }

    groupPendingDelete?.let { group ->
        AlertDialog(
            onDismissRequest = { groupPendingDelete = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteGroup(group)
                        val index = groups.indexOf(group)
                        if (index != -1) {
                            groups.removeAt(index)
                            selectedIndices.removeAt(index)
                        }
                        groupPendingDelete = null
                    },
                ) {
                    Text(text = stringResource(MR.strings.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { groupPendingDelete = null }) {
                    Text(text = stringResource(MR.strings.action_cancel))
                }
            },
            title = {
                Text(text = stringResource(TDMR.strings.delete_pin_group))
            },
            text = {
                Text(text = stringResource(TDMR.strings.delete_pin_group_confirmation, group))
            },
        )
    }

    AlertDialog(
        title = {
            Column {
                Text(text = source.visualName)
                Text(
                    text = stringResource(TDMR.strings.action_pin_groups),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            pinned = !pinned
                            onTogglePin()
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (pinned) {
                            MaterialSymbols.RoundedFilled.Keep
                        } else {
                            MaterialSymbols.Rounded.Keep
                        },
                        contentDescription = null,
                        tint = if (pinned) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Text(
                        text = stringResource(if (pinned) MR.strings.action_unpin else MR.strings.action_pin),
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                groups.forEachIndexed { index, group ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedIndices[index] = !selectedIndices[index]
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = selectedIndices[index],
                            onCheckedChange = null,
                        )
                        Text(
                            text = group,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp),
                        )
                        IconButton(
                            onClick = { groupPendingDelete = group },
                        ) {
                            Icon(
                                imageVector = MaterialSymbols.Rounded.Delete,
                                contentDescription = stringResource(MR.strings.action_delete),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { createNewGroup = !createNewGroup }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = createNewGroup,
                        onCheckedChange = null,
                    )
                    OutlinedTextField(
                        value = newGroupName,
                        onValueChange = {
                            val sanitized = it.replace("|", "")
                            newGroupName = sanitized
                            createNewGroup = sanitized.isNotBlank()
                        },
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .fillMaxWidth(),
                        placeholder = { Text(text = stringResource(TDMR.strings.action_add_pin_group)) },
                        singleLine = true,
                    )
                }
            }
        },
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val finalGroups = groups
                        .filterIndexed { index, _ -> selectedIndices[index] }
                        .toMutableSet()

                    if (createNewGroup && newGroupName.isNotBlank()) {
                        finalGroups.add(newGroupName.trim())
                    }
                    onConfirm(finalGroups)
                },
            ) {
                Text(text = stringResource(MR.strings.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}

sealed interface SourceUiModel {
    data class Item(
        val source: Source,
        val sectionKey: String = "",
        val hasDefaultPreset: Boolean = false,
    ) : SourceUiModel
    data class Header(
        val language: String,
        val isGroup: Boolean = false,
    ) : SourceUiModel
}
