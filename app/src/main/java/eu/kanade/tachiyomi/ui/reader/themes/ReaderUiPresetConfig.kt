@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.reader.themes

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.graphics.ColorUtils

enum class ReaderPresetCategory(val label: String) {
    ALL("All (20)"),
    PAPER_LIGHT("Paper & Light"),
    DARK("Dark"),
    STYLIZED("Stylized"),
    ERGONOMIC("Ergonomic"),
}

enum class ReaderCornerKind {
    ROUNDED,
    SHARP,
    PILL,
    CUT_CHAMFER,
    SLANTED,
}

enum class ReaderBorderStyle {
    NONE,
    HAIRLINE,
    THICK_INK,
    DOUBLE_RULE,
    NEON_GLOW,
    DASHED,
    CRIMSON_ACCENT_LINE,
}

enum class ReaderToolbarStyle {
    FULL_BAR,
    FLOATING_PILL,
    SLANTED_ACTION,
    CRIMSON_RULE,
    TANKOBON_OBI,
    NEWSPRINT_BANNER,
    STAMPED_MARGIN,
    FROSTED_GLASS,
    DENSE_TERMINAL,
    COMIC_PANEL,
    BOOKSHELF_WOOD,
    ONE_HAND_THUMB_DECK,
    AUTO_HIDE_SLIM,
    ZEN_HIDDEN,
}

enum class ReaderChromeBehavior {
    STANDARD,
    AUTO_HIDE_FAST,
    TAP_ONLY_ZEN,
    ONE_HAND_BOTTOM,
}

enum class ReaderFontKind {
    SERIF,
    OLD_NOVEL_SERIF,
    SANS,
    BOLD_DISPLAY,
    MONO,
    SOFT_ROUNDED,
}

enum class ReaderSignatureDetail {
    INK_PAPER_RULE,
    AMOLED_EDGE_LINE,
    MIDNIGHT_BLUE_GLOW,
    SEPIA_CORNER_BRACKETS,
    SHONEN_SPEED_SLASH,
    SHOJO_BLOSSOM_SPARKLE,
    NOIR_CRIMSON_STRIPE,
    CYBER_NEON_CIRCUIT,
    TANKOBON_SPINE_OBI,
    WEEKLY_HUGE_NUMBER_HALFTONE,
    ZEN_DOT_HORIZON,
    WASHI_FIBERS_INDIGO_STAMP,
    FROSTED_SPECULAR_RIM,
    COVER_MATCH_SWATCHES,
    TERMINAL_SCANLINES,
    COMIC_POP_HALFTONE,
    FOREST_BOTANICAL_RULE,
    EINK_REGISTRATION_MARKS,
    BOOKSHELF_WOOD_3D_SPINES,
    ONE_HAND_THUMB_ARC,
}

@Immutable
data class ReaderUiPalette(
    val isDark: Boolean,
    val chromeBackdrop: Color,
    val toolbarSurface: Color,
    val surfaceElevated: Color,
    val primary: Color,
    val onPrimary: Color,
    val onSurface: Color,
    val onSurfaceMuted: Color,
    val border: Color,
    val secondaryAccent: Color,
    val badgeBg: Color,
    val badgeText: Color,
)

@Immutable
data class ReaderUiPresetConfig(
    val id: String,
    val indexNumber: Int,
    val shortName: String,
    val displayName: String,
    val subtitle: String,
    val category: ReaderPresetCategory,
    val palette: ReaderUiPalette,
    val fontKind: ReaderFontKind,
    val cornerKind: ReaderCornerKind,
    val toolbarCornerDp: Int,
    val controlCornerDp: Int,
    val borderStyle: ReaderBorderStyle,
    val borderWidthDp: Float,
    val toolbarStyle: ReaderToolbarStyle,
    val chromeBehavior: ReaderChromeBehavior = ReaderChromeBehavior.STANDARD,
    val toolbarHeightDp: Int = 52,
    val horizontalPaddingDp: Int = 12,
    val verticalPaddingDp: Int = 8,
    val itemSpacingDp: Int = 8,
    val toolbarOpacity: Float = 0.96f,
    val blurRadiusDp: Int = 0,
    val disableMotion: Boolean = false,
    val uppercaseLabels: Boolean = false,
    val denseListMode: Boolean = false,
    val hugePageNumbers: Boolean = false,
    val hardOffsetShadowDp: Int = 0,
    val slantDegrees: Float = 0f,
    val isDynamicCoverMatch: Boolean = false,
    val autoHideDelayMs: Long = 0L,
    val titleWeight: FontWeight = FontWeight.SemiBold,
    val letterSpacingSp: Float = 0f,
    val signatureDetail: ReaderSignatureDetail,
    val signatureLabel: String,
)

fun ReaderFontKind.toFontFamily(): FontFamily = when (this) {
    ReaderFontKind.SERIF -> FontFamily.Serif
    ReaderFontKind.OLD_NOVEL_SERIF -> FontFamily.Serif
    ReaderFontKind.SANS -> FontFamily.SansSerif
    ReaderFontKind.BOLD_DISPLAY -> FontFamily.SansSerif
    ReaderFontKind.MONO -> FontFamily.Monospace
    ReaderFontKind.SOFT_ROUNDED -> FontFamily.SansSerif
}

/**
 * Ensures UI text always meets readable contrast against its surface without ever touching manga pages.
 */
object ReaderContrastGuard {
    private const val MIN_BODY_CONTRAST = 4.5

    fun contrastRatio(foreground: Color, background: Color): Double {
        val bgOpaque = if (background.alpha < 0.99f) {
            Color(ColorUtils.compositeColors(background.toArgb(), 0xFF12141C.toInt()))
        } else {
            background
        }
        val fgArgb = foreground.copy(alpha = 1f).toArgb()
        val bgArgb = bgOpaque.copy(alpha = 1f).toArgb()
        return ColorUtils.calculateContrast(fgArgb, bgArgb)
    }

    fun ensureReadableText(preferred: Color, background: Color, minContrast: Double = MIN_BODY_CONTRAST): Color {
        if (contrastRatio(preferred, background) >= minContrast) return preferred
        val darkInk = Color(0xFF111318)
        val lightInk = Color(0xFFF8FAFC)
        val darkRatio = contrastRatio(darkInk, background)
        val lightRatio = contrastRatio(lightInk, background)
        return if (lightRatio >= darkRatio) lightInk else darkInk
    }

    fun resolvePalette(
        config: ReaderUiPresetConfig,
        dynamicPalette: ReaderUiPalette? = null,
    ): ReaderUiPalette {
        val base = if (config.isDynamicCoverMatch && dynamicPalette != null) {
            dynamicPalette
        } else {
            config.palette
        }
        return base.copy(
            onSurface = ensureReadableText(base.onSurface, base.toolbarSurface, 4.5),
            onPrimary = ensureReadableText(base.onPrimary, base.primary, 4.5),
            badgeText = ensureReadableText(base.badgeText, base.badgeBg, 4.5),
        )
    }
}
