@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.theme

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.roundToInt

enum class CategoryBgMode(
    val shortLabel: String,
    val label: String,
    val subtitle: String,
) {
    PRESET_DEFAULT("Auto", "Auto (Preset Default)", "Slideshow on Cinematic Glass, clean elsewhere"),
    OFF("Off", "Off", "Always show solid preset canvas"),
    CUSTOM_IMAGE("My Photo", "Custom Picture", "Single image picked from your device"),
    STATIC_COVER("Cover", "Category Cover", "Pick one title's cover in this category"),
    COVER_SLIDESHOW("Slideshow", "Cover Slideshow", "Cycles through every cover in this category"),
    CUSTOM_SLIDESHOW("Photo Show", "Photo Slideshow", "Cycles through your added device photos"),
    ;

    companion object {
        fun fromName(name: String?): CategoryBgMode =
            entries.firstOrNull { it.name == name } ?: PRESET_DEFAULT
    }
}

data class CategoryBackgroundConfig(
    val mode: CategoryBgMode = CategoryBgMode.PRESET_DEFAULT,
    val customImagePaths: List<String> = emptyList(),
    val selectedCustomIndex: Int = 0,
    val staticCoverMangaId: Long? = null,
    val intervalSeconds: Int = 6,
    val blurDp: Int = 10,
    val dimAlpha: Float = 0.58f,
    val glassBarOpacity: Float = 0.80f,
    val genreBlendOpacity: Float = 0.32f,
    val cardOpacity: Float = 0.92f,
    val shuffle: Boolean = false,
    val kenBurns: Boolean = true,
    val includeCustomInCoverSlideshow: Boolean = true,
) {
    fun existingCustomPaths(): List<String> =
        customImagePaths.filter { path -> path.isNotBlank() && File(path).exists() }

    fun summaryLabel(activePreset: LibraryUiPreset? = null): String {
        val effective = if (activePreset != null) {
            CategoryBackgroundStore.effectiveMode(this, activePreset)
        } else {
            mode
        }
        val glassPct = (glassBarOpacity * 100f).roundToInt()
        val dimPct = (dimAlpha * 100f).roundToInt()
        return when (mode) {
            CategoryBgMode.PRESET_DEFAULT -> when (effective) {
                CategoryBgMode.COVER_SLIDESHOW -> "Auto · Slideshow (${intervalSeconds}s) · Dim $dimPct%"
                else -> "Auto · Glass $glassPct%"
            }
            CategoryBgMode.OFF -> "Off · Glass $glassPct%"
            CategoryBgMode.CUSTOM_IMAGE -> {
                val count = existingCustomPaths().size
                if (count > 0) "Photo · Dim $dimPct%" else "Custom picture (none yet)"
            }
            CategoryBgMode.STATIC_COVER -> {
                if (staticCoverMangaId != null) "Cover · Dim $dimPct%" else "First cover · Dim $dimPct%"
            }
            CategoryBgMode.COVER_SLIDESHOW -> "Slideshow (${intervalSeconds}s) · Dim $dimPct%"
            CategoryBgMode.CUSTOM_SLIDESHOW -> {
                val count = existingCustomPaths().size
                if (count > 0) "Photos ($count · ${intervalSeconds}s) · Dim $dimPct%" else "Photo slideshow (none yet)"
            }
        }
    }
}

object CategoryBackgroundStore {
    private const val PREFS_NAME = "tsundoku_category_backgrounds"
    private const val KEY_GLOBAL_CONFIG = "global_bg_config"
    private const val KEY_CATEGORY_CONFIGS = "category_bg_configs"
    private const val BG_DIR_NAME = "category_backgrounds"

    @Volatile
    private var initialized = false

    private val _globalConfig = MutableStateFlow(CategoryBackgroundConfig())
    val globalConfig: StateFlow<CategoryBackgroundConfig> = _globalConfig.asStateFlow()

    private val _categoryConfigs = MutableStateFlow<Map<Long, CategoryBackgroundConfig>>(emptyMap())
    val categoryConfigs: StateFlow<Map<Long, CategoryBackgroundConfig>> = _categoryConfigs.asStateFlow()

    fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            _globalConfig.value = prefs.getString(KEY_GLOBAL_CONFIG, null)
                ?.let { raw -> runCatching { parseConfig(JSONObject(raw)) }.getOrNull() }
                ?: CategoryBackgroundConfig()

            val overrides = HashMap<Long, CategoryBackgroundConfig>()
            prefs.getString(KEY_CATEGORY_CONFIGS, null)?.let { raw ->
                runCatching {
                    val obj = JSONObject(raw)
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val catId = k.toLongOrNull() ?: continue
                        val cfgObj = obj.optJSONObject(k) ?: continue
                        overrides[catId] = parseConfig(cfgObj)
                    }
                }
            }
            _categoryConfigs.value = overrides
            initialized = true
        }
    }

    fun resolve(
        categoryId: Long?,
        global: CategoryBackgroundConfig = _globalConfig.value,
        overrides: Map<Long, CategoryBackgroundConfig> = _categoryConfigs.value,
    ): CategoryBackgroundConfig {
        return categoryId?.let { overrides[it] } ?: global
    }

    fun effectiveMode(
        config: CategoryBackgroundConfig,
        preset: LibraryUiPreset,
    ): CategoryBgMode {
        return when (config.mode) {
            CategoryBgMode.PRESET_DEFAULT -> {
                if (preset.spec.autoCoverBackdrop) CategoryBgMode.COVER_SLIDESHOW else CategoryBgMode.OFF
            }
            else -> config.mode
        }
    }

    fun setGlobalConfig(context: Context, config: CategoryBackgroundConfig) {
        ensureLoaded(context)
        val normalized = normalize(config)
        _globalConfig.value = normalized
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_GLOBAL_CONFIG, encodeConfig(normalized).toString())
            .apply()
    }

    fun setCategoryConfig(context: Context, categoryId: Long, config: CategoryBackgroundConfig?) {
        ensureLoaded(context)
        val updated = _categoryConfigs.value.toMutableMap()
        if (config == null) {
            updated.remove(categoryId)
        } else {
            updated[categoryId] = normalize(config)
        }
        _categoryConfigs.value = updated
        persistOverrides(context, updated)
    }

    fun updateConfig(
        context: Context,
        categoryId: Long?,
        transform: (CategoryBackgroundConfig) -> CategoryBackgroundConfig,
    ) {
        ensureLoaded(context)
        if (categoryId == null) {
            setGlobalConfig(context, transform(_globalConfig.value))
        } else {
            val base = _categoryConfigs.value[categoryId] ?: _globalConfig.value
            setCategoryConfig(context, categoryId, transform(base))
        }
    }

    suspend fun importImagesFromUris(
        context: Context,
        categoryId: Long?,
        uris: List<Uri>,
    ): List<String> = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext emptyList()
        val appContext = context.applicationContext
        val dir = File(appContext.filesDir, BG_DIR_NAME).apply { mkdirs() }
        val scopeKey = categoryId?.toString() ?: "global"
        val stamp = System.currentTimeMillis()
        val saved = ArrayList<String>(uris.size)

        uris.forEachIndexed { idx, uri ->
            runCatching {
                val ext = when (appContext.contentResolver.getType(uri)?.lowercase()) {
                    "image/png" -> "png"
                    "image/webp" -> "webp"
                    else -> "jpg"
                }
                val dest = File(dir, "catbg_${scopeKey}_${stamp}_$idx.$ext")
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                if (dest.exists() && dest.length() > 0L) {
                    saved.add(dest.absolutePath)
                } else {
                    dest.delete()
                }
            }
        }
        saved
    }

    fun addCustomImages(context: Context, categoryId: Long?, newPaths: List<String>) {
        if (newPaths.isEmpty()) return
        updateConfig(context, categoryId) { current ->
            val merged = (current.customImagePaths + newPaths).distinct()
            val nextMode = when {
                current.mode == CategoryBgMode.COVER_SLIDESHOW -> CategoryBgMode.COVER_SLIDESHOW
                newPaths.size > 1 || (merged.size > 1 && current.mode == CategoryBgMode.CUSTOM_SLIDESHOW) -> {
                    CategoryBgMode.CUSTOM_SLIDESHOW
                }
                else -> CategoryBgMode.CUSTOM_IMAGE
            }
            val nextIndex = if (nextMode == CategoryBgMode.CUSTOM_IMAGE) {
                merged.lastIndex.coerceAtLeast(0)
            } else {
                current.selectedCustomIndex.coerceIn(0, (merged.size - 1).coerceAtLeast(0))
            }
            current.copy(
                mode = nextMode,
                customImagePaths = merged,
                selectedCustomIndex = nextIndex,
            )
        }
    }

    fun removeCustomImage(context: Context, categoryId: Long?, path: String) {
        updateConfig(context, categoryId) { current ->
            val remaining = current.customImagePaths.filterNot { it == path }
            val nextIndex = current.selectedCustomIndex.coerceIn(0, (remaining.size - 1).coerceAtLeast(0))
            val nextMode = when {
                remaining.isEmpty() && (current.mode == CategoryBgMode.CUSTOM_IMAGE || current.mode == CategoryBgMode.CUSTOM_SLIDESHOW) -> {
                    CategoryBgMode.PRESET_DEFAULT
                }
                else -> current.mode
            }
            current.copy(
                mode = nextMode,
                customImagePaths = remaining,
                selectedCustomIndex = nextIndex,
            )
        }
        deleteFileIfUnreferenced(path)
    }

    fun clearCustomImages(context: Context, categoryId: Long?) {
        val current = resolve(categoryId)
        val paths = current.customImagePaths
        updateConfig(context, categoryId) { cfg ->
            val nextMode = if (cfg.mode == CategoryBgMode.CUSTOM_IMAGE || cfg.mode == CategoryBgMode.CUSTOM_SLIDESHOW) {
                CategoryBgMode.PRESET_DEFAULT
            } else {
                cfg.mode
            }
            cfg.copy(
                mode = nextMode,
                customImagePaths = emptyList(),
                selectedCustomIndex = 0,
            )
        }
        paths.forEach(::deleteFileIfUnreferenced)
    }

    private fun deleteFileIfUnreferenced(path: String) {
        if (path.isBlank()) return
        val stillUsed = path in _globalConfig.value.customImagePaths ||
            _categoryConfigs.value.values.any { path in it.customImagePaths }
        if (!stillUsed) {
            runCatching { File(path).delete() }
        }
    }

    private fun normalize(config: CategoryBackgroundConfig): CategoryBackgroundConfig {
        val safeInterval = config.intervalSeconds.coerceIn(2, 120)
        val safeBlur = config.blurDp.coerceIn(0, 28)
        val safeDim = config.dimAlpha.coerceIn(0f, 0.95f)
        val safeGlass = config.glassBarOpacity.coerceIn(0f, 1f)
        val safeGenre = config.genreBlendOpacity.coerceIn(0f, 0.80f)
        val safeCard = config.cardOpacity.coerceIn(0f, 1f)
        val safeIndex = if (config.customImagePaths.isEmpty()) {
            0
        } else {
            config.selectedCustomIndex.coerceIn(0, config.customImagePaths.lastIndex)
        }
        return config.copy(
            intervalSeconds = safeInterval,
            blurDp = safeBlur,
            dimAlpha = safeDim,
            glassBarOpacity = safeGlass,
            genreBlendOpacity = safeGenre,
            cardOpacity = safeCard,
            selectedCustomIndex = safeIndex,
        )
    }

    private fun persistOverrides(context: Context, map: Map<Long, CategoryBackgroundConfig>) {
        val root = JSONObject()
        map.forEach { (catId, cfg) -> root.put(catId.toString(), encodeConfig(cfg)) }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CATEGORY_CONFIGS, root.toString())
            .apply()
    }

    private fun encodeConfig(config: CategoryBackgroundConfig): JSONObject {
        val arr = JSONArray()
        config.customImagePaths.forEach { arr.put(it) }
        return JSONObject().apply {
            put("mode", config.mode.name)
            put("customImagePaths", arr)
            put("selectedCustomIndex", config.selectedCustomIndex)
            if (config.staticCoverMangaId != null) {
                put("staticCoverMangaId", config.staticCoverMangaId)
            }
            put("intervalSeconds", config.intervalSeconds)
            put("blurDp", config.blurDp)
            put("dimAlpha", config.dimAlpha.toDouble())
            put("glassBarOpacity", config.glassBarOpacity.toDouble())
            put("genreBlendOpacity", config.genreBlendOpacity.toDouble())
            put("cardOpacity", config.cardOpacity.toDouble())
            put("shuffle", config.shuffle)
            put("kenBurns", config.kenBurns)
            put("includeCustomInCoverSlideshow", config.includeCustomInCoverSlideshow)
        }
    }

    private fun parseConfig(obj: JSONObject): CategoryBackgroundConfig {
        val paths = buildList {
            val arr = obj.optJSONArray("customImagePaths")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val p = arr.optString(i)
                    if (p.isNotBlank()) add(p)
                }
            }
        }
        val coverId = if (obj.has("staticCoverMangaId") && !obj.isNull("staticCoverMangaId")) {
            obj.optLong("staticCoverMangaId")
        } else {
            null
        }
        return normalize(
            CategoryBackgroundConfig(
                mode = CategoryBgMode.fromName(obj.optString("mode")),
                customImagePaths = paths,
                selectedCustomIndex = obj.optInt("selectedCustomIndex", 0),
                staticCoverMangaId = coverId,
                intervalSeconds = obj.optInt("intervalSeconds", 6),
                blurDp = obj.optInt("blurDp", 10),
                dimAlpha = obj.optDouble("dimAlpha", 0.58).toFloat(),
                glassBarOpacity = obj.optDouble("glassBarOpacity", 0.80).toFloat(),
                genreBlendOpacity = obj.optDouble("genreBlendOpacity", 0.32).toFloat(),
                cardOpacity = obj.optDouble("cardOpacity", 0.92).toFloat(),
                shuffle = obj.optBoolean("shuffle", false),
                kenBurns = obj.optBoolean("kenBurns", true),
                includeCustomInCoverSlideshow = obj.optBoolean("includeCustomInCoverSlideshow", true),
            ),
        )
    }
}
