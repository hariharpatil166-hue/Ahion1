package eu.kanade.tachiyomi.ui.reader.effects.modules.nature

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereSlot
import eu.kanade.tachiyomi.ui.reader.effects.EffectDrawUtils
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import kotlin.math.PI
import kotlin.math.sin

object RisingEmbersModule : AtmosphereEffectModule {
    override val id: String = "atm_rising_embers"
    override val title: String = "Rising Embers"
    override val subtitle: String = "Warm floating sparks rising softly from bottom edge"
    override val group: EffectGroup = EffectGroup.NATURE_NIGHT
    override val slot: AtmosphereSlot = AtmosphereSlot.WEATHER_NATURE
    override val accentColor: Color = Color(0xFFFB923C)
    override val defaultStrength: Float = 0.5f
    override val isAnimated: Boolean = true

    private val seeds = EffectDrawUtils.createSeeds(2303, 34)

    override fun DrawScope.drawAtmosphere(
        timeSec: Float,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val s = strength.coerceIn(0f, 1f)
        if (s <= 0.01f) return
        val t = if (reducedMotion) 0.7f else timeSec
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                0.76f to Color.Transparent,
                1f to Color(0xFFEA580C).copy(alpha = (0.14f * s).coerceAtMost(0.20f)),
            ),
        )
        val count = if (isPreview) 14 else (12 + (seeds.size - 12) * s).toInt()
        for (i in 0 until count) {
            val p = seeds[i]
            val prog = EffectDrawUtils.positiveMod(p.y + t * (0.09f + 0.11f * p.speed), 1f)
            val ny = 1.03f - prog * 1.08f
            val nx = EffectDrawUtils.positiveMod(p.x + sin(t * 1.6f + p.phase) * 0.035f, 1f)
            val edge = EffectDrawUtils.edgeReadabilityFactor(nx, ny, centerFloor = 0.18f)
            val fade = sin(prog * PI.toFloat()).coerceIn(0f, 1f)
            val a = (0.72f * fade * p.alpha * s * edge).coerceIn(0f, 0.85f)
            val r = (if (isPreview) 1.4f else 2.4f) * (0.65f + p.size * 0.55f)
            val col = when (i % 3) {
                0 -> Color(0xFFFDE047)
                1 -> Color(0xFFFB923C)
                else -> Color(0xFFEF4444)
            }
            val c = Offset(nx * size.width, ny * size.height)
            drawCircle(color = col.copy(alpha = a * 0.28f), radius = r * 2.5f, center = c)
            drawCircle(color = col.copy(alpha = a), radius = r, center = c)
        }
    }
}
