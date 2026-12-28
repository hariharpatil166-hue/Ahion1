package eu.kanade.tachiyomi.ui.reader.effects.modules.paperlight

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereSlot
import eu.kanade.tachiyomi.ui.reader.effects.EffectDrawUtils
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup

object PaperGrainModule : AtmosphereEffectModule {
    override val id: String = "atm_paper_grain"
    override val title: String = "Paper Grain"
    override val subtitle: String = "Static manga print texture (0% background CPU)"
    override val group: EffectGroup = EffectGroup.PAPER_LIGHT
    override val slot: AtmosphereSlot = AtmosphereSlot.PAPER_LIGHT
    override val accentColor: Color = Color(0xFFD6C3A5)
    override val defaultStrength: Float = 0.45f
    override val isAnimated: Boolean = false

    private val seeds = EffectDrawUtils.createSeeds(3101, 240)

    override fun DrawScope.drawAtmosphere(
        timeSec: Float,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val s = strength.coerceIn(0f, 1f)
        if (s <= 0.01f) return
        val count = if (isPreview) 110 else seeds.size
        for (i in 0 until count) {
            val p = seeds[i]
            val edge = EffectDrawUtils.edgeReadabilityFactor(p.x, p.y, centerFloor = 0.28f)
            val a = (0.095f * p.alpha * s * edge).coerceIn(0f, 0.14f)
            val color = if (i % 2 == 0) Color(0xFF1F1B16) else Color(0xFFF5ECD7)
            drawCircle(
                color = color.copy(alpha = a),
                radius = 0.7f + p.size * 0.9f,
                center = Offset(p.x * size.width, p.y * size.height),
            )
        }
    }
}
