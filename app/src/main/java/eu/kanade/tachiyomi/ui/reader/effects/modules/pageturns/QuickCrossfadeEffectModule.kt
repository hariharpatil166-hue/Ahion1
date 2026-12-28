package eu.kanade.tachiyomi.ui.reader.effects.modules.pageturns

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import eu.kanade.tachiyomi.ui.reader.effects.PageTurnEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.PageTurnFrame
import kotlin.math.abs

object QuickCrossfadeEffectModule : PageTurnEffectModule {
    override val id: String = "turn_quick_crossfade"
    override val title: String = "Quick Crossfade"
    override val subtitle: String = "Crisp 150 ms page dissolve, gentle on eyes"
    override val group: EffectGroup = EffectGroup.PAGE_TURN
    override val accentColor: Color = Color(0xFFA78BFA)
    override val defaultStrength: Float = 0.7f
    override val recommendedDurationMs: Int = 150

    override fun computeTransform(
        progress: Float,
        widthPx: Float,
        heightPx: Float,
        strength: Float,
        reducedMotion: Boolean,
        isIncoming: Boolean,
        isRtl: Boolean,
    ): PageTurnFrame {
        val a = abs(progress.coerceIn(-1f, 1f))
        val fadeCurve = (1f - a).coerceIn(0f, 1f)
        val alpha = if (reducedMotion) fadeCurve else (1f - a * (0.65f + 0.35f * strength.coerceIn(0f, 1f)))
        return PageTurnFrame(
            translationX = 0f,
            alpha = alpha.coerceIn(0f, 1f),
        )
    }

    override fun DrawScope.drawPageTurnOverlay(
        progress: Float,
        strength: Float,
        reducedMotion: Boolean,
        isRtl: Boolean,
        isPreview: Boolean,
    ) = Unit
}
