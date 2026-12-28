@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.reader.themes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ReaderUiPresetPickerDialog(
    onDismissRequest: () -> Unit,
    mangaId: Long? = null,
) {
    val context = LocalContext.current
    remember(context) { ReaderUiPresetStore.ensureLoaded(context) }

    val globalPreset by ReaderUiPresetStore.activePreset.collectAsState()
    val overrides by ReaderUiPresetStore.perMangaOverrides.collectAsState()
    val dynamicCover by ReaderUiPresetStore.dynamicCoverPalette.collectAsState()

    var editingThisMangaOnly by remember(mangaId) {
        mutableStateOf(mangaId != null && overrides.containsKey(mangaId))
    }
    val activeMangaId = mangaId
    val useMangaScope = editingThisMangaOnly && activeMangaId != null
    val activePreset = if (activeMangaId != null && useMangaScope) {
        overrides[activeMangaId]?.let { ReaderUiPresetsCatalog.byId(it) } ?: globalPreset
    } else {
        globalPreset
    }

    var selectedCategory by remember { mutableStateOf(ReaderPresetCategory.ALL) }
    val filteredPresets = remember(selectedCategory) {
        ReaderUiPresetsCatalog.filterByCategory(selectedCategory)
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Column {
                Text(
                    text = "Manga Reader UI Presets",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "20 distinct configs · Manga pages stay untouched",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 540.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Scope chips when opened from inside a specific manga
                if (mangaId != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = !useMangaScope,
                            onClick = { editingThisMangaOnly = false },
                            label = { Text("All Manga", maxLines = 1) },
                        )
                        FilterChip(
                            selected = useMangaScope,
                            onClick = { editingThisMangaOnly = true },
                            label = { Text("This Manga", maxLines = 1) },
                        )
                        if (useMangaScope && overrides.containsKey(mangaId)) {
                            TextButton(
                                onClick = { ReaderUiPresetStore.selectPresetForManga(context, mangaId, null) },
                            ) {
                                Text("Reset", fontSize = 11.sp)
                            }
                        }
                    }
                }

                // Live large preview using the exact same single config theme renderer!
                ReaderPresetLiveHeroPreview(
                    config = activePreset,
                    dynamicPalette = dynamicCover,
                )

                // Category filter chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ReaderPresetCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label, maxLines = 1, fontSize = 11.sp) },
                        )
                    }
                }

                // 2-column grid of all 20 live preview cards
                val rows = remember(filteredPresets) { filteredPresets.chunked(2) }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(rows, key = { row -> row.joinToString("_") { it.id } }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            pair.forEach { preset ->
                                ReaderPresetPreviewCard(
                                    config = preset,
                                    dynamicPalette = dynamicCover,
                                    selected = preset.id == activePreset.id,
                                    onClick = {
                                        if (useMangaScope && mangaId != null) {
                                            ReaderUiPresetStore.selectPresetForManga(context, mangaId, preset)
                                        } else {
                                            ReaderUiPresetStore.selectGlobalPreset(context, preset)
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { ReaderUiPresetStore.reset(context) }) {
                Text("Default")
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
private fun ReaderPresetLiveHeroPreview(
    config: ReaderUiPresetConfig,
    dynamicPalette: ReaderUiPalette?,
) {
    val palette = remember(config, dynamicPalette) {
        ReaderContrastGuard.resolvePalette(config, dynamicPalette)
    }
    val fontFamily = remember(config.fontKind) { config.fontKind.toFontFamily() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(142.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.chromeBackdrop)
            .border(1.dp, palette.border.copy(alpha = 0.65f), RoundedCornerShape(14.dp)),
    ) {
        // Untouched neutral white manga page in the center (demonstrates zero page tinting!)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(width = 88.dp, height = 122.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCrispMangaPageArt()
            }
        }

        // Top toolbar rendered by the exact shared ReaderToolbarSurface
        if (config.chromeBehavior != ReaderChromeBehavior.ONE_HAND_BOTTOM) {
            ReaderToolbarSurface(
                config = config,
                palette = palette,
                isBottomBar = false,
                isPreview = true,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (config.denseListMode) "> CH.042" else if (config.uppercaseLabels) "CH. 42" else "Ch. 42",
                        fontFamily = fontFamily,
                        fontWeight = config.titleWeight,
                        fontSize = 11.sp,
                        color = palette.onSurface,
                        maxLines = 1,
                    )
                    if (config.chromeBehavior == ReaderChromeBehavior.TAP_ONLY_ZEN) {
                        Text(
                            text = "Tap to show",
                            fontFamily = fontFamily,
                            fontSize = 9.sp,
                            color = palette.onSurfaceMuted,
                        )
                    } else if (config.hugePageNumbers) {
                        Text(
                            text = "14",
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp,
                            color = palette.primary,
                        )
                    } else {
                        Surface(
                            shape = config.resolveControlShape(),
                            color = palette.badgeBg,
                        ) {
                            Text(
                                text = if (config.uppercaseLabels) "LIVE" else "UI",
                                fontFamily = fontFamily,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.badgeText,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }

        // Bottom toolbar / thumb deck
        ReaderToolbarSurface(
            config = config,
            palette = palette,
            isBottomBar = true,
            isPreview = true,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (config.signatureDetail == ReaderSignatureDetail.BOOKSHELF_WOOD_3D_SPINES) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp),
                    ) {
                        drawBookshelf3DSpines(0f, size.height, palette.toolbarSurface, palette.primary)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (config.chromeBehavior == ReaderChromeBehavior.ONE_HAND_BOTTOM) 34.dp else 24.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = config.displayName,
                        fontFamily = fontFamily,
                        fontSize = 10.sp,
                        fontWeight = config.titleWeight,
                        color = palette.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (config.denseListMode) "[14/28]" else "14 / 28",
                        fontFamily = fontFamily,
                        fontSize = if (config.hugePageNumbers) 13.sp else 9.sp,
                        fontWeight = if (config.hugePageNumbers) FontWeight.Black else FontWeight.SemiBold,
                        color = palette.primary,
                    )
                }
            }
        }

        // Small signature label note
        Text(
            text = config.signatureLabel,
            fontSize = 8.sp,
            color = palette.onSurfaceMuted,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 6.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(palette.chromeBackdrop.copy(alpha = 0.85f))
                .padding(horizontal = 4.dp, vertical = 2.dp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ReaderPresetPreviewCard(
    config: ReaderUiPresetConfig,
    dynamicPalette: ReaderUiPalette?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = remember(config, dynamicPalette) {
        ReaderContrastGuard.resolvePalette(config, dynamicPalette)
    }
    val fontFamily = remember(config.fontKind) { config.fontKind.toFontFamily() }
    val cardBorder = if (selected) palette.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(if (selected) 2.dp else 1.dp, cardBorder),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(6.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .clip(config.resolveToolbarShape())
                    .background(palette.chromeBackdrop)
                    .border(
                        width = if (config.borderStyle == ReaderBorderStyle.THICK_INK) 2.dp else 0.8.dp,
                        color = palette.border,
                        shape = config.resolveToolbarShape(),
                    ),
            ) {
                // Crisp untouched mini white manga page inside preview
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(width = 34.dp, height = 46.dp)
                        .background(Color.White),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCrispMangaPageArt()
                    }
                }

                // Mini top bar (hidden in One-Hand / Zen preview hint)
                if (config.chromeBehavior != ReaderChromeBehavior.ONE_HAND_BOTTOM) {
                    ReaderToolbarSurface(
                        config = config,
                        palette = palette,
                        isBottomBar = false,
                        isPreview = true,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(13.dp)
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (config.denseListMode) ">04" else if (config.hugePageNumbers) "42" else "Ch.4",
                                fontFamily = fontFamily,
                                fontSize = if (config.hugePageNumbers) 9.sp else 7.sp,
                                fontWeight = config.titleWeight,
                                color = if (config.hugePageNumbers) palette.primary else palette.onSurface,
                                maxLines = 1,
                            )
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(palette.primary),
                            )
                        }
                    }
                }

                // Mini bottom bar
                ReaderToolbarSurface(
                    config = config,
                    palette = palette,
                    isBottomBar = true,
                    isPreview = true,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (config.chromeBehavior == ReaderChromeBehavior.ONE_HAND_BOTTOM) 18.dp else 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (config.signatureDetail == ReaderSignatureDetail.BOOKSHELF_WOOD_3D_SPINES) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawBookshelf3DSpines(0f, size.height, palette.toolbarSurface, palette.primary)
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.65f)
                                    .height(2.dp)
                                    .background(palette.primary),
                            )
                        }
                    }
                }

                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(3.dp)
                            .size(15.dp)
                            .clip(CircleShape)
                            .background(palette.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = palette.onPrimary,
                            modifier = Modifier.size(10.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = config.displayName,
                fontFamily = fontFamily,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = config.subtitle,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun DrawScope.drawCrispMangaPageArt() {
    val w = size.width
    val h = size.height
    val ink = Color(0xFF141414)
    drawRect(color = Color.White, size = size)
    drawRoundRect(
        color = Color(0xFFE5E5E5),
        topLeft = Offset(3f, 3f),
        size = Size(w - 6f, h * 0.42f),
        cornerRadius = CornerRadius(1f, 1f),
    )
    drawRoundRect(
        color = ink,
        topLeft = Offset(3f, 3f),
        size = Size(w - 6f, h * 0.42f),
        cornerRadius = CornerRadius(1f, 1f),
        style = Stroke(width = 1f),
    )
    drawRoundRect(
        color = Color(0xFFDCDCDC),
        topLeft = Offset(3f, h * 0.50f),
        size = Size(w - 6f, h * 0.45f),
        cornerRadius = CornerRadius(1f, 1f),
    )
    drawRoundRect(
        color = ink,
        topLeft = Offset(3f, h * 0.50f),
        size = Size(w - 6f, h * 0.45f),
        cornerRadius = CornerRadius(1f, 1f),
        style = Stroke(width = 1f),
    )
    // Speech bubble staying crisp pure white
    drawOval(
        color = Color.White,
        topLeft = Offset(w * 0.22f, h * 0.34f),
        size = Size(w * 0.56f, h * 0.24f),
    )
    drawOval(
        color = ink,
        topLeft = Offset(w * 0.22f, h * 0.34f),
        size = Size(w * 0.56f, h * 0.24f),
        style = Stroke(width = 0.9f),
    )
}
