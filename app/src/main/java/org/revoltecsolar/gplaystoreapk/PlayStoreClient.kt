package org.revoltecsolar.gplaystoreapk

import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

class PlayStoreClient(
    private val httpClient: OkHttpClient = defaultClient(),
    private val searchEndpoint: HttpUrl = DEFAULT_ENDPOINT.toHttpUrl()
) {
    fun search(query: String): List<PlayApp> {
        require(query.isNotBlank()) { "Query must not be blank" }

        val url = searchEndpoint.newBuilder()
            .setQueryParameter("c", "apps")
            .setQueryParameter("q", query)
            .setQueryParameter("hl", "de")
            .setQueryParameter("gl", "DE")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Accept-Language", "de-DE,de;q=0.9,en;q=0.8")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            val body = response.body?.string() ?: throw IOException("Empty response")
            return PlayStoreParser.parseSearchResults(body, url.toString())
        }
    }

    companion object {
        private const val DEFAULT_ENDPOINT = "https://play.google.com/store/search"

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }
}
