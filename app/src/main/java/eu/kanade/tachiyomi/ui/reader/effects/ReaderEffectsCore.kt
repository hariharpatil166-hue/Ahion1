@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.reader.effects

import android.content.Context
import android.provider.Settings
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.random.Random

enum class EffectGroup(val label: String, val shortLabel: String) {
    WEATHER("Weather", "Weather"),
    NATURE_NIGHT("Nature & Night", "Nature"),
    PAPER_LIGHT("Paper & Light", "Paper & Light"),
    PAGE_TURN("Page Turns", "Page Turns"),
    CHAPTER_CHANGE("Chapter Changes", "Chapters"),
    FEEDBACK("Feedback", "Feedback"),
}

enum class AtmosphereSlot(val label: String) {
    WEATHER_NATURE("Weather / Nature"),
    PAPER_LIGHT("Paper & Light"),
}

data class ParticleSeed(
    val x: Float,
    val y: Float,
    val speed: Float,
    val size: Float,
    val phase: Float,
    val drift: Float,
    val alpha: Float,
    val variant: Int,
)

data class PageTurnFrame(
    val translationX: Float = 0f,
    val translationY: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val alpha: Float = 1f,
    val rotationY: Float = 0f,
    val cameraDistanceDp: Float = 16f,
    val shadowAlpha: Float = 0f,
    val curlAmount: Float = 0f,
)

data class ChapterTransitionInfo(
    val chapterTitle: String = "Chapter 12",
    val chapterSubtitle: String = "Next Chapter",
    val isRtl: Boolean = true,
)

enum class FeedbackKind {
    TAP_RIPPLE,
    CHAPTER_FINISHED,
}

data class FeedbackEvent(
    val id: Long,
    val kind: FeedbackKind,
    val originXNorm: Float = 0.5f,
    val originYNorm: Float = 0.5f,
)

sealed interface ReaderEffectModule {
    val id: String
    val title: String
    val subtitle: String
    val group: EffectGroup
    val accentColor: Color
    val defaultStrength: Float
        get() = 0.55f
    val defaultEnabled: Boolean
        get() = false
    val isAnimated: Boolean
        get() = false
    val previewFpsCap: Int
        get() = 60
}

interface AtmosphereEffectModule : ReaderEffectModule {
    val slot: AtmosphereSlot
    val recommendedFrameIntervalMs: Long
        get() = 16L

    fun DrawScope.drawAtmosphere(
        timeSec: Float,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    )
}

interface PageTurnEffectModule : ReaderEffectModule {
    val recommendedDurationMs: Int
        get() = 280
    override val isAnimated: Boolean
        get() = true

    /**
     * [progress] is in [-1f, 1f]:
     *   0f  = resting current page
     *  <0f  = outgoing toward left (or previous page depending on direction)
     *  >0f  = incoming from right
     */
    fun computeTransform(
        progress: Float,
        widthPx: Float,
        heightPx: Float,
        strength: Float,
        reducedMotion: Boolean,
        isIncoming: Boolean,
        isRtl: Boolean,
    ): PageTurnFrame

    fun DrawScope.drawPageTurnOverlay(
        progress: Float,
        strength: Float,
        reducedMotion: Boolean,
        isRtl: Boolean,
        isPreview: Boolean,
    )
}

interface ChapterChangeEffectModule : ReaderEffectModule {
    val durationMs: Int
        get() = 650
    override val isAnimated: Boolean
        get() = true

    /**
     * [progress] goes 0f -> 1f across the chapter transition.
     */
    fun DrawScope.drawChapterTransition(
        progress: Float,
        strength: Float,
        info: ChapterTransitionInfo,
        reducedMotion: Boolean,
        isPreview: Boolean,
    )
}

interface FeedbackEffectModule : ReaderEffectModule {
    val kind: FeedbackKind
    val durationMs: Int
        get() = 500
    override val isAnimated: Boolean
        get() = true

    fun DrawScope.drawFeedback(
        progress: Float,
        originNorm: Offset,
        strength: Float,
        reducedMotion: Boolean,
        isPreview: Boolean,
    )
}

object MotionPolicy {
    fun isSystemReduceMotion(context: Context): Boolean {
        return runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
            scale <= 0.01f
        }.getOrDefault(false)
    }

    fun effectiveReduceMotion(
        systemReduceMotion: Boolean,
        respectSystem: Boolean,
        manualReduceMotion: Boolean,
    ): Boolean = manualReduceMotion || (respectSystem && systemReduceMotion)
}

object EffectDrawUtils {
    const val TWO_PI: Float = (PI * 2.0).toFloat()

    /**
     * Deterministic particle seed list allocated once per module (zero per-frame allocations).
     */
    fun createSeeds(seed: Int, count: Int): List<ParticleSeed> {
        val rng = Random(seed)
        return List(count) { idx ->
            ParticleSeed(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                speed = 0.55f + rng.nextFloat() * 0.85f,
                size = 0.6f + rng.nextFloat() * 0.9f,
                phase = rng.nextFloat() * TWO_PI,
                drift = (rng.nextFloat() - 0.5f) * 2f,
                alpha = 0.45f + rng.nextFloat() * 0.55f,
                variant = idx % 4,
            )
        }
    }

    /**
     * Keeps art and speech bubbles crisp: returns [centerFloor] near the middle of the page,
     * ramping smoothly up to 1.0f around the outer edges.
     */
    fun edgeReadabilityFactor(
        nx: Float,
        ny: Float,
        centerFloor: Float = 0.16f,
        edgeStart: Float = 0.24f,
    ): Float {
        val dx = (nx - 0.5f) * 2f
        val dy = (ny - 0.5f) * 2f
        val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceIn(0f, 1.42f)
        val t = ((dist - edgeStart) / (1.0f - edgeStart)).coerceIn(0f, 1f)
        val smooth = t * t * (3f - 2f * t)
        return centerFloor + (1f - centerFloor) * smooth
    }

    fun easeOutCubic(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        val inv = 1f - c
        return 1f - inv * inv * inv
    }

    fun easeInOutSine(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return (-(kotlin.math.cos(PI * c) - 1.0) / 2.0).toFloat()
    }

    fun easeOutBack(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        val c1 = 1.70158f
        val c3 = c1 + 1f
        val x = c - 1f
        return 1f + c3 * x * x * x + c1 * x * x
    }

    fun positiveMod(value: Float, mod: Float): Float {
        val r = value % mod
        return if (r < 0f) r + mod else r
    }
}
