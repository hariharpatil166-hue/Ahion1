@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.presentation.library.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.tachiyomi.ui.theme.CategoryBackgroundStore
import eu.kanade.tachiyomi.ui.theme.CategoryBarConfig
import eu.kanade.tachiyomi.ui.theme.CategoryBarCountMode
import eu.kanade.tachiyomi.ui.theme.CategoryBarDensity
import eu.kanade.tachiyomi.ui.theme.CategoryBarInlineSide
import eu.kanade.tachiyomi.ui.theme.CategoryBarPosition
import eu.kanade.tachiyomi.ui.theme.CategoryBarStyle
import eu.kanade.tachiyomi.ui.theme.CategoryBarStyleStore
import eu.kanade.tachiyomi.ui.theme.LibraryUiPreset
import kotlin.math.roundToInt

@Composable
fun CategoryBarStyleDialog(
    onDismissRequest: () -> Unit,
    activePreset: LibraryUiPreset = LibraryUiPreset.CLASSIC,
    activeCategoryId: Long? = null,
) {
    val context = LocalContext.current
    remember(context) {
        CategoryBarStyleStore.ensureLoaded(context)
        CategoryBackgroundStore.ensureLoaded(context)
    }

    val cfg by CategoryBarStyleStore.config.collectAsState()
    val globalBg by CategoryBackgroundStore.globalConfig.collectAsState()
    val catBgs by CategoryBackgroundStore.categoryConfigs.collectAsState()
    val resolvedBg = CategoryBackgroundStore.resolve(activeCategoryId, globalBg, catBgs)

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Column {
                Text(
                    text = "Category Bar Style",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Style, placement, size & glass opacity",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Live mini preview of the selected Category Bar style
                CategoryBarLivePreview(
                    config = cfg,
                    activePreset = activePreset,
                    barOpacity = resolvedBg.glassBarOpacity,
                )

                // Style grid (2x3)
                Text(
                    text = "BAR STYLE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CategoryBarStyle.entries.chunked(3).forEach { rowStyles ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            rowStyles.forEach { style ->
                                val selected = cfg.style == style
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            CategoryBarStyleStore.update(context) { it.copy(style = style) }
                                        },
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = style.shortLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Text(
                    text = cfg.style.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                // Position (Top, Bottom, Beside Top 4 Icons, Auto)
                Text(
                    text = "POSITION",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CategoryBarPosition.entries.chunked(2).forEach { rowPos ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            rowPos.forEach { pos ->
                                FilterChip(
                                    selected = cfg.position == pos,
                                    onClick = { CategoryBarStyleStore.update(context) { it.copy(position = pos) } },
                                    label = {
                                        Text(
                                            text = pos.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontSize = 11.sp,
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
                Text(
                    text = cfg.position.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Inline side selector
                if (cfg.position == CategoryBarPosition.BESIDE_TOP_ICONS || cfg.position == CategoryBarPosition.AUTO) {
                    Text(
                        text = "4-ICON SIDE (WHEN BESIDE ICONS)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CategoryBarInlineSide.entries.forEach { side ->
                            FilterChip(
                                selected = cfg.inlineSide == side,
                                onClick = { CategoryBarStyleStore.update(context) { it.copy(inlineSide = side) } },
                                label = { Text(side.shortLabel, maxLines = 1) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                // Size / Density
                Text(
                    text = "SIZE & HEIGHT",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CategoryBarDensity.entries.forEach { d ->
                        FilterChip(
                            selected = cfg.density == d,
                            onClick = { CategoryBarStyleStore.update(context) { it.copy(density = d) } },
                            label = { Text(d.shortLabel, maxLines = 1) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Item Counts mode
                Text(
                    text = "ITEM COUNTS",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CategoryBarCountMode.entries.forEach { cm ->
                        FilterChip(
                            selected = cfg.countMode == cm,
                            onClick = { CategoryBarStyleStore.update(context) { it.copy(countMode = cm) } },
                            label = { Text(cm.shortLabel, maxLines = 1) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Border toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { CategoryBarStyleStore.update(context) { it.copy(showBorder = !it.showBorder) } }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Show bar & active chip border", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = cfg.showBorder,
                        onCheckedChange = { CategoryBarStyleStore.update(context) { c -> c.copy(showBorder = it) } },
                    )
                }

                // Corner radius override slider
                val currentCorner = cfg.resolveCornerDp(activePreset.spec.tabCornerDp)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Corner Radius", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            text = if (cfg.cornerRadiusOverrideDp == null) "Auto (${currentCorner} dp)" else "${currentCorner} dp",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Slider(
                        value = currentCorner.toFloat(),
                        onValueChange = { v ->
                            CategoryBarStyleStore.update(context) { it.copy(cornerRadiusOverrideDp = v.roundToInt()) }
                        },
                        valueRange = 0f..28f,
                    )
                }

                // Floating side margin slider
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Side Margin", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            text = "${cfg.floatingMarginDp} dp",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Slider(
                        value = cfg.floatingMarginDp.toFloat(),
                        onValueChange = { v ->
                            CategoryBarStyleStore.update(context) { it.copy(floatingMarginDp = v.roundToInt()) }
                        },
                        valueRange = 0f..20f,
                    )
                }

                // Glass Bar Opacity slider (synced straight to CategoryBackgroundStore!)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Glass Bar Opacity", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            text = if (resolvedBg.glassBarOpacity <= 0.005f) "0% (Clear)" else "${(resolvedBg.glassBarOpacity * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Slider(
                        value = resolvedBg.glassBarOpacity,
                        onValueChange = { v ->
                            CategoryBackgroundStore.updateConfig(context, activeCategoryId) {
                                it.copy(glassBarOpacity = v)
                            }
                        },
                        valueRange = 0f..1f,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { CategoryBarStyleStore.reset(context) }) {
                Text("Reset")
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
private fun CategoryBarLivePreview(
    config: CategoryBarConfig,
    activePreset: LibraryUiPreset,
    barOpacity: Float,
) {
    val spec = activePreset.spec
    val corner = config.resolveCornerDp(spec.tabCornerDp).dp
    val showOuter = !config.hasNoOuterContainer()
    val borderScale = (0.25f + 0.75f * barOpacity).coerceIn(0f, 1f)
    val previewLabels = listOf("Reading" to 12, "Action" to 38, "Saved" to 9)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(66.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    listOf(spec.primary.copy(alpha = 0.28f), spec.canvasTop, spec.canvasBottom),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        val rowContent: @Composable () -> Unit = {
            Row(
                modifier = Modifier.padding(horizontal = if (showOuter) 6.dp else 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                previewLabels.forEachIndexed { idx, (label, count) ->
                    val selected = idx == 0
                    val showCount = when (config.countMode) {
                        CategoryBarCountMode.HIDE -> false
                        else -> true
                    }
                    if (config.style == CategoryBarStyle.MINIMAL_UNDERLINE) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = label,
                                    fontSize = config.density.fontSizeSp.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) spec.primary else spec.onSurface.copy(alpha = 0.76f),
                                )
                                if (showCount) {
                                    Text(
                                        text = count.toString(),
                                        fontSize = 9.sp,
                                        color = if (selected) spec.primary.copy(alpha = 0.85f) else spec.onSurface.copy(alpha = 0.5f),
                                    )
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .width(if (selected) 26.dp else 0.dp)
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(spec.primary),
                            )
                        }
                    } else {
                        val chipBg = when {
                            selected -> spec.primary.copy(alpha = (0.20f + 0.16f * barOpacity).coerceIn(0.16f, 0.42f))
                            config.style == CategoryBarStyle.CAPSULE_CHIPS -> spec.tabSurface.copy(alpha = (barOpacity * 0.72f).coerceIn(0f, 0.92f))
                            else -> Color.Transparent
                        }
                        val chipBorder = when {
                            !config.showBorder -> null
                            selected -> BorderStroke(1.dp, spec.primary.copy(alpha = 0.75f))
                            config.style == CategoryBarStyle.CAPSULE_CHIPS -> BorderStroke(1.dp, spec.tabBorder.copy(alpha = spec.tabBorder.alpha * borderScale))
                            else -> null
                        }
                        Surface(
                            shape = RoundedCornerShape(corner),
                            color = chipBg,
                            border = chipBorder,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = config.density.hPadDp.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = label,
                                    fontSize = (config.density.fontSizeSp - 1).sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) spec.primary else spec.onSurface.copy(alpha = 0.78f),
                                    maxLines = 1,
                                )
                                if (showCount) {
                                    Text(
                                        text = count.toString(),
                                        fontSize = 9.sp,
                                        color = if (selected) spec.primary.copy(alpha = 0.9f) else spec.onSurface.copy(alpha = 0.52f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showOuter) {
            Surface(
                shape = RoundedCornerShape(corner),
                color = spec.tabSurface.copy(alpha = barOpacity),
                border = if (config.showBorder) {
                    BorderStroke(1.dp, spec.tabBorder.copy(alpha = spec.tabBorder.alpha * borderScale))
                } else {
                    null
                },
                shadowElevation = if (config.style == CategoryBarStyle.FLOATING_CARD || config.style == CategoryBarStyle.FLOATING_PILL) 4.dp else 0.dp,
                modifier = Modifier.padding(horizontal = config.floatingMarginDp.coerceAtMost(16).dp),
            ) {
                rowContent()
            }
        } else {
            rowContent()
        }
    }
}
