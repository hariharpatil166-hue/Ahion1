package eu.kanade.tachiyomi.ui.reader.effects.modules.weather

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereSlot
import eu.kanade.tachiyomi.ui.reader.effects.EffectDrawUtils
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import kotlin.math.sin

object GentleSnowfallModule : AtmosphereEffectModule {
    override val id: String = "atm_gentle_snow"
    override val title: String = "Gentle Snowfall"
    override val subtitle: String = "Soft drifting flakes fading lightly near center"
    override val group: EffectGroup = EffectGroup.WEATHER
    override val slot: AtmosphereSlot = AtmosphereSlot.WEATHER_NATURE
    override val accentColor: Color = Color(0xFFE0F2FE)
    override val defaultStrength: Float = 0.5f
    override val isAnimated: Boolean = true

    private val seeds = EffectDrawUtils.createSeeds(1404, 48)

    override fun DrawScope.drawAtmosphere(
        timeSec: Float,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val s = strength.coerceIn(0f, 1f)
        if (s <= 0.01f) return
        val t = if (reducedMotion) 0.8f else timeSec
        val count = if (isPreview) 22 else (16 + (seeds.size - 16) * s).toInt()
        for (i in 0 until count) {
            val p = seeds[i]
            val ny = EffectDrawUtils.positiveMod(p.y + t * (0.045f + 0.06f * p.speed), 1.08f) - 0.04f
            val sway = sin(t * (0.7f + p.speed * 0.4f) + p.phase) * 0.04f
            val nx = EffectDrawUtils.positiveMod(p.x + sway, 1f)
            val edge = EffectDrawUtils.edgeReadabilityFactor(nx, ny, centerFloor = 0.18f)
            val a = (0.58f * p.alpha * s * edge).coerceIn(0f, 0.78f)
            val r = (if (isPreview) 1.6f else 2.8f) * (0.65f + p.size * 0.65f)
            val c = Offset(nx * size.width, ny * size.height)
            drawCircle(color = Color(0xFFE0F2FE).copy(alpha = a * 0.28f), radius = r * 2f, center = c)
            drawCircle(color = Color.White.copy(alpha = a), radius = r, center = c)
        }
    }
}
