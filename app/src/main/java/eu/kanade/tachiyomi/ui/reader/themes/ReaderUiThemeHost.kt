@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.reader.themes

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

val LocalReaderPresetConfig = compositionLocalOf { ReaderUiPresetsCatalog.INK_AND_PAPER }
val LocalReaderResolvedPalette = compositionLocalOf { ReaderUiPresetsCatalog.INK_AND_PAPER.palette }

@Composable
fun ReaderUiPresetTheme(
    config: ReaderUiPresetConfig,
    dynamicPalette: ReaderUiPalette? = null,
    content: @Composable () -> Unit,
) {
    val palette = remember(config, dynamicPalette) {
        ReaderContrastGuard.resolvePalette(config, dynamicPalette)
    }
    val fontFamily = remember(config.fontKind) { config.fontKind.toFontFamily() }
    val baseTypo = MaterialTheme.typography

    val colorScheme = remember(palette) {
        if (palette.isDark) {
            darkColorScheme(
                primary = palette.primary,
                onPrimary = palette.onPrimary,
                background = palette.chromeBackdrop,
                onBackground = palette.onSurface,
                surface = palette.toolbarSurface,
                onSurface = palette.onSurface,
                surfaceVariant = palette.surfaceElevated,
                onSurfaceVariant = palette.onSurfaceMuted,
                outline = palette.border,
                outlineVariant = palette.border.copy(alpha = 0.55f),
            )
        } else {
            lightColorScheme(
                primary = palette.primary,
                onPrimary = palette.onPrimary,
                background = palette.chromeBackdrop,
                onBackground = palette.onSurface,
                surface = palette.toolbarSurface,
                onSurface = palette.onSurface,
                surfaceVariant = palette.surfaceElevated,
                onSurfaceVariant = palette.onSurfaceMuted,
                outline = palette.border,
                outlineVariant = palette.border.copy(alpha = 0.55f),
            )
        }
    }

    val typography = remember(baseTypo, fontFamily, config.letterSpacingSp) {
        fun TextStyle.applyReaderFont(): TextStyle {
            val ls: TextUnit = if (config.letterSpacingSp != 0f) {
                val base = if (letterSpacing.isSp) letterSpacing.value else 0f
                (base + config.letterSpacingSp).sp
            } else {
                letterSpacing
            }
            return copy(fontFamily = fontFamily, letterSpacing = ls)
        }
        baseTypo.copy(
            headlineSmall = baseTypo.headlineSmall.applyReaderFont(),
            titleLarge = baseTypo.titleLarge.applyReaderFont(),
            titleMedium = baseTypo.titleMedium.applyReaderFont(),
            titleSmall = baseTypo.titleSmall.applyReaderFont(),
            bodyLarge = baseTypo.bodyLarge.applyReaderFont(),
            bodyMedium = baseTypo.bodyMedium.applyReaderFont(),
            bodySmall = baseTypo.bodySmall.applyReaderFont(),
            labelLarge = baseTypo.labelLarge.applyReaderFont(),
            labelMedium = baseTypo.labelMedium.applyReaderFont(),
            labelSmall = baseTypo.labelSmall.applyReaderFont(),
        )
    }

    CompositionLocalProvider(
        LocalReaderPresetConfig provides config,
        LocalReaderResolvedPalette provides palette,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content,
        )
    }
}

/**
 * Single configurable reader chrome system hosting ALL 20 presets.
 *
 * CRITICAL GUARANTEE: [mangaPageContent] is rendered inside an untouched Box with zero
 * color filter, tint, scrim, or overlay applied over the manga pages.
 */
@Composable
fun ReaderUiChromeHost(
    chapterTitle: String,
    mangaTitle: String,
    currentPage: Int,
    totalPages: Int,
    onNavigateBack: () -> Unit,
    onPageSeek: (Int) -> Unit,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onOpenEffects: (() -> Unit)? = null,
    mangaId: Long? = null,
    chromeVisibleOverride: Boolean? = null,
    pauseAutoHide: Boolean = false,
    modifier: Modifier = Modifier,
    transparentBackdrop: Boolean = false,
    mangaPageContent: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    remember(context) { ReaderUiPresetStore.ensureLoaded(context) }

    val activeGlobal by ReaderUiPresetStore.activePreset.collectAsState()
    val overrides by ReaderUiPresetStore.perMangaOverrides.collectAsState()
    val dynamicCover by ReaderUiPresetStore.dynamicCoverPalette.collectAsState()
    val controllerVisible by ReaderUiPresetController.chromeVisible.collectAsState()
    val interactionTick by ReaderUiPresetController.interactionTick.collectAsState()
    val pickerVisible by ReaderUiPresetController.pickerVisible.collectAsState()

    val config = remember(mangaId, activeGlobal, overrides) {
        val pid = mangaId?.let { overrides[it] }
        if (pid != null) ReaderUiPresetsCatalog.byId(pid) else activeGlobal
    }
    val chromeVisible = chromeVisibleOverride ?: controllerVisible

    // Auto-hide timer strictly for AMOLED (and any preset defining autoHideDelayMs > 0)
    LaunchedEffect(config.id, chromeVisible, interactionTick, pickerVisible, pauseAutoHide) {
        if (chromeVisible && !pickerVisible && !pauseAutoHide && config.autoHideDelayMs > 0L) {
            delay(config.autoHideDelayMs)
            ReaderUiPresetController.setChromeVisible(false)
        }
    }

    ReaderUiPresetTheme(config = config, dynamicPalette = dynamicCover) {
        val palette = LocalReaderResolvedPalette.current
        val enterAnim = if (config.disableMotion) {
            fadeIn(animationSpec = snap())
        } else {
            fadeIn(tween(180)) + slideInVertically(tween(200)) { -it / 3 }
        }
        val exitAnim = if (config.disableMotion) {
            fadeOut(animationSpec = snap())
        } else {
            fadeOut(tween(160)) + slideOutVertically(tween(180)) { -it / 3 }
        }
        val bottomEnter = if (config.disableMotion) {
            fadeIn(animationSpec = snap())
        } else {
            fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 3 }
        }
        val bottomExit = if (config.disableMotion) {
            fadeOut(animationSpec = snap())
        } else {
            fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 3 }
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .then(
                    if (transparentBackdrop) {
                        Modifier
                    } else {
                        Modifier.background(palette.chromeBackdrop)
                    },
                ),
        ) {
            // Untouched Manga Page Layer — NEVER tinted, blurred, dimmed, or filtered!
            mangaPageContent()

            // Top Chrome (omitted in One-Hand mode because controls sit in thumb reach below!)
            if (config.chromeBehavior != ReaderChromeBehavior.ONE_HAND_BOTTOM) {
                AnimatedVisibility(
                    visible = chromeVisible,
                    enter = enterAnim,
                    exit = exitAnim,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding(),
                ) {
                    ReaderToolbarSurface(
                        config = config,
                        palette = palette,
                        isBottomBar = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = config.horizontalPaddingDp.dp,
                                vertical = config.verticalPaddingDp.dp,
                            ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(config.toolbarHeightDp.dp)
                                .padding(horizontal = if (config.denseListMode) 6.dp else 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(config.itemSpacingDp.dp),
                        ) {
                            MiniGlyphButton(
                                kind = MiniGlyph.BACK,
                                color = palette.onSurface,
                                config = config,
                                palette = palette,
                                onClick = {
                                    ReaderUiPresetController.notifyUserInteraction()
                                    onNavigateBack()
                                },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                val titleText = if (config.uppercaseLabels) chapterTitle.uppercase() else chapterTitle
                                Text(
                                    text = if (config.denseListMode) "> $titleText" else titleText,
                                    color = palette.onSurface,
                                    fontWeight = config.titleWeight,
                                    fontSize = if (config.denseListMode) 12.sp else 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (!config.denseListMode) {
                                    Text(
                                        text = mangaTitle,
                                        color = palette.onSurfaceMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (config.hugePageNumbers) {
                                Text(
                                    text = "${currentPage.coerceAtLeast(1)}",
                                    color = palette.primary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 26.sp,
                                )
                            }
                            if (onOpenEffects != null) {
                                ReaderPresetChipButton(
                                    label = if (config.denseListMode) "[FX]" else "FX",
                                    config = config,
                                    palette = palette,
                                    onClick = {
                                        ReaderUiPresetController.notifyUserInteraction()
                                        onOpenEffects()
                                    },
                                )
                            }
                            ReaderPresetChipButton(
                                label = if (config.denseListMode) "[UI]" else "UI",
                                config = config,
                                palette = palette,
                                filled = true,
                                onClick = {
                                    ReaderUiPresetController.openPicker(context)
                                },
                            )
                        }
                    }
                }
            }

            // Bottom Chrome (Standard or ergonomic One-Hand thumb deck!)
            AnimatedVisibility(
                visible = chromeVisible,
                enter = bottomEnter,
                exit = bottomExit,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            ) {
                ReaderToolbarSurface(
                    config = config,
                    palette = palette,
                    isBottomBar = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = config.horizontalPaddingDp.dp,
                            vertical = config.verticalPaddingDp.dp,
                        ),
                ) {
                    if (config.chromeBehavior == ReaderChromeBehavior.ONE_HAND_BOTTOM) {
                        OneHandThumbDeckContent(
                            config = config,
                            palette = palette,
                            chapterTitle = chapterTitle,
                            currentPage = currentPage,
                            totalPages = totalPages,
                            onNavigateBack = onNavigateBack,
                            onPageSeek = onPageSeek,
                            onPrevChapter = onPrevChapter,
                            onNextChapter = onNextChapter,
                            onOpenEffects = onOpenEffects,
                            onOpenPicker = { ReaderUiPresetController.openPicker(context) },
                        )
                    } else {
                        StandardBottomBarContent(
                            config = config,
                            palette = palette,
                            currentPage = currentPage,
                            totalPages = totalPages,
                            onPageSeek = onPageSeek,
                            onPrevChapter = onPrevChapter,
                            onNextChapter = onNextChapter,
                        )
                    }
                }
            }
        }

        if (pickerVisible) {
            ReaderUiPresetPickerDialog(
                onDismissRequest = ReaderUiPresetController::closePicker,
                mangaId = mangaId,
            )
        }
    }
}

@Composable
private fun StandardBottomBarContent(
    config: ReaderUiPresetConfig,
    palette: ReaderUiPalette,
    currentPage: Int,
    totalPages: Int,
    onPageSeek: (Int) -> Unit,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
) {
    val maxPage = totalPages.coerceAtLeast(1)
    val safePage = currentPage.coerceIn(1, maxPage)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        if (config.signatureDetail == ReaderSignatureDetail.BOOKSHELF_WOOD_3D_SPINES) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .padding(bottom = 4.dp),
            ) {
                drawBookshelf3DSpines(
                    topY = 0f,
                    shelfHeight = size.height,
                    shelfWoodColor = palette.toolbarSurface,
                    brassColor = palette.primary,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MiniGlyphButton(
                kind = MiniGlyph.PREV,
                color = palette.onSurface,
                config = config,
                palette = palette,
                onClick = {
                    ReaderUiPresetController.notifyUserInteraction()
                    onPrevChapter()
                },
            )
            Slider(
                value = safePage.toFloat(),
                onValueChange = {
                    ReaderUiPresetController.notifyUserInteraction()
                    onPageSeek(it.toInt().coerceIn(1, maxPage))
                },
                valueRange = 1f..maxPage.toFloat().coerceAtLeast(1f),
                colors = SliderDefaults.colors(
                    thumbColor = palette.primary,
                    activeTrackColor = palette.primary,
                    inactiveTrackColor = palette.onSurfaceMuted.copy(alpha = 0.28f),
                ),
                modifier = Modifier.weight(1f),
            )
            val counterText = when {
                config.denseListMode -> "[$safePage/$maxPage]"
                config.hugePageNumbers -> "$safePage/$maxPage"
                else -> "$safePage / $maxPage"
            }
            Text(
                text = counterText,
                color = if (config.hugePageNumbers) palette.primary else palette.onSurface,
                fontWeight = if (config.hugePageNumbers) FontWeight.Black else FontWeight.SemiBold,
                fontSize = if (config.hugePageNumbers) 18.sp else if (config.denseListMode) 11.sp else 12.sp,
                maxLines = 1,
            )
            MiniGlyphButton(
                kind = MiniGlyph.NEXT,
                color = palette.onSurface,
                config = config,
                palette = palette,
                onClick = {
                    ReaderUiPresetController.notifyUserInteraction()
                    onNextChapter()
                },
            )
        }
    }
}

@Composable
private fun OneHandThumbDeckContent(
    config: ReaderUiPresetConfig,
    palette: ReaderUiPalette,
    chapterTitle: String,
    currentPage: Int,
    totalPages: Int,
    onNavigateBack: () -> Unit,
    onPageSeek: (Int) -> Unit,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onOpenEffects: (() -> Unit)?,
    onOpenPicker: () -> Unit,
) {
    val maxPage = totalPages.coerceAtLeast(1)
    val safePage = currentPage.coerceIn(1, maxPage)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Slider(
                value = safePage.toFloat(),
                onValueChange = {
                    ReaderUiPresetController.notifyUserInteraction()
                    onPageSeek(it.toInt().coerceIn(1, maxPage))
                },
                valueRange = 1f..maxPage.toFloat().coerceAtLeast(1f),
                colors = SliderDefaults.colors(
                    thumbColor = palette.primary,
                    activeTrackColor = palette.primary,
                    inactiveTrackColor = palette.onSurfaceMuted.copy(alpha = 0.28f),
                ),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$safePage/$maxPage",
                color = palette.primary,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MiniGlyphButton(MiniGlyph.BACK, palette.onSurface, config, palette, onNavigateBack)
            MiniGlyphButton(MiniGlyph.PREV, palette.onSurface, config, palette, onPrevChapter)
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = chapterTitle,
                    color = palette.onSurface,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onOpenEffects != null) {
                ReaderPresetChipButton("FX", config, palette, false, onOpenEffects)
            }
            ReaderPresetChipButton("UI", config, palette, true, onOpenPicker)
            MiniGlyphButton(MiniGlyph.NEXT, palette.onSurface, config, palette, onNextChapter)
        }
    }
}

@Composable
internal fun ReaderToolbarSurface(
    config: ReaderUiPresetConfig,
    palette: ReaderUiPalette,
    isBottomBar: Boolean,
    modifier: Modifier = Modifier,
    isPreview: Boolean = false,
    content: @Composable () -> Unit,
) {
    val shape = config.resolveToolbarShape()
    val borderStroke = when (config.borderStyle) {
        ReaderBorderStyle.NONE -> null
        ReaderBorderStyle.HAIRLINE -> BorderStroke(config.borderWidthDp.dp, palette.border)
        ReaderBorderStyle.THICK_INK -> BorderStroke(config.borderWidthDp.dp, palette.border)
        ReaderBorderStyle.DOUBLE_RULE -> BorderStroke(config.borderWidthDp.dp, palette.border)
        ReaderBorderStyle.NEON_GLOW -> BorderStroke(config.borderWidthDp.dp, palette.primary.copy(alpha = 0.85f))
        ReaderBorderStyle.DASHED -> BorderStroke(config.borderWidthDp.dp, palette.border)
        ReaderBorderStyle.CRIMSON_ACCENT_LINE -> BorderStroke(0.8.dp, palette.border)
    }

    Box(modifier = modifier) {
        // Hard offset comic drop shadow for Comic Pop (#16)
        if (config.hardOffsetShadowDp > 0) {
            val d = (if (isPreview) config.hardOffsetShadowDp.coerceAtMost(2) else config.hardOffsetShadowDp).dp
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = d, y = d)
                    .clip(shape)
                    .background(palette.border),
            )
        }

        Surface(
            shape = shape,
            color = palette.toolbarSurface.copy(alpha = config.toolbarOpacity.coerceIn(0.45f, 1f)),
            border = borderStroke,
            shadowElevation = if (config.disableMotion || config.hardOffsetShadowDp > 0) 0.dp else 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Blurred frosted layer strictly inside the toolbar surface — never over manga pages
                if (config.blurRadiusDp > 0) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .blur(config.blurRadiusDp.dp)
                            .background(palette.toolbarSurface.copy(alpha = 0.35f)),
                    )
                }
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawPresetSignatureDetail(
                        config = config,
                        palette = palette,
                        isBottomBar = isBottomBar,
                        isPreview = isPreview,
                    )
                }
                content()
            }
        }
    }
}

@Composable
private fun ReaderPresetChipButton(
    label: String,
    config: ReaderUiPresetConfig,
    palette: ReaderUiPalette,
    filled: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = config.resolveControlShape()
    Surface(
        shape = shape,
        color = if (filled) palette.primary else palette.surfaceElevated,
        border = if (config.borderWidthDp > 0f) {
            BorderStroke(
                width = if (config.borderStyle == ReaderBorderStyle.THICK_INK) 2.dp else 1.dp,
                color = if (filled) palette.border else palette.border.copy(alpha = 0.7f),
            )
        } else {
            null
        },
        modifier = Modifier
            .clip(shape)
            .clickable(onClick = onClick),
    ) {
        Text(
            text = if (config.uppercaseLabels) label.uppercase() else label,
            color = if (filled) palette.onPrimary else palette.onSurface,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
        )
    }
}

private enum class MiniGlyph { BACK, PREV, NEXT }

@Composable
private fun MiniGlyphButton(
    kind: MiniGlyph,
    color: Color,
    config: ReaderUiPresetConfig,
    palette: ReaderUiPalette,
    onClick: () -> Unit,
) {
    val shape = config.resolveControlShape()
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(16.dp)) {
            val stroke = 2.dp.toPx()
            when (kind) {
                MiniGlyph.BACK -> {
                    drawLine(color, Offset(size.width * 0.65f, size.height * 0.18f), Offset(size.width * 0.25f, size.height * 0.50f), stroke, StrokeCap.Round)
                    drawLine(color, Offset(size.width * 0.25f, size.height * 0.50f), Offset(size.width * 0.65f, size.height * 0.82f), stroke, StrokeCap.Round)
                }
                MiniGlyph.PREV -> {
                    drawLine(color, Offset(size.width * 0.22f, size.height * 0.20f), Offset(size.width * 0.22f, size.height * 0.80f), stroke, StrokeCap.Round)
                    drawLine(color, Offset(size.width * 0.78f, size.height * 0.20f), Offset(size.width * 0.42f, size.height * 0.50f), stroke, StrokeCap.Round)
                    drawLine(color, Offset(size.width * 0.42f, size.height * 0.50f), Offset(size.width * 0.78f, size.height * 0.80f), stroke, StrokeCap.Round)
                }
                MiniGlyph.NEXT -> {
                    drawLine(color, Offset(size.width * 0.78f, size.height * 0.20f), Offset(size.width * 0.78f, size.height * 0.80f), stroke, StrokeCap.Round)
                    drawLine(color, Offset(size.width * 0.22f, size.height * 0.20f), Offset(size.width * 0.58f, size.height * 0.50f), stroke, StrokeCap.Round)
                    drawLine(color, Offset(size.width * 0.58f, size.height * 0.50f), Offset(size.width * 0.22f, size.height * 0.80f), stroke, StrokeCap.Round)
                }
            }
        }
    }
}

/**
 * Drop-in Android View overlay for XML-based ReaderActivity (e.g., top child of root FrameLayout).
 * When toolbars are hidden (AMOLED auto-hide or Zen tap-to-show), every touch passes straight through.
 */
class ReaderUiChromeOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    private val _chapterTitle = mutableStateOf("Chapter")
    private val _mangaTitle = mutableStateOf("Manga")
    private val _currentPage = mutableIntStateOf(1)
    private val _totalPages = mutableIntStateOf(1)
    private val _mangaId = mutableStateOf<Long?>(null)
    private val _onNavigateBack = mutableStateOf<() -> Unit>({})
    private val _onPageSeek = mutableStateOf<(Int) -> Unit>({})
    private val _onPrevChapter = mutableStateOf<() -> Unit>({})
    private val _onNextChapter = mutableStateOf<() -> Unit>({})
    private val _onOpenEffects = mutableStateOf<(() -> Unit)?>(null)

    var chapterTitle: String
        get() = _chapterTitle.value
        set(value) { _chapterTitle.value = value }

    var mangaTitle: String
        get() = _mangaTitle.value
        set(value) { _mangaTitle.value = value }

    var currentPage: Int
        get() = _currentPage.intValue
        set(value) { _currentPage.intValue = value }

    var totalPages: Int
        get() = _totalPages.intValue
        set(value) { _totalPages.intValue = value }

    var mangaId: Long?
        get() = _mangaId.value
        set(value) { _mangaId.value = value }

    var onNavigateBack: () -> Unit
        get() = _onNavigateBack.value
        set(value) { _onNavigateBack.value = value }

    var onPageSeek: (Int) -> Unit
        get() = _onPageSeek.value
        set(value) { _onPageSeek.value = value }

    var onPrevChapter: () -> Unit
        get() = _onPrevChapter.value
        set(value) { _onPrevChapter.value = value }

    var onNextChapter: () -> Unit
        get() = _onNextChapter.value
        set(value) { _onNextChapter.value = value }

    var onOpenEffects: (() -> Unit)?
        get() = _onOpenEffects.value
        set(value) { _onOpenEffects.value = value }

    private val composeView = ComposeView(context).apply {
        isFocusable = false
        isFocusableInTouchMode = false
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            ReaderUiChromeHost(
                chapterTitle = _chapterTitle.value,
                mangaTitle = _mangaTitle.value,
                currentPage = _currentPage.intValue,
                totalPages = _totalPages.intValue,
                onNavigateBack = _onNavigateBack.value,
                onPageSeek = _onPageSeek.value,
                onPrevChapter = _onPrevChapter.value,
                onNextChapter = _onNextChapter.value,
                onOpenEffects = _onOpenEffects.value,
                mangaId = _mangaId.value,
                transparentBackdrop = true,
            )
        }
    }

    init {
        ReaderUiPresetStore.ensureLoaded(context)
        addView(
            composeView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
    }

    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        if (!ReaderUiPresetController.chromeVisible.value && !ReaderUiPresetController.pickerVisible.value) {
            return false
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean {
        if (!ReaderUiPresetController.chromeVisible.value && !ReaderUiPresetController.pickerVisible.value) {
            return false
        }
        return super.onInterceptTouchEvent(ev)
    }
}
