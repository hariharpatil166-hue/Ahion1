package eu.kanade.tachiyomi.extension.neoqn

import android.content.Context
import android.util.Log
import com.lagradost.quicknovel.MainAPI
import dalvik.system.PathClassLoader
import eu.kanade.tachiyomi.source.Source
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipFile

/**
 * Loads an unmodified NeoQN / QuickNovel provider APK (such as NeoQN_Providers.apk)
 * by reading assets/plugin.json and instantiating each MainAPI class via PathClassLoader.
 */
object NeoQnExtensionLoader {

    private const val TAG = "NeoQnExtensionLoader"
    private const val PLUGIN_JSON_PATH = "assets/plugin.json"

    data class PluginMetadata(
        val pluginId: String,
        val name: String,
        val version: Int,
        val mainClasses: List<String>,
    )

    fun isNeoQnApk(apkFile: File): Boolean {
        if (!apkFile.exists() || !apkFile.isFile) return false
        return try {
            ZipFile(apkFile).use { zip ->
                zip.getEntry(PLUGIN_JSON_PATH) != null
            }
        } catch (_: Exception) {
            false
        }
    }

    fun readMetadata(apkFile: File): PluginMetadata? {
        return try {
            ZipFile(apkFile).use { zip ->
                val entry = zip.getEntry(PLUGIN_JSON_PATH) ?: return null
                val jsonText = zip.getInputStream(entry).bufferedReader().use { it.readText() }
                val root = JSONObject(jsonText)
                val arr = root.optJSONArray("mainClasses") ?: return null
                val classes = buildList {
                    for (i in 0 until arr.length()) {
                        val cls = arr.optString(i)
                        if (cls.isNotBlank()) add(cls)
                    }
                }
                PluginMetadata(
                    pluginId = root.optString("pluginId", apkFile.nameWithoutExtension),
                    name = root.optString("name", "NeoQN Pack"),
                    version = root.optInt("version", 1),
                    mainClasses = classes,
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse plugin.json in ${apkFile.name}", e)
            null
        }
    }

    fun loadSources(context: Context, apkFile: File): List<Source> {
        val meta = readMetadata(apkFile) ?: return emptyList()
        val classLoader = PathClassLoader(apkFile.absolutePath, context.classLoader)
        val loaded = mutableListOf<Source>()

        for (className in meta.mainClasses) {
            try {
                val clazz = Class.forName(className, false, classLoader)
                if (MainAPI::class.java.isAssignableFrom(clazz)) {
                    val instance = clazz.getDeclaredConstructor().newInstance() as MainAPI
                    loaded.add(NeoQnSourceAdapter(instance))
                }
            } catch (t: Throwable) {
                // Skip individual broken/missing-resource providers without crashing the whole pack
                Log.w(TAG, "Skipped NeoQN provider $className: ${t.javaClass.simpleName}: ${t.message}")
            }
        }
        Log.i(TAG, "Loaded ${loaded.size}/${meta.mainClasses.size} NeoQN providers from ${apkFile.name}")
        return loaded
    }
}
