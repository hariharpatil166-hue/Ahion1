@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.reader.effects

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.compose.LifecycleStartEffect

/**
 * Full-screen pass-through Compose overlay rendering:
 * - Paired Atmosphere layer (1 Weather/Nature + 1 Paper & Light)
 * - Active Page Turn overlay shadow/curl/seam during drag
 * - Active Chapter Change reveal animation
 * - Active Feedback animation (Ink Ripple / Screentone Burst)
 * - Optional in-app Reader Effects Settings Dialog
 *
 * Strictly zero pointerInput/clickable/focusable modifiers so taps, swipes & pinch-zoom pass through.
 */
@Composable
fun ReaderEffectsHostOverlay(
    modifier: Modifier = Modifier,
    includeSettingsDialog: Boolean = true,
    forceReduceMotion: Boolean = false,
) {
    val context = LocalContext.current
    remember(context) { ReaderEffectsStore.ensureLoaded(context) }

    val snapshot by ReaderEffectsStore.state.collectAsState()
    val pageProgress by ReaderEffectsController.pageDragProgress.collectAsState()
    val isRtl by ReaderEffectsController.isRtl.collectAsState()
    val chapterEvent by ReaderEffectsController.chapterTransition.collectAsState()
    val feedbackEvent by ReaderEffectsController.feedbackEvent.collectAsState()
    val settingsVisible by ReaderEffectsController.settingsVisible.collectAsState()

    var isForeground by remember { mutableStateOf(true) }
    var systemReduceMotion by remember { mutableStateOf(MotionPolicy.isSystemReduceMotion(context)) }

    // Pause animation loop automatically whenever the reader leaves the foreground
    LifecycleStartEffect(context) {
        isForeground = true
        systemReduceMotion = MotionPolicy.isSystemReduceMotion(context)
        onStopOrDispose {
            isForeground = false
        }
    }

    val reducedMotion = forceReduceMotion || MotionPolicy.effectiveReduceMotion(
        systemReduceMotion = systemReduceMotion,
        respectSystem = snapshot.respectSystemReduceMotion,
        manualReduceMotion = snapshot.manualReduceMotion,
    )

    val activeAtmosphere = remember(snapshot.enabledIds) { snapshot.activeAtmospherePair() }
    val activePageTurn = remember(snapshot.enabledIds) { snapshot.activePageTurn() }
    val activeChapterModule = remember(snapshot.enabledIds) { snapshot.activeChapterChange() }
    val activeFeedbackModule = remember(snapshot.enabledIds, feedbackEvent?.kind) {
        feedbackEvent?.let { snapshot.activeFeedback(it.kind) }
    }

    // Determine whether we need a live clock at all (static effects = 0 fps = zero battery draw!)
    val minFrameMs = remember(activeAtmosphere, snapshot.batterySaverMode) {
        val animated = activeAtmosphere.filter { it.isAnimated }
        if (animated.isEmpty()) {
            0L
        } else {
            val fastest = animated.minOf { it.recommendedFrameIntervalMs }
            if (snapshot.batterySaverMode) maxOf(fastest, 33L) else fastest
        }
    }

    var atmosphereTimeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isForeground, reducedMotion, minFrameMs) {
        if (!isForeground || reducedMotion || minFrameMs <= 0L) return@LaunchedEffect
        var startNanos = -1L
        var lastEmitNanos = 0L
        val intervalNanos = minFrameMs * 1_000_000L
        while (true) {
            withFrameNanos { frameNanos ->
                if (startNanos < 0L) {
                    startNanos = frameNanos
                    lastEmitNanos = frameNanos
                } else if (frameNanos - lastEmitNanos >= intervalNanos) {
                    lastEmitNanos = frameNanos
                    atmosphereTimeSec = ((frameNanos - startNanos) / 1_000_000_000.0).toFloat()
                }
            }
        }
    }

    var chapterProgress by remember(chapterEvent?.id) { mutableFloatStateOf(0f) }
    LaunchedEffect(chapterEvent?.id, activeChapterModule, reducedMotion) {
        val ev = chapterEvent ?: return@LaunchedEffect
        val mod = activeChapterModule ?: run {
            ReaderEffectsController.clearChapterTransition(ev.id)
            return@LaunchedEffect
        }
        val durationMs = if (reducedMotion) 200 else mod.durationMs
        chapterProgress = 0f
        var startNanos = -1L
        while (chapterProgress < 1f) {
            withFrameNanos { nanos ->
                if (startNanos < 0L) startNanos = nanos
                val elapsedMs = (nanos - startNanos) / 1_000_000f
                chapterProgress = (elapsedMs / durationMs).coerceIn(0f, 1f)
            }
        }
        ReaderEffectsController.clearChapterTransition(ev.id)
    }

    var feedbackProgress by remember(feedbackEvent?.id) { mutableFloatStateOf(0f) }
    LaunchedEffect(feedbackEvent?.id, activeFeedbackModule, reducedMotion) {
        val ev = feedbackEvent ?: return@LaunchedEffect
        val mod = activeFeedbackModule ?: run {
            ReaderEffectsController.clearFeedbackEvent(ev.id)
            return@LaunchedEffect
        }
        val durationMs = if (reducedMotion) 180 else mod.durationMs
        feedbackProgress = 0f
        var startNanos = -1L
        while (feedbackProgress < 1f) {
            withFrameNanos { nanos ->
                if (startNanos < 0L) startNanos = nanos
                val elapsedMs = (nanos - startNanos) / 1_000_000f
                feedbackProgress = (elapsedMs / durationMs).coerceIn(0f, 1f)
            }
        }
        ReaderEffectsController.clearFeedbackEvent(ev.id)
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Paired Atmosphere Canvas (faint in center, stronger at edges)
        if (activeAtmosphere.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                activeAtmosphere.forEach { module ->
                    with(module) {
                        drawAtmosphere(
                            timeSec = atmosphereTimeSec,
                            strength = snapshot.strengthOf(module),
                            reducedMotion = reducedMotion,
                            isPreview = false,
                        )
                    }
                }
            }
        }

        // 2. Page Turn shadow/curl/spine overlay during page drags
        if (activePageTurn != null && kotlin.math.abs(pageProgress) > 0.005f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                with(activePageTurn) {
                    drawPageTurnOverlay(
                        progress = pageProgress,
                        strength = snapshot.strengthOf(activePageTurn),
                        reducedMotion = reducedMotion,
                        isRtl = isRtl,
                        isPreview = false,
                    )
                }
            }
        }

        // 3. Chapter Change Transition Canvas
        val activeChapterEvent = chapterEvent
        if (activeChapterEvent != null && activeChapterModule != null && chapterProgress < 1f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                with(activeChapterModule) {
                    drawChapterTransition(
                        progress = chapterProgress,
                        strength = snapshot.strengthOf(activeChapterModule),
                        info = activeChapterEvent.info,
                        reducedMotion = reducedMotion,
                        isPreview = false,
                    )
                }
            }
        }

        // 4. Tap / Finish Feedback Canvas
        val activeFeedbackEvent = feedbackEvent
        if (activeFeedbackEvent != null && activeFeedbackModule != null && feedbackProgress < 1f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                with(activeFeedbackModule) {
                    drawFeedback(
                        progress = feedbackProgress,
                        originNorm = Offset(activeFeedbackEvent.originXNorm, activeFeedbackEvent.originYNorm),
                        strength = snapshot.strengthOf(activeFeedbackModule),
                        reducedMotion = reducedMotion,
                        isPreview = false,
                    )
                }
            }
        }
    }

    if (includeSettingsDialog && settingsVisible) {
        ReaderEffectsSettingsDialog(
            onDismissRequest = ReaderEffectsController::closeSettings,
            forceReduceMotion = forceReduceMotion,
        )
    }
}

/**
 * Drop-in Android View wrapper for XML-based ReaderActivity (e.g., overlay inside FrameLayout).
 * Never blocks taps, swipes, long presses, or pinch-zoom gestures.
 */
class ReaderEffectsOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    private val composeView = ComposeView(context).apply {
        isClickable = false
        isFocusable = false
        isFocusableInTouchMode = false
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            ReaderEffectsHostOverlay(includeSettingsDialog = true)
        }
    }

    init {
        isClickable = false
        isFocusable = false
        isFocusableInTouchMode = false
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        ReaderEffectsStore.ensureLoaded(context)
        addView(
            composeView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
    }

    // Strict pass-through: let every tap/swipe/pinch go straight to the manga viewer below
    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean = false
    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean = false
    override fun onTouchEvent(event: MotionEvent?): Boolean = false
}
