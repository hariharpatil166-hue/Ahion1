package eu.kanade.tachiyomi.ui.reader.effects.modules.weather

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereSlot
import eu.kanade.tachiyomi.ui.reader.effects.EffectDrawUtils
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import kotlin.math.PI
import kotlin.math.sin

object DistantStormModule : AtmosphereEffectModule {
    override val id: String = "atm_distant_storm"
    override val title: String = "Distant Storm"
    override val subtitle: String = "Soft edge rain with rare, dim, slow lightning glow"
    override val group: EffectGroup = EffectGroup.WEATHER
    override val slot: AtmosphereSlot = AtmosphereSlot.WEATHER_NATURE
    override val accentColor: Color = Color(0xFF818CF8)
    override val defaultStrength: Float = 0.48f
    override val isAnimated: Boolean = true
    override val recommendedFrameIntervalMs: Long = 22L

    private val seeds = EffectDrawUtils.createSeeds(1303, 52)

    override fun DrawScope.drawAtmosphere(
        timeSec: Float,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val s = strength.coerceIn(0f, 1f)
        if (s <= 0.01f) return
        val t = if (reducedMotion) 0.5f else timeSec

        // Cool storm tint hugging top & side borders only
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color(0xFF1E293B).copy(alpha = (0.24f * s).coerceAtMost(0.32f)),
                0.28f to Color.Transparent,
                0.82f to Color.Transparent,
                1f to Color(0xFF0F172A).copy(alpha = (0.18f * s).coerceAtMost(0.24f)),
            ),
        )

        // Rare, dim, gentle single flash (12s cycle, max 0.12 alpha, no rapid flashing!)
        if (!reducedMotion) {
            val cycle = if (isPreview) 5.5f else 12.5f
            val phase = EffectDrawUtils.positiveMod(t, cycle)
            val flashDuration = 0.72f
            if (phase < flashDuration) {
                val glow = sin((phase / flashDuration) * PI.toFloat()).coerceIn(0f, 1f)
                val peakAlpha = (0.12f * glow * s).coerceAtMost(0.14f)
                val originX = if (((t / cycle).toInt() % 2) == 0) size.width * 0.18f else size.width * 0.82f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFC7D2FE).copy(alpha = peakAlpha), Color.Transparent),
                        center = Offset(originX, size.height * 0.08f),
                        radius = size.maxDimension * 0.72f,
                    ),
                    radius = size.maxDimension * 0.72f,
                    center = Offset(originX, size.height * 0.08f),
                )
            }
        }

        // Light diagonal drizzle weighted toward edges
        val count = if (isPreview) 20 else (16 + (seeds.size - 16) * s).toInt()
        for (i in 0 until count) {
            val p = seeds[i]
            val ny = EffectDrawUtils.positiveMod(p.y + t * (1.1f * p.speed), 1.15f) - 0.08f
            val nx = EffectDrawUtils.positiveMod(p.x - ny * 0.18f, 1.1f) - 0.05f
            val edge = EffectDrawUtils.edgeReadabilityFactor(nx, ny, centerFloor = 0.14f)
            val a = (0.26f * p.alpha * s * edge).coerceIn(0f, 0.42f)
            val sx = nx * size.width
            val sy = ny * size.height
            val len = (if (isPreview) 10f else 28f) * (0.7f + p.size * 0.5f)
            drawLine(
                color = Color(0xFFA5B4FC).copy(alpha = a),
                start = Offset(sx, sy),
                end = Offset(sx - len * 0.22f, sy + len),
                strokeWidth = if (isPreview) 1.0f else 1.4f,
                cap = StrokeCap.Round,
            )
        }
    }
}
