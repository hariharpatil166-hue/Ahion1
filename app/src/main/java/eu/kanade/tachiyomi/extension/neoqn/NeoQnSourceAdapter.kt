package eu.kanade.tachiyomi.extension.neoqn

import com.lagradost.quicknovel.LoadResponse
import com.lagradost.quicknovel.MainAPI
import com.lagradost.quicknovel.ReleaseStatus
import com.lagradost.quicknovel.SearchResponse
import com.lagradost.quicknovel.StreamResponse
import eu.kanade.tachiyomi.source.NovelSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.online.HttpSource
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import okhttp3.Response
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Wraps a compiled QuickNovel/NeoQN MainAPI provider as a native Tsundoku NovelSource.
 */
class NeoQnSourceAdapter(
    private val api: MainAPI,
) : HttpSource(), NovelSource {

    override val name: String = api.name.ifBlank { api::class.java.simpleName }
    override val baseUrl: String = api.mainUrl.trimEnd('/')
    override val lang: String = api.lang.ifBlank { "en" }
    override val supportsLatest: Boolean = false
    override val isNovelSource: Boolean = true

    // Short-lived cache so getMangaDetails + getChapterList don't fetch the same novel page twice
    private val loadCache = ConcurrentHashMap<String, Pair<Long, LoadResponse>>()
    private val cacheTtlMs = 60_000L

    private suspend fun loadCached(url: String): LoadResponse? {
        val now = System.currentTimeMillis()
        val cached = loadCache[url]
        if (cached != null && now - cached.first < cacheTtlMs) {
            return cached.second
        }
        val loaded = api.load(url) ?: return null
        loadCache[url] = now to loaded
        return loaded
    }

    override suspend fun getPopularManga(page: Int): MangasPage {
        val defaultCategory = api.mainCategories.firstOrNull()?.second
        val defaultOrder = api.orderBys.firstOrNull()?.second
        val defaultTag = api.tags.firstOrNull()?.second
        val res = api.loadMainPage(page, defaultCategory, defaultOrder, defaultTag)
        val mangas = res.list.map { it.toSManga() }
        return MangasPage(mangas, mangas.isNotEmpty())
    }

    override suspend fun getSearchManga(
        page: Int,
        query: String,
        filters: FilterList,
    ): MangasPage {
        val res = api.search(query)
        return MangasPage(res.map { it.toSManga() }, false)
    }

    override suspend fun getMangaDetails(manga: SManga): SManga {
        val loaded = loadCached(manga.url) ?: return manga
        return SManga.create().apply {
            url = manga.url
            title = loaded.name.ifBlank { manga.title }
            author = loaded.author
            description = loaded.synopsis
            thumbnail_url = loaded.posterUrl ?: manga.thumbnail_url
            genre = loaded.tags?.joinToString(", ")
            status = when (loaded.status) {
                ReleaseStatus.Ongoing -> SManga.ONGOING
                ReleaseStatus.Completed -> SManga.COMPLETED
                ReleaseStatus.Paused -> SManga.ON_HIATUS
                ReleaseStatus.Dropped -> SManga.CANCELLED
                ReleaseStatus.Stubbed, null -> SManga.UNKNOWN
            }
            initialized = true
        }
    }

    override suspend fun getChapterList(manga: SManga): List<SChapter> {
        val loaded = loadCached(manga.url) as? StreamResponse ?: return emptyList()
        return loaded.data.mapIndexed { idx, ch ->
            SChapter.create().apply {
                name = ch.name
                url = ch.url
                chapter_number = (idx + 1).toFloat()
                date_upload = parseChapterDate(ch.dateOfRelease)
            }
        }.reversed() // Tsundoku/Mihon expects newest chapter first
    }

    override suspend fun getPageList(chapter: SChapter): List<Page> {
        return listOf(Page(0, chapter.url, null))
    }

    override suspend fun fetchPageText(page: Page): String {
        return api.loadHtml(page.url) ?: ""
    }

    private fun parseChapterDate(raw: String?): Long {
        val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return 0L
        val lower = text.lowercase(Locale.ENGLISH)

        val relMatch = Regex("(\\d+)\\s+(sec|second|min|minute|hour|day|week|month|year)s?\\s+ago").find(lower)
        if (relMatch != null) {
            val amount = relMatch.groupValues[1].toIntOrNull() ?: return 0L
            val unit = relMatch.groupValues[2]
            val cal = Calendar.getInstance()
            when {
                unit.startsWith("sec") -> cal.add(Calendar.SECOND, -amount)
                unit.startsWith("min") -> cal.add(Calendar.MINUTE, -amount)
                unit.startsWith("hour") -> cal.add(Calendar.HOUR_OF_DAY, -amount)
                unit.startsWith("day") -> cal.add(Calendar.DAY_OF_YEAR, -amount)
                unit.startsWith("week") -> cal.add(Calendar.WEEK_OF_YEAR, -amount)
                unit.startsWith("month") -> cal.add(Calendar.MONTH, -amount)
                unit.startsWith("year") -> cal.add(Calendar.YEAR, -amount)
            }
            return cal.timeInMillis
        }

        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd",
            "MMM dd, yyyy",
            "MMMM dd, yyyy",
            "dd MMM yyyy",
            "dd/MM/yyyy",
            "MM/dd/yyyy",
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.ENGLISH)
                sdf.isLenient = false
                val parsed = sdf.parse(text)
                if (parsed != null) return parsed.time
            } catch (_: Throwable) {
            }
        }
        return 0L
    }

    private fun SearchResponse.toSManga(): SManga = SManga.create().apply {
        title = name
        url = this@toSManga.url
        thumbnail_url = posterUrl
    }

    // Unused HttpSource boilerplate (overridden by suspend methods above)
    override fun popularMangaRequest(page: Int): Request = throw UnsupportedOperationException()
    override fun popularMangaParse(response: Response): MangasPage = throw UnsupportedOperationException()
    override fun latestUpdatesRequest(page: Int): Request = throw UnsupportedOperationException()
    override fun latestUpdatesParse(response: Response): MangasPage = throw UnsupportedOperationException()
    override fun searchMangaRequest(page: Int, query: String, filters: FilterList): Request = throw UnsupportedOperationException()
    override fun searchMangaParse(response: Response): MangasPage = throw UnsupportedOperationException()
    override fun mangaDetailsParse(response: Response): SManga = throw UnsupportedOperationException()
    override fun chapterListParse(response: Response): List<SChapter> = throw UnsupportedOperationException()
    override fun pageListParse(response: Response): List<Page> = throw UnsupportedOperationException()
    override fun imageUrlParse(response: Response): String = ""
}
