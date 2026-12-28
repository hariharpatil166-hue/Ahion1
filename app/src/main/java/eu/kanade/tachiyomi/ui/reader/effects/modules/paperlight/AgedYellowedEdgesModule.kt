package eu.kanade.tachiyomi.ui.reader.effects.modules.paperlight

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereSlot
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup

object AgedYellowedEdgesModule : AtmosphereEffectModule {
    override val id: String = "atm_aged_edges"
    override val title: String = "Aged Yellowed Edges"
    override val subtitle: String = "Warm vintage paperback patina along outer borders"
    override val group: EffectGroup = EffectGroup.PAPER_LIGHT
    override val slot: AtmosphereSlot = AtmosphereSlot.PAPER_LIGHT
    override val accentColor: Color = Color(0xFFD9A05B)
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
        val edgeColor = Color(0xFFC2904A).copy(alpha = (0.34f * s).coerceAtMost(0.45f))
        val bandX = size.width * 0.18f
        val bandY = size.height * 0.14f
        drawRect(
            brush = Brush.horizontalGradient(
                0f to edgeColor,
                1f to Color.Transparent,
                startX = 0f,
                endX = bandX,
            ),
            size = size,
        )
        drawRect(
            brush = Brush.horizontalGradient(
                0f to Color.Transparent,
                1f to edgeColor,
                startX = size.width - bandX,
                endX = size.width,
            ),
            size = size,
        )
        drawRect(
            brush = Brush.verticalGradient(
                0f to edgeColor.copy(alpha = edgeColor.alpha * 0.9f),
                1f to Color.Transparent,
                startY = 0f,
                endY = bandY,
            ),
            size = size,
        )
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                1f to edgeColor.copy(alpha = edgeColor.alpha * 1.1f),
                startY = size.height - bandY,
                endY = size.height,
            ),
            size = size,
        )
    }
}
