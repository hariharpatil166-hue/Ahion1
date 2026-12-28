package eu.kanade.tachiyomi.ui.reader.effects.modules.pageturns

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import eu.kanade.tachiyomi.ui.reader.effects.EffectDrawUtils
import eu.kanade.tachiyomi.ui.reader.effects.EffectGroup
import eu.kanade.tachiyomi.ui.reader.effects.PageTurnEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.PageTurnFrame
import kotlin.math.abs

object PanelGuidedZoomEffectModule : PageTurnEffectModule {
    override val id: String = "turn_panel_zoom"
    override val title: String = "Panel Guided Zoom"
    override val subtitle: String = "Steps through manga panels in reading order"
    override val group: EffectGroup = EffectGroup.PAGE_TURN
    override val accentColor: Color = Color(0xFFF59E0B)
    override val defaultStrength: Float = 0.65f
    override val recommendedDurationMs: Int = 320

    // Normalized fallback panels [left, top, right, bottom] (3-row manga grid)
    val defaultPanelsRtl: List<FloatArray> = listOf(
        floatArrayOf(0.50f, 0.04f, 0.96f, 0.34f),
        floatArrayOf(0.04f, 0.04f, 0.50f, 0.34f),
        floatArrayOf(0.04f, 0.36f, 0.96f, 0.66f),
        floatArrayOf(0.50f, 0.68f, 0.96f, 0.96f),
        floatArrayOf(0.04f, 0.68f, 0.50f, 0.96f),
    )

    val defaultPanelsLtr: List<FloatArray> = listOf(
        floatArrayOf(0.04f, 0.04f, 0.50f, 0.34f),
        floatArrayOf(0.50f, 0.04f, 0.96f, 0.34f),
        floatArrayOf(0.04f, 0.36f, 0.96f, 0.66f),
        floatArrayOf(0.04f, 0.68f, 0.50f, 0.96f),
        floatArrayOf(0.50f, 0.68f, 0.96f, 0.96f),
    )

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
        if (reducedMotion) return PageTurnFrame(alpha = 1f - a)
        val s = strength.coerceIn(0f, 1f)
        val zoom = 1f + EffectDrawUtils.easeInOutSine(1f - a) * (0.28f * s)
        val panX = progress * widthPx * 0.25f * s
        return PageTurnFrame(
            translationX = panX,
            scaleX = zoom,
            scaleY = zoom,
            alpha = 1f - a * 0.15f,
        )
    }

    override fun DrawScope.drawPageTurnOverlay(
        progress: Float,
        strength: Float,
        reducedMotion: Boolean,
        isRtl: Boolean,
        isPreview: Boolean,
    ) {
        val s = strength.coerceIn(0f, 1f)
        val panels = if (isRtl) defaultPanelsRtl else defaultPanelsLtr
        val idx = ((abs(progress) * panels.size).toInt()).coerceIn(0, panels.lastIndex)
        val rect = panels[idx]
        val left = rect[0] * size.width
        val top = rect[1] * size.height
        val w = (rect[2] - rect[0]) * size.width
        val h = (rect[3] - rect[1]) * size.height
        drawRoundRect(
            color = accentColor.copy(alpha = (0.55f * s).coerceIn(0.15f, 0.8f)),
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = CornerRadius(6f, 6f),
            style = Stroke(width = if (isPreview) 2.5f else 3f),
        )
    }
}
