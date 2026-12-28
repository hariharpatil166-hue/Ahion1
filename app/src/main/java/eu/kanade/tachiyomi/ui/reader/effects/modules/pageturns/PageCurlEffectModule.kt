package eu.kanade.tachiyomi.ui.reader.effects.modules.pageturns

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import eu.kanade.tachiyomi.ui.reader.effects.PageTurnEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.PageTurnFrame
import kotlin.math.abs
import kotlin.math.sin

object PageCurlEffectModule : PageTurnEffectModule {
    override val id: String = "turn_page_curl"
    override val title: String = "Page Curl"
    override val subtitle: String = "Soft curled fold with directional drop shadow"
    override val group: EffectGroup = EffectGroup.PAGE_TURN
    override val accentColor: Color = Color(0xFF93C5FD)
    override val defaultStrength: Float = 0.65f
    override val recommendedDurationMs: Int = 340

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
            return PageTurnFrame(alpha = 1f - a * 0.9f)
        }
        val s = strength.coerceIn(0f, 1f)
        if (isIncoming) {
            return PageTurnFrame(
                translationX = 0f,
                scaleX = 0.96f + 0.04f * (1f - a),
                scaleY = 0.96f + 0.04f * (1f - a),
                alpha = 0.85f + 0.15f * (1f - a),
                shadowAlpha = a * 0.35f * s,
            )
        }
        val dir = if (isRtl) 1f else -1f
        val rot = -p * (26f + 22f * s) * dir
        val tx = p * widthPx * (0.85f + 0.15f * s)
        return PageTurnFrame(
            translationX = tx,
            rotationY = rot,
            cameraDistanceDp = 22f,
            scaleX = 1f - 0.05f * a * s,
            scaleY = 1f - 0.03f * a * s,
            alpha = 1f,
            shadowAlpha = sin(a * Math.PI).toFloat() * 0.42f * s,
            curlAmount = a * s,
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
        val s = strength.coerceIn(0f, 1f)
        val foldX = if (isRtl) size.width * (1f - a) else size.width * a
        val bandW = size.width * (0.14f + 0.10f * s)
        val startX = (foldX - bandW * 0.5f).coerceAtLeast(0f)
        val endX = (foldX + bandW * 0.5f).coerceAtMost(size.width)
        val shadowA = (sin(a * Math.PI).toFloat() * 0.38f * s).coerceIn(0f, 0.46f)
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.Black.copy(alpha = shadowA),
                    Color.White.copy(alpha = shadowA * 0.42f),
                    Color.Black.copy(alpha = shadowA * 0.25f),
                    Color.Transparent,
                ),
                startX = startX,
                endX = endX,
            ),
            topLeft = Offset.Zero,
            size = size,
        )
    }
}
