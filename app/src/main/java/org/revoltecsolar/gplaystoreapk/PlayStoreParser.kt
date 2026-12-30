package org.revoltecsolar.gplaystoreapk

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

object PlayStoreParser {
    private const val DEFAULT_BASE_URL = "https://play.google.com/store/search?c=apps"
    private const val PLAY_STORE_HOST = "play.google.com"
    private const val DETAILS_PATH = "/store/apps/details"
    private val packageNameRegex = Regex("^[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+$")
    private val whitespaceRegex = Regex("\\s+")

    fun parseSearchResults(
        html: String,
        baseUrl: String = DEFAULT_BASE_URL
    ): List<PlayApp> {
        val document = Jsoup.parse(html, baseUrl)
        val apps = linkedMapOf<String, PlayApp>()

        document.select("a[href]").forEach { link ->
            val url = link.absUrl("href").toHttpUrlOrNull() ?: return@forEach
            if (!url.isPlayStoreDetailsUrl()) return@forEach

            val packageName = url.queryParameter("id")
                ?.takeIf { packageNameRegex.matches(it) }
                ?: return@forEach
            if (apps.containsKey(packageName)) return@forEach

            val metadataRoot = metadataRoot(link)
            val name = extractName(link, metadataRoot) ?: return@forEach
            val playStoreUrl = url.newBuilder()
                .query(null)
                .addQueryParameter("id", packageName)
                .build()
                .toString()

            apps[packageName] = PlayApp(
                packageName = packageName,
                name = name,
                developer = extractDeveloper(metadataRoot),
                iconUrl = extractIcon(metadataRoot),
                playStoreUrl = playStoreUrl
            )
        }

        return apps.values.take(50)
    }

    private fun HttpUrl.isPlayStoreDetailsUrl(): Boolean =
        scheme == "https" &&
            host == PLAY_STORE_HOST &&
            encodedPath.trimEnd('/') == DETAILS_PATH

    private fun metadataRoot(link: Element): Element {
        val sibling = link.nextElementSibling() ?: return link
        val hasCurrentCardMetadata = sibling.selectFirst(".vWM94c, img[itemprop=image]") != null
        return if (link.attr("aria-label").isNotBlank() && hasCurrentCardMetadata) sibling else link
    }

    private fun extractName(link: Element, metadataRoot: Element): String? {
        val candidates = listOfNotNull(
            link.attr("aria-label").takeIf { it.isNotBlank() },
            metadataRoot.selectFirst("[data-app-name]")?.attr("data-app-name"),
            metadataRoot.selectFirst(".vWM94c, .WsMG1c, .nnK0zc")?.text(),
            metadataRoot.selectFirst("h1, h2, h3")?.text(),
            metadataRoot.select("span").firstOrNull { it.text().isNotBlank() }?.text(),
            link.ownText()
        )
        return candidates.asSequence()
            .map(::cleanText)
            .firstOrNull { it.isNotEmpty() }
            ?.take(200)
    }

    private fun extractDeveloper(metadataRoot: Element): String? {
        val candidates = listOfNotNull(
            metadataRoot.selectFirst("[data-developer]")?.attr("data-developer"),
            metadataRoot.selectFirst(".LbQbAe, .Vbfug, [rel=author]")?.text()
        )
        return candidates.asSequence()
            .map(::cleanText)
            .firstOrNull { it.isNotEmpty() }
            ?.take(200)
    }

    private fun extractIcon(metadataRoot: Element): String? {
        val images = metadataRoot.select("img[src]")
        val image = images.firstOrNull {
            it.attr("itemprop") == "image" && !it.isMediaThumbnail()
        } ?: images.firstOrNull { !it.isMediaThumbnail() } ?: return null
        val url = image.absUrl("src").toHttpUrlOrNull() ?: return null
        val isGoogleHost = url.host == "googleusercontent.com" ||
            url.host.endsWith(".googleusercontent.com")
        return url.takeIf { it.scheme == "https" && isGoogleHost }?.toString()
    }

    private fun Element.isMediaThumbnail(): Boolean {
        val alt = attr("alt").lowercase()
        val source = attr("src").lowercase()
        return alt.contains("screenshot") ||
            alt.contains("video") ||
            source.contains("ytimg.com") ||
            source.contains("youtube.com")
    }

    private fun cleanText(value: String): String =
        value.replace(whitespaceRegex, " ").trim()
}
