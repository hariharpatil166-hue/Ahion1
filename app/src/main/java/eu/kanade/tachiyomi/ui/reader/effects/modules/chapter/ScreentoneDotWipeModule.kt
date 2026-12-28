package eu.kanade.tachiyomi.ui.reader.effects.modules.chapter

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.ChapterChangeEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.ChapterTransitionInfo
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import kotlin.math.sin

object ScreentoneDotWipeModule : ChapterChangeEffectModule {
    override val id: String = "chapter_screentone_wipe"
    override val title: String = "Screentone Dot Wipe"
    override val subtitle: String = "Halftone manga dot wave sweeps across the page"
    override val group: EffectGroup = EffectGroup.CHAPTER_CHANGE
    override val accentColor: Color = Color(0xFFE2E8F0)
    override val defaultStrength: Float = 0.7f
    override val durationMs: Int = 620

    override fun DrawScope.drawChapterTransition(
        progress: Float,
        strength: Float,
        info: ChapterTransitionInfo,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val p = progress.coerceIn(0f, 1f)
        val s = strength.coerceIn(0f, 1f)
        if (reducedMotion) {
            drawRect(color = Color(0xFF111115).copy(alpha = (1f - p) * 0.45f * s))
            return
        }
        val cols = if (isPreview) 10 else 14
        val step = size.width / cols
        val rows = (size.height / step).toInt().coerceAtLeast(1)
        val maxDotR = step * 0.62f * s.coerceAtLeast(0.35f)
        val dotColor = Color(0xFF111116).copy(alpha = (0.86f * s).coerceIn(0.25f, 0.94f))
        val wavePeak = sin(p * Math.PI).toFloat()

        for (r in 0..rows) {
            val y = r * step + step * 0.5f
            for (c in 0..cols) {
                val x = c * step + (if (r % 2 == 0) 0f else step * 0.5f)
                val diag = ((c.toFloat() / cols) * 0.65f + (r.toFloat() / rows) * 0.35f)
                val dirDiag = if (info.isRtl) 1f - diag else diag
                val local = 1f - kotlin.math.abs((p * 1.45f - 0.22f) - dirDiag) * 2.2f
                val rad = (maxDotR * local.coerceIn(0f, 1f) * (0.65f + 0.35f * wavePeak))
                if (rad > 1f) {
                    drawCircle(color = dotColor, radius = rad, center = Offset(x, y))
                }
            }
        }
    }
}
