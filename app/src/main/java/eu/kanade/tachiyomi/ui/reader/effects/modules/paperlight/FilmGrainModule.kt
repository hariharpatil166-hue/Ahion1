package eu.kanade.tachiyomi.ui.reader.effects.modules.paperlight

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.AtmosphereSlot
import eu.kanade.tachiyomi.ui.reader.effects.EffectDrawUtils
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup

object FilmGrainModule : AtmosphereEffectModule {
    override val id: String = "atm_film_grain"
    override val title: String = "Film Grain"
    override val subtitle: String = "Low-battery 10 fps analog grain, faint in center"
    override val group: EffectGroup = EffectGroup.PAPER_LIGHT
    override val slot: AtmosphereSlot = AtmosphereSlot.PAPER_LIGHT
    override val accentColor: Color = Color(0xFF9CA3AF)
    override val defaultStrength: Float = 0.42f
    override val isAnimated: Boolean = true
    // Swap between 4 cached seed frames at ~10 fps instead of 60 fps full noise
    override val recommendedFrameIntervalMs: Long = 100L
    override val previewFpsCap: Int = 10

    private val frames = listOf(
        EffectDrawUtils.createSeeds(3701, 160),
        EffectDrawUtils.createSeeds(3702, 160),
        EffectDrawUtils.createSeeds(3703, 160),
        EffectDrawUtils.createSeeds(3704, 160),
    )

    override fun DrawScope.drawAtmosphere(
        timeSec: Float,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    ) {
        val s = strength.coerceIn(0f, 1f)
        if (s <= 0.01f) return
        val frameIdx = if (reducedMotion) 0 else ((timeSec * 10f).toInt() and 3)
        val pts = frames[frameIdx]
        val count = if (isPreview) 85 else pts.size
        for (i in 0 until count) {
            val p = pts[i]
            val edge = EffectDrawUtils.edgeReadabilityFactor(p.x, p.y, centerFloor = 0.22f)
            val a = (0.11f * p.alpha * s * edge).coerceIn(0f, 0.16f)
            val col = if (i % 3 == 0) Color.White else Color.Black
            drawCircle(
                color = col.copy(alpha = a),
                radius = 0.65f + p.size * 0.85f,
                center = Offset(p.x * size.width, p.y * size.height),
            )
        }
    }
}
