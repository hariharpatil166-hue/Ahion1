package eu.kanade.tachiyomi.ui.reader.effects.modules.nature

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

object SwayingLeafShadowsModule : AtmosphereEffectModule {
    override val id: String = "atm_leaf_shadows"
    override val title: String = "Swaying Leaf Shadows"
    override val subtitle: String = "Gentle dappled tree shadows resting along the corners"
    override val group: EffectGroup = EffectGroup.NATURE_NIGHT
    override val slot: AtmosphereSlot = AtmosphereSlot.WEATHER_NATURE
    override val accentColor: Color = Color(0xFF4ADE80)
    override val defaultStrength: Float = 0.44f
    override val isAnimated: Boolean = true
    override val recommendedFrameIntervalMs: Long = 33L

    private val seeds = EffectDrawUtils.createSeeds(2505, 14)

    override fun DrawScope.drawAtmosphere(
        timeSec: Float,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val s = strength.coerceIn(0f, 1f)
        if (s <= 0.01f) return
        val t = if (reducedMotion) 0.5f else timeSec
        val shadowColor = Color(0xFF0F2418)
        seeds.forEachIndexed { idx, p ->
            // Place dappled canopy shadows exclusively near top corners / side edges
            val topRight = idx % 2 == 0
            val baseX = if (topRight) 0.82f + p.x * 0.22f else -0.04f + p.x * 0.22f
            val baseY = -0.02f + p.y * 0.36f
            val sway = sin(t * (0.45f + p.speed * 0.25f) + p.phase) * 0.025f
            val x = (baseX + sway) * size.width
            val y = (baseY + sway * 0.4f) * size.height
            val lw = size.width * (0.14f + p.size * 0.12f)
            val lh = lw * 0.48f
            val angle = (if (topRight) -32f else 32f) + sin(t * 0.55f + p.phase) * 8f
            val a = (0.16f * p.alpha * s).coerceIn(0f, 0.24f)
            rotate(degrees = angle, pivot = Offset(x, y)) {
                drawOval(
                    color = shadowColor.copy(alpha = a),
                    topLeft = Offset(x - lw * 0.5f, y - lh * 0.5f),
                    size = Size(lw, lh),
                )
            }
        }
    }
}
