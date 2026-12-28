package eu.kanade.tachiyomi.ui.reader.effects.modules.paperlight

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereSlot
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup

object SoftVignetteModule : AtmosphereEffectModule {
    override val id: String = "atm_soft_vignette"
    override val title: String = "Soft Vignette"
    override val subtitle: String = "Gently darkens outer corners while center stays crisp"
    override val group: EffectGroup = EffectGroup.PAPER_LIGHT
    override val slot: AtmosphereSlot = AtmosphereSlot.PAPER_LIGHT
    override val accentColor: Color = Color(0xFF64748B)
    override val defaultStrength: Float = 0.5f
    override val isAnimated: Boolean = false

    override fun DrawScope.drawAtmosphere(
        timeSec: Float,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val s = strength.coerceIn(0f, 1f)
        if (s <= 0.01f) return
        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        val radius = size.maxDimension * 0.72f
        drawRect(
            brush = Brush.radialGradient(
                0f to Color.Transparent,
                0.56f to Color.Transparent,
                1f to Color.Black.copy(alpha = (0.58f * s).coerceAtMost(0.68f)),
                center = center,
                radius = radius,
            ),
            size = size,
        )
    }
}
