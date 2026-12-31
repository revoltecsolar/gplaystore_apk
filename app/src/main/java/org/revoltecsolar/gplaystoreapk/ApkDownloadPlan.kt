package org.revoltecsolar.gplaystoreapk

import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.AppFile
import com.aurora.gplayapi.model.Delivery
import com.aurora.gplayapi.model.Restriction
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object ApkDownloadPlan {
    private val cookieNameRegex = Regex("^[A-Za-z0-9_.-]+$")
    private val unsafeFilenameRegex = Regex("[^A-Za-z0-9._-]")

    fun create(app: App, delivery: Delivery): PendingDownload {
        if (!app.isFree) {
            throw DownloadException("Nur kostenlose Apps können anonym geladen werden.")
        }
        if (app.restriction != Restriction.AVAILABLE) {
            throw DownloadException("Die App ist für dieses Gerät oder diese Region nicht verfügbar.")
        }
        if (app.versionCode <= 0L || app.offerType <= 0) {
            throw DownloadException("Play hat keine aktuelle Version für die App geliefert.")
        }
        if (delivery.forwardLocked) {
            throw DownloadException("Forward-locked Apps werden nicht unterstützt.")
        }
        if (delivery.encryption != null) {
            throw DownloadException("Verschlüsselte Deliveries werden nicht unterstützt.")
        }
        val hasExternalDependencies =
            app.dependencies.dependentPackages.isNotEmpty() ||
                app.dependencies.dependentLibraries.isNotEmpty() ||
                app.dependencies.packages.isNotEmpty() ||
                app.dependencies.libraries.isNotEmpty() ||
                app.assetPacks.isNotEmpty()
        if (hasExternalDependencies) {
            throw DownloadException("Apps mit externen Bibliotheken oder Asset-Packs werden nicht unterstützt.")
        }
        if (delivery.files.any { it.type == AppFile.Type.OBB || it.type == AppFile.Type.PATCH }) {
            throw DownloadException("Apps mit zusätzlichen OBB-Dateien werden nicht unterstützt.")
        }

        val files = delivery.files.map { it.toDownloadFile() }
        if (files.none { !it.isSplit }) {
            throw DownloadException("Play hat keine Basis-APK geliefert.")
        }
        val cookies = delivery.downloadAuthCookies.map { cookie ->
            if (!cookieNameRegex.matches(cookie.name) || cookie.value.any { it == '\r' || it == '\n' }) {
                throw DownloadException("Play hat ein ungültiges Download-Cookie geliefert.")
            }
            DownloadCookie(cookie.name, cookie.value)
        }

        return PendingDownload(
            app = app.toPlayApp(),
            files = files,
            cookies = cookies,
            totalBytes = files.sumOf { it.size }
        )
    }

    fun digestAlgorithm(file: ApkDownloadFile): String =
        if (file.sha256.isNotBlank()) "SHA-256" else "SHA-1"

    fun verifyDownload(file: ApkDownloadFile, actualSize: Long, actualHash: String) {
        if (file.size > 0L && actualSize != file.size) {
            throw DownloadException("Größenprüfung für ${file.name} fehlgeschlagen.")
        }
        val expectedHash = if (file.sha256.isNotBlank()) file.sha256 else file.sha1
        if (!expectedHash.equals(actualHash, ignoreCase = true)) {
            throw DownloadException("Hash-Prüfung für ${file.name} fehlgeschlagen.")
        }
    }

    fun displayName(pending: PendingDownload, file: ApkDownloadFile): String {
        val rawName = if (file.isSplit) {
            "${pending.app.packageName}.${pending.app.versionCode}.${file.name}"
        } else {
            "${pending.app.packageName}.${pending.app.versionCode}.apk"
        }
        return rawName.replace(unsafeFilenameRegex, "_").takeLast(240)
    }

    fun App.toPlayApp(): PlayApp = PlayApp(
        packageName = packageName,
        name = displayName.ifBlank { packageName },
        developer = developerName.takeIf { it.isNotBlank() },
        iconUrl = iconArtwork.url.ifBlank { iconArtwork.urlAlt }.takeIf { it.isNotBlank() },
        playStoreUrl = shareUrl.ifBlank {
            "https://play.google.com/store/apps/details?id=$packageName"
        },
        versionCode = versionCode,
        versionName = versionName,
        isFree = isFree
    )

    private fun AppFile.toDownloadFile(): ApkDownloadFile {
        if (name.isBlank()) {
            throw DownloadException("Play hat einen Dateinamen ohne Bezeichnung geliefert.")
        }
        if (size < 0L) {
            throw DownloadException("Play hat eine ungültige Dateigröße für $name geliefert.")
        }
        if (sha256.isBlank() && sha1.isBlank()) {
            throw DownloadException("Play hat keinen Prüf-Hash für $name geliefert.")
        }
        val parsedUrl = url.toHttpUrlOrNull()
            ?: throw DownloadException("Play hat eine ungültige Download-URL für $name geliefert.")
        if (parsedUrl.scheme != "https" ||
            parsedUrl.username.isNotEmpty() ||
            parsedUrl.password.isNotEmpty()
        ) {
            throw DownloadException("Nur HTTPS-Download-URLs ohne Zugangsdaten sind erlaubt.")
        }
        return ApkDownloadFile(
            name = name,
            url = parsedUrl.toString(),
            size = size,
            sha256 = sha256,
            sha1 = sha1,
            isSplit = type == AppFile.Type.SPLIT
        )
    }
}
