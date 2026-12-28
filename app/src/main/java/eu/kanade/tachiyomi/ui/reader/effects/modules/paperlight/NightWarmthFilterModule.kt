package eu.kanade.tachiyomi.ui.reader.effects.modules.paperlight

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereSlot
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup

object NightWarmthFilterModule : AtmosphereEffectModule {
    override val id: String = "atm_night_warmth"
    override val title: String = "Night Warmth Filter"
    override val subtitle: String = "Amber blue-light comfort wash for late reading"
    override val group: EffectGroup = EffectGroup.PAPER_LIGHT
    override val slot: AtmosphereSlot = AtmosphereSlot.PAPER_LIGHT
    override val accentColor: Color = Color(0xFFF59E0B)
    override val defaultStrength: Float = 0.4f
    override val isAnimated: Boolean = false

    override fun DrawScope.drawAtmosphere(
        timeSec: Float,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val s = strength.coerceIn(0f, 1f)
        if (s <= 0.01f) return
        drawRect(
            color = Color(0xFFFF9826).copy(alpha = (0.28f * s).coerceAtMost(0.36f)),
            size = size,
        )
    }
}
