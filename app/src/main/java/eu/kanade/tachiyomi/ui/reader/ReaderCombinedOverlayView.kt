@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.reader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import eu.kanade.tachiyomi.ui.reader.effects.ReaderEffectsController
import eu.kanade.tachiyomi.ui.reader.effects.ReaderEffectsHostOverlay
import eu.kanade.tachiyomi.ui.reader.effects.ReaderEffectsStore
import eu.kanade.tachiyomi.ui.reader.themes.ReaderUiChromeHost
import eu.kanade.tachiyomi.ui.reader.themes.ReaderUiPresetController
import eu.kanade.tachiyomi.ui.reader.themes.ReaderUiPresetStore
import eu.kanade.tachiyomi.ui.reader.themes.ReaderContrastGuard
import eu.kanade.tachiyomi.ui.reader.themes.ReaderUiPresetsCatalog

/**
 * Unified Compose host combining BOTH Manga Reader updates:
 *   1. 34 independent Effects modules (Weather, Nature, Paper & Light, Page Turns, Chapters, Feedback)
 *   2. 20 config-driven Reader UI Presets (single theme system, zero page tinting)
 *
 * Coupling details:
 *   - FX button opens the 34-module Effects dialog automatically.
 *   - UI button opens the 20-preset Theme picker automatically.
 *   - Switching to E-Ink (#18, disableMotion = true) automatically freezes animated effects too.
 *   - AMOLED auto-hide pauses while either dialog is open.
 *   - [mangaPageContent] is rendered untouched underneath both layers.
 */
@Composable
fun ReaderCombinedHost(
    chapterTitle: String,
    mangaTitle: String,
    currentPage: Int,
    totalPages: Int,
    onNavigateBack: () -> Unit,
    onPageSeek: (Int) -> Unit,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
    mangaId: Long? = null,
    chromeVisibleOverride: Boolean? = null,
    transparentBackdrop: Boolean = false,
    modifier: Modifier = Modifier,
    mangaPageContent: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    remember(context) {
        ReaderEffectsStore.ensureLoaded(context)
        ReaderUiPresetStore.ensureLoaded(context)
    }

    val activeGlobal by ReaderUiPresetStore.activePreset.collectAsState()
    val overrides by ReaderUiPresetStore.perMangaOverrides.collectAsState()
    val effectsDialogVisible by ReaderEffectsController.settingsVisible.collectAsState()

    val resolvedPreset = remember(mangaId, activeGlobal, overrides) {
        val pid = mangaId?.let { overrides[it] }
        if (pid != null) ReaderUiPresetsCatalog.byId(pid) else activeGlobal
    }

    val dynamicCover by ReaderUiPresetStore.dynamicCoverPalette.collectAsState()
    val resolvedPalette = remember(resolvedPreset, dynamicCover) {
        ReaderContrastGuard.resolvePalette(resolvedPreset, dynamicCover)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (transparentBackdrop) Modifier else Modifier.background(resolvedPalette.chromeBackdrop),
            ),
    ) {
        // Layer 1: Untouched Manga Pages (never tinted, blurred, dimmed, or filtered by UI presets)
        mangaPageContent()

        // Layer 2: Non-blocking Effects Overlay (all atmosphere modules off by default, center-faint)
        ReaderEffectsHostOverlay(
            modifier = Modifier.fillMaxSize(),
            includeSettingsDialog = true,
            forceReduceMotion = resolvedPreset.disableMotion,
        )

        // Layer 3: Config-driven Reader Chrome (20 UI Presets) + built-in FX & UI dialog triggers
        ReaderUiChromeHost(
            chapterTitle = chapterTitle,
            mangaTitle = mangaTitle,
            currentPage = currentPage,
            totalPages = totalPages,
            onNavigateBack = onNavigateBack,
            onPageSeek = onPageSeek,
            onPrevChapter = onPrevChapter,
            onNextChapter = onNextChapter,
            onOpenEffects = { ReaderEffectsController.openSettings(context) },
            mangaId = mangaId,
            chromeVisibleOverride = chromeVisibleOverride,
            pauseAutoHide = effectsDialogVisible,
            transparentBackdrop = true,
            modifier = Modifier.fillMaxSize(),
            mangaPageContent = {},
        )
    }
}

/**
 * Single drop-in XML View for ReaderActivity combining BOTH:
 *   - 34 Manga Reader Effects (`eu.kanade.tachiyomi.ui.reader.effects`)
 *   - 20 Manga Reader UI Presets (`eu.kanade.tachiyomi.ui.reader.themes`)
 *
 * Reactive Compose properties let ReaderActivity update page/chapter info anytime after inflation.
 * When chrome is hidden (Zen / AMOLED auto-hide), touches bypass this view completely.
 */
class ReaderCombinedOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    private val _chapterTitle = mutableStateOf("Chapter")
    private val _mangaTitle = mutableStateOf("Manga")
    private val _currentPage = mutableIntStateOf(1)
    private val _totalPages = mutableIntStateOf(1)
    private val _mangaId = mutableStateOf<Long?>(null)
    private val _onNavigateBack = mutableStateOf<() -> Unit>({})
    private val _onPageSeek = mutableStateOf<(Int) -> Unit>({})
    private val _onPrevChapter = mutableStateOf<() -> Unit>({})
    private val _onNextChapter = mutableStateOf<() -> Unit>({})

    var chapterTitle: String
        get() = _chapterTitle.value
        set(value) { _chapterTitle.value = value }

    var mangaTitle: String
        get() = _mangaTitle.value
        set(value) { _mangaTitle.value = value }

    var currentPage: Int
        get() = _currentPage.intValue
        set(value) { _currentPage.intValue = value }

    var totalPages: Int
        get() = _totalPages.intValue
        set(value) { _totalPages.intValue = value }

    var mangaId: Long?
        get() = _mangaId.value
        set(value) { _mangaId.value = value }

    var onNavigateBack: () -> Unit
        get() = _onNavigateBack.value
        set(value) { _onNavigateBack.value = value }

    var onPageSeek: (Int) -> Unit
        get() = _onPageSeek.value
        set(value) { _onPageSeek.value = value }

    var onPrevChapter: () -> Unit
        get() = _onPrevChapter.value
        set(value) { _onPrevChapter.value = value }

    var onNextChapter: () -> Unit
        get() = _onNextChapter.value
        set(value) { _onNextChapter.value = value }

    private val composeView = ComposeView(context).apply {
        isFocusable = false
        isFocusableInTouchMode = false
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            ReaderCombinedHost(
                chapterTitle = _chapterTitle.value,
                mangaTitle = _mangaTitle.value,
                currentPage = _currentPage.intValue,
                totalPages = _totalPages.intValue,
                onNavigateBack = _onNavigateBack.value,
                onPageSeek = _onPageSeek.value,
                onPrevChapter = _onPrevChapter.value,
                onNextChapter = _onNextChapter.value,
                mangaId = _mangaId.value,
                transparentBackdrop = true,
            )
        }
    }

    init {
        ReaderEffectsStore.ensureLoaded(context)
        ReaderUiPresetStore.ensureLoaded(context)
        addView(
            composeView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
    }

    fun updateState(
        mangaId: Long?,
        mangaTitle: String,
        chapterTitle: String,
        currentPage: Int,
        totalPages: Int,
    ) {
        this.mangaId = mangaId
        this.mangaTitle = mangaTitle
        this.chapterTitle = chapterTitle
        this.currentPage = currentPage
        this.totalPages = totalPages
    }

    fun openEffects() = ReaderEffectsController.openSettings(context)
    fun openPresets() = ReaderUiPresetController.openPicker(context)
    fun toggleChrome() = ReaderUiPresetController.toggleChromeVisibility()
    fun updateCover(drawable: Drawable?, fallbackGenres: List<String>? = null) =
        ReaderUiPresetStore.updateCoverFromDrawable(drawable, fallbackGenres)
    fun updateCover(bitmap: Bitmap?, fallbackGenres: List<String>? = null) =
        ReaderUiPresetStore.updateCoverFromBitmap(bitmap, fallbackGenres)
    fun onPageDrag(progress: Float) = ReaderEffectsController.onPageDrag(progress)
    fun applyPageTurnToView(pageView: View, progress: Float, isIncoming: Boolean, isRtl: Boolean = true) =
        ReaderEffectsController.applyPageTurnToView(context, pageView, progress, isIncoming, isRtl)
    fun triggerChapterChange(title: String, subtitle: String = "Next Chapter", isRtl: Boolean = true) =
        ReaderEffectsController.triggerChapterChange(title, subtitle, isRtl)
    fun triggerTapRipple(xNorm: Float, yNorm: Float) = ReaderEffectsController.triggerTapRipple(xNorm, yNorm)
    fun triggerChapterFinished() = ReaderEffectsController.triggerChapterFinished()

    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        if (!ReaderUiPresetController.chromeVisible.value && !ReaderUiPresetController.pickerVisible.value) {
            return false
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean {
        if (!ReaderUiPresetController.chromeVisible.value && !ReaderUiPresetController.pickerVisible.value) {
            return false
        }
        return super.onInterceptTouchEvent(ev)
    }
}
