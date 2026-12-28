package eu.kanade.tachiyomi.ui.reader.effects.modules.feedback

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import eu.kanade.tachiyomi.ui.reader.effects.EffectDrawUtils
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import eu.kanade.tachiyomi.ui.reader.effects.FeedbackEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.FeedbackKind

object InkRippleTapModule : FeedbackEffectModule {
    override val id: String = "feedback_ink_ripple"
    override val title: String = "Ink Ripple on Tap"
    override val subtitle: String = "Subtle sumi-ink ring expands wherever you tap"
    override val group: EffectGroup = EffectGroup.FEEDBACK
    override val kind: FeedbackKind = FeedbackKind.TAP_RIPPLE
    override val accentColor: Color = Color(0xFF94A3B8)
    override val defaultStrength: Float = 0.58f
    override val durationMs: Int = 460

    override fun DrawScope.drawFeedback(
        progress: Float,
        originNorm: Offset,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val p = progress.coerceIn(0f, 1f)
        val s = strength.coerceIn(0f, 1f)
        val cx = originNorm.x * size.width
        val cy = originNorm.y * size.height
        val maxR = (size.minDimension * (if (isPreview) 0.36f else 0.16f)) * (0.65f + 0.55f * s)
        val alpha = (1f - p) * (0.58f * s)
        if (alpha <= 0.01f) return
        if (reducedMotion) {
            drawCircle(
                color = Color(0xFF1F2937).copy(alpha = alpha * 0.65f),
                radius = maxR * 0.5f,
                center = Offset(cx, cy),
            )
            return
        }
        val r = EffectDrawUtils.easeOutCubic(p) * maxR
        drawCircle(
            color = Color(0xFF0F172A).copy(alpha = alpha * 0.45f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 6f * (1f - p * 0.6f)),
        )
        drawCircle(
            color = Color.White.copy(alpha = alpha * 0.35f),
            radius = (r * 0.65f).coerceAtLeast(1f),
            center = Offset(cx, cy),
            style = Stroke(width = 2f),
        )
    }
}
