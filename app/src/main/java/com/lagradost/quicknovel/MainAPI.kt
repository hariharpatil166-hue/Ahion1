package com.lagradost.quicknovel

import com.lagradost.nicehttp.Requests

enum class ReleaseStatus {
    Ongoing,
    Completed,
    Paused,
    Dropped,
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
)

class StreamResponse(
    override var name: String,
    override var url: String,
    var data: List<ChapterData>,
) : LoadResponse(name, url)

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
    return StreamResponse(name = name, url = finalUrl, data = data).apply {
        initializer()
    }
}

fun LoadResponse.setStatus(status: String?) {
    val normalized = status?.trim()?.lowercase() ?: return
    this.status = when {
        normalized.contains("complet") || normalized.contains("finish") -> ReleaseStatus.Completed
        normalized.contains("hiatus") || normalized.contains("pause") -> ReleaseStatus.Paused
        normalized.contains("drop") || normalized.contains("cancel") -> ReleaseStatus.Dropped
        normalized.contains("ongo") -> ReleaseStatus.Ongoing
        else -> null
    }
}
