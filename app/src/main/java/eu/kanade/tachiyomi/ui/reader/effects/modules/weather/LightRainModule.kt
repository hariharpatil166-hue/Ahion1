package eu.kanade.tachiyomi.ui.reader.effects.modules.weather

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereSlot
import eu.kanade.tachiyomi.ui.reader.effects.EffectDrawUtils
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup

object LightRainModule : AtmosphereEffectModule {
    override val id: String = "atm_light_rain"
    override val title: String = "Light Rain"
    override val subtitle: String = "Fine slanted drizzle, faint over speech bubbles"
    override val group: EffectGroup = EffectGroup.WEATHER
    override val slot: AtmosphereSlot = AtmosphereSlot.WEATHER_NATURE
    override val accentColor: Color = Color(0xFF7DD3FC)
    override val defaultStrength: Float = 0.48f
    override val isAnimated: Boolean = true

    private val seeds = EffectDrawUtils.createSeeds(1101, 56)

    override fun DrawScope.drawAtmosphere(
        timeSec: Float,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val s = strength.coerceIn(0f, 1f)
        if (s <= 0.01f) return
        val t = if (reducedMotion) 0.4f else timeSec
        val count = if (isPreview) 26 else (18 + (seeds.size - 18) * s).toInt()
        val dropColor = Color(0xFFBAE6FD)
        for (i in 0 until count) {
            val p = seeds[i]
            val ny = EffectDrawUtils.positiveMod(p.y + t * (0.95f * p.speed), 1.12f) - 0.06f
            val nx = EffectDrawUtils.positiveMod(p.x - ny * 0.12f, 1.08f) - 0.04f
            val edge = EffectDrawUtils.edgeReadabilityFactor(nx, ny, centerFloor = 0.15f)
            val a = (0.28f * p.alpha * s * edge).coerceIn(0f, 0.46f)
            if (a <= 0.01f) continue
            val sx = nx * size.width
            val sy = ny * size.height
            val len = (if (isPreview) 10f else 24f) * (0.7f + p.size * 0.6f)
            drawLine(
                color = dropColor.copy(alpha = a),
                start = Offset(sx, sy),
                end = Offset(sx - len * 0.14f, sy + len),
                strokeWidth = (if (isPreview) 1.0f else 1.4f) + p.size * 0.4f,
                cap = StrokeCap.Round,
            )
        }
    }
}
