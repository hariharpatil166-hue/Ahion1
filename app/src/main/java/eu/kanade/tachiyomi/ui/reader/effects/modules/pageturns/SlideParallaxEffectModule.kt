package eu.kanade.tachiyomi.ui.reader.effects.modules.pageturns

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import eu.kanade.tachiyomi.ui.reader.effects.PageTurnEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.PageTurnFrame
import kotlin.math.abs

object SlideParallaxEffectModule : PageTurnEffectModule {
    override val id: String = "turn_slide_parallax"
    override val title: String = "Slide + Parallax"
    override val subtitle: String = "Smooth page slide with subtle depth shift"
    override val group: EffectGroup = EffectGroup.PAGE_TURN
    override val accentColor: Color = Color(0xFF38BDF8)
    override val defaultStrength: Float = 0.6f
    override val recommendedDurationMs: Int = 260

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
        if (reducedMotion) {
            return PageTurnFrame(alpha = 1f - a)
        }
        val s = strength.coerceIn(0f, 1f)
        val parallax = if (isIncoming) 0.72f + 0.14f * (1f - s) else 1f
        return PageTurnFrame(
            translationX = p * widthPx * parallax,
            scaleX = if (isIncoming) 1f - 0.03f * a * s else 1f,
            scaleY = if (isIncoming) 1f - 0.03f * a * s else 1f,
            alpha = 1f - (if (isIncoming) 0.18f * a * s else 0f),
            shadowAlpha = a * 0.24f * s,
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
        val a = abs(progress.coerceIn(-1f, 1f))
        if (a <= 0.01f) return
        val edgeX = if (progress >= 0f) size.width * (1f - a) else size.width * a
        val w = size.width * 0.09f
        val alpha = (0.20f * a * strength.coerceIn(0f, 1f)).coerceIn(0f, 0.28f)
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = alpha), Color.Transparent),
                startX = (edgeX - w).coerceAtLeast(0f),
                endX = (edgeX + w).coerceAtMost(size.width),
            ),
            size = size,
        )
    }
}
