package eu.kanade.tachiyomi.ui.reader.effects.modules.pageturns

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import eu.kanade.tachiyomi.ui.reader.effects.PageTurnEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.PageTurnFrame
import kotlin.math.abs

object StackUnderlayEffectModule : PageTurnEffectModule {
    override val id: String = "turn_stack"
    override val title: String = "Page Stack"
    override val subtitle: String = "Top page slides off; next waits underneath"
    override val group: EffectGroup = EffectGroup.PAGE_TURN
    override val accentColor: Color = Color(0xFF34D399)
    override val defaultStrength: Float = 0.65f
    override val recommendedDurationMs: Int = 270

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
        val s = strength.coerceIn(0f, 1f)
        return if (isIncoming) {
            val scale = 1f - (0.06f * a * s)
            PageTurnFrame(
                translationX = 0f,
                scaleX = scale,
                scaleY = scale,
                alpha = 1f - 0.14f * a * s,
                shadowAlpha = a * 0.28f * s,
            )
        } else {
            PageTurnFrame(
                translationX = p * widthPx,
                alpha = 1f,
                shadowAlpha = a * 0.30f * s,
            )
        }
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
        val s = strength.coerceIn(0f, 1f)
        val edge = if (progress >= 0f) size.width * (1f - a) else size.width * a
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Black.copy(alpha = 0.22f * a * s), Color.Transparent),
                startX = edge,
                endX = (edge + size.width * 0.14f).coerceAtMost(size.width),
            ),
            size = size,
        )
    }
}
