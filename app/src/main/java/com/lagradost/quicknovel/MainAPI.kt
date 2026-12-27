package com.lagradost.quicknovel

import android.util.Log
import com.lagradost.nicehttp.Requests
import org.jsoup.Jsoup

enum class ReleaseStatus {
    Ongoing,
    Completed,
    Paused,
    Dropped,
    Stubbed,
}

data class SearchResponse(
    var name: String,
    var url: String,
    var posterUrl: String? = null,
    var rating: Int? = null,
    var latestChapter: String? = null,
    var apiName: String = "",
    var posterHeaders: Map<String, String>? = null,
)

data class HeadMainPageResponse(
    val url: String,
    val list: List<SearchResponse>,
)

data class ChapterData(
    var name: String,
    var url: String,
    var dateOfRelease: String? = null,
    var views: Int? = null,
)

data class UserReview(
    val review: String,
    val reviewTitle: String? = null,
    val username: String? = null,
    val reviewDate: String? = null,
    val avatarUrl: String? = null,
    val rating: Int? = null,
    val spoilers: Boolean? = null,
)

open class LoadResponse(
    open var name: String,
    open var url: String,
    open var author: String? = null,
    open var posterUrl: String? = null,
    open var synopsis: String? = null,
    open var tags: List<String>? = null,
    open var status: ReleaseStatus? = null,
    open var related: List<SearchResponse>? = null,
    open var rating: Int? = null,
    open var peopleVoted: Int? = null,
    open var views: Int? = null,
    open var posterHeaders: Map<String, String>? = null,
    open val apiName: String = "",
)

data class StreamResponse(
    override var url: String,
    override var name: String,
    var data: List<ChapterData>,
    override var author: String? = null,
    override var posterUrl: String? = null,
    override var synopsis: String? = null,
    override var rating: Int? = null,
    override var peopleVoted: Int? = null,
    override var views: Int? = null,
    override val apiName: String = "",
    override var tags: List<String>? = null,
    override var status: ReleaseStatus? = null,
    override var posterHeaders: Map<String, String>? = null,
    var nextChapter: ChapterData? = null,
    override var related: List<SearchResponse>? = null,
) : LoadResponse(
    name = name,
    url = url,
    author = author,
    posterUrl = posterUrl,
    synopsis = synopsis,
    tags = tags,
    status = status,
    related = related,
    rating = rating,
    peopleVoted = peopleVoted,
    views = views,
    posterHeaders = posterHeaders,
    apiName = apiName,
)

abstract class MainAPI {
    open val name: String = ""
    open val mainUrl: String = ""
    open val lang: String = "en"
    open val iconId: Int? = null
    open val iconBackgroundId: Int? = null
    open val iconFullScreen: Boolean = false
    open val hasMainPage: Boolean = false
    open val hasReviews: Boolean = false
    open val usesCloudFlareKiller: Boolean = false

    open val mainCategories: List<Pair<String, String>> = emptyList()
    open val orderBys: List<Pair<String, String>> = emptyList()
    open val tags: List<Pair<String, String>> = emptyList()

    open suspend fun loadMainPage(
        page: Int,
        mainCategory: String?,
        orderBy: String?,
        tag: String?,
    ): HeadMainPageResponse {
        throw NotImplementedError("loadMainPage not implemented")
    }

    open suspend fun search(query: String): List<SearchResponse> {
        return emptyList()
    }

    open suspend fun load(url: String): LoadResponse? {
        return null
    }

    open suspend fun loadHtml(url: String): String? {
        return null
    }

    open suspend fun loadReviews(
        url: String,
        page: Int,
        showSpoilers: Boolean,
    ): List<UserReview> {
        return emptyList()
    }
}

class MainActivity {
    companion object {
        lateinit var app: Requests
    }
}

val app: Requests
    get() = MainActivity.app

fun MainAPI.fixUrl(url: String): String {
    if (url.startsWith("http://") || url.startsWith("https://")) return url
    if (url.startsWith("//")) return "https:$url"
    val cleanBase = mainUrl.trimEnd('/')
    val cleanPath = url.trimStart('/')
    return "$cleanBase/$cleanPath"
}

fun MainAPI.fixUrlNull(url: String?): String? {
    if (url.isNullOrBlank()) return null
    return fixUrl(url)
}

fun MainAPI.newSearchResponse(
    name: String,
    url: String,
    fix: Boolean = true,
    initializer: SearchResponse.() -> Unit = {},
): SearchResponse {
    val finalUrl = if (fix) fixUrl(url) else url
    return SearchResponse(name = name, url = finalUrl, apiName = this.name).apply(initializer)
}

fun MainAPI.newChapterData(
    name: String,
    url: String,
    fix: Boolean = true,
    initializer: ChapterData.() -> Unit = {},
): ChapterData {
    val finalUrl = if (fix) fixUrl(url) else url
    return ChapterData(name = name, url = finalUrl).apply(initializer)
}

suspend fun MainAPI.newStreamResponse(
    name: String,
    url: String,
    data: List<ChapterData>,
    fix: Boolean = true,
    initializer: suspend StreamResponse.() -> Unit = {},
): StreamResponse {
    val finalUrl = if (fix) fixUrl(url) else url
    return StreamResponse(
        url = finalUrl,
        name = name,
        data = data,
        apiName = this.name,
    ).apply {
        initializer()
    }
}

fun LoadResponse.setStatus(status: String?): Boolean {
    val normalized = status?.trim()?.lowercase() ?: return false
    val parsed = when {
        normalized.contains("complet") || normalized.contains("finish") -> ReleaseStatus.Completed
        normalized.contains("hiatus") || normalized.contains("pause") -> ReleaseStatus.Paused
        normalized.contains("drop") || normalized.contains("cancel") -> ReleaseStatus.Dropped
        normalized.contains("ongo") -> ReleaseStatus.Ongoing
        normalized.contains("stub") -> ReleaseStatus.Stubbed
        else -> null
    } ?: return false
    this.status = parsed
    return true
}

fun stripHtml(
    html: String,
    chapterName: String? = null,
    chapterIndex: Int? = null,
    removeTitle: Boolean = false,
): String {
    return try {
        val doc = Jsoup.parseBodyFragment(html)
        doc.select("script, style, noscript, iframe, ins, .ads, .advertisement").remove()
        doc.body().html()
    } catch (_: Throwable) {
        html
    }
}

fun String.getTextClean(): String {
    return this.replace("\u00A0", " ").replace(Regex("\\s+"), " ").trim()
}

fun logError(throwable: Throwable) {
    Log.e("NeoQN", "Provider error: ${throwable.message}", throwable)
}

fun logError(exception: Exception) {
    Log.e("NeoQN", "Provider error: ${exception.message}", exception)
}

fun <T> safe(block: () -> T): T? {
    return try {
        block()
    } catch (t: Throwable) {
        logError(t)
        null
    }
}
