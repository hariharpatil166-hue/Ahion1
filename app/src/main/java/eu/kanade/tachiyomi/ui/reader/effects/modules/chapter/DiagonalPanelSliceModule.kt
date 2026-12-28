package eu.kanade.tachiyomi.ui.reader.effects.modules.chapter

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.ChapterChangeEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.ChapterTransitionInfo
import eu.kanade.tachiyomi.ui.reader.effects.EffectDrawUtils
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup

object DiagonalPanelSliceModule : ChapterChangeEffectModule {
    override val id: String = "chapter_diagonal_slice"
    override val title: String = "Diagonal Panel Slice"
    override val subtitle: String = "Shonen speed-cut splits the screen diagonally"
    override val group: EffectGroup = EffectGroup.CHAPTER_CHANGE
    override val accentColor: Color = Color(0xFF38BDF8)
    override val defaultStrength: Float = 0.72f
    override val durationMs: Int = 540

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
            drawRect(color = Color(0xFF0A0A0E).copy(alpha = (1f - p) * 0.45f * s))
            return
        }
        val split = EffectDrawUtils.easeOutCubic(p) * size.width * 0.95f
        val top = Path().apply {
            moveTo(-split, 0f)
            lineTo(size.width - split, 0f)
            lineTo(size.width * 0.12f - split, size.height)
            lineTo(-split, size.height)
            close()
        }
        val bottom = Path().apply {
            moveTo(size.width + split, 0f)
            lineTo(size.width + split, size.height)
            lineTo(size.width * 0.12f + split, size.height)
            close()
        }
        val fill = Color(0xFF0E1118).copy(alpha = (0.86f * (1f - p * 0.3f) * s).coerceIn(0.2f, 0.92f))
        drawPath(top, color = fill)
        drawPath(bottom, color = fill)
        // Bright ink slash accent
        val slashAlpha = ((1f - p) * 0.85f * s).coerceIn(0f, 0.9f)
        if (slashAlpha > 0.02f) {
            drawLine(
                color = accentColor.copy(alpha = slashAlpha),
                start = Offset(size.width * 0.98f, 0f),
                end = Offset(size.width * 0.10f, size.height),
                strokeWidth = if (isPreview) 2.5f else 5f,
                cap = StrokeCap.Round,
            )
        }
    }
}
