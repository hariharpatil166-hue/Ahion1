package eu.kanade.tachiyomi.ui.reader.effects.modules.chapter

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import eu.kanade.tachiyomi.ui.reader.effects.ChapterChangeEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.ChapterTransitionInfo
import eu.kanade.tachiyomi.ui.reader.effects.EffectDrawUtils
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup

object CoverGrowTransitionModule : ChapterChangeEffectModule {
    override val id: String = "chapter_cover_grow"
    override val title: String = "Cover Grow Reveal"
    override val subtitle: String = "Cover frame expands outward into the first page"
    override val group: EffectGroup = EffectGroup.CHAPTER_CHANGE
    override val accentColor: Color = Color(0xFF60A5FA)
    override val defaultStrength: Float = 0.68f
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
            drawRect(color = Color(0xFF0E1320).copy(alpha = (1f - p) * 0.45f * s))
            return
        }
        val grow = EffectDrawUtils.easeOutCubic(p)
        val fadeOut = (1f - p).coerceIn(0f, 1f)
        val startW = size.width * 0.34f
        val startH = size.height * 0.44f
        val w = startW + (size.width - startW) * grow
        val h = startH + (size.height - startH) * grow
        val left = (size.width - w) * 0.5f
        val top = (size.height - h) * 0.5f
        val corner = 18f * (1f - grow)

        drawRect(color = Color(0xFF090C14).copy(alpha = (0.48f * fadeOut * s).coerceIn(0f, 0.6f)))
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(
                    accentColor.copy(alpha = 0.28f * fadeOut * s),
                    Color(0xFF141823).copy(alpha = 0.72f * fadeOut * s),
                ),
            ),
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = CornerRadius(corner, corner),
        )
        drawRoundRect(
            color = accentColor.copy(alpha = (0.85f * fadeOut * s).coerceIn(0f, 0.9f)),
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(width = if (isPreview) 2f else 3.5f),
        )
    }
}
