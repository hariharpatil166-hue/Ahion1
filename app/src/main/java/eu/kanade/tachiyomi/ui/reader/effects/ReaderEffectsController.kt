@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.reader.effects

import android.content.Context
import android.view.View
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong

data class ActiveChapterTransition(
    val id: Long,
    val info: ChapterTransitionInfo,
)

/**
 * Lightweight bridge allowing View-based readers (PagerViewer, WebtoonViewer, ReaderActivity)
 * to trigger reader effects with 1-line calls while never intercepting touch input.
 */
object ReaderEffectsController {
    private val seq = AtomicLong(1L)

    private val _settingsVisible = MutableStateFlow(false)
    val settingsVisible: StateFlow<Boolean> = _settingsVisible.asStateFlow()

    private val _pageDragProgress = MutableStateFlow(0f)
    val pageDragProgress: StateFlow<Float> = _pageDragProgress.asStateFlow()

    private val _isRtl = MutableStateFlow(true)
    val isRtl: StateFlow<Boolean> = _isRtl.asStateFlow()

    private val _chapterTransition = MutableStateFlow<ActiveChapterTransition?>(null)
    val chapterTransition: StateFlow<ActiveChapterTransition?> = _chapterTransition.asStateFlow()

    private val _feedbackEvent = MutableStateFlow<FeedbackEvent?>(null)
    val feedbackEvent: StateFlow<FeedbackEvent?> = _feedbackEvent.asStateFlow()

    fun openSettings(context: Context) {
        ReaderEffectsStore.ensureLoaded(context)
        _settingsVisible.value = true
    }

    fun closeSettings() {
        _settingsVisible.value = false
    }

    fun setReadingDirection(isRtl: Boolean) {
        _isRtl.value = isRtl
    }

    /** Call from your pager/scroll callback with progress in [-1f, 1f] (0f at rest). */
    fun onPageDrag(progress: Float) {
        _pageDragProgress.value = progress.coerceIn(-1f, 1f)
    }

    /** Helper to apply the active Page Turn effect directly onto any Android View (Pager/PageView). */
    fun applyPageTurnToView(
        context: Context,
        view: View,
        progress: Float,
        isIncoming: Boolean,
        isRtl: Boolean = _isRtl.value,
    ) {
        ReaderEffectsStore.ensureLoaded(context)
        val snap = ReaderEffectsStore.state.value
        val module = snap.activePageTurn() ?: return
        val reduced = MotionPolicy.effectiveReduceMotion(
            systemReduceMotion = MotionPolicy.isSystemReduceMotion(context),
            respectSystem = snap.respectSystemReduceMotion,
            manualReduceMotion = snap.manualReduceMotion,
        )
        val frame = module.computeTransform(
            progress = progress,
            widthPx = view.width.toFloat().coerceAtLeast(1f),
            heightPx = view.height.toFloat().coerceAtLeast(1f),
            strength = snap.strengthOf(module),
            reducedMotion = reduced,
            isIncoming = isIncoming,
            isRtl = isRtl,
        )
        view.translationX = frame.translationX
        view.translationY = frame.translationY
        view.scaleX = frame.scaleX
        view.scaleY = frame.scaleY
        view.alpha = frame.alpha
        view.rotationY = frame.rotationY
        view.cameraDistance = frame.cameraDistanceDp * view.resources.displayMetrics.density * 8f
    }

    /** Call when the reader switches to a new chapter. */
    fun triggerChapterChange(
        title: String,
        subtitle: String = "Next Chapter",
        isRtl: Boolean = _isRtl.value,
    ) {
        _chapterTransition.value = ActiveChapterTransition(
            id = seq.incrementAndGet(),
            info = ChapterTransitionInfo(chapterTitle = title, chapterSubtitle = subtitle, isRtl = isRtl),
        )
    }

    fun clearChapterTransition(id: Long) {
        if (_chapterTransition.value?.id == id) {
            _chapterTransition.value = null
        }
    }

    /** Call inside your existing tap listener with normalized coordinates [0f..1f]. Never consumes taps. */
    fun triggerTapRipple(xNorm: Float, yNorm: Float) {
        _feedbackEvent.value = FeedbackEvent(
            id = seq.incrementAndGet(),
            kind = FeedbackKind.TAP_RIPPLE,
            originXNorm = xNorm.coerceIn(0f, 1f),
            originYNorm = yNorm.coerceIn(0f, 1f),
        )
    }

    /** Call when the user reaches/finishes the last page of a chapter. */
    fun triggerChapterFinished() {
        _feedbackEvent.value = FeedbackEvent(
            id = seq.incrementAndGet(),
            kind = FeedbackKind.CHAPTER_FINISHED,
            originXNorm = 0.5f,
            originYNorm = 0.5f,
        )
    }

    fun clearFeedbackEvent(id: Long) {
        if (_feedbackEvent.value?.id == id) {
            _feedbackEvent.value = null
        }
    }
}
