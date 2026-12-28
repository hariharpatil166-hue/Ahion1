@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.theme

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

enum class CategoryBarStyle(
    val shortLabel: String,
    val label: String,
    val subtitle: String,
    val defaultCornerDp: Int,
) {
    STANDARD("Standard", "Standard Bar", "Full-width scrollable Material tab row", 16),
    FLOATING_PILL("Pill", "Floating Pill", "Rounded glass pill bar hovering with side margins", 24),
    FLOATING_CARD("Card", "Floating Card", "Elevated rounded glass card with accent outline", 14),
    CAPSULE_CHIPS("Bubbles", "Floating Chips", "Individual floating pill chips with no bar backing", 20),
    MINIMAL_UNDERLINE("Underline", "Minimal Underline", "Clean transparent tabs with bottom accent indicator", 4),
    COMPACT_CHIPS("Compact", "Compact Chips", "Slim low-profile rounded chips for maximum grid space", 10),
    ;

    companion object {
        fun fromName(name: String?): CategoryBarStyle =
            entries.firstOrNull { it.name == name } ?: STANDARD
    }
}

enum class CategoryBarPosition(
    val shortLabel: String,
    val label: String,
    val subtitle: String,
) {
    AUTO("Auto", "Auto (Preset / Top Bar)", "Inline beside 4 icons on corner bar; bottom on Commuter"),
    TOP("Top", "Top", "Anchored above library grid/list"),
    BOTTOM("Bottom", "Bottom (Thumb Zone)", "Docked near bottom nav for one-handed reach"),
    BESIDE_TOP_ICONS("Beside 4", "Beside Top 4 Icons", "Compact category bar next to the 4-icon capsule"),
    ;

    companion object {
        fun fromName(name: String?): CategoryBarPosition =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}

enum class CategoryBarInlineSide(
    val shortLabel: String,
    val label: String,
) {
    AUTO("Auto", "Follow Top Bar Style"),
    ICONS_RIGHT("Right", "4 Icons Right · Tabs Left"),
    ICONS_LEFT("Left", "4 Icons Left · Tabs Right"),
    ;

    companion object {
        fun fromName(name: String?): CategoryBarInlineSide =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}

enum class CategoryBarDensity(
    val shortLabel: String,
    val label: String,
    val heightDp: Int,
    val fontSizeSp: Int,
    val hPadDp: Int,
) {
    COMPACT("Compact", "Compact", 30, 11, 9),
    NORMAL("Normal", "Normal", 36, 12, 11),
    COZY("Cozy", "Cozy", 42, 13, 14),
    ;

    companion object {
        fun fromName(name: String?): CategoryBarDensity =
            entries.firstOrNull { it.name == name } ?: NORMAL
    }
}

enum class CategoryBarCountMode(
    val shortLabel: String,
    val label: String,
) {
    AUTO("Auto", "Follow App Setting"),
    SHOW("Show", "Always Show"),
    HIDE("Hide", "Always Hide"),
    ;

    companion object {
        fun fromName(name: String?): CategoryBarCountMode =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}

data class CategoryBarConfig(
    val style: CategoryBarStyle = CategoryBarStyle.STANDARD,
    val position: CategoryBarPosition = CategoryBarPosition.AUTO,
    val inlineSide: CategoryBarInlineSide = CategoryBarInlineSide.AUTO,
    val density: CategoryBarDensity = CategoryBarDensity.NORMAL,
    val countMode: CategoryBarCountMode = CategoryBarCountMode.AUTO,
    val showBorder: Boolean = true,
    val floatingMarginDp: Int = 10,
    val cornerRadiusOverrideDp: Int? = null,
) {
    fun resolveCornerDp(presetFallbackDp: Int): Int {
        cornerRadiusOverrideDp?.let { return it.coerceIn(0, 28) }
        return if (style == CategoryBarStyle.STANDARD) {
            presetFallbackDp.coerceIn(0, 28)
        } else {
            style.defaultCornerDp
        }
    }

    fun hasNoOuterContainer(): Boolean =
        style == CategoryBarStyle.CAPSULE_CHIPS || style == CategoryBarStyle.MINIMAL_UNDERLINE

    fun summaryLabel(): String = buildString {
        append(style.shortLabel)
        append(" · ")
        append(position.shortLabel)
        if (density != CategoryBarDensity.NORMAL) {
            append(" · ")
            append(density.shortLabel)
        }
    }
}

object CategoryBarStyleStore {
    private const val PREFS_NAME = "tsundoku_category_bar_style"
    private const val KEY_CONFIG_JSON = "category_bar_config_v1"

    @Volatile
    private var initialized = false

    private val _config = MutableStateFlow(CategoryBarConfig())
    val config: StateFlow<CategoryBarConfig> = _config.asStateFlow()

    fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            _config.value = prefs.getString(KEY_CONFIG_JSON, null)
                ?.let { raw -> runCatching { parse(JSONObject(raw)) }.getOrNull() }
                ?: CategoryBarConfig()
            initialized = true
        }
    }

    fun setConfig(context: Context, newConfig: CategoryBarConfig) {
        ensureLoaded(context)
        val normalized = normalize(newConfig)
        _config.value = normalized
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CONFIG_JSON, encode(normalized).toString())
            .apply()
    }

    fun update(context: Context, transform: (CategoryBarConfig) -> CategoryBarConfig) {
        ensureLoaded(context)
        setConfig(context, transform(_config.value))
    }

    fun reset(context: Context) {
        setConfig(context, CategoryBarConfig())
    }

    private fun normalize(cfg: CategoryBarConfig): CategoryBarConfig = cfg.copy(
        floatingMarginDp = cfg.floatingMarginDp.coerceIn(0, 20),
        cornerRadiusOverrideDp = cfg.cornerRadiusOverrideDp?.coerceIn(0, 28),
    )

    private fun encode(cfg: CategoryBarConfig): JSONObject = JSONObject().apply {
        put("style", cfg.style.name)
        put("position", cfg.position.name)
        put("inlineSide", cfg.inlineSide.name)
        put("density", cfg.density.name)
        put("countMode", cfg.countMode.name)
        put("showBorder", cfg.showBorder)
        put("floatingMarginDp", cfg.floatingMarginDp)
        if (cfg.cornerRadiusOverrideDp != null) {
            put("cornerRadiusOverrideDp", cfg.cornerRadiusOverrideDp)
        }
    }

    private fun parse(obj: JSONObject): CategoryBarConfig = normalize(
        CategoryBarConfig(
            style = CategoryBarStyle.fromName(obj.optString("style")),
            position = CategoryBarPosition.fromName(obj.optString("position")),
            inlineSide = CategoryBarInlineSide.fromName(obj.optString("inlineSide")),
            density = CategoryBarDensity.fromName(obj.optString("density")),
            countMode = CategoryBarCountMode.fromName(obj.optString("countMode")),
            showBorder = obj.optBoolean("showBorder", true),
            floatingMarginDp = obj.optInt("floatingMarginDp", 10),
            cornerRadiusOverrideDp = if (obj.has("cornerRadiusOverrideDp") && !obj.isNull("cornerRadiusOverrideDp")) {
                obj.optInt("cornerRadiusOverrideDp")
            } else {
                null
            },
        ),
    )
}
