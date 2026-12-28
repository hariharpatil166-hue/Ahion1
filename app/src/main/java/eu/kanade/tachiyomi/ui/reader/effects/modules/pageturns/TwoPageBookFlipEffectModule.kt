package eu.kanade.tachiyomi.ui.reader.effects.modules.pageturns

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import eu.kanade.tachiyomi.ui.reader.effects.PageTurnEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.PageTurnFrame
import kotlin.math.abs
import kotlin.math.sin

object TwoPageBookFlipEffectModule : PageTurnEffectModule {
    override val id: String = "turn_two_page_flip"
    override val title: String = "Two-Page Book Flip"
    override val subtitle: String = "3D spread flip anchored by center spine shadow"
    override val group: EffectGroup = EffectGroup.PAGE_TURN
    override val accentColor: Color = Color(0xFFFBBF24)
    override val defaultStrength: Float = 0.7f
    override val recommendedDurationMs: Int = 360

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
        val dir = if (isRtl) 1f else -1f
        val maxAngle = 58f + 32f * s
        val rotY = if (isIncoming) (1f - a) * 0f else -p * maxAngle * dir
        return PageTurnFrame(
            translationX = if (isIncoming) 0f else p * widthPx * 0.12f,
            rotationY = rotY,
            cameraDistanceDp = 28f,
            alpha = if (a > 0.92f) (1f - a) / 0.08f else 1f,
            shadowAlpha = sin(a * Math.PI).toFloat() * 0.42f * s,
        )
    }

    override fun DrawScope.drawPageTurnOverlay(
        progress: Float,
        strength: Float,
        reducedMotion: Boolean,
        isRtl: Boolean,
        isPreview: Boolean,
    ) {
        val s = strength.coerceIn(0f, 1f)
        val spineX = size.width * 0.5f
        val a = abs(progress.coerceIn(-1f, 1f))
        val spineAlpha = if (isPreview) 0.34f * s else (0.14f + 0.28f * sin(a * Math.PI).toFloat()) * s
        val halfW = size.width * 0.08f
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.Black.copy(alpha = spineAlpha.coerceIn(0f, 0.45f)),
                    Color.Black.copy(alpha = (spineAlpha * 0.85f).coerceIn(0f, 0.40f)),
                    Color.Transparent,
                ),
                startX = spineX - halfW,
                endX = spineX + halfW,
            ),
            size = size,
        )
    }
}
