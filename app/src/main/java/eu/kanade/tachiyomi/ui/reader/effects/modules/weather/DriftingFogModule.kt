package eu.kanade.tachiyomi.ui.reader.effects.modules.weather

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereSlot
import eu.kanade.tachiyomi.ui.reader.effects.EffectDrawUtils
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import kotlin.math.sin

object DriftingFogModule : AtmosphereEffectModule {
    override val id: String = "atm_drifting_fog"
    override val title: String = "Drifting Fog"
    override val subtitle: String = "Slow mist banks rolling gently across top and bottom edges"
    override val group: EffectGroup = EffectGroup.WEATHER
    override val slot: AtmosphereSlot = AtmosphereSlot.WEATHER_NATURE
    override val accentColor: Color = Color(0xFFCBD5E1)
    override val defaultStrength: Float = 0.45f
    override val isAnimated: Boolean = true
    override val recommendedFrameIntervalMs: Long = 33L

    private val seeds = EffectDrawUtils.createSeeds(1505, 8)

    override fun DrawScope.drawAtmosphere(
        timeSec: Float,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val s = strength.coerceIn(0f, 1f)
        if (s <= 0.01f) return
        val t = if (reducedMotion) 0.5f else timeSec
        seeds.forEachIndexed { idx, p ->
            val dir = if (idx % 2 == 0) 1f else -1f
            // Keep mist banks near top & bottom borders so center panels stay sharp
            val bandY = if (idx < 4) 0.05f + p.y * 0.16f else 0.79f + p.y * 0.18f
            val driftX = EffectDrawUtils.positiveMod(p.x + dir * t * (0.025f + p.speed * 0.02f), 1.4f) - 0.2f
            val cx = driftX * size.width
            val cy = (bandY + sin(t * 0.35f + p.phase) * 0.015f) * size.height
            val rad = size.width * (0.36f + p.size * 0.22f)
            val a = (0.14f * p.alpha * s).coerceIn(0f, 0.24f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFCBD5E1).copy(alpha = a), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = rad,
                ),
                radius = rad,
                center = Offset(cx, cy),
            )
        }
    }
}
