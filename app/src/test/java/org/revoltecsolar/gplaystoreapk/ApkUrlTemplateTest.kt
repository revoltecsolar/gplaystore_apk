package org.revoltecsolar.gplaystoreapk

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ApkUrlTemplateTest {
    private val app = PlayApp(
        packageName = "com.example.app",
        name = "Example App/One",
        developer = null,
        iconUrl = null,
        playStoreUrl = "https://play.google.com/store/apps/details?id=com.example.app"
    )

    @Test
    fun `expands and encodes placeholders`() {
        val template = ApkUrlTemplate(
            "https://downloads.example.org/apks/{package_id}/{app_name}.apk"
        )

        val url = template.expand(app).toHttpUrl()

        assertEquals("downloads.example.org", url.host)
        assertEquals(
            "/apks/com.example.app/Example%20App%2FOne.apk",
            url.encodedPath
        )
    }

    @Test
    fun `preserves query parameters`() {
        val template = ApkUrlTemplate(
            "https://downloads.example.org/{package_id}.apk?channel=stable"
        )

        val url = template.expand(app).toHttpUrl()

        assertEquals("stable", url.queryParameter("channel"))
        assertEquals("/com.example.app.apk", url.encodedPath)
    }

    @Test
    fun `rejects unsafe or invalid templates`() {
        val templates = listOf(
            "",
            "http://downloads.example.org/{package_id}.apk",
            "https://downloads.example.org/{app_name}.apk",
            "https://user:pass@downloads.example.org/{package_id}.apk",
            "https://downloads.example.org/{package_id}.apk#fragment",
            "https://downloads.example.org/{package_id}/download",
            "https://downloads.example.org/{package_id}.apk?next={unknown}"
        )

        templates.forEach { template ->
            assertThrows(IllegalArgumentException::class.java) {
                ApkUrlTemplate(template)
            }
        }
    }

    @Test
    fun `rejects a variable download host`() {
        val template = ApkUrlTemplate("https://{package_id}.example.org/{package_id}.apk")
        val otherApp = app.copy(packageName = "org.example.other")

        assertThrows(IllegalArgumentException::class.java) {
            template.expand(otherApp)
        }
    }
}
