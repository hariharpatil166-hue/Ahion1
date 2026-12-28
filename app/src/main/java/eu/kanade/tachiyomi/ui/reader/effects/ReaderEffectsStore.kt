@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.reader.effects

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class ReaderEffectsSnapshot(
    val enabledIds: Set<String> = emptySet(),
    val strengths: Map<String, Float> = emptyMap(),
    val respectSystemReduceMotion: Boolean = true,
    val manualReduceMotion: Boolean = false,
    val batterySaverMode: Boolean = false,
) {
    fun isEnabled(moduleId: String): Boolean = moduleId in enabledIds

    fun strengthOf(module: ReaderEffectModule): Float =
        (strengths[module.id] ?: module.defaultStrength).coerceIn(0f, 1f)

    fun activeWeatherNature(): AtmosphereEffectModule? =
        ReaderEffectsRegistry.weatherAndNatureModules.firstOrNull { it.id in enabledIds }

    fun activePaperLight(): AtmosphereEffectModule? =
        ReaderEffectsRegistry.paperLightModules.firstOrNull { it.id in enabledIds }

    fun activeAtmospherePair(): List<AtmosphereEffectModule> =
        listOfNotNull(activeWeatherNature(), activePaperLight())

    fun activePageTurn(): PageTurnEffectModule? =
        ReaderEffectsRegistry.pageTurnModules.firstOrNull { it.id in enabledIds }

    fun activeChapterChange(): ChapterChangeEffectModule? =
        ReaderEffectsRegistry.chapterChangeModules.firstOrNull { it.id in enabledIds }

    fun activeFeedback(kind: FeedbackKind): FeedbackEffectModule? =
        ReaderEffectsRegistry.feedbackModules.firstOrNull { it.kind == kind && it.id in enabledIds }
}

object ReaderEffectsStore {
    private const val PREFS_NAME = "scorpion_manga_reader_effects_v1"
    private const val KEY_STATE_JSON = "effects_state_json"

    @Volatile
    private var initialized = false

    private val _state = MutableStateFlow(ReaderEffectsSnapshot())
    val state: StateFlow<ReaderEffectsSnapshot> = _state.asStateFlow()

    fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val loaded = prefs.getString(KEY_STATE_JSON, null)
                ?.let { raw -> runCatching { parse(JSONObject(raw)) }.getOrNull() }
                ?: ReaderEffectsSnapshot()
            _state.value = enforcePairing(loaded)
            initialized = true
        }
    }

    fun setEnabled(context: Context, moduleId: String, enabled: Boolean) {
        ensureLoaded(context)
        val module = ReaderEffectsRegistry.byId(moduleId) ?: return
        val current = _state.value
        val nextEnabled = current.enabledIds.toMutableSet()

        if (!enabled) {
            nextEnabled.remove(moduleId)
        } else {
            // Pairing & mutual-exclusion rules:
            // - At most 1 Weather/Nature atmosphere effect paired with 1 Paper & Light effect
            // - At most 1 Page Turn effect at a time
            // - At most 1 Chapter Change effect at a time
            // - Feedback modules are independent
            when (module) {
                is AtmosphereEffectModule -> {
                    ReaderEffectsRegistry.atmosphereModules
                        .filter { it.slot == module.slot }
                        .forEach { nextEnabled.remove(it.id) }
                }
                is PageTurnEffectModule -> {
                    ReaderEffectsRegistry.pageTurnModules.forEach { nextEnabled.remove(it.id) }
                }
                is ChapterChangeEffectModule -> {
                    ReaderEffectsRegistry.chapterChangeModules.forEach { nextEnabled.remove(it.id) }
                }
                is FeedbackEffectModule -> Unit
            }
            nextEnabled.add(moduleId)
        }

        val updated = current.copy(enabledIds = nextEnabled)
        _state.value = updated
        persist(context, updated)
    }

    fun setStrength(context: Context, moduleId: String, strength: Float) {
        ensureLoaded(context)
        val clamped = strength.coerceIn(0f, 1f)
        val current = _state.value
        val nextStrengths = current.strengths.toMutableMap()
        nextStrengths[moduleId] = clamped
        val updated = current.copy(strengths = nextStrengths)
        _state.value = updated
        persist(context, updated)
    }

    fun setRespectSystemReduceMotion(context: Context, respect: Boolean) {
        ensureLoaded(context)
        val updated = _state.value.copy(respectSystemReduceMotion = respect)
        _state.value = updated
        persist(context, updated)
    }

    fun setManualReduceMotion(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        val updated = _state.value.copy(manualReduceMotion = enabled)
        _state.value = updated
        persist(context, updated)
    }

    fun setBatterySaverMode(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        val updated = _state.value.copy(batterySaverMode = enabled)
        _state.value = updated
        persist(context, updated)
    }

    fun disableAllAtmosphere(context: Context) {
        ensureLoaded(context)
        val atmIds = ReaderEffectsRegistry.atmosphereModules.mapTo(HashSet()) { it.id }
        val updated = _state.value.copy(enabledIds = _state.value.enabledIds - atmIds)
        _state.value = updated
        persist(context, updated)
    }

    fun resetAll(context: Context) {
        ensureLoaded(context)
        val fresh = ReaderEffectsSnapshot()
        _state.value = fresh
        persist(context, fresh)
    }

    private fun enforcePairing(snapshot: ReaderEffectsSnapshot): ReaderEffectsSnapshot {
        val kept = LinkedHashSet<String>()
        var hasWeatherNature = false
        var hasPaperLight = false
        var hasPageTurn = false
        var hasChapter = false

        for (id in snapshot.enabledIds) {
            val m = ReaderEffectsRegistry.byId(id) ?: continue
            when (m) {
                is AtmosphereEffectModule -> when (m.slot) {
                    AtmosphereSlot.WEATHER_NATURE -> if (!hasWeatherNature) {
                        kept.add(id)
                        hasWeatherNature = true
                    }
                    AtmosphereSlot.PAPER_LIGHT -> if (!hasPaperLight) {
                        kept.add(id)
                        hasPaperLight = true
                    }
                }
                is PageTurnEffectModule -> if (!hasPageTurn) {
                    kept.add(id)
                    hasPageTurn = true
                }
                is ChapterChangeEffectModule -> if (!hasChapter) {
                    kept.add(id)
                    hasChapter = true
                }
                is FeedbackEffectModule -> kept.add(id)
            }
        }
        return snapshot.copy(enabledIds = kept)
    }

    private fun persist(context: Context, snapshot: ReaderEffectsSnapshot) {
        val enabledArr = JSONArray()
        snapshot.enabledIds.forEach { enabledArr.put(it) }
        val strengthObj = JSONObject()
        snapshot.strengths.forEach { (id, v) -> strengthObj.put(id, v.toDouble()) }
        val root = JSONObject().apply {
            put("enabledIds", enabledArr)
            put("strengths", strengthObj)
            put("respectSystemReduceMotion", snapshot.respectSystemReduceMotion)
            put("manualReduceMotion", snapshot.manualReduceMotion)
            put("batterySaverMode", snapshot.batterySaverMode)
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STATE_JSON, root.toString())
            .apply()
    }

    private fun parse(obj: JSONObject): ReaderEffectsSnapshot {
        val enabled = LinkedHashSet<String>()
        obj.optJSONArray("enabledIds")?.let { arr ->
            for (i in 0 until arr.length()) {
                val id = arr.optString(i)
                if (id.isNotBlank()) enabled.add(id)
            }
        }
        val strengths = HashMap<String, Float>()
        obj.optJSONObject("strengths")?.let { mapObj ->
            val keys = mapObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                strengths[k] = mapObj.optDouble(k, 0.55).toFloat().coerceIn(0f, 1f)
            }
        }
        return ReaderEffectsSnapshot(
            enabledIds = enabled,
            strengths = strengths,
            respectSystemReduceMotion = obj.optBoolean("respectSystemReduceMotion", true),
            manualReduceMotion = obj.optBoolean("manualReduceMotion", false),
            batterySaverMode = obj.optBoolean("batterySaverMode", false),
        )
    }
}
