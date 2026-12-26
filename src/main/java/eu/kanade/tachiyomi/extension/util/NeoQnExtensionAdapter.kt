package eu.kanade.tachiyomi.extension.util

import android.content.Context
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.SMangaUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import logcat.LogPriority
import org.json.JSONObject
import tachiyomi.core.common.util.system.logcat
import java.lang.reflect.Method
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn

/**
 * Reflection bridge that allows Scorpion/Mihon to load NeoQN / QuickNovel
 * single-APK provider bundles (e.g. NeoQN_Providers.apk containing assets/plugin.json)
 * directly as native novel CatalogueSources without modifying or recompiling the APK.
 */
internal object NeoQnExtensionAdapter {

    private const val PLUGIN_JSON_ENTRY = "assets/plugin.json"

    data class PluginMeta(
        val pluginId: String,
        val name: String,
        val version: Int,
        val mainClasses: List<String>,
    )

    fun isNeoQnProviderApk(apkPath: String?): Boolean {
        if (apkPath.isNullOrBlank()) return false
        return try {
            ZipFile(apkPath).use { zip ->
                zip.getEntry(PLUGIN_JSON_ENTRY) != null
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun readPluginMetadata(apkPath: String): PluginMeta? {
        return try {
            ZipFile(apkPath).use { zip ->
                val entry = zip.getEntry(PLUGIN_JSON_ENTRY) ?: return null
                val raw = zip.getInputStream(entry).bufferedReader().use { it.readText() }
                val json = JSONObject(raw)
                val classesArr = json.optJSONArray("mainClasses")
                val classes = buildList {
                    if (classesArr != null) {
                        for (i in 0 until classesArr.length()) {
                            val cls = classesArr.optString(i).trim()
                            if (cls.isNotEmpty()) add(cls)
                        }
                    }
                }
                PluginMeta(
                    pluginId = json.optString("pluginId").ifBlank { "com.neoqn.providers" },
                    name = json.optString("name").ifBlank { "NeoQN Providers" },
                    version = json.optInt("version", 1),
                    mainClasses = classes,
                )
            }
        } catch (e: Throwable) {
            logcat(LogPriority.ERROR, e) { "Failed to read NeoQN plugin.json from $apkPath" }
            null
        }
    }

    fun loadSources(
        context: Context,
        apkPath: String,
        classLoader: ClassLoader,
    ): List<Source> {
        val meta = readPluginMetadata(apkPath) ?: return emptyList()

        // Initialize QuickNovel BaseApplication.context if bundled in the APK
        runCatching {
            val baseAppClass = Class.forName("com.lagradost.quicknovel.BaseApplication", true, classLoader)
            val setContext = baseAppClass.methods.firstOrNull {
                it.name == "setContext" && it.parameterCount == 1
            }
            setContext?.invoke(null, context.applicationContext)
        }

        // Touch MainActivity companion so its static Requests instance is initialized
        runCatching {
            Class.forName("com.lagradost.quicknovel.MainActivity", true, classLoader)
        }

        val sources = mutableListOf<Source>()
        for (className in meta.mainClasses) {
            try {
                val clazz = Class.forName(className, true, classLoader)
                val instance = clazz.getDeclaredConstructor().newInstance()
                sources.add(NeoQnProviderSource(instance, classLoader))
            } catch (e: Throwable) {
                logcat(LogPriority.WARN, e) { "Skipping NeoQN provider $className: ${e.message}" }
            }
        }
        return sources
    }
}

/**
 * Wraps a com.lagradost.quicknovel.MainAPI provider instance as a Scorpion novel CatalogueSource.
 */
private class NeoQnProviderSource(
    private val provider: Any,
    private val pluginClassLoader: ClassLoader,
) : CatalogueSource {

    override val name: String = invokeString("getName")?.ifBlank { null }
        ?: provider.javaClass.simpleName.removeSuffix("Provider")

    override val lang: String = normalizeLang(invokeString("getLang"))

    override val id: Long = generateSourceId(name, lang)

    override val isNovelSource: Boolean = true

    override val supportsLatest: Boolean = true

    private val mainUrl: String = invokeString("getMainUrl").orEmpty().trimEnd('/')

    private val loadCache = ConcurrentHashMap<String, Pair<Any, Long>>()
    private val cacheTtlMs = 60_000L

    override fun toString(): String = "$name (${lang.uppercase()})"

    override fun getFilterList(): FilterList = FilterList()

    override suspend fun getPopularManga(page: Int): MangasPage = withContext(Dispatchers.IO) {
        loadMainPageInternal(page, orderIndex = 0)
    }

    override suspend fun getLatestUpdates(page: Int): MangasPage = withContext(Dispatchers.IO) {
        loadMainPageInternal(page, orderIndex = 1)
    }

    private suspend fun loadMainPageInternal(page: Int, orderIndex: Int): MangasPage {
        val hasMainPage = invokeBoolean("getHasMainPage")
        if (!hasMainPage) {
            return MangasPage(emptyList(), false)
        }

        val category = firstPairSecond(invokeAny("getMainCategories"), 0)
        val orderBy = firstPairSecond(invokeAny("getOrderBys"), orderIndex)
            ?: firstPairSecond(invokeAny("getOrderBys"), 0)
        val tag = firstPairSecond(invokeAny("getTags"), 0)

        val response = invokeSuspend(
            methodName = "loadMainPage",
            paramTypes = arrayOf(
                Int::class.javaPrimitiveType!!,
                String::class.java,
                String::class.java,
                String::class.java,
                Continuation::class.java,
            ),
            args = arrayOf(page, category, orderBy, tag),
        ) ?: return MangasPage(emptyList(), false)

        val list = invokeAnyOn(response, "getList") as? List<*> ?: emptyList<Any>()
        val mangas = list.mapNotNull { it?.let(::searchResponseToSManga) }
        return MangasPage(mangas, mangas.isNotEmpty())
    }

    override suspend fun getSearchManga(
        page: Int,
        query: String,
        filters: FilterList,
    ): MangasPage = withContext(Dispatchers.IO) {
        if (page > 1) return@withContext MangasPage(emptyList(), false)
        if (query.isBlank()) return@withContext getPopularManga(page)

        val result = invokeSuspend(
            methodName = "search",
            paramTypes = arrayOf(String::class.java, Continuation::class.java),
            args = arrayOf(query),
        ) as? List<*> ?: emptyList<Any>()

        val mangas = result.mapNotNull { it?.let(::searchResponseToSManga) }
        MangasPage(mangas, false)
    }

    override suspend fun getMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate = withContext(Dispatchers.IO) {
        val loaded = loadNovel(manga.url, forceRefresh = fetchChapters || fetchDetails)
            ?: return@withContext SMangaUpdate(manga, chapters)

        val updatedManga = if (fetchDetails) {
            loadResponseToSManga(loaded, manga)
        } else {
            manga
        }
        val updatedChapters = if (fetchChapters) {
            loadResponseToChapters(loaded)
        } else {
            chapters
        }
        SMangaUpdate(updatedManga, updatedChapters)
    }

    @Deprecated("Superseded by getMangaUpdate")
    override suspend fun getMangaDetails(manga: SManga): SManga = withContext(Dispatchers.IO) {
        val loaded = loadNovel(manga.url, forceRefresh = false) ?: return@withContext manga
        loadResponseToSManga(loaded, manga)
    }

    @Deprecated("Superseded by getMangaUpdate")
    override suspend fun getChapterList(manga: SManga): List<SChapter> = withContext(Dispatchers.IO) {
        val loaded = loadNovel(manga.url, forceRefresh = true) ?: return@withContext emptyList()
        loadResponseToChapters(loaded)
    }

    override suspend fun getPageList(chapter: SChapter): List<Page> {
        if (chapter.url.isBlank()) return emptyList()
        return listOf(Page(0, chapter.url, ""))
    }

    override suspend fun fetchPageText(page: Page): String = withContext(Dispatchers.IO) {
        if (!page.text.isNullOrBlank()) return@withContext page.text!!
        val url = resolveUrl(page.url)
        val html = invokeSuspend(
            methodName = "loadHtml",
            paramTypes = arrayOf(String::class.java, Continuation::class.java),
            args = arrayOf(url),
        ) as? String
        html?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Empty chapter content from $name")
    }

    private suspend fun loadNovel(url: String, forceRefresh: Boolean): Any? {
        val resolved = resolveUrl(url)
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            val cached = loadCache[resolved]
            if (cached != null && now - cached.second < cacheTtlMs) {
                return cached.first
            }
        }
        val result = invokeSuspend(
            methodName = "load",
            paramTypes = arrayOf(String::class.java, Continuation::class.java),
            args = arrayOf(resolved),
        )
        if (result != null) {
            loadCache[resolved] = result to now
        }
        return result
    }

    private fun searchResponseToSManga(item: Any): SManga? {
        val titleStr = invokeStringOn(item, "getName")?.trim() ?: return null
        val urlStr = invokeStringOn(item, "getUrl")?.trim() ?: return null
        return SManga.create().apply {
            title = titleStr
            url = urlStr
            thumbnail_url = invokeStringOn(item, "getPosterUrl")?.let(::resolveNullableUrl)
        }
    }

    private fun loadResponseToSManga(loaded: Any, existing: SManga): SManga {
        return SManga.create().apply {
            url = existing.url
            title = invokeStringOn(loaded, "getName")?.takeIf { it.isNotBlank() } ?: existing.title
            author = invokeStringOn(loaded, "getAuthor")?.takeIf { it.isNotBlank() } ?: existing.author
            description = invokeStringOn(loaded, "getSynopsis")?.takeIf { it.isNotBlank() }
                ?: existing.description
            val tags = (invokeAnyOn(loaded, "getTags") as? List<*>)
                ?.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotEmpty) }
            if (!tags.isNullOrEmpty()) {
                genre = tags.joinToString(", ")
            }
            thumbnail_url = invokeStringOn(loaded, "getPosterUrl")?.let(::resolveNullableUrl)
                ?: existing.thumbnail_url
            status = mapReleaseStatus(invokeAnyOn(loaded, "getStatus")?.toString())
            initialized = true
        }
    }

    private fun loadResponseToChapters(loaded: Any): List<SChapter> {
        val rawChapters = invokeAnyOn(loaded, "getData") as? List<*> ?: return emptyList()
        // QuickNovel returns chapters oldest-first; Mihon expects newest-first.
        return rawChapters.mapIndexedNotNull { index, item ->
            if (item == null) return@mapIndexedNotNull null
            val chName = invokeStringOn(item, "getName")?.trim()?.takeIf { it.isNotEmpty() }
                ?: "Chapter ${index + 1}"
            val chUrl = invokeStringOn(item, "getUrl")?.trim()?.takeIf { it.isNotEmpty() }
                ?: return@mapIndexedNotNull null
            SChapter.create().apply {
                name = chName
                url = chUrl
                chapter_number = (index + 1).toFloat()
            }
        }.asReversed()
    }

    private fun mapReleaseStatus(statusName: String?): Int {
        return when (statusName?.uppercase()) {
            "ONGOING" -> SManga.ONGOING
            "COMPLETED" -> SManga.COMPLETED
            "PAUSED", "ON_HIATUS" -> SManga.ON_HIATUS
            "CANCELLED", "DROPPED" -> SManga.CANCELLED
            else -> SManga.UNKNOWN
        }
    }

    private fun resolveUrl(url: String): String {
        val trimmed = url.trim()
        return when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("/") && mainUrl.isNotEmpty() -> "$mainUrl$trimmed"
            mainUrl.isNotEmpty() -> "$mainUrl/$trimmed"
            else -> trimmed
        }
    }

    private fun resolveNullableUrl(url: String?): String? {
        if (url.isNullOrBlank() || url == "null") return null
        return resolveUrl(url)
    }

    private suspend fun invokeSuspend(
        methodName: String,
        paramTypes: Array<Class<*>>,
        args: Array<Any?>,
    ): Any? {
        val method = findMethod(provider.javaClass, methodName, paramTypes)
            ?: throw NoSuchMethodException("${provider.javaClass.name}.$methodName")
        val prevCl = Thread.currentThread().contextClassLoader
        return try {
            Thread.currentThread().contextClassLoader = pluginClassLoader
            suspendCoroutineUninterceptedOrReturn { cont ->
                method.invoke(provider, *args, cont)
            }
        } finally {
            Thread.currentThread().contextClassLoader = prevCl
        }
    }

    private fun findMethod(clazz: Class<*>, name: String, paramTypes: Array<Class<*>>): Method? {
        return try {
            clazz.getMethod(name, *paramTypes)
        } catch (_: NoSuchMethodException) {
            clazz.methods.firstOrNull { m ->
                m.name == name && m.parameterCount == paramTypes.size
            }
        }
    }

    private fun invokeString(methodName: String): String? = invokeStringOn(provider, methodName)

    private fun invokeBoolean(methodName: String): Boolean {
        return (invokeAnyOn(provider, methodName) as? Boolean) ?: false
    }

    private fun invokeAny(methodName: String): Any? = invokeAnyOn(provider, methodName)

    private fun invokeStringOn(target: Any, methodName: String): String? {
        return invokeAnyOn(target, methodName) as? String
    }

    private fun invokeAnyOn(target: Any, methodName: String): Any? {
        return try {
            target.javaClass.getMethod(methodName).invoke(target)
        } catch (_: Throwable) {
            null
        }
    }

    private fun firstPairSecond(listObj: Any?, index: Int): String? {
        val list = listObj as? List<*> ?: return null
        val item = list.getOrNull(index) ?: return null
        return (item as? Pair<*, *>)?.second?.toString()
            ?: invokeAnyOn(item, "getSecond")?.toString()
    }

    companion object {
        private fun normalizeLang(raw: String?): String {
            val cleaned = raw?.trim()?.lowercase().orEmpty()
            return when {
                cleaned.isEmpty() -> "en"
                cleaned.length >= 2 -> cleaned.substring(0, 2)
                else -> "en"
            }
        }

        private fun generateSourceId(name: String, lang: String): Long {
            val key = "neoqn/${name.lowercase()}/$lang/1"
            val bytes = MessageDigest.getInstance("MD5").digest(key.toByteArray())
            return (0..7).map { bytes[it].toLong() and 0xff shl 8 * (7 - it) }
                .reduce(Long::or) and Long.MAX_VALUE
        }
    }
}
