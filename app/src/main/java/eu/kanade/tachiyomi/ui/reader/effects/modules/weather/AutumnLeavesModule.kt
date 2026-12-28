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

object AutumnLeavesModule : AtmosphereEffectModule {
    override val id: String = "atm_autumn_leaves"
    override val title: String = "Autumn Leaves"
    override val subtitle: String = "Tumbling amber & crimson leaves carried on the wind"
    override val group: EffectGroup = EffectGroup.WEATHER
    override val slot: AtmosphereSlot = AtmosphereSlot.WEATHER_NATURE
    override val accentColor: Color = Color(0xFFEA580C)
    override val defaultStrength: Float = 0.52f
    override val isAnimated: Boolean = true

    private val seeds = EffectDrawUtils.createSeeds(1606, 26)
    private val palette = listOf(
        Color(0xFFEA580C),
        Color(0xFFD97706),
        Color(0xFFDC2626),
        Color(0xFFF59E0B),
    )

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
            val ny = EffectDrawUtils.positiveMod(p.y + t * (0.06f + 0.07f * p.speed), 1.1f) - 0.05f
            val nx = EffectDrawUtils.positiveMod(p.x + t * 0.045f * p.speed + sin(t * 1.2f + p.phase) * 0.05f, 1.08f) - 0.04f
            val edge = EffectDrawUtils.edgeReadabilityFactor(nx, ny, centerFloor = 0.22f)
            val a = (0.68f * p.alpha * s * edge).coerceIn(0f, 0.80f)
            val x = nx * size.width
            val y = ny * size.height
            val lw = (if (isPreview) 6f else 13f) * (0.7f + p.size * 0.5f)
            val lh = lw * 0.55f
            val angle = (t * 42f * p.drift + p.phase * 57f) % 360f
            rotate(degrees = angle, pivot = Offset(x, y)) {
                drawOval(
                    color = palette[p.variant].copy(alpha = a),
                    topLeft = Offset(x - lw * 0.5f, y - lh * 0.5f),
                    size = Size(lw, lh),
                )
            }
        }
    }
}
