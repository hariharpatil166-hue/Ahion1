package eu.kanade.tachiyomi.ui.reader.effects.modules.pageturns

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import eu.kanade.tachiyomi.ui.reader.effects.PageTurnEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.PageTurnFrame
import kotlin.math.abs

object SmoothWebtoonScrollEffectModule : PageTurnEffectModule {
    override val id: String = "turn_smooth_webtoon"
    override val title: String = "Smooth Webtoon Scroll"
    override val subtitle: String = "Vertical strip glide with soft seam blending"
    override val group: EffectGroup = EffectGroup.PAGE_TURN
    override val accentColor: Color = Color(0xFF22D3EE)
    override val defaultStrength: Float = 0.6f
    override val recommendedDurationMs: Int = 220

    override fun computeTransform(
        progress: Float,
        widthPx: Float,
        heightPx: Float,
        strength: Float,
        reducedMotion: Boolean,
        isIncoming: Boolean,
        isRtl: Boolean,
    ): PageTurnFrame {
        val p = progress.coerceIn(-1f, 1f)
        val a = abs(p)
        if (reducedMotion) return PageTurnFrame(alpha = 1f - a)
        return PageTurnFrame(
            translationY = p * heightPx * 0.92f,
            alpha = 1f,
            shadowAlpha = 0f,
        )
    }

    override fun DrawScope.drawPageTurnOverlay(
        progress: Float,
        strength: Float,
        reducedMotion: Boolean,
        isRtl: Boolean,
        isPreview: Boolean,
    ) {
        if (reducedMotion) return
        val s = strength.coerceIn(0f, 1f)
        val edgeH = size.height * 0.055f
        val alpha = 0.14f * s
        // Subtle top/bottom fade softens vertical panel transitions while scrolling
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Black.copy(alpha = alpha),
                1f to Color.Transparent,
                startY = 0f,
                endY = edgeH,
            ),
            size = size,
        )
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                1f to Color.Black.copy(alpha = alpha),
                startY = size.height - edgeH,
                endY = size.height,
            ),
            size = size,
        )
    }
}
