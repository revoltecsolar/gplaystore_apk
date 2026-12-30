package org.revoltecsolar.gplaystoreapk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayStoreParserTest {
    @Test
    fun `parses deduplicates and filters play store results`() {
        val html = """
            <html><body>
                <a href="/store/apps/details?id=com.example.one&amp;hl=de">
                    <img src="https://play-lh.googleusercontent.com/icon.png">
                    <span>Example   One</span>
                    <div class="Vbfug">Example Dev</div>
                </a>
                <a href="/store/apps/details?id=com.example.one">
                    <h3>Duplicate</h3>
                </a>
                <a href="./apps/details?id=org.example.two&amp;hl=en">
                    <span data-app-name="Second App"></span>
                    <span data-developer="Second Dev"></span>
                </a>
                <a href="https://example.com/store/apps/details?id=bad.example">
                    <h3>External</h3>
                </a>
                <a href="/store/apps/details?id=invalid">
                    <h3>Invalid package</h3>
                </a>
                <a href="/store/apps/details?id=missing.name"></a>
            </body></html>
        """.trimIndent()

        val results = PlayStoreParser.parseSearchResults(html)

        assertEquals(2, results.size)
        val first = results[0]
        assertEquals("com.example.one", first.packageName)
        assertEquals("Example One", first.name)
        assertEquals("Example Dev", first.developer)
        assertEquals("https://play-lh.googleusercontent.com/icon.png", first.iconUrl)
        assertEquals(
            "https://play.google.com/store/apps/details?id=com.example.one",
            first.playStoreUrl
        )

        val second = results[1]
        assertEquals("org.example.two", second.packageName)
        assertEquals("Second App", second.name)
        assertEquals("Second Dev", second.developer)
        assertNull(second.iconUrl)
        assertEquals(
            "https://play.google.com/store/apps/details?id=org.example.two",
            second.playStoreUrl
        )
    }

    @Test
    fun `reads current cards and ignores screenshot thumbnails`() {
        val html = """
            <html><body>
                <div>
                    <a href="/store/apps/details?id=org.thoughtcrime.securesms"
                       aria-label="Signal – Sicherer Messenger"></a>
                    <div>
                        <img src="https://play-lh.googleusercontent.com/signal-icon=s64"
                             itemprop="image" alt="Bild für Symbol">
                        <div class="vWM94c">Signal – Sicherer Messenger</div>
                        <div class="LbQbAe">Signal Foundation</div>
                    </div>
                </div>
                <a href="/store/apps/details?id=org.thoughtcrime.securesms">
                    <img src="https://i.ytimg.com/vi/example/hqdefault.jpg" alt="Screenshot">
                    <span>Duplicate</span>
                </a>
                <a href="/store/apps/details?id=network.loki.messenger">
                    <img src="https://i.ytimg.com/vi/example/hqdefault.jpg" alt="Screenshot">
                    <span>Session</span>
                    <img src="https://play-lh.googleusercontent.com/session-icon=s64"
                         itemprop="image" alt="Bild für Symbol">
                </a>
            </body></html>
        """.trimIndent()

        val results = PlayStoreParser.parseSearchResults(html)

        assertEquals(2, results.size)
        assertEquals("org.thoughtcrime.securesms", results[0].packageName)
        assertEquals("Signal – Sicherer Messenger", results[0].name)
        assertEquals("Signal Foundation", results[0].developer)
        assertEquals("https://play-lh.googleusercontent.com/signal-icon=s64", results[0].iconUrl)
        assertEquals("Session", results[1].name)
        assertEquals("https://play-lh.googleusercontent.com/session-icon=s64", results[1].iconUrl)
    }

    @Test
    fun `returns empty list for empty html`() {
        assertTrue(PlayStoreParser.parseSearchResults("").isEmpty())
    }
}
