package org.revoltecsolar.gplaystoreapk

import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.AppDependencies
import com.aurora.gplayapi.model.AppFile
import com.aurora.gplayapi.model.Artwork
import com.aurora.gplayapi.model.Delivery
import com.aurora.gplayapi.model.DeliveryEncryption
import com.aurora.gplayapi.model.DownloadCookie as PlayDownloadCookie
import com.aurora.gplayapi.model.Restriction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkDownloadPlanTest {
    private val app = App(
        packageName = "com.example.app",
        displayName = "Example App",
        developerName = "Example Dev",
        iconArtwork = Artwork(url = "https://play-lh.googleusercontent.com/icon.png"),
        isFree = true,
        offerType = 1,
        versionCode = 42L,
        versionName = "4.2",
        restriction = Restriction.AVAILABLE
    )
    private val baseFile = AppFile(
        name = "base.apk",
        url = "https://play.googleapis.com/delivery/base",
        size = 1_000L,
        sha256 = "ab".repeat(32),
        type = AppFile.Type.BASE
    )
    private val splitFile = AppFile(
        name = "config.en.apk",
        url = "https://play.googleapis.com/delivery/split",
        size = 500L,
        sha1 = "cd".repeat(20),
        type = AppFile.Type.SPLIT
    )
    private val delivery = Delivery(
        files = listOf(baseFile, splitFile),
        downloadAuthCookies = listOf(PlayDownloadCookie(name = "MarketDA", value = "dummy"))
    )

    @Test
    fun `creates plan for base and split apks`() {
        val pending = ApkDownloadPlan.create(app, delivery)

        assertEquals(2, pending.files.size)
        assertEquals(1_500L, pending.totalBytes)
        assertEquals("4.2", pending.app.versionName)
        assertEquals(42L, pending.app.versionCode)
        assertEquals(
            "https://play.google.com/store/apps/details?id=com.example.app",
            pending.app.playStoreUrl
        )
        assertEquals(1, pending.cookies.size)
        assertEquals("SHA-256", ApkDownloadPlan.digestAlgorithm(pending.files[0]))
        assertEquals("SHA-1", ApkDownloadPlan.digestAlgorithm(pending.files[1]))
    }

    @Test
    fun `rejects paid encrypted and forward locked deliveries`() {
        assertThrows(DownloadException::class.java) {
            ApkDownloadPlan.create(app.copy(isFree = false), delivery)
        }
        assertThrows(DownloadException::class.java) {
            ApkDownloadPlan.create(app, delivery.copy(encryption = DeliveryEncryption()))
        }
        assertThrows(DownloadException::class.java) {
            ApkDownloadPlan.create(app, delivery.copy(forwardLocked = true))
        }
    }

    @Test
    fun `rejects external dependencies and expansion files`() {
        val dependentApp = app.copy(
            dependencies = AppDependencies(dependentPackages = listOf("com.example.library"))
        )
        assertThrows(DownloadException::class.java) {
            ApkDownloadPlan.create(dependentApp, delivery)
        }
        val obb = baseFile.copy(name = "main.obb", type = AppFile.Type.OBB)
        assertThrows(DownloadException::class.java) {
            ApkDownloadPlan.create(app, delivery.copy(files = listOf(obb)))
        }
    }

    @Test
    fun `rejects missing hashes and insecure urls`() {
        assertThrows(DownloadException::class.java) {
            ApkDownloadPlan.create(
                app,
                delivery.copy(files = listOf(baseFile.copy(sha256 = "", sha1 = "")))
            )
        }
        assertThrows(DownloadException::class.java) {
            ApkDownloadPlan.create(
                app,
                delivery.copy(files = listOf(baseFile.copy(url = "http://example.com/base.apk")))
            )
        }
    }

    @Test
    fun `verifies size and hash before publishing`() {
        val file = ApkDownloadPlan.create(app, delivery).files.first()

        ApkDownloadPlan.verifyDownload(file, 1_000L, "AB".repeat(32))
        assertThrows(DownloadException::class.java) {
            ApkDownloadPlan.verifyDownload(file, 999L, "ab".repeat(32))
        }
        assertThrows(DownloadException::class.java) {
            ApkDownloadPlan.verifyDownload(file, 1_000L, "00".repeat(32))
        }
    }

    @Test
    fun `sanitizes filenames and rejects invalid cookies`() {
        val pending = ApkDownloadPlan.create(app, delivery)
        val split = pending.files[1].copy(name = "config en/ärm.apk")
        val displayName = ApkDownloadPlan.displayName(pending, split)

        assertTrue(displayName.endsWith(".apk"))
        assertFalse(displayName.contains("/"))
        assertThrows(DownloadException::class.java) {
            ApkDownloadPlan.create(
                app,
                delivery.copy(
                    downloadAuthCookies = listOf(PlayDownloadCookie(name = "Bad Cookie", value = "x"))
                )
            )
        }
        assertThrows(DownloadException::class.java) {
            ApkDownloadPlan.create(
                app,
                delivery.copy(
                    downloadAuthCookies = listOf(
                        PlayDownloadCookie(name = "MarketDA", value = "x\r\nInjected: yes")
                    )
                )
            )
        }
    }
}
