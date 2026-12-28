package eu.kanade.tachiyomi.ui.reader.effects.modules.weather

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereSlot
import eu.kanade.tachiyomi.ui.reader.effects.EffectDrawUtils
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import kotlin.math.sin

object SlidingDropletsModule : AtmosphereEffectModule {
    override val id: String = "atm_sliding_droplets"
    override val title: String = "Sliding Droplets"
    override val subtitle: String = "Beads of rain creeping slowly down screen edges"
    override val group: EffectGroup = EffectGroup.WEATHER
    override val slot: AtmosphereSlot = AtmosphereSlot.WEATHER_NATURE
    override val accentColor: Color = Color(0xFF38BDF8)
    override val defaultStrength: Float = 0.52f
    override val isAnimated: Boolean = true
    override val recommendedFrameIntervalMs: Long = 22L

    private val seeds = EffectDrawUtils.createSeeds(1202, 24)

    override fun DrawScope.drawAtmosphere(
        timeSec: Float,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val s = strength.coerceIn(0f, 1f)
        if (s <= 0.01f) return
        val t = if (reducedMotion) 1.2f else timeSec
        val count = if (isPreview) 10 else (8 + (seeds.size - 8) * s).toInt()
        for (i in 0 until count) {
            val p = seeds[i]
            // Bias droplets toward outer left/right margins for crisp bubble readability
            val leftSide = i % 2 == 0
            val nx = if (leftSide) p.x * 0.24f else 0.76f + p.x * 0.24f
            val ny = EffectDrawUtils.positiveMod(p.y + t * (0.045f + 0.055f * p.speed), 1.15f) - 0.07f
            val wobble = sin(t * 2.2f + p.phase) * (if (isPreview) 1.5f else 4f)
            val x = nx * size.width + wobble
            val y = ny * size.height
            val r = (if (isPreview) 2.2f else 3.8f) * (0.7f + p.size * 0.6f)
            val trailLen = r * (3.5f + p.speed * 3f)
            val a = (0.42f * p.alpha * s).coerceIn(0f, 0.55f)
            drawLine(
                color = Color(0xFFBAE6FD).copy(alpha = a * 0.35f),
                start = Offset(x, y - trailLen),
                end = Offset(x, y),
                strokeWidth = r * 0.55f,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = Color(0xFF93C5FD).copy(alpha = a * 0.6f),
                radius = r,
                center = Offset(x, y),
            )
            drawCircle(
                color = Color.White.copy(alpha = a * 0.85f),
                radius = r * 0.35f,
                center = Offset(x - r * 0.25f, y - r * 0.25f),
            )
        }
    }
}
