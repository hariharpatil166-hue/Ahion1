package eu.kanade.tachiyomi.ui.reader.effects.modules.paperlight

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereSlot
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import kotlin.math.sin

object CandlelightFlickerModule : AtmosphereEffectModule {
    override val id: String = "atm_candlelight"
    override val title: String = "Candlelight (Slow)"
    override val subtitle: String = "Cozy warm edge glow with gentle low-frequency breathing"
    override val group: EffectGroup = EffectGroup.PAPER_LIGHT
    override val slot: AtmosphereSlot = AtmosphereSlot.PAPER_LIGHT
    override val accentColor: Color = Color(0xFFFBBF24)
    override val defaultStrength: Float = 0.5f
    override val isAnimated: Boolean = true
    override val recommendedFrameIntervalMs: Long = 33L

    override fun DrawScope.drawAtmosphere(
        timeSec: Float,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val s = strength.coerceIn(0f, 1f)
        if (s <= 0.01f) return
        val t = if (reducedMotion) 0f else timeSec
        // Slow dual-sine breathing (0.45 Hz + 0.92 Hz) — zero harsh flicker or strobe!
        val wave = 0.88f + 0.08f * sin(t * 2.83f) + 0.04f * sin(t * 5.78f)
        val cx = size.width * 0.5f
        val cy = size.height * 0.54f
        val radius = size.maxDimension * 0.78f
        drawRect(
            brush = Brush.radialGradient(
                0f to Color(0xFFFFB74D).copy(alpha = (0.06f * wave * s).coerceAtMost(0.10f)),
                0.55f to Color(0xFFD97706).copy(alpha = (0.14f * wave * s).coerceAtMost(0.22f)),
                1f to Color(0xFF451A03).copy(alpha = (0.42f * s).coerceAtMost(0.50f)),
                center = Offset(cx, cy),
                radius = radius,
            ),
            size = size,
        )
    }
}
