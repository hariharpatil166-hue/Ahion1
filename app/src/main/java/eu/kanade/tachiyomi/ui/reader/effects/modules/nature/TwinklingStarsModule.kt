package eu.kanade.tachiyomi.ui.reader.effects.modules.nature

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereSlot
import eu.kanade.tachiyomi.ui.reader.effects.EffectDrawUtils
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import kotlin.math.sin

object TwinklingStarsModule : AtmosphereEffectModule {
    override val id: String = "atm_twinkling_stars"
    override val title: String = "Twinkling Stars"
    override val subtitle: String = "Quiet night sparkles softly framing the page"
    override val group: EffectGroup = EffectGroup.NATURE_NIGHT
    override val slot: AtmosphereSlot = AtmosphereSlot.WEATHER_NATURE
    override val accentColor: Color = Color(0xFFBFDBFE)
    override val defaultStrength: Float = 0.5f
    override val isAnimated: Boolean = true
    override val recommendedFrameIntervalMs: Long = 33L

    private val seeds = EffectDrawUtils.createSeeds(2202, 46)

    override fun DrawScope.drawAtmosphere(
        timeSec: Float,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val s = strength.coerceIn(0f, 1f)
        if (s <= 0.01f) return
        val t = if (reducedMotion) 0.5f else timeSec
        val count = if (isPreview) 22 else (18 + (seeds.size - 18) * s).toInt()
        for (i in 0 until count) {
            val p = seeds[i]
            val edge = EffectDrawUtils.edgeReadabilityFactor(p.x, p.y, centerFloor = 0.14f)
            val twinkle = 0.28f + 0.72f * ((sin(t * (0.9f + p.speed * 0.9f) + p.phase) + 1f) * 0.5f)
            val a = (0.68f * twinkle * p.alpha * s * edge).coerceIn(0f, 0.80f)
            val r = (if (isPreview) 1.0f else 1.6f) * (0.6f + p.size * 0.7f)
            val c = Offset(p.x * size.width, p.y * size.height)
            drawCircle(color = Color(0xFFE0F2FE).copy(alpha = a * 0.35f), radius = r * 2.2f, center = c)
            drawCircle(color = Color.White.copy(alpha = a), radius = r, center = c)
        }
    }
}
