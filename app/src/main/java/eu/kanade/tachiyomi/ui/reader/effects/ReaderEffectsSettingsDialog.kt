@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.reader.effects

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import androidx.lifecycle.compose.LifecycleStartEffect
import kotlin.math.roundToInt

@Composable
fun ReaderEffectsSettingsDialog(
    onDismissRequest: () -> Unit,
    forceReduceMotion: Boolean = false,
) {
    val context = LocalContext.current
    remember(context) { ReaderEffectsStore.ensureLoaded(context) }
    val snapshot by ReaderEffectsStore.state.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var isForeground by remember { mutableStateOf(true) }
    var systemReduceMotion by remember { mutableStateOf(MotionPolicy.isSystemReduceMotion(context)) }

    LifecycleStartEffect(context) {
        isForeground = true
        systemReduceMotion = MotionPolicy.isSystemReduceMotion(context)
        onStopOrDispose { isForeground = false }
    }

    val reducedMotion = forceReduceMotion || MotionPolicy.effectiveReduceMotion(
        systemReduceMotion = systemReduceMotion,
        respectSystem = snapshot.respectSystemReduceMotion,
        manualReduceMotion = snapshot.manualReduceMotion,
    )

    // Shared preview clock for all visible previews in the dialog (1 clock -> smooth 60 fps & light battery!)
    var previewTimeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isForeground, reducedMotion, snapshot.batterySaverMode) {
        if (!isForeground || reducedMotion) return@LaunchedEffect
        val minMs = if (snapshot.batterySaverMode) 33L else 16L
        val intervalNanos = minMs * 1_000_000L
        var startNanos = -1L
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (startNanos < 0L) {
                    startNanos = nanos
                    lastNanos = nanos
                } else if (nanos - lastNanos >= intervalNanos) {
                    lastNanos = nanos
                    previewTimeSec = ((nanos - startNanos) / 1_000_000_000.0).toFloat()
                }
            }
        }
    }

    val tabLabels = remember {
        listOf("Weather", "Nature", "Paper & Light", "Page Turns", "Chapters", "Feedback")
    }
    val modulesForTab = remember(selectedTab) {
        when (selectedTab) {
            0 -> ReaderEffectsRegistry.weatherModules
            1 -> ReaderEffectsRegistry.natureModules
            2 -> ReaderEffectsRegistry.paperLightModules
            3 -> ReaderEffectsRegistry.pageTurnModules
            4 -> ReaderEffectsRegistry.chapterChangeModules
            else -> ReaderEffectsRegistry.feedbackModules
        }
    }

    val activeWeather = snapshot.activeWeatherNature()
    val activePaper = snapshot.activePaperLight()

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Column {
                Text(
                    text = "Manga Reader Effects",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "34 modules · Pair 1 Weather/Nature + 1 Paper & Light",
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
                // Active Atmosphere Pairing Banner
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ATMOSPHERE PAIR",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "${activeWeather?.title ?: "No Weather/Nature"}  +  ${activePaper?.title ?: "No Paper/Light"}",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (activeWeather != null || activePaper != null) {
                            TextButton(onClick = { ReaderEffectsStore.disableAllAtmosphere(context) }) {
                                Text("Clear", fontSize = 11.sp)
                            }
                        }
                    }
                }

                // Category tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tabLabels.forEachIndexed { idx, label ->
                        FilterChip(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            label = { Text(label, maxLines = 1, fontSize = 11.sp) },
                        )
                    }
                }

                // Module list
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(modulesForTab, key = { it.id }) { module ->
                        EffectModuleCard(
                            module = module,
                            enabled = snapshot.isEnabled(module.id),
                            strength = snapshot.strengthOf(module),
                            previewTimeSec = previewTimeSec,
                            reducedMotion = reducedMotion,
                            onToggle = { ReaderEffectsStore.setEnabled(context, module.id, it) },
                            onStrengthChange = { ReaderEffectsStore.setStrength(context, module.id, it) },
                        )
                    }

                    item(key = "motion_battery_controls") {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "MOTION & BATTERY",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.9.sp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            CompactSwitchRow(
                                title = "Respect system Reduce Motion",
                                checked = snapshot.respectSystemReduceMotion,
                                onCheckedChange = { ReaderEffectsStore.setRespectSystemReduceMotion(context, it) },
                            )
                            CompactSwitchRow(
                                title = "Reduce Motion (in-app override)",
                                checked = snapshot.manualReduceMotion,
                                onCheckedChange = { ReaderEffectsStore.setManualReduceMotion(context, it) },
                            )
                            CompactSwitchRow(
                                title = "Battery Saver (30 fps cap)",
                                checked = snapshot.batterySaverMode,
                                onCheckedChange = { ReaderEffectsStore.setBatterySaverMode(context, it) },
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { ReaderEffectsStore.resetAll(context) }) {
                Text("Reset All")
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
private fun EffectModuleCard(
    module: ReaderEffectModule,
    enabled: Boolean,
    strength: Float,
    previewTimeSec: Float,
    reducedMotion: Boolean,
    onToggle: (Boolean) -> Unit,
    onStrengthChange: (Float) -> Unit,
) {
    val cardBorderColor = if (enabled) {
        module.accentColor.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (enabled) {
            module.accentColor.copy(alpha = 0.10f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(if (enabled) 1.5.dp else 1.dp, cardBorderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Live animated Canvas preview over a mini manga panel with a speech bubble
                Box(
                    modifier = Modifier
                        .size(width = 74.dp, height = 92.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFECE8DF))
                        .border(1.dp, Color(0xFF334155).copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                        .clickable { onToggle(!enabled) },
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawMiniMangaPanel()
                        val effectiveStrength = if (strength > 0.05f) strength else module.defaultStrength
                        when (module) {
                            is AtmosphereEffectModule -> with(module) {
                                drawAtmosphere(
                                    timeSec = previewTimeSec,
                                    strength = effectiveStrength,
                                    reducedMotion = reducedMotion,
                                    isPreview = true,
                                )
                            }
                            is PageTurnEffectModule -> with(module) {
                                val prog = if (reducedMotion) 0.45f else kotlin.math.sin(previewTimeSec * 1.4f) * 0.75f
                                drawPageTurnOverlay(
                                    progress = prog,
                                    strength = effectiveStrength,
                                    reducedMotion = reducedMotion,
                                    isRtl = true,
                                    isPreview = true,
                                )
                            }
                            is ChapterChangeEffectModule -> with(module) {
                                val prog = if (reducedMotion) 0.48f else EffectDrawUtils.positiveMod(previewTimeSec * 0.55f, 1f)
                                drawChapterTransition(
                                    progress = prog,
                                    strength = effectiveStrength,
                                    info = ChapterTransitionInfo(),
                                    reducedMotion = reducedMotion,
                                    isPreview = true,
                                )
                            }
                            is FeedbackEffectModule -> with(module) {
                                val prog = if (reducedMotion) 0.45f else EffectDrawUtils.positiveMod(previewTimeSec * 0.85f, 1f)
                                drawFeedback(
                                    progress = prog,
                                    originNorm = Offset(0.55f, 0.52f),
                                    strength = effectiveStrength,
                                    reducedMotion = reducedMotion,
                                    isPreview = true,
                                )
                            }
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(module.accentColor),
                            )
                            Text(
                                text = module.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = onToggle,
                        )
                    }
                    Text(
                        text = module.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (module is AtmosphereEffectModule && !module.isAnimated) {
                        Text(
                            text = "Static · 0% idle battery",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Strength / Intensity slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Strength",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = strength,
                    onValueChange = onStrengthChange,
                    valueRange = 0f..1f,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${(strength * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.width(34.dp),
                )
            }
        }
    }
}

private fun DrawScope.drawMiniMangaPanel() {
    val w = size.width
    val h = size.height
    val border = Color(0xFF1F2937)
    // Two stylized manga panels
    drawRoundRect(
        color = Color(0xFFE2DDD1),
        topLeft = Offset(4f, 4f),
        size = Size(w - 8f, h * 0.44f),
        cornerRadius = CornerRadius(2f, 2f),
    )
    drawRoundRect(
        color = border,
        topLeft = Offset(4f, 4f),
        size = Size(w - 8f, h * 0.44f),
        cornerRadius = CornerRadius(2f, 2f),
        style = Stroke(width = 1.4f),
    )
    drawRoundRect(
        color = Color(0xFFDDD7C9),
        topLeft = Offset(4f, h * 0.52f),
        size = Size(w - 8f, h * 0.44f),
        cornerRadius = CornerRadius(2f, 2f),
    )
    drawRoundRect(
        color = border,
        topLeft = Offset(4f, h * 0.52f),
        size = Size(w - 8f, h * 0.44f),
        cornerRadius = CornerRadius(2f, 2f),
        style = Stroke(width = 1.4f),
    )
    // White speech bubble in the center so user checks readability directly in the preview
    drawOval(
        color = Color.White,
        topLeft = Offset(w * 0.20f, h * 0.36f),
        size = Size(w * 0.60f, h * 0.26f),
    )
    drawOval(
        color = border,
        topLeft = Offset(w * 0.20f, h * 0.36f),
        size = Size(w * 0.60f, h * 0.26f),
        style = Stroke(width = 1.2f),
    )
    // Tiny text lines inside speech bubble
    drawLine(border.copy(alpha = 0.7f), Offset(w * 0.34f, h * 0.46f), Offset(w * 0.66f, h * 0.46f), strokeWidth = 1.6f)
    drawLine(border.copy(alpha = 0.55f), Offset(w * 0.38f, h * 0.53f), Offset(w * 0.62f, h * 0.53f), strokeWidth = 1.4f)
}

@Composable
private fun CompactSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
