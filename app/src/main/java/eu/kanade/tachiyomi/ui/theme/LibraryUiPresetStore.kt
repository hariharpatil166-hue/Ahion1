package eu.kanade.tachiyomi.ui.theme

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import kotlin.random.Random

enum class LibraryPresetTabPosition {
    TOP,
    BOTTOM,
}

enum class LibraryPresetDecoration {
    NONE,
    PAPER_GRAIN,
    RADIAL_SPOTLIGHT,
    ARCHIVAL_LINES,
    SOFT_MARGIN_TINT,
    TOP_GLOW,
}

data class LibraryPresetSpec(
    val isDark: Boolean,
    val canvasTop: Color,
    val canvasBottom: Color,
    val surface: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val tabSurface: Color,
    val tabBorder: Color,
    val tabCornerDp: Int = 16,
    val tabBorderWidthDp: Int = 1,
    val tabHorizontalPaddingDp: Int = 12,
    val tabVerticalPaddingDp: Int = 6,
    val cardCornerDp: Int = 14,
    val tabPosition: LibraryPresetTabPosition = LibraryPresetTabPosition.TOP,
    val decoration: LibraryPresetDecoration = LibraryPresetDecoration.NONE,
    val disableAnimations: Boolean = false,
    val showHairlineDivider: Boolean = false,
    val fontFamily: FontFamily = FontFamily.Default,
    val lineHeightScale: Float = 1f,
    val letterSpacingDeltaSp: Float = 0f,
    val recommendedDisplayMode: LibraryDisplayMode = LibraryDisplayMode.CompactGrid,
    val recommendedPortraitColumns: Int = 0,
    val overrideTitleMaxLines: Int? = null,
    val overrideShowUrlInList: Boolean? = null,
    val recommendedDownloadBadge: Boolean? = null,
    val recommendedUnreadBadge: Boolean? = null,
    val recommendedShowContinueButton: Boolean? = null,
    val recommendedShowItemCount: Boolean? = null,
    val autoCoverBackdrop: Boolean = false,
)

enum class LibraryUiPreset(
    val id: String,
    val shortName: String,
    val displayName: String,
    val subtitle: String,
    val isFullHub: Boolean = false,
    val spec: LibraryPresetSpec,
) {
    CLASSIC(
        id = "classic",
        shortName = "Classic",
        displayName = "Classic Default",
        subtitle = "Follows your app theme & layout",
        spec = LibraryPresetSpec(
            isDark = true,
            canvasTop = Color(0xFF0E1320),
            canvasBottom = Color(0xFF0B0E14),
            surface = Color(0xFF141823),
            surfaceContainer = Color(0xFF181D2A),
            surfaceContainerHigh = Color(0xFF1F2535),
            surfaceContainerHighest = Color(0xFF283044),
            primary = Color(0xFF38BDF8),
            onPrimary = Color(0xFF06202C),
            primaryContainer = Color(0xFF123647),
            onPrimaryContainer = Color(0xFFBAE6FD),
            onSurface = Color(0xFFE6E9F0),
            onSurfaceVariant = Color(0xFF9AA3B5),
            outline = Color(0xFF2E3748),
            tabSurface = Color(0xCC141823),
            tabBorder = Color.White.copy(alpha = 0.08f),
        ),
    ),
    CINEMATIC_HUB(
        id = "cinematic_hub",
        shortName = "Hub",
        displayName = "Cinematic Media Hub",
        subtitle = "Full-library showcase & spotlight rows",
        isFullHub = true,
        spec = LibraryPresetSpec(
            isDark = true,
            canvasTop = Color(0xFF090D16),
            canvasBottom = Color(0xFF05070B),
            surface = Color(0xFF121722),
            surfaceContainer = Color(0xFF171E2C),
            surfaceContainerHigh = Color(0xFF1E2738),
            surfaceContainerHighest = Color(0xFF263147),
            primary = Color(0xFF60A5FA),
            onPrimary = Color(0xFF061A33),
            primaryContainer = Color(0xFF172C4D),
            onPrimaryContainer = Color(0xFFDBEAFE),
            onSurface = Color(0xFFF3F6FB),
            onSurfaceVariant = Color(0xFF9AA8BF),
            outline = Color(0xFF2B3548),
            tabSurface = Color(0xCC121722),
            tabBorder = Color.White.copy(alpha = 0.12f),
            decoration = LibraryPresetDecoration.RADIAL_SPOTLIGHT,
        ),
    ),
    CINEMATIC_GLASS(
        id = "cinematic_glass",
        shortName = "Cinematic",
        displayName = "09 · Cinematic Glass",
        subtitle = "Hub-style Obsidian glass, blur backdrop & genre glow",
        isFullHub = false,
        spec = LibraryPresetSpec(
            isDark = true,
            canvasTop = Color(0xFF0E1320),
            canvasBottom = Color(0xFF07090E),
            surface = Color(0xFF141823),
            surfaceContainer = Color(0xFF191F2E),
            surfaceContainerHigh = Color(0xFF21293C),
            surfaceContainerHighest = Color(0xFF2A344D),
            primary = Color(0xFF38BDF8),
            onPrimary = Color(0xFF051C28),
            primaryContainer = Color(0xFF0E3245),
            onPrimaryContainer = Color(0xFFBAE6FD),
            onSurface = Color(0xFFF3F6FB),
            onSurfaceVariant = Color(0xFF9FB0C8),
            outline = Color(0xFF2C3A52),
            tabSurface = Color(0xBA141823),
            tabBorder = Color(0xFF38BDF8).copy(alpha = 0.28f),
            tabCornerDp = 18,
            cardCornerDp = 14,
            decoration = LibraryPresetDecoration.RADIAL_SPOTLIGHT,
            recommendedDisplayMode = LibraryDisplayMode.ComfortableGrid,
            recommendedPortraitColumns = 2,
            overrideTitleMaxLines = 2,
            recommendedUnreadBadge = true,
            recommendedShowContinueButton = true,
            recommendedShowItemCount = true,
            autoCoverBackdrop = true,
        ),
    ),
    TANKOBON_PRINT(
        id = "tankobon_print",
        shortName = "Tankobon",
        displayName = "01 · Tankobon Print",
        subtitle = "Warm paper, grain texture & classic serif",
        spec = LibraryPresetSpec(
            isDark = false,
            canvasTop = Color(0xFFF6F1E7),
            canvasBottom = Color(0xFFEEE4D3),
            surface = Color(0xFFFBF7F0),
            surfaceContainer = Color(0xFFEFE7D8),
            surfaceContainerHigh = Color(0xFFE8DEC9),
            surfaceContainerHighest = Color(0xFFDFD3BB),
            primary = Color(0xFF8C3B2B),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFEBD2C8),
            onPrimaryContainer = Color(0xFF3A150E),
            onSurface = Color(0xFF201B16),
            onSurfaceVariant = Color(0xFF5E5246),
            outline = Color(0xFFC5B59C),
            tabSurface = Color(0xFFFBF7F0),
            tabBorder = Color(0xFFD5C7AF),
            tabCornerDp = 8,
            cardCornerDp = 6,
            decoration = LibraryPresetDecoration.PAPER_GRAIN,
            fontFamily = FontFamily.Serif,
            lineHeightScale = 1.12f,
            letterSpacingDeltaSp = 0.15f,
            recommendedDisplayMode = LibraryDisplayMode.ComfortableGrid,
            recommendedPortraitColumns = 2,
            overrideTitleMaxLines = 3,
            recommendedUnreadBadge = true,
            recommendedDownloadBadge = false,
        ),
    ),
    MIDNIGHT_OLED(
        id = "midnight_oled",
        shortName = "OLED",
        displayName = "02 · Midnight OLED",
        subtitle = "Pure #000000 canvas, ash ink & zero glow",
        spec = LibraryPresetSpec(
            isDark = true,
            canvasTop = Color(0xFF000000),
            canvasBottom = Color(0xFF000000),
            surface = Color(0xFF000000),
            surfaceContainer = Color(0xFF0A0A0A),
            surfaceContainerHigh = Color(0xFF121212),
            surfaceContainerHighest = Color(0xFF1A1A1A),
            primary = Color(0xFF8CA0AE),
            onPrimary = Color(0xFF090D10),
            primaryContainer = Color(0xFF151D22),
            onPrimaryContainer = Color(0xFFC9D5DE),
            onSurface = Color(0xFFB8B8B8),
            onSurfaceVariant = Color(0xFF707070),
            outline = Color(0xFF242424),
            tabSurface = Color(0xFF000000),
            tabBorder = Color(0xFF1B1B1B),
            tabCornerDp = 12,
            cardCornerDp = 8,
            recommendedDisplayMode = LibraryDisplayMode.CoverOnlyGrid,
            recommendedPortraitColumns = 3,
            overrideTitleMaxLines = 1,
            recommendedUnreadBadge = true,
            recommendedDownloadBadge = false,
        ),
    ),
    EINK_MINIMAL(
        id = "eink_minimal",
        shortName = "E-Ink",
        displayName = "03 · E-Ink Minimal",
        subtitle = "High-contrast monochrome, no animations",
        spec = LibraryPresetSpec(
            isDark = false,
            canvasTop = Color(0xFFFAFAFA),
            canvasBottom = Color(0xFFFAFAFA),
            surface = Color(0xFFFFFFFF),
            surfaceContainer = Color(0xFFF0F0F0),
            surfaceContainerHigh = Color(0xFFE6E6E6),
            surfaceContainerHighest = Color(0xFFD9D9D9),
            primary = Color(0xFF111111),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFE2E2E2),
            onPrimaryContainer = Color(0xFF000000),
            onSurface = Color(0xFF0A0A0A),
            onSurfaceVariant = Color(0xFF444444),
            outline = Color(0xFF1E1E1E),
            tabSurface = Color(0xFFFFFFFF),
            tabBorder = Color(0xFF1A1A1A),
            tabCornerDp = 2,
            tabBorderWidthDp = 1,
            cardCornerDp = 2,
            disableAnimations = true,
            showHairlineDivider = true,
            fontFamily = FontFamily.SansSerif,
            recommendedDisplayMode = LibraryDisplayMode.List,
            overrideTitleMaxLines = 2,
            recommendedUnreadBadge = true,
            recommendedDownloadBadge = false,
            recommendedShowItemCount = true,
        ),
    ),
    WEBTOON_STREAM(
        id = "webtoon_stream",
        shortName = "Webtoon",
        displayName = "04 · Webtoon Stream",
        subtitle = "Edge-to-edge full-bleed dark cyan flow",
        spec = LibraryPresetSpec(
            isDark = true,
            canvasTop = Color(0xFF0A0F18),
            canvasBottom = Color(0xFF06090F),
            surface = Color(0xFF101826),
            surfaceContainer = Color(0xFF151F30),
            surfaceContainerHigh = Color(0xFF1C283E),
            surfaceContainerHighest = Color(0xFF24334E),
            primary = Color(0xFF22D3EE),
            onPrimary = Color(0xFF04222A),
            primaryContainer = Color(0xFF0E3A46),
            onPrimaryContainer = Color(0xFFB5F4FF),
            onSurface = Color(0xFFE7EEF7),
            onSurfaceVariant = Color(0xFF8EA1BB),
            outline = Color(0xFF26354B),
            tabSurface = Color(0xE6101826),
            tabBorder = Color(0xFF22D3EE).copy(alpha = 0.22f),
            tabCornerDp = 0,
            tabHorizontalPaddingDp = 0,
            tabVerticalPaddingDp = 0,
            cardCornerDp = 4,
            decoration = LibraryPresetDecoration.TOP_GLOW,
            fontFamily = FontFamily.SansSerif,
            recommendedDisplayMode = LibraryDisplayMode.CoverOnlyGrid,
            recommendedPortraitColumns = 2,
            overrideTitleMaxLines = 1,
            recommendedUnreadBadge = true,
        ),
    ),
    PANEL_FOCUS(
        id = "panel_focus",
        shortName = "Panel",
        displayName = "05 · Panel Focus",
        subtitle = "Theatre spotlight & framed amber accents",
        spec = LibraryPresetSpec(
            isDark = true,
            canvasTop = Color(0xFF121116),
            canvasBottom = Color(0xFF09090C),
            surface = Color(0xFF18171E),
            surfaceContainer = Color(0xFF201F28),
            surfaceContainerHigh = Color(0xFF282732),
            surfaceContainerHighest = Color(0xFF33313F),
            primary = Color(0xFFF59E0B),
            onPrimary = Color(0xFF1C1202),
            primaryContainer = Color(0xFF3E2B08),
            onPrimaryContainer = Color(0xFFFDE68A),
            onSurface = Color(0xFFF3F0EA),
            onSurfaceVariant = Color(0xFFA6A096),
            outline = Color(0xFF38332B),
            tabSurface = Color(0xE018171E),
            tabBorder = Color(0xFFF59E0B).copy(alpha = 0.28f),
            tabCornerDp = 10,
            cardCornerDp = 8,
            decoration = LibraryPresetDecoration.RADIAL_SPOTLIGHT,
            recommendedDisplayMode = LibraryDisplayMode.ComfortableGrid,
            recommendedPortraitColumns = 2,
            overrideTitleMaxLines = 2,
            recommendedShowContinueButton = true,
        ),
    ),
    SCHOLAR_LORE(
        id = "scholar_lore",
        shortName = "Scholar",
        displayName = "06 · Scholar & Lore",
        subtitle = "Archival index, brass rules & serif ledger",
        spec = LibraryPresetSpec(
            isDark = true,
            canvasTop = Color(0xFF15191F),
            canvasBottom = Color(0xFF101318),
            surface = Color(0xFF1C222A),
            surfaceContainer = Color(0xFF232A34),
            surfaceContainerHigh = Color(0xFF2B333F),
            surfaceContainerHighest = Color(0xFF353F4E),
            primary = Color(0xFFC9A25E),
            onPrimary = Color(0xFF1C1506),
            primaryContainer = Color(0xFF3B301C),
            onPrimaryContainer = Color(0xFFF1E0B9),
            onSurface = Color(0xFFE7E1D5),
            onSurfaceVariant = Color(0xFF9F998C),
            outline = Color(0xFF3C434D),
            tabSurface = Color(0xFF1C222A),
            tabBorder = Color(0xFFC9A25E).copy(alpha = 0.28f),
            tabCornerDp = 6,
            cardCornerDp = 4,
            decoration = LibraryPresetDecoration.ARCHIVAL_LINES,
            showHairlineDivider = true,
            fontFamily = FontFamily.Serif,
            lineHeightScale = 1.08f,
            letterSpacingDeltaSp = 0.2f,
            recommendedDisplayMode = LibraryDisplayMode.List,
            overrideTitleMaxLines = 3,
            overrideShowUrlInList = true,
            recommendedShowItemCount = true,
        ),
    ),
    COMFORT_DYSLEXIA(
        id = "comfort_dyslexia",
        shortName = "Comfort",
        displayName = "07 · Comfort & Dyslexia",
        subtitle = "Soft sage tint, wide spacing & easy reading",
        spec = LibraryPresetSpec(
            isDark = false,
            canvasTop = Color(0xFFEDF3EC),
            canvasBottom = Color(0xFFE3ECE2),
            surface = Color(0xFFF5F9F4),
            surfaceContainer = Color(0xFFE1EAE0),
            surfaceContainerHigh = Color(0xFFD8E3D7),
            surfaceContainerHighest = Color(0xFFCEDBCE),
            primary = Color(0xFF2D6A62),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFCBE2DC),
            onPrimaryContainer = Color(0xFF10322E),
            onSurface = Color(0xFF1D2A22),
            onSurfaceVariant = Color(0xFF475A4E),
            outline = Color(0xFFA7BCB0),
            tabSurface = Color(0xFFF5F9F4),
            tabBorder = Color(0xFFB5C9BD),
            tabCornerDp = 20,
            cardCornerDp = 16,
            decoration = LibraryPresetDecoration.SOFT_MARGIN_TINT,
            fontFamily = FontFamily.SansSerif,
            lineHeightScale = 1.22f,
            letterSpacingDeltaSp = 0.5f,
            recommendedDisplayMode = LibraryDisplayMode.ComfortableGrid,
            recommendedPortraitColumns = 2,
            overrideTitleMaxLines = 3,
            recommendedUnreadBadge = true,
        ),
    ),
    COMMUTER_EXPRESS(
        id = "commuter_express",
        shortName = "Commuter",
        displayName = "08 · Commuter Express",
        subtitle = "Bottom thumb tabs & bold quick-action deck",
        spec = LibraryPresetSpec(
            isDark = true,
            canvasTop = Color(0xFF0E1624),
            canvasBottom = Color(0xFF080D16),
            surface = Color(0xFF152033),
            surfaceContainer = Color(0xFF1C2A42),
            surfaceContainerHigh = Color(0xFF243552),
            surfaceContainerHighest = Color(0xFF2D4164),
            primary = Color(0xFFFF6B4A),
            onPrimary = Color(0xFF230A04),
            primaryContainer = Color(0xFF4C2118),
            onPrimaryContainer = Color(0xFFFFD6CC),
            onSurface = Color(0xFFF0F4FA),
            onSurfaceVariant = Color(0xFF9EB2CA),
            outline = Color(0xFF304360),
            tabSurface = Color(0xF0152033),
            tabBorder = Color(0xFFFF6B4A).copy(alpha = 0.30f),
            tabCornerDp = 22,
            tabHorizontalPaddingDp = 10,
            tabVerticalPaddingDp = 8,
            cardCornerDp = 14,
            tabPosition = LibraryPresetTabPosition.BOTTOM,
            fontFamily = FontFamily.SansSerif,
            recommendedDisplayMode = LibraryDisplayMode.CompactGrid,
            recommendedPortraitColumns = 2,
            overrideTitleMaxLines = 2,
            recommendedDownloadBadge = true,
            recommendedUnreadBadge = true,
            recommendedShowContinueButton = true,
        ),
    );

    companion object {
        fun fromId(id: String?): LibraryUiPreset =
            entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

object LibraryUiPresetStore {
    private const val PREFS_NAME = "tsundoku_library_ui_presets"
    private const val KEY_GLOBAL_PRESET = "global_preset"
    private const val KEY_LAST_NON_HUB = "last_non_hub_preset"
    private const val KEY_CATEGORY_PRESETS_JSON = "category_presets_json"
    private const val KEY_SHOW_QUICK_BAR = "show_quick_bar"
    private const val KEY_SYNC_LAYOUT = "sync_layout_on_select"

    @Volatile
    private var initialized = false

    private val _globalPreset = MutableStateFlow(LibraryUiPreset.CLASSIC)
    val globalPreset: StateFlow<LibraryUiPreset> = _globalPreset.asStateFlow()

    private val _categoryPresets = MutableStateFlow<Map<Long, LibraryUiPreset>>(emptyMap())
    val categoryPresets: StateFlow<Map<Long, LibraryUiPreset>> = _categoryPresets.asStateFlow()

    private val _showQuickBar = MutableStateFlow(true)
    val showQuickBar: StateFlow<Boolean> = _showQuickBar.asStateFlow()

    private val _syncLayoutOnSelect = MutableStateFlow(false)
    val syncLayoutOnSelect: StateFlow<Boolean> = _syncLayoutOnSelect.asStateFlow()

    private var lastNonHubPreset: LibraryUiPreset = LibraryUiPreset.CLASSIC

    fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedGlobal = LibraryUiPreset.fromId(prefs.getString(KEY_GLOBAL_PRESET, LibraryUiPreset.CLASSIC.id))
            val savedLastNonHub = LibraryUiPreset.fromId(prefs.getString(KEY_LAST_NON_HUB, LibraryUiPreset.CLASSIC.id))
                .let { if (it.isFullHub) LibraryUiPreset.CLASSIC else it }

            _globalPreset.value = savedGlobal
            lastNonHubPreset = savedLastNonHub
            _showQuickBar.value = prefs.getBoolean(KEY_SHOW_QUICK_BAR, true)
            _syncLayoutOnSelect.value = prefs.getBoolean(KEY_SYNC_LAYOUT, false)

            val map = HashMap<Long, LibraryUiPreset>()
            prefs.getString(KEY_CATEGORY_PRESETS_JSON, null)?.let { raw ->
                runCatching {
                    val obj = JSONObject(raw)
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val catId = k.toLongOrNull() ?: continue
                        val preset = LibraryUiPreset.fromId(obj.optString(k))
                        if (!preset.isFullHub) {
                            map[catId] = preset
                        }
                    }
                }
            }
            _categoryPresets.value = map
            initialized = true
        }
    }

    fun resolveForCategory(
        categoryId: Long?,
        global: LibraryUiPreset,
        overrides: Map<Long, LibraryUiPreset>,
    ): LibraryUiPreset {
        val catOverride = categoryId?.let { overrides[it] }
        if (catOverride != null && !catOverride.isFullHub) return catOverride
        return if (global.isFullHub) LibraryUiPreset.CLASSIC else global
    }

    fun setGlobalPreset(context: Context, preset: LibraryUiPreset) {
        ensureLoaded(context)
        _globalPreset.value = preset
        val editor = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_GLOBAL_PRESET, preset.id)
        if (!preset.isFullHub) {
            lastNonHubPreset = preset
            editor.putString(KEY_LAST_NON_HUB, preset.id)
        }
        editor.apply()
    }

    fun restoreLastNonHubPreset(context: Context) {
        ensureLoaded(context)
        setGlobalPreset(context, lastNonHubPreset)
    }

    fun setCategoryPreset(context: Context, categoryId: Long, preset: LibraryUiPreset?) {
        ensureLoaded(context)
        val updated = _categoryPresets.value.toMutableMap()
        if (preset == null || preset.isFullHub) {
            updated.remove(categoryId)
        } else {
            updated[categoryId] = preset
        }
        _categoryPresets.value = updated

        val obj = JSONObject()
        updated.forEach { (id, p) -> obj.put(id.toString(), p.id) }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CATEGORY_PRESETS_JSON, obj.toString())
            .apply()
    }

    fun setShowQuickBar(context: Context, show: Boolean) {
        ensureLoaded(context)
        _showQuickBar.value = show
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SHOW_QUICK_BAR, show)
            .apply()
    }

    fun setSyncLayoutOnSelect(context: Context, sync: Boolean) {
        ensureLoaded(context)
        _syncLayoutOnSelect.value = sync
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SYNC_LAYOUT, sync)
            .apply()
    }

    fun applyRecommendedLayout(preset: LibraryUiPreset, prefs: LibraryPreferences) {
        if (preset == LibraryUiPreset.CLASSIC || preset.isFullHub) return
        val spec = preset.spec
        prefs.displayMode.set(spec.recommendedDisplayMode)
        if (spec.recommendedDisplayMode != LibraryDisplayMode.List) {
            prefs.portraitColumns.set(spec.recommendedPortraitColumns)
        }
        spec.overrideTitleMaxLines?.let { prefs.titleMaxLines.set(it) }
        spec.overrideShowUrlInList?.let { prefs.showUrlInList.set(it) }
        spec.recommendedDownloadBadge?.let { prefs.downloadBadge.set(it) }
        spec.recommendedUnreadBadge?.let { prefs.unreadBadge.set(it) }
        spec.recommendedShowContinueButton?.let { prefs.showContinueReadingButton.set(it) }
        spec.recommendedShowItemCount?.let { prefs.categoryNumberOfItems.set(it) }
        prefs.categoryTabs.set(true)
    }
}

@Composable
fun LibraryUiPresetTheme(
    preset: LibraryUiPreset,
    content: @Composable () -> Unit,
) {
    if (preset == LibraryUiPreset.CLASSIC || preset.isFullHub) {
        content()
        return
    }

    val baseTypography = MaterialTheme.typography
    val colorScheme = remember(preset) { buildPresetColorScheme(preset.spec) }
    val typography = remember(preset, baseTypography) { buildPresetTypography(baseTypography, preset.spec) }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        content = content,
    )
}

private fun buildPresetColorScheme(spec: LibraryPresetSpec): ColorScheme {
    return if (spec.isDark) {
        darkColorScheme(
            primary = spec.primary,
            onPrimary = spec.onPrimary,
            primaryContainer = spec.primaryContainer,
            onPrimaryContainer = spec.onPrimaryContainer,
            secondary = spec.primary,
            onSecondary = spec.onPrimary,
            secondaryContainer = spec.surfaceContainerHigh,
            onSecondaryContainer = spec.onSurface,
            background = spec.canvasTop,
            onBackground = spec.onSurface,
            surface = spec.surface,
            onSurface = spec.onSurface,
            surfaceVariant = spec.surfaceContainer,
            onSurfaceVariant = spec.onSurfaceVariant,
            surfaceContainerLowest = spec.canvasBottom,
            surfaceContainerLow = spec.surface,
            surfaceContainer = spec.surfaceContainer,
            surfaceContainerHigh = spec.surfaceContainerHigh,
            surfaceContainerHighest = spec.surfaceContainerHighest,
            outline = spec.outline,
            outlineVariant = spec.tabBorder,
        )
    } else {
        lightColorScheme(
            primary = spec.primary,
            onPrimary = spec.onPrimary,
            primaryContainer = spec.primaryContainer,
            onPrimaryContainer = spec.onPrimaryContainer,
            secondary = spec.primary,
            onSecondary = spec.onPrimary,
            secondaryContainer = spec.surfaceContainerHigh,
            onSecondaryContainer = spec.onSurface,
            background = spec.canvasTop,
            onBackground = spec.onSurface,
            surface = spec.surface,
            onSurface = spec.onSurface,
            surfaceVariant = spec.surfaceContainer,
            onSurfaceVariant = spec.onSurfaceVariant,
            surfaceContainerLowest = spec.surface,
            surfaceContainerLow = spec.canvasTop,
            surfaceContainer = spec.surfaceContainer,
            surfaceContainerHigh = spec.surfaceContainerHigh,
            surfaceContainerHighest = spec.surfaceContainerHighest,
            outline = spec.outline,
            outlineVariant = spec.tabBorder,
        )
    }
}

private fun scaleTextStyle(
    style: TextStyle,
    fontFamily: FontFamily,
    lineHeightScale: Float,
    letterSpacingDeltaSp: Float,
    fallbackLineHeightSp: Float,
): TextStyle {
    val newLineHeight: TextUnit = if (lineHeightScale != 1f) {
        val base = if (style.lineHeight.isSp) style.lineHeight.value else fallbackLineHeightSp
        (base * lineHeightScale).sp
    } else {
        style.lineHeight
    }
    val newLetterSpacing: TextUnit = if (letterSpacingDeltaSp != 0f) {
        val base = if (style.letterSpacing.isSp) style.letterSpacing.value else 0f
        (base + letterSpacingDeltaSp).sp
    } else {
        style.letterSpacing
    }
    return style.copy(
        fontFamily = fontFamily,
        lineHeight = newLineHeight,
        letterSpacing = newLetterSpacing,
    )
}

private fun buildPresetTypography(base: Typography, spec: LibraryPresetSpec): Typography {
    val ff = spec.fontFamily
    val lh = spec.lineHeightScale
    val ls = spec.letterSpacingDeltaSp
    return base.copy(
        displayLarge = scaleTextStyle(base.displayLarge, ff, lh, ls, 64f),
        displayMedium = scaleTextStyle(base.displayMedium, ff, lh, ls, 52f),
        displaySmall = scaleTextStyle(base.displaySmall, ff, lh, ls, 44f),
        headlineLarge = scaleTextStyle(base.headlineLarge, ff, lh, ls, 40f),
        headlineMedium = scaleTextStyle(base.headlineMedium, ff, lh, ls, 36f),
        headlineSmall = scaleTextStyle(base.headlineSmall, ff, lh, ls, 32f),
        titleLarge = scaleTextStyle(base.titleLarge, ff, lh, ls, 28f),
        titleMedium = scaleTextStyle(base.titleMedium, ff, lh, ls, 24f),
        titleSmall = scaleTextStyle(base.titleSmall, ff, lh, ls, 20f),
        bodyLarge = scaleTextStyle(base.bodyLarge, ff, lh, ls, 24f),
        bodyMedium = scaleTextStyle(base.bodyMedium, ff, lh, ls, 20f),
        bodySmall = scaleTextStyle(base.bodySmall, ff, lh, ls, 16f),
        labelLarge = scaleTextStyle(base.labelLarge, ff, lh, ls, 20f),
        labelMedium = scaleTextStyle(base.labelMedium, ff, lh, ls, 16f),
        labelSmall = scaleTextStyle(base.labelSmall, ff, lh, ls, 16f),
    )
}

@Composable
fun LibraryPresetCanvasDecoration(
    preset: LibraryUiPreset,
    modifier: Modifier = Modifier,
) {
    val decoration = preset.spec.decoration
    if (decoration == LibraryPresetDecoration.NONE) return

    val accent = preset.spec.primary
    val ink = preset.spec.onSurface

    val grainPoints = remember(decoration) {
        if (decoration == LibraryPresetDecoration.PAPER_GRAIN) {
            val rng = Random(42)
            List(220) {
                Triple(rng.nextFloat(), rng.nextFloat(), 0.7f + rng.nextFloat() * 1.1f)
            }
        } else {
            emptyList()
        }
    }

    Canvas(modifier = modifier) {
        when (decoration) {
            LibraryPresetDecoration.PAPER_GRAIN -> {
                val dotColor = ink.copy(alpha = 0.032f)
                grainPoints.forEach { (nx, ny, radius) ->
                    drawCircle(
                        color = dotColor,
                        radius = radius,
                        center = Offset(nx * size.width, ny * size.height),
                    )
                }
            }
            LibraryPresetDecoration.RADIAL_SPOTLIGHT -> {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.12f),
                        radius = size.maxDimension * 0.62f,
                    ),
                )
            }
            LibraryPresetDecoration.ARCHIVAL_LINES -> {
                val stepPx = 44.dp.toPx()
                if (stepPx > 0f) {
                    val lineColor = accent.copy(alpha = 0.055f)
                    var y = stepPx
                    while (y < size.height) {
                        drawLine(
                            color = lineColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1f,
                        )
                        y += stepPx
                    }
                    drawLine(
                        color = accent.copy(alpha = 0.09f),
                        start = Offset(20.dp.toPx(), 0f),
                        end = Offset(20.dp.toPx(), size.height),
                        strokeWidth = 1.2f,
                    )
                }
            }
            LibraryPresetDecoration.SOFT_MARGIN_TINT -> {
                drawRect(
                    brush = Brush.horizontalGradient(
                        0f to accent.copy(alpha = 0.07f),
                        0.10f to Color.Transparent,
                        0.90f to Color.Transparent,
                        1f to accent.copy(alpha = 0.07f),
                    ),
                )
            }
            LibraryPresetDecoration.TOP_GLOW -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to accent.copy(alpha = 0.12f),
                        0.22f to Color.Transparent,
                        1f to Color.Transparent,
                    ),
                )
            }
            LibraryPresetDecoration.NONE -> Unit
        }
    }
}
