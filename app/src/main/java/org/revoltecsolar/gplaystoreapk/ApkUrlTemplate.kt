package org.revoltecsolar.gplaystoreapk

import java.net.URLEncoder
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

class ApkUrlTemplate(template: String) {
    private val value: String
    private val host: String

    init {
        val candidate = template.trim()
        require(candidate.isNotEmpty()) { "Die URL-Vorlage darf nicht leer sein." }
        require(candidate.contains(PACKAGE_PLACEHOLDER)) {
            "Die URL-Vorlage muss $PACKAGE_PLACEHOLDER enthalten."
        }
        val remaining = candidate
            .replace(PACKAGE_PLACEHOLDER, "")
            .replace(APP_NAME_PLACEHOLDER, "")
        require(!remaining.contains('{') && !remaining.contains('}')) {
            "Die URL-Vorlage enthält einen unbekannten Platzhalter."
        }

        val validated = validate(expand(candidate, "com.example.app", "Example App"))
        value = candidate
        host = validated.host
    }

    fun expand(app: PlayApp): String {
        val url = validate(expand(value, app.packageName, app.name))
        require(url.host == host) { "Der Download-Host darf nicht variabel sein." }
        return url.toString()
    }

    private fun expand(template: String, packageName: String, appName: String): String =
        template
            .replace(PACKAGE_PLACEHOLDER, encode(packageName))
            .replace(APP_NAME_PLACEHOLDER, encode(appName))

    private fun validate(expanded: String): HttpUrl {
        val url = expanded.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Die URL-Vorlage ist keine gültige URL.")
        require(url.scheme == "https") { "Nur HTTPS-Downloads sind erlaubt." }
        require(url.host.isNotBlank()) { "Der Download-Host fehlt." }
        require(url.username.isEmpty() && url.password.isEmpty()) {
            "Zugangsdaten in Download-URLs sind nicht erlaubt."
        }
        require(url.fragment.isNullOrEmpty()) { "URL-Fragmente sind nicht erlaubt." }
        require(url.encodedPath.endsWith(".apk", ignoreCase = true)) {
            "Der URL-Pfad muss auf .apk enden."
        }
        return url
    }

    companion object {
        const val PACKAGE_PLACEHOLDER = "{package_id}"
        const val APP_NAME_PLACEHOLDER = "{app_name}"

        private fun encode(value: String): String =
            URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    }
}
