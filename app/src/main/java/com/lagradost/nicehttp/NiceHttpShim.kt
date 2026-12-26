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
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.util.concurrent.TimeUnit

class NiceResponse(
    val text: String,
    val url: String,
    val code: Int,
    val headers: Headers,
    val body: ResponseBody,
) {
    val document: Document by lazy { Jsoup.parse(text, url) }
}

open class Requests(
    private val baseClient: OkHttpClient,
) {
    suspend fun get(
        url: String,
        headers: Map<String, String> = emptyMap(),
        referer: String? = null,
        params: Map<String, String> = emptyMap(),
        cookies: Map<String, String> = emptyMap(),
        allowRedirects: Boolean = true,
        cacheTime: Int = 0,
        cacheUnit: TimeUnit = TimeUnit.MINUTES,
        timeout: Long = 30L,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: Any? = null,
    ): NiceResponse = withContext(Dispatchers.IO) {
        val finalUrl = buildUrlWithParams(url, params)
        val reqBuilder = Request.Builder().url(finalUrl).get()
        applyHeaders(reqBuilder, headers, referer, cookies)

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
        )
    }

    suspend fun post(
        url: String,
        headers: Map<String, String> = emptyMap(),
        referer: String? = null,
        params: Map<String, String> = emptyMap(),
        data: Map<String, String> = emptyMap(),
        files: List<Any> = emptyList(),
        cookies: Map<String, String> = emptyMap(),
        json: Any? = null,
        requestBody: RequestBody? = null,
        allowRedirects: Boolean = true,
        cacheTime: Int = 0,
        cacheUnit: TimeUnit = TimeUnit.MINUTES,
        timeout: Long = 30L,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: Any? = null,
    ): NiceResponse = withContext(Dispatchers.IO) {
        val finalUrl = buildUrlWithParams(url, params)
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

        val reqBuilder = Request.Builder().url(finalUrl).post(body)
        applyHeaders(reqBuilder, headers, referer, cookies)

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
