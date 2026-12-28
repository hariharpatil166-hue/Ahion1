package eu.kanade.tachiyomi.ui.reader.effects.modules.feedback

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.EffectDrawUtils
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import eu.kanade.tachiyomi.ui.reader.effects.FeedbackEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.FeedbackKind
import kotlin.math.cos
import kotlin.math.sin

object ScreentoneBurstFinishModule : FeedbackEffectModule {
    override val id: String = "feedback_screentone_burst"
    override val title: String = "Screentone Burst (Finish)"
    override val subtitle: String = "Celebratory manga halftone burst when a chapter ends"
    override val group: EffectGroup = EffectGroup.FEEDBACK
    override val kind: FeedbackKind = FeedbackKind.CHAPTER_FINISHED
    override val accentColor: Color = Color(0xFFF472B6)
    override val defaultStrength: Float = 0.68f
    override val durationMs: Int = 720

    private val seeds = EffectDrawUtils.createSeeds(9202, 24)

    override fun DrawScope.drawFeedback(
        progress: Float,
        originNorm: Offset,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val p = progress.coerceIn(0f, 1f)
        val s = strength.coerceIn(0f, 1f)
        val fade = sin(p * Math.PI).toFloat().coerceIn(0f, 1f)
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val maxR = size.minDimension * 0.48f
        if (reducedMotion) {
            drawCircle(
                color = accentColor.copy(alpha = 0.25f * fade * s),
                radius = maxR * 0.7f,
                center = Offset(cx, cy),
            )
            return
        }
        val expand = EffectDrawUtils.easeOutCubic(p)
        seeds.forEachIndexed { idx, seed ->
            val angle = seed.phase
            val rInner = maxR * (0.18f + 0.35f * expand)
            val rOuter = maxR * (0.38f + 0.62f * expand * (0.75f + seed.speed * 0.25f))
            val color = if (idx % 3 == 0) accentColor else Color(0xFF1F2937)
            val a = (0.75f * fade * s).coerceIn(0f, 0.85f)
            if (idx % 2 == 0) {
                drawLine(
                    color = color.copy(alpha = a),
                    start = Offset(cx + cos(angle) * rInner, cy + sin(angle) * rInner),
                    end = Offset(cx + cos(angle) * rOuter, cy + sin(angle) * rOuter),
                    strokeWidth = if (isPreview) 2f else 4f,
                    cap = StrokeCap.Round,
                )
            } else {
                drawCircle(
                    color = color.copy(alpha = a),
                    radius = (2.5f + seed.size * 4f) * (1f - p * 0.3f),
                    center = Offset(cx + cos(angle) * rOuter, cy + sin(angle) * rOuter),
                )
            }
        }
    }
}
