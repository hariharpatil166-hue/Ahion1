package eu.kanade.tachiyomi.ui.reader.effects.modules.weather

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereSlot
import eu.kanade.tachiyomi.ui.reader.effects.EffectDrawUtils
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import kotlin.math.sin

object FallingSakuraModule : AtmosphereEffectModule {
    override val id: String = "atm_sakura_petals"
    override val title: String = "Falling Sakura Petals"
    override val subtitle: String = "Soft pink cherry blossoms, faint over the center"
    override val group: EffectGroup = EffectGroup.WEATHER
    override val slot: AtmosphereSlot = AtmosphereSlot.WEATHER_NATURE
    override val accentColor: Color = Color(0xFFF472B6)
    override val defaultStrength: Float = 0.52f
    override val isAnimated: Boolean = true

    private val seeds = EffectDrawUtils.createSeeds(1707, 28)

    override fun DrawScope.drawAtmosphere(
        timeSec: Float,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val s = strength.coerceIn(0f, 1f)
        if (s <= 0.01f) return
        val t = if (reducedMotion) 0.9f else timeSec
        val count = if (isPreview) 12 else (9 + (seeds.size - 9) * s).toInt()
        for (i in 0 until count) {
            val p = seeds[i]
            val ny = EffectDrawUtils.positiveMod(p.y + t * (0.055f + 0.06f * p.speed), 1.1f) - 0.05f
            val nx = EffectDrawUtils.positiveMod(p.x + t * 0.03f * p.speed + sin(t * 1.1f + p.phase) * 0.045f, 1.08f) - 0.04f
            val edge = EffectDrawUtils.edgeReadabilityFactor(nx, ny, centerFloor = 0.22f)
            val a = (0.62f * p.alpha * s * edge).coerceIn(0f, 0.76f)
            val x = nx * size.width
            val y = ny * size.height
            val pw = (if (isPreview) 5.5f else 11.5f) * (0.7f + p.size * 0.55f)
            val ph = pw * 0.56f
            val color = if (i % 2 == 0) Color(0xFFF9A8D4) else Color(0xFFF472B6)
            val angle = (t * (32f + p.speed * 35f) + p.phase * 57f) % 360f
            rotate(degrees = angle, pivot = Offset(x, y)) {
                drawOval(
                    color = color.copy(alpha = a),
                    topLeft = Offset(x - pw * 0.5f, y - ph * 0.5f),
                    size = Size(pw, ph),
                )
            }
        }
    }
}
