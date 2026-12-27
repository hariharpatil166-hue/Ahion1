@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.theme

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.File

internal object MangaBackdropStore {
    private const val PREFS_NAME = "tsundoku_manga_backdrops"
    private const val KEY_BACKDROPS = "backdrop_paths"
    private const val DIR_NAME = "manga_backdrops"

    @Volatile
    private var initialized = false

    val customBackdrops = MutableStateFlow<Map<Long, String>>(emptyMap())

    fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val loaded = prefs.getStringSet(KEY_BACKDROPS, emptySet())
                .orEmpty()
                .mapNotNull { entry ->
                    val idx = entry.indexOf('|')
                    if (idx <= 0) return@mapNotNull null
                    val id = entry.substring(0, idx).toLongOrNull() ?: return@mapNotNull null
                    val path = entry.substring(idx + 1)
                    if (File(path).exists()) id to path else null
                }
                .toMap()
            customBackdrops.value = loaded
            initialized = true
        }
    }

    suspend fun setCustomBackdrop(context: Context, mangaId: Long, sourceUri: Uri): Boolean {
        return withContext(Dispatchers.IO) {
            runCatching {
                val appCtx = context.applicationContext
                val dir = File(appCtx.filesDir, DIR_NAME).apply { mkdirs() }
                dir.listFiles { f -> f.name.startsWith("bg_${mangaId}_") }?.forEach { it.delete() }
                val dest = File(dir, "bg_${mangaId}_${System.currentTimeMillis()}.jpg")
                appCtx.contentResolver.openInputStream(sourceUri)?.use { input ->
                    dest.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: return@runCatching false

                synchronized(this@MangaBackdropStore) {
                    ensureLoaded(appCtx)
                    val updated = customBackdrops.value.toMutableMap()
                    updated[mangaId] = dest.absolutePath
                    customBackdrops.value = updated
                    save(appCtx, updated)
                }
                true
            }.getOrDefault(false)
        }
    }

    fun clearCustomBackdrop(context: Context, mangaId: Long) {
        synchronized(this) {
            val appCtx = context.applicationContext
            ensureLoaded(appCtx)
            val oldPath = customBackdrops.value[mangaId]
            if (oldPath != null) {
                runCatching { File(oldPath).delete() }
            }
            val updated = customBackdrops.value - mangaId
            customBackdrops.value = updated
            save(appCtx, updated)
        }
    }

    private fun save(context: Context, map: Map<Long, String>) {
        val serialized = map.entries.mapTo(HashSet()) { "${it.key}|${it.value}" }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_BACKDROPS, serialized)
            .apply()
    }
}
