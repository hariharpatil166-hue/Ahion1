package eu.kanade.tachiyomi.ui.reader.effects.modules.nature

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereSlot
import eu.kanade.tachiyomi.ui.reader.effects.EffectDrawUtils
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import kotlin.math.cos
import kotlin.math.sin

object SunbeamsDustModule : AtmosphereEffectModule {
    override val id: String = "atm_sunbeams_dust"
    override val title: String = "Sunbeams & Dust"
    override val subtitle: String = "Soft corner god-rays with floating sunlit motes"
    override val group: EffectGroup = EffectGroup.NATURE_NIGHT
    override val slot: AtmosphereSlot = AtmosphereSlot.WEATHER_NATURE
    override val accentColor: Color = Color(0xFFFEF08A)
    override val defaultStrength: Float = 0.46f
    override val isAnimated: Boolean = true
    override val recommendedFrameIntervalMs: Long = 33L

    private val seeds = EffectDrawUtils.createSeeds(2606, 26)

    override fun DrawScope.drawAtmosphere(
        timeSec: Float,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val s = strength.coerceIn(0f, 1f)
        if (s <= 0.01f) return
        val t = if (reducedMotion) 0.5f else timeSec
        val w = size.width
        val h = size.height
        val origin = Offset(w * 0.08f, -h * 0.06f)

        // Warm diagonal rays fanning along top/left edges
        for (r in 0 until 3) {
            val sway = sin(t * (0.28f + r * 0.07f) + r) * w * 0.03f
            val spread = w * (0.14f + r * 0.22f) + sway
            val beamW = w * 0.14f
            val beamA = (0.11f * s * (0.75f + 0.25f * sin(t * 0.6f + r))).coerceIn(0f, 0.16f)
            val path = Path().apply {
                moveTo(origin.x, origin.y)
                lineTo(spread - beamW * 0.5f, h * 0.72f)
                lineTo(spread + beamW * 0.5f, h * 0.72f)
                close()
            }
            drawPath(
                path = path,
                brush = Brush.verticalGradient(
                    0f to Color(0xFFFEF08A).copy(alpha = beamA),
                    0.75f to Color(0xFFFDE68A).copy(alpha = beamA * 0.28f),
                    1f to Color.Transparent,
                ),
            )
        }

        // Dust motes
        val count = if (isPreview) 12 else (10 + (seeds.size - 10) * s).toInt()
        for (i in 0 until count) {
            val p = seeds[i]
            val nx = EffectDrawUtils.positiveMod(p.x + sin(t * 0.35f + p.phase) * 0.025f, 1f)
            val ny = EffectDrawUtils.positiveMod(p.y + cos(t * 0.30f + p.phase) * 0.025f, 1f)
            val edge = EffectDrawUtils.edgeReadabilityFactor(nx, ny, centerFloor = 0.20f)
            val a = (0.50f * p.alpha * s * edge).coerceIn(0f, 0.62f)
            drawCircle(
                color = Color(0xFFFEF9C3).copy(alpha = a),
                radius = (if (isPreview) 1.2f else 2.0f) * (0.6f + p.size * 0.6f),
                center = Offset(nx * w, ny * h),
            )
        }
    }
}
