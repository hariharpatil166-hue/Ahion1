package eu.kanade.tachiyomi.ui.reader.effects.modules.nature

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereSlot
import eu.kanade.tachiyomi.ui.reader.effects.EffectDrawUtils
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import kotlin.math.cos
import kotlin.math.sin

object FirefliesModule : AtmosphereEffectModule {
    override val id: String = "atm_fireflies"
    override val title: String = "Fireflies"
    override val subtitle: String = "Slow floating warm & cyan glows around margins"
    override val group: EffectGroup = EffectGroup.NATURE_NIGHT
    override val slot: AtmosphereSlot = AtmosphereSlot.WEATHER_NATURE
    override val accentColor: Color = Color(0xFFFDE047)
    override val defaultStrength: Float = 0.52f
    override val isAnimated: Boolean = true
    override val recommendedFrameIntervalMs: Long = 22L

    private val seeds = EffectDrawUtils.createSeeds(2101, 24)

    override fun DrawScope.drawAtmosphere(
        timeSec: Float,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val s = strength.coerceIn(0f, 1f)
        if (s <= 0.01f) return
        val t = if (reducedMotion) 1.0f else timeSec
        val count = if (isPreview) 10 else (8 + (seeds.size - 8) * s).toInt()
        for (i in 0 until count) {
            val p = seeds[i]
            val nx = EffectDrawUtils.positiveMod(p.x + cos(t * (0.25f + p.speed * 0.2f) + p.phase) * 0.045f, 1f)
            val ny = EffectDrawUtils.positiveMod(p.y + sin(t * (0.22f + p.speed * 0.18f) + p.phase * 1.2f) * 0.045f, 1f)
            val edge = EffectDrawUtils.edgeReadabilityFactor(nx, ny, centerFloor = 0.16f)
            val pulse = 0.30f + 0.70f * ((sin(t * (0.9f + p.speed * 0.6f) + p.phase) + 1f) * 0.5f)
            val a = (0.72f * pulse * p.alpha * s * edge).coerceIn(0f, 0.85f)
            val r = (if (isPreview) 1.8f else 2.8f) * (0.65f + p.size * 0.55f)
            val c = Offset(nx * size.width, ny * size.height)
            val orb = if (i % 4 == 0) Color(0xFF7DD3FC) else Color(0xFFFDE047)
            drawCircle(color = orb.copy(alpha = a * 0.25f), radius = r * 3.4f, center = c)
            drawCircle(color = orb.copy(alpha = a), radius = r, center = c)
        }
    }
}
