package eu.kanade.tachiyomi.ui.reader.effects.modules.nature

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereSlot
import eu.kanade.tachiyomi.ui.reader.effects.EffectDrawUtils
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import kotlin.math.PI
import kotlin.math.sin

object UnderwaterBubblesModule : AtmosphereEffectModule {
    override val id: String = "atm_underwater_bubbles"
    override val title: String = "Underwater Bubbles"
    override val subtitle: String = "Calm rising bubbles & subtle expanding ripples"
    override val group: EffectGroup = EffectGroup.NATURE_NIGHT
    override val slot: AtmosphereSlot = AtmosphereSlot.WEATHER_NATURE
    override val accentColor: Color = Color(0xFF22D3EE)
    override val defaultStrength: Float = 0.48f
    override val isAnimated: Boolean = true
    override val recommendedFrameIntervalMs: Long = 22L

    private val seeds = EffectDrawUtils.createSeeds(2404, 28)

    override fun DrawScope.drawAtmosphere(
        timeSec: Float,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val s = strength.coerceIn(0f, 1f)
        if (s <= 0.01f) return
        val t = if (reducedMotion) 0.8f else timeSec
        val count = if (isPreview) 12 else (10 + (seeds.size - 10) * s).toInt()
        for (i in 0 until count) {
            val p = seeds[i]
            if (i < 5) {
                // Soft concentric ripple near edges
                val prog = EffectDrawUtils.positiveMod(t * (0.25f + p.speed * 0.15f) + p.phase, 1f)
                val nx = if (i % 2 == 0) 0.08f + p.x * 0.18f else 0.74f + p.x * 0.18f
                val ny = p.y
                val rad = (if (isPreview) 6f else 14f) + prog * (if (isPreview) 14f else 42f)
                val a = ((1f - prog) * 0.30f * s).coerceIn(0f, 0.38f)
                drawCircle(
                    color = Color(0xFF38BDF8).copy(alpha = a),
                    radius = rad,
                    center = Offset(nx * size.width, ny * size.height),
                    style = Stroke(width = 1.4f),
                )
            } else {
                val prog = EffectDrawUtils.positiveMod(p.y + t * (0.055f + 0.06f * p.speed), 1f)
                val ny = 1.04f - prog * 1.1f
                val nx = EffectDrawUtils.positiveMod(p.x + sin(t * 1.4f + p.phase) * 0.025f, 1f)
                val edge = EffectDrawUtils.edgeReadabilityFactor(nx, ny, centerFloor = 0.18f)
                val fade = sin(prog * PI.toFloat()).coerceIn(0f, 1f)
                val a = (0.48f * fade * p.alpha * s * edge).coerceIn(0f, 0.62f)
                val r = (if (isPreview) 2.2f else 4.2f) * (0.6f + p.size * 0.65f)
                val c = Offset(nx * size.width, ny * size.height)
                drawCircle(
                    color = Color(0xFFBAE6FD).copy(alpha = a),
                    radius = r,
                    center = c,
                    style = Stroke(width = 1.3f),
                )
                drawCircle(
                    color = Color.White.copy(alpha = a * 0.7f),
                    radius = r * 0.25f,
                    center = Offset(c.x - r * 0.3f, c.y - r * 0.3f),
                )
            }
        }
    }
}
