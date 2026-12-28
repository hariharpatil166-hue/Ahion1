package eu.kanade.tachiyomi.ui.reader.effects.modules.paperlight

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereSlot
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup

object ReadingLampSpotlightModule : AtmosphereEffectModule {
    override val id: String = "atm_reading_lamp"
    override val title: String = "Reading Lamp Spotlight"
    override val subtitle: String = "Warm bright reading pool, darker corners outside"
    override val group: EffectGroup = EffectGroup.PAPER_LIGHT
    override val slot: AtmosphereSlot = AtmosphereSlot.PAPER_LIGHT
    override val accentColor: Color = Color(0xFFFDE68A)
    override val defaultStrength: Float = 0.55f
    override val isAnimated: Boolean = false

    override fun DrawScope.drawAtmosphere(
        timeSec: Float,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val s = strength.coerceIn(0f, 1f)
        if (s <= 0.01f) return
        val center = Offset(size.width * 0.5f, size.height * 0.44f)
        val radius = size.maxDimension * 0.68f
        drawRect(
            brush = Brush.radialGradient(
                0f to Color(0xFFFFF7D6).copy(alpha = (0.10f * s).coerceAtMost(0.14f)),
                0.45f to Color.Transparent,
                0.78f to Color(0xFF0A0806).copy(alpha = (0.34f * s).coerceAtMost(0.45f)),
                1f to Color(0xFF050403).copy(alpha = (0.62f * s).coerceAtMost(0.72f)),
                center = center,
                radius = radius,
            ),
            size = size,
        )
    }
}
