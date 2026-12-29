package eu.kanade.presentation.manga.components

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Lightweight SharedPreferences-backed store for tracking how many times
 * a user has read a manga (works for both ongoing and completed manga).
 */
object MangaReadCountStore {
    private const val PREFS_NAME = "manga_read_count_prefs"
    private const val KEY_PREFIX = "read_count_"

    private var loaded = false
    private val _counts = MutableStateFlow<Map<Long, Int>>(emptyMap())
    val counts: StateFlow<Map<Long, Int>> = _counts.asStateFlow()

    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val map = mutableMapOf<Long, Int>()
        for ((key, value) in prefs.all) {
            if (key.startsWith(KEY_PREFIX) && value is Int) {
                val mangaId = key.removePrefix(KEY_PREFIX).toLongOrNull()
                if (mangaId != null && value > 0) {
                    map[mangaId] = value
                }
            }
        }
        _counts.value = map
    }

    fun getCount(mangaId: Long): Int = _counts.value[mangaId] ?: 0

    fun setCount(context: Context, mangaId: Long, count: Int) {
        val safeCount = count.coerceAtLeast(0)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            if (safeCount == 0) {
                remove("$KEY_PREFIX$mangaId")
            } else {
                putInt("$KEY_PREFIX$mangaId", safeCount)
            }
            apply()
        }
        _counts.update { current ->
            current.toMutableMap().apply {
                if (safeCount == 0) remove(mangaId) else put(mangaId, safeCount)
            }
        }
    }

    fun increment(context: Context, mangaId: Long) {
        setCount(context, mangaId, getCount(mangaId) + 1)
    }

    fun decrement(context: Context, mangaId: Long) {
        setCount(context, mangaId, (getCount(mangaId) - 1).coerceAtLeast(0))
    }
}
