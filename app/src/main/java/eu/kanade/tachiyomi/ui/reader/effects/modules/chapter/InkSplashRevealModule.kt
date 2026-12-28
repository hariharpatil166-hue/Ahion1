package eu.kanade.tachiyomi.ui.reader.effects.modules.chapter

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.ChapterChangeEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.ChapterTransitionInfo
import eu.kanade.tachiyomi.ui.reader.effects.EffectDrawUtils
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

object InkSplashRevealModule : ChapterChangeEffectModule {
    override val id: String = "chapter_ink_splash"
    override val title: String = "Ink Splash Reveal"
    override val subtitle: String = "Organic sumi-ink bloom opens into the next chapter"
    override val group: EffectGroup = EffectGroup.CHAPTER_CHANGE
    override val accentColor: Color = Color(0xFF94A3B8)
    override val defaultStrength: Float = 0.72f
    override val durationMs: Int = 680

    private val lobeSeeds = EffectDrawUtils.createSeeds(8101, 14)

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
            drawRect(color = Color(0xFF0A0A0D).copy(alpha = (1f - p) * 0.55f * s))
            return
        }
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val maxR = hypot(cx.toDouble(), cy.toDouble()).toFloat() * 1.15f
        val spread = if (p < 0.5f) {
            EffectDrawUtils.easeOutCubic(p * 2f)
        } else {
            1f - EffectDrawUtils.easeOutCubic((p - 0.5f) * 2f)
        }
        val inkColor = Color(0xFF0B0B10).copy(alpha = (0.90f * s).coerceIn(0.2f, 0.96f))
        val baseR = maxR * spread * 0.72f
        drawCircle(color = inkColor, radius = baseR, center = Offset(cx, cy))
        lobeSeeds.forEach { seed ->
            val ang = seed.phase
            val dist = baseR * (0.65f + seed.speed * 0.35f)
            val r = baseR * (0.20f + seed.size * 0.16f)
            drawCircle(
                color = inkColor,
                radius = r,
                center = Offset(cx + cos(ang) * dist, cy + sin(ang) * dist),
            )
        }
    }
}
