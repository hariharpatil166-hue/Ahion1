@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.reader.themes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

object ReaderUiPresetStore {
    private const val PREFS_NAME = "scorpion_manga_reader_ui_presets_v1"
    private const val KEY_ACTIVE_ID = "active_preset_id"
    private const val KEY_MANGA_OVERRIDES = "per_manga_preset_overrides"

    @Volatile
    private var initialized = false

    private val _activePreset = MutableStateFlow(ReaderUiPresetsCatalog.INK_AND_PAPER)
    val activePreset: StateFlow<ReaderUiPresetConfig> = _activePreset.asStateFlow()

    private val _perMangaOverrides = MutableStateFlow<Map<Long, String>>(emptyMap())
    val perMangaOverrides: StateFlow<Map<Long, String>> = _perMangaOverrides.asStateFlow()

    private val _dynamicCoverPalette = MutableStateFlow<ReaderUiPalette?>(null)
    val dynamicCoverPalette: StateFlow<ReaderUiPalette?> = _dynamicCoverPalette.asStateFlow()

    fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedId = prefs.getString(KEY_ACTIVE_ID, ReaderUiPresetsCatalog.INK_AND_PAPER.id)
            _activePreset.value = ReaderUiPresetsCatalog.byId(savedId)

            val overrides = HashMap<Long, String>()
            prefs.getString(KEY_MANGA_OVERRIDES, null)?.let { raw ->
                runCatching {
                    val obj = JSONObject(raw)
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val mid = k.toLongOrNull() ?: continue
                        val pid = obj.optString(k)
                        if (pid.isNotBlank()) overrides[mid] = pid
                    }
                }
            }
            _perMangaOverrides.value = overrides
            initialized = true
        }
    }

    fun resolveForManga(mangaId: Long?): ReaderUiPresetConfig {
        val overrideId = mangaId?.let { _perMangaOverrides.value[it] }
        return if (overrideId != null) ReaderUiPresetsCatalog.byId(overrideId) else _activePreset.value
    }

    fun selectGlobalPreset(context: Context, preset: ReaderUiPresetConfig) {
        ensureLoaded(context)
        _activePreset.value = preset
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_ID, preset.id)
            .apply()
    }

    fun selectPresetForManga(context: Context, mangaId: Long, preset: ReaderUiPresetConfig?) {
        ensureLoaded(context)
        val updated = _perMangaOverrides.value.toMutableMap()
        if (preset == null) {
            updated.remove(mangaId)
        } else {
            updated[mangaId] = preset.id
        }
        _perMangaOverrides.value = updated
        val root = JSONObject()
        updated.forEach { (id, pid) -> root.put(id.toString(), pid) }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MANGA_OVERRIDES, root.toString())
            .apply()
    }

    fun updateCoverFromBitmap(bitmap: Bitmap?, fallbackGenres: List<String>? = null) {
        _dynamicCoverPalette.value = CoverColorExtractor.fromBitmap(bitmap, fallbackGenres)
    }

    fun updateCoverFromDrawable(drawable: Drawable?, fallbackGenres: List<String>? = null) {
        _dynamicCoverPalette.value = CoverColorExtractor.fromDrawable(drawable, fallbackGenres)
    }

    fun updateCoverFromGenres(genres: List<String>?) {
        _dynamicCoverPalette.value = CoverColorExtractor.fromGenres(genres)
    }

    fun reset(context: Context) {
        ensureLoaded(context)
        _activePreset.value = ReaderUiPresetsCatalog.INK_AND_PAPER
        _perMangaOverrides.value = emptyMap()
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ACTIVE_ID)
            .remove(KEY_MANGA_OVERRIDES)
            .apply()
    }
}

object ReaderUiPresetController {
    private val _pickerVisible = MutableStateFlow(false)
    val pickerVisible: StateFlow<Boolean> = _pickerVisible.asStateFlow()

    private val _chromeVisible = MutableStateFlow(true)
    val chromeVisible: StateFlow<Boolean> = _chromeVisible.asStateFlow()

    private val _interactionTick = MutableStateFlow(0L)
    val interactionTick: StateFlow<Long> = _interactionTick.asStateFlow()

    fun openPicker(context: Context) {
        ReaderUiPresetStore.ensureLoaded(context)
        _pickerVisible.value = true
    }

    fun closePicker() {
        _pickerVisible.value = false
    }

    fun setChromeVisible(visible: Boolean) {
        _chromeVisible.value = visible
        if (visible) {
            _interactionTick.value = _interactionTick.value + 1L
        }
    }

    fun toggleChromeVisibility() {
        setChromeVisible(!_chromeVisible.value)
    }

    fun notifyUserInteraction() {
        _interactionTick.value = _interactionTick.value + 1L
    }
}
