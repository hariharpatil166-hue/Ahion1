package eu.kanade.tachiyomi.ui.reader.effects.modules.chapter

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import eu.kanade.tachiyomi.ui.reader.effects.ChapterChangeEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.ChapterTransitionInfo
import eu.kanade.tachiyomi.ui.reader.effects.EffectDrawUtils
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import kotlin.math.sin

object ChapterTitleCardSlamModule : ChapterChangeEffectModule {
    override val id: String = "chapter_title_slam"
    override val title: String = "Chapter Title Card Slam"
    override val subtitle: String = "Dramatic manga title plate snaps in between chapters"
    override val group: EffectGroup = EffectGroup.CHAPTER_CHANGE
    override val accentColor: Color = Color(0xFFF59E0B)
    override val defaultStrength: Float = 0.72f
    override val durationMs: Int = 920

    override fun DrawScope.drawChapterTransition(
        progress: Float,
        strength: Float,
        info: ChapterTransitionInfo,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val p = progress.coerceIn(0f, 1f)
        val s = strength.coerceIn(0f, 1f)
        val env = when {
            p < 0.22f -> EffectDrawUtils.easeOutBack(p / 0.22f)
            p > 0.78f -> 1f - EffectDrawUtils.easeOutCubic((p - 0.78f) / 0.22f)
            else -> 1f
        }.coerceIn(0f, 1.15f)
        val alpha = if (reducedMotion) sin(p * Math.PI).toFloat() else env.coerceIn(0f, 1f)
        drawRect(color = Color(0xFF0A0A0E).copy(alpha = (0.58f * alpha * s).coerceIn(0f, 0.72f)))

        val cardW = size.width * (0.76f + 0.08f * (1f - alpha))
        val cardH = size.height * (if (isPreview) 0.34f else 0.16f)
        val left = (size.width - cardW) * 0.5f
        val top = (size.height - cardH) * 0.5f

        drawRoundRect(
            color = Color(0xFF14161D).copy(alpha = (0.94f * alpha * s).coerceIn(0f, 0.96f)),
            topLeft = Offset(left, top),
            size = Size(cardW, cardH),
            cornerRadius = CornerRadius(8f, 8f),
        )
        drawRoundRect(
            color = accentColor.copy(alpha = (0.90f * alpha * s).coerceIn(0f, 0.95f)),
            topLeft = Offset(left, top),
            size = Size(cardW, cardH),
            cornerRadius = CornerRadius(8f, 8f),
            style = Stroke(width = if (isPreview) 2f else 4f),
        )
        // Graphic title bars representing the slammed chapter plaque (text rendered cleanly in overlay composable)
        drawRect(
            color = Color.White.copy(alpha = 0.85f * alpha),
            topLeft = Offset(left + cardW * 0.10f, top + cardH * 0.30f),
            size = Size(cardW * 0.58f, cardH * 0.15f),
        )
        drawRect(
            color = accentColor.copy(alpha = 0.78f * alpha),
            topLeft = Offset(left + cardW * 0.10f, top + cardH * 0.58f),
            size = Size(cardW * 0.36f, cardH * 0.11f),
        )
    }
}
