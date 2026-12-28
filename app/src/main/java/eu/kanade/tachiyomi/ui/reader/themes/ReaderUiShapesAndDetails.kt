@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.reader.themes

import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.tan
import kotlin.random.Random

fun ReaderUiPresetConfig.resolveToolbarShape(): Shape = resolveShape(toolbarCornerDp.dp)
fun ReaderUiPresetConfig.resolveControlShape(): Shape = resolveShape(controlCornerDp.dp)

private fun ReaderUiPresetConfig.resolveShape(radius: Dp): Shape = when (cornerKind) {
    ReaderCornerKind.SHARP -> RoundedCornerShape(0.dp)
    ReaderCornerKind.ROUNDED -> RoundedCornerShape(radius)
    ReaderCornerKind.PILL -> RoundedCornerShape(50)
    ReaderCornerKind.CUT_CHAMFER -> GenericShape { size, _ ->
        val c = radius.value.coerceAtLeast(6f) * 2.2f
        val cut = c.coerceAtMost(size.minDimension * 0.35f)
        moveTo(cut, 0f)
        lineTo(size.width - cut, 0f)
        lineTo(size.width, cut)
        lineTo(size.width, size.height - cut)
        lineTo(size.width - cut, size.height)
        lineTo(cut, size.height)
        lineTo(0f, size.height - cut)
        lineTo(0f, cut)
        close()
    }
    ReaderCornerKind.SLANTED -> GenericShape { size, _ ->
        val angleRad = Math.toRadians(kotlin.math.abs(slantDegrees).toDouble().coerceAtLeast(7.0))
        val skew = (size.height * tan(angleRad)).toFloat().coerceAtMost(size.width * 0.14f)
        moveTo(skew, 0f)
        lineTo(size.width, 0f)
        lineTo(size.width - skew, size.height)
        lineTo(0f, size.height)
        close()
    }
}

private val washiFiberPoints = List(28) { idx ->
    val r = Random(4400 + idx * 17)
    FloatArray(4) {
        when (it) {
            0 -> r.nextFloat()
            1 -> r.nextFloat()
            2 -> r.nextFloat() * 0.12f + 0.04f
            else -> (r.nextFloat() - 0.5f) * 0.14f
        }
    }
}

private val paperGrainPoints = List(70) { idx ->
    val r = Random(1200 + idx * 31)
    Triple(r.nextFloat(), r.nextFloat(), 0.7f + r.nextFloat() * 1.1f)
}

/**
 * Single shared Canvas renderer drawing each preset's distinct signature detail
 * inside toolbars and preview cards — never over manga pages.
 */
fun DrawScope.drawPresetSignatureDetail(
    config: ReaderUiPresetConfig,
    palette: ReaderUiPalette,
    isBottomBar: Boolean = false,
    isPreview: Boolean = false,
) {
    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) return

    when (config.signatureDetail) {
        ReaderSignatureDetail.INK_PAPER_RULE -> {
            // Subtle cream grain + fine fountain-pen rule
            paperGrainPoints.forEachIndexed { idx, (nx, ny, r) ->
                if (isPreview && idx % 2 != 0) return@forEachIndexed
                drawCircle(
                    color = palette.onSurface.copy(alpha = 0.045f),
                    radius = r,
                    center = Offset(nx * w, ny * h),
                )
            }
            val ruleY = if (isBottomBar) 2.dp.toPx() else h - 2.dp.toPx()
            drawLine(
                color = palette.secondaryAccent.copy(alpha = 0.6f),
                start = Offset(10f, ruleY),
                end = Offset(w - 10f, ruleY),
                strokeWidth = 1.4f,
            )
        }

        ReaderSignatureDetail.AMOLED_EDGE_LINE -> {
            // Razor-thin dim progress hairline along edge — zero glow
            val lineY = if (isBottomBar) 0.8f else h - 0.8f
            drawLine(
                color = Color(0xFF333333),
                start = Offset(0f, lineY),
                end = Offset(w, lineY),
                strokeWidth = 1.2f,
            )
            drawLine(
                color = palette.primary.copy(alpha = 0.75f),
                start = Offset(0f, lineY),
                end = Offset(w * 0.42f, lineY),
                strokeWidth = 1.6f,
            )
        }

        ReaderSignatureDetail.MIDNIGHT_BLUE_GLOW -> {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(palette.primary.copy(alpha = 0.24f), Color.Transparent),
                    center = Offset(w * 0.5f, if (isBottomBar) h else 0f),
                    radius = w * 0.58f,
                ),
            )
        }

        ReaderSignatureDetail.SEPIA_CORNER_BRACKETS -> {
            val inset = if (isPreview) 3f else 6f
            val arm = if (isPreview) 6f else 11f
            val c = palette.primary.copy(alpha = 0.65f)
            // Top-left & bottom-right antique novel corner brackets
            drawLine(c, Offset(inset, inset), Offset(inset + arm, inset), strokeWidth = 1.6f)
            drawLine(c, Offset(inset, inset), Offset(inset, inset + arm), strokeWidth = 1.6f)
            drawLine(c, Offset(w - inset, h - inset), Offset(w - inset - arm, h - inset), strokeWidth = 1.6f)
            drawLine(c, Offset(w - inset, h - inset), Offset(w - inset, h - inset - arm), strokeWidth = 1.6f)
        }

        ReaderSignatureDetail.SHONEN_SPEED_SLASH -> {
            // Diagonal orange-red action slashes across right side of toolbar
            val slashCount = if (isPreview) 4 else 6
            for (i in 0 until slashCount) {
                val x = w * (0.64f + i * 0.055f)
                drawLine(
                    color = (if (i % 2 == 0) palette.primary else palette.secondaryAccent).copy(alpha = 0.28f),
                    start = Offset(x + h * 0.28f, 0f),
                    end = Offset(x - h * 0.16f, h),
                    strokeWidth = if (i % 2 == 0) 4f else 2f,
                )
            }
        }

        ReaderSignatureDetail.SHOJO_BLOSSOM_SPARKLE -> {
            // Tiny 4-point pastel sparkles + soft gradient ribbon
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color(0xFFFCE7F3).copy(alpha = 0.45f), Color.Transparent, Color(0xFFFBCFE8).copy(alpha = 0.55f)),
                ),
            )
            val spots = listOf(Offset(w * 0.14f, h * 0.26f), Offset(w * 0.84f, h * 0.70f), Offset(w * 0.91f, h * 0.28f))
            spots.forEachIndexed { idx, pt ->
                val s = if (isPreview) 3.5f else if (idx == 0) 5.5f else 4f
                val col = if (idx % 2 == 0) palette.primary.copy(alpha = 0.45f) else palette.secondaryAccent.copy(alpha = 0.55f)
                drawLine(col, Offset(pt.x - s, pt.y), Offset(pt.x + s, pt.y), strokeWidth = 1.4f, cap = StrokeCap.Round)
                drawLine(col, Offset(pt.x, pt.y - s), Offset(pt.x, pt.y + s), strokeWidth = 1.4f, cap = StrokeCap.Round)
            }
        }

        ReaderSignatureDetail.NOIR_CRIMSON_STRIPE -> {
            // Signature: strictly one razor crimson line
            val y = if (isBottomBar) 1.5f else h - 1.5f
            drawLine(
                color = palette.primary,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = if (isPreview) 2f else 3f,
            )
        }

        ReaderSignatureDetail.CYBER_NEON_CIRCUIT -> {
            // Dual neon edge brackets (cyan left, magenta right)
            val arm = if (isPreview) 9f else 18f
            val cyan = palette.primary
            val mag = palette.secondaryAccent
            drawLine(cyan, Offset(2f, 2f), Offset(arm, 2f), strokeWidth = 2.2f)
            drawLine(cyan, Offset(2f, 2f), Offset(2f, h * 0.55f), strokeWidth = 2.2f)
            drawLine(mag, Offset(w - 2f, h - 2f), Offset(w - arm, h - 2f), strokeWidth = 2.2f)
            drawLine(mag, Offset(w - 2f, h - 2f), Offset(w - 2f, h * 0.45f), strokeWidth = 2.2f)
        }

        ReaderSignatureDetail.TANKOBON_SPINE_OBI -> {
            // Left vertical paperback spine crease + bottom red/navy obi wrap strip
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to Color.Black.copy(alpha = 0.14f),
                    0.06f to Color.Transparent,
                ),
                size = Size(w * 0.12f, h),
            )
            val obiH = (h * 0.22f).coerceAtLeast(4f)
            drawRect(
                color = palette.primary.copy(alpha = 0.90f),
                topLeft = Offset(0f, if (isBottomBar) 0f else h - obiH),
                size = Size(w, obiH),
            )
        }

        ReaderSignatureDetail.WEEKLY_HUGE_NUMBER_HALFTONE -> {
            // Halftone newsprint strip along margin
            val step = if (isPreview) 4.5f else 6.5f
            val cols = ((w * 0.34f) / step).toInt()
            for (c in 0..cols) {
                for (r in 0..2) {
                    val x = w - c * step - 4f
                    val y = if (isBottomBar) 4f + r * step else h - 4f - r * step
                    drawCircle(
                        color = palette.onSurface.copy(alpha = (0.16f - (c.toFloat() / cols.coerceAtLeast(1)) * 0.14f).coerceAtLeast(0.02f)),
                        radius = 1.4f,
                        center = Offset(x, y),
                    )
                }
            }
            drawLine(
                color = palette.primary,
                start = Offset(0f, if (isBottomBar) 2f else h - 2f),
                end = Offset(w, if (isBottomBar) 2f else h - 2f),
                strokeWidth = 2.4f,
            )
        }

        ReaderSignatureDetail.ZEN_DOT_HORIZON -> {
            val cy = if (isBottomBar) 2f else h - 2f
            drawLine(
                color = palette.border,
                start = Offset(w * 0.18f, cy),
                end = Offset(w * 0.82f, cy),
                strokeWidth = 1f,
            )
            drawCircle(
                color = palette.onSurfaceMuted.copy(alpha = 0.45f),
                radius = 2f,
                center = Offset(w * 0.5f, cy),
            )
        }

        ReaderSignatureDetail.WASHI_FIBERS_INDIGO_STAMP -> {
            // Delicate mulberry paper fibers + tiny vermilion/indigo hanko seal square
            washiFiberPoints.forEach { f ->
                val sx = f[0] * w
                val sy = f[1] * h
                drawLine(
                    color = palette.primary.copy(alpha = 0.10f),
                    start = Offset(sx, sy),
                    end = Offset(sx + f[2] * w, sy + f[3] * h),
                    strokeWidth = 0.9f,
                )
            }
            val stampSize = if (isPreview) 7f else 12f
            val sx = w - stampSize - (if (isPreview) 4f else 8f)
            val sy = if (isBottomBar) (h - stampSize) * 0.5f else (h - stampSize) * 0.5f
            drawRoundRect(
                color = palette.secondaryAccent.copy(alpha = 0.88f),
                topLeft = Offset(sx, sy),
                size = Size(stampSize, stampSize),
                cornerRadius = CornerRadius(1.5f, 1.5f),
                style = Stroke(width = 1.4f),
            )
            drawCircle(
                color = palette.secondaryAccent.copy(alpha = 0.72f),
                radius = stampSize * 0.18f,
                center = Offset(sx + stampSize * 0.5f, sy + stampSize * 0.5f),
            )
        }

        ReaderSignatureDetail.FROSTED_SPECULAR_RIM -> {
            // Top glass specular sheen
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.22f),
                    0.45f to Color.White.copy(alpha = 0.04f),
                    1f to Color.Transparent,
                ),
            )
        }

        ReaderSignatureDetail.COVER_MATCH_SWATCHES -> {
            // Live color swatch dots displaying extracted cover palette
            val dots = listOf(palette.primary, palette.secondaryAccent, palette.surfaceElevated)
            val r = if (isPreview) 3f else 4.2f
            dots.forEachIndexed { idx, col ->
                val cx = w - (if (isPreview) 8f else 14f) - idx * (r * 2.5f)
                val cy = if (isBottomBar) 8f else h - 8f
                drawCircle(color = col, radius = r, center = Offset(cx, cy))
                drawCircle(color = Color.White.copy(alpha = 0.45f), radius = r, center = Offset(cx, cy), style = Stroke(0.8f))
            }
        }

        ReaderSignatureDetail.TERMINAL_SCANLINES -> {
            // Ultra-subtle CRT scanlines every 4 px
            var y = 2f
            val lineCol = palette.primary.copy(alpha = 0.06f)
            while (y < h) {
                drawLine(lineCol, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                y += 4f
            }
            // Block terminal cursor on left edge
            drawRect(
                color = palette.primary.copy(alpha = 0.85f),
                topLeft = Offset(3f, h * 0.25f),
                size = Size(if (isPreview) 2.5f else 4f, h * 0.50f),
            )
        }

        ReaderSignatureDetail.COMIC_POP_HALFTONE -> {
            // Bold comic pop dots across bottom-right corner
            val dotGap = if (isPreview) 5f else 8f
            val rows = ((h * 0.7f) / dotGap).toInt().coerceAtLeast(1)
            val cols = ((w * 0.30f) / dotGap).toInt().coerceAtLeast(1)
            for (c in 0 until cols) {
                for (r in 0 until rows) {
                    val x = w - c * dotGap - 5f
                    val y = h - r * dotGap - 5f
                    val rad = (1.8f * (1f - c.toFloat() / cols)).coerceAtLeast(0.5f)
                    drawCircle(color = palette.onSurface.copy(alpha = 0.16f), radius = rad, center = Offset(x, y))
                }
            }
        }

        ReaderSignatureDetail.FOREST_BOTANICAL_RULE -> {
            // Organic sage stem line + subtle leaf bud dot
            val y = if (isBottomBar) 2.5f else h - 2.5f
            drawLine(
                color = palette.primary.copy(alpha = 0.35f),
                start = Offset(12f, y),
                end = Offset(w - 12f, y),
                strokeWidth = 1.2f,
            )
            drawOval(
                color = palette.primary.copy(alpha = 0.55f),
                topLeft = Offset(w * 0.5f - 6f, y - 2.5f),
                size = Size(12f, 5f),
            )
        }

        ReaderSignatureDetail.EINK_REGISTRATION_MARKS -> {
            // Minimal monochrome registration bar ticks (zero glow, zero motion)
            val y = if (isBottomBar) 1f else h - 1f
            drawLine(Color.Black, Offset(0f, y), Offset(w, y), strokeWidth = 1.6f)
            drawLine(Color.Black, Offset(w * 0.5f, y - 4f), Offset(w * 0.5f, y + 4f), strokeWidth = 1.2f)
        }

        ReaderSignatureDetail.BOOKSHELF_WOOD_3D_SPINES -> {
            // Layered horizontal walnut wood-grain lines + brass trim edge
            var y = 3f
            var idx = 0
            while (y < h) {
                drawLine(
                    color = (if (idx % 2 == 0) Color(0xFF1F1209) else Color(0xFF5A3923)).copy(alpha = 0.35f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = if (idx % 3 == 0) 2.2f else 1.2f,
                )
                y += 6f
                idx++
            }
            val brassY = if (isBottomBar) 1.5f else h - 1.5f
            drawLine(
                color = palette.primary.copy(alpha = 0.72f),
                start = Offset(0f, brassY),
                end = Offset(w, brassY),
                strokeWidth = 2f,
            )
        }

        ReaderSignatureDetail.ONE_HAND_THUMB_ARC -> {
            // Subtle ergonomic arc curve along the thumb-reach deck
            val path = Path().apply {
                moveTo(0f, h * 0.25f)
                quadraticTo(w * 0.5f, -h * 0.10f, w, h * 0.25f)
            }
            drawPath(
                path = path,
                color = palette.primary.copy(alpha = 0.26f),
                style = Stroke(
                    width = 1.6f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                ),
            )
        }
    }
}

/**
 * Draws a decorative mini 3D shelf of manga spines (used by Bookshelf #19 in picker & chapter strip).
 */
fun DrawScope.drawBookshelf3DSpines(
    topY: Float,
    shelfHeight: Float,
    shelfWoodColor: Color,
    brassColor: Color,
) {
    val spineColors = listOf(
        Color(0xFF991B1B),
        Color(0xFF1E3A8A),
        Color(0xFF065F46),
        Color(0xFFD97706),
        Color(0xFF6B21A8),
        Color(0xFFBE185D),
        Color(0xFF334155),
    )
    var x = 4f
    var i = 0
    while (x < size.width - 6f) {
        val sw = (6f + (i % 3) * 2.5f).coerceAtMost(size.width - x - 2f)
        val sh = shelfHeight * (0.68f + (i % 3) * 0.08f)
        val y = topY + shelfHeight - sh - 4f
        val col = spineColors[i % spineColors.size]
        // Spine face
        drawRect(color = col, topLeft = Offset(x, y), size = Size(sw, sh))
        // 3D left highlight bevel
        drawRect(color = Color.White.copy(alpha = 0.22f), topLeft = Offset(x, y), size = Size(1.4f, sh))
        // 3D right shadow bevel
        drawRect(color = Color.Black.copy(alpha = 0.35f), topLeft = Offset(x + sw - 1.4f, y), size = Size(1.4f, sh))
        // Spine band stripe
        drawRect(color = brassColor.copy(alpha = 0.72f), topLeft = Offset(x + 1f, y + sh * 0.72f), size = Size((sw - 2f).coerceAtLeast(1f), 2f))
        x += sw + 1.5f
        i++
    }
    // Thick wood plank underneath spines
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF5C3A21), shelfWoodColor, Color(0xFF1A0F08)),
            startY = topY + shelfHeight - 4f,
            endY = topY + shelfHeight + 2f,
        ),
        topLeft = Offset(0f, topY + shelfHeight - 4f),
        size = Size(size.width, 6f),
    )
}
