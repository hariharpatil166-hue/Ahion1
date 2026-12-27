package com.lagradost.nicehttp

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.util.concurrent.TimeUnit
import kotlin.reflect.KClass

interface ResponseParser {
    fun <T : Any> parse(text: String, kClass: KClass<T>): T
    fun <T : Any> parseSafe(text: String, kClass: KClass<T>): T?
    fun writeValueAsString(obj: Any): String
}

class NiceResponse(
    val text: String,
    val url: String,
    val code: Int,
    val headers: Headers,
    val body: ResponseBody,
    val okhttpResponse: Response? = null,
    val parser: ResponseParser? = null,
) {
    val isSuccessful: Boolean
        get() = code in 200..299

    val document: Document by lazy { Jsoup.parse(text, url) }

    val cookies: Map<String, String> by lazy {
        val map = LinkedHashMap<String, String>()
        headers.values("Set-Cookie").forEach { raw ->
            val pair = raw.substringBefore(';')
            val idx = pair.indexOf('=')
            if (idx > 0) {
                map[pair.substring(0, idx).trim()] = pair.substring(idx + 1).trim()
            }
        }
        map
    }

    val size: Long?
        get() = text.length.toLong()
}

open class Requests(
    var baseClient: OkHttpClient = OkHttpClient(),
    var defaultHeaders: Map<String, String> = emptyMap(),
    var defaultReferer: String? = null,
    var defaultData: Map<String, String> = emptyMap(),
    var defaultCookies: Map<String, String> = emptyMap(),
    var defaultCacheTime: Int = 0,
    var defaultCacheTimeUnit: TimeUnit = TimeUnit.MINUTES,
    var defaultTimeOut: Long = 30L,
    var responseParser: ResponseParser? = null,
) {
    suspend fun get(
        url: String,
        headers: Map<String, String> = emptyMap(),
        referer: String? = null,
        params: Map<String, String> = emptyMap(),
        cookies: Map<String, String> = emptyMap(),
        allowRedirects: Boolean = true,
        cacheTime: Int = defaultCacheTime,
        cacheUnit: TimeUnit = defaultCacheTimeUnit,
        timeout: Long = defaultTimeOut,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: ResponseParser? = this.responseParser,
    ): NiceResponse = executeRequest(
        method = "GET",
        url = url,
        headers = headers,
        referer = referer,
        params = params,
        cookies = cookies,
        data = emptyMap(),
        json = null,
        requestBody = null,
        allowRedirects = allowRedirects,
        timeout = timeout,
        interceptor = interceptor,
        responseParser = responseParser,
    )

    suspend fun head(
        url: String,
        headers: Map<String, String> = emptyMap(),
        referer: String? = null,
        params: Map<String, String> = emptyMap(),
        cookies: Map<String, String> = emptyMap(),
        allowRedirects: Boolean = true,
        cacheTime: Int = defaultCacheTime,
        cacheUnit: TimeUnit = defaultCacheTimeUnit,
        timeout: Long = defaultTimeOut,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: ResponseParser? = this.responseParser,
    ): NiceResponse = executeRequest(
        method = "HEAD",
        url = url,
        headers = headers,
        referer = referer,
        params = params,
        cookies = cookies,
        data = emptyMap(),
        json = null,
        requestBody = null,
        allowRedirects = allowRedirects,
        timeout = timeout,
        interceptor = interceptor,
        responseParser = responseParser,
    )

    suspend fun post(
        url: String,
        headers: Map<String, String> = emptyMap(),
        referer: String? = null,
        params: Map<String, String> = emptyMap(),
        cookies: Map<String, String> = emptyMap(),
        data: Map<String, String> = defaultData,
        files: List<Any> = emptyList(),
        json: Any? = null,
        requestBody: RequestBody? = null,
        allowRedirects: Boolean = true,
        cacheTime: Int = defaultCacheTime,
        cacheUnit: TimeUnit = defaultCacheTimeUnit,
        timeout: Long = defaultTimeOut,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: ResponseParser? = this.responseParser,
    ): NiceResponse = executeRequest(
        method = "POST",
        url = url,
        headers = headers,
        referer = referer,
        params = params,
        cookies = cookies,
        data = data,
        json = json,
        requestBody = requestBody,
        allowRedirects = allowRedirects,
        timeout = timeout,
        interceptor = interceptor,
        responseParser = responseParser,
    )

    suspend fun put(
        url: String,
        headers: Map<String, String> = emptyMap(),
        referer: String? = null,
        params: Map<String, String> = emptyMap(),
        cookies: Map<String, String> = emptyMap(),
        data: Map<String, String> = defaultData,
        files: List<Any> = emptyList(),
        json: Any? = null,
        requestBody: RequestBody? = null,
        allowRedirects: Boolean = true,
        cacheTime: Int = defaultCacheTime,
        cacheUnit: TimeUnit = defaultCacheTimeUnit,
        timeout: Long = defaultTimeOut,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: ResponseParser? = this.responseParser,
    ): NiceResponse = executeRequest(
        method = "PUT",
        url = url,
        headers = headers,
        referer = referer,
        params = params,
        cookies = cookies,
        data = data,
        json = json,
        requestBody = requestBody,
        allowRedirects = allowRedirects,
        timeout = timeout,
        interceptor = interceptor,
        responseParser = responseParser,
    )

    suspend fun delete(
        url: String,
        headers: Map<String, String> = emptyMap(),
        referer: String? = null,
        params: Map<String, String> = emptyMap(),
        cookies: Map<String, String> = emptyMap(),
        data: Map<String, String> = defaultData,
        files: List<Any> = emptyList(),
        json: Any? = null,
        requestBody: RequestBody? = null,
        allowRedirects: Boolean = true,
        cacheTime: Int = defaultCacheTime,
        cacheUnit: TimeUnit = defaultCacheTimeUnit,
        timeout: Long = defaultTimeOut,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: ResponseParser? = this.responseParser,
    ): NiceResponse = executeRequest(
        method = "DELETE",
        url = url,
        headers = headers,
        referer = referer,
        params = params,
        cookies = cookies,
        data = data,
        json = json,
        requestBody = requestBody,
        allowRedirects = allowRedirects,
        timeout = timeout,
        interceptor = interceptor,
        responseParser = responseParser,
    )

    suspend fun patch(
        url: String,
        headers: Map<String, String> = emptyMap(),
        referer: String? = null,
        params: Map<String, String> = emptyMap(),
        cookies: Map<String, String> = emptyMap(),
        data: Map<String, String> = defaultData,
        files: List<Any> = emptyList(),
        json: Any? = null,
        requestBody: RequestBody? = null,
        allowRedirects: Boolean = true,
        cacheTime: Int = defaultCacheTime,
        cacheUnit: TimeUnit = defaultCacheTimeUnit,
        timeout: Long = defaultTimeOut,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: ResponseParser? = this.responseParser,
    ): NiceResponse = executeRequest(
        method = "PATCH",
        url = url,
        headers = headers,
        referer = referer,
        params = params,
        cookies = cookies,
        data = data,
        json = json,
        requestBody = requestBody,
        allowRedirects = allowRedirects,
        timeout = timeout,
        interceptor = interceptor,
        responseParser = responseParser,
    )

    private suspend fun executeRequest(
        method: String,
        url: String,
        headers: Map<String, String>,
        referer: String?,
        params: Map<String, String>,
        cookies: Map<String, String>,
        data: Map<String, String>,
        json: Any?,
        requestBody: RequestBody?,
        allowRedirects: Boolean,
        timeout: Long,
        interceptor: Interceptor?,
        responseParser: ResponseParser?,
    ): NiceResponse = withContext(Dispatchers.IO) {
        val finalUrl = buildUrlWithParams(url, params)
        val reqBuilder = Request.Builder().url(finalUrl)

        when (method) {
            "GET" -> reqBuilder.get()
            "HEAD" -> reqBuilder.head()
            else -> {
                val body: RequestBody = when {
                    requestBody != null -> requestBody
                    json != null -> {
                        val jsonStr = when (json) {
                            is String -> json
                            is Map<*, *> -> JSONObject(json).toString()
                            is Collection<*> -> JSONArray(json).toString()
                            else -> json.toString()
                        }
                        jsonStr.toRequestBody("application/json; charset=utf-8".toMediaType())
                    }
                    data.isNotEmpty() -> FormBody.Builder().apply {
                        data.forEach { (k, v) -> add(k, v) }
                    }.build()
                    else -> ByteArray(0).toRequestBody(null)
                }
                reqBuilder.method(method, body)
            }
        }

        val mergedHeaders = LinkedHashMap<String, String>(defaultHeaders).apply { putAll(headers) }
        val mergedCookies = LinkedHashMap<String, String>(defaultCookies).apply { putAll(cookies) }
        applyHeaders(reqBuilder, mergedHeaders, referer ?: defaultReferer, mergedCookies)

        val client = buildClient(allowRedirects, timeout, interceptor)
        val response = client.newCall(reqBuilder.build()).execute()
        val rawBody = response.body
        val text = rawBody.string()
        val mediaType = rawBody.contentType()
        NiceResponse(
            text = text,
            url = response.request.url.toString(),
            code = response.code,
            headers = response.headers,
            body = text.toResponseBody(mediaType),
            okhttpResponse = response,
            parser = responseParser,
        )
    }

    private fun buildUrlWithParams(url: String, params: Map<String, String>): String {
        if (params.isEmpty()) return url
        val builder = url.toHttpUrlOrNull()?.newBuilder() ?: return url
        params.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        return builder.build().toString()
    }

    private fun applyHeaders(
        builder: Request.Builder,
        headers: Map<String, String>,
        referer: String?,
        cookies: Map<String, String>,
    ) {
        headers.forEach { (k, v) -> builder.header(k, v) }
        if (!referer.isNullOrBlank()) {
            builder.header("Referer", referer)
        }
        if (cookies.isNotEmpty()) {
            val cookieStr = cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
            builder.header("Cookie", cookieStr)
        }
    }

    private fun buildClient(
        allowRedirects: Boolean,
        timeout: Long,
        interceptor: Interceptor?,
    ): OkHttpClient {
        val b = baseClient.newBuilder()
            .followRedirects(allowRedirects)
            .followSslRedirects(allowRedirects)
        if (timeout > 0L) {
            b.connectTimeout(timeout, TimeUnit.SECONDS)
            b.readTimeout(timeout, TimeUnit.SECONDS)
        }
        if (interceptor != null) {
            b.addInterceptor(interceptor)
        }
        return b.build()
    }
}
