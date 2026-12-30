package org.revoltecsolar.gplaystoreapk

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import com.aurora.gplayapi.PlayClient
import com.aurora.gplayapi.android.NativeDeviceProperties
import com.aurora.gplayapi.device.DeviceProfile
import com.aurora.gplayapi.device.DeviceRegistry
import com.aurora.gplayapi.engine.OkHttpEngine
import com.aurora.gplayapi.session.DefaultPlaySessions
import com.aurora.gplayapi.session.PlaySessions
import com.aurora.gplayapi.web.WebPlayClient
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.revoltecsolar.gplaystoreapk.ApkDownloadPlan.displayName
import org.revoltecsolar.gplaystoreapk.ApkDownloadPlan.toPlayApp

class AuroraPlayRepository(context: Context) {
    private val appContext = context.applicationContext
    private val apiClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()
    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()
    private val engine = OkHttpEngine(apiClient)
    private val locale: Locale by lazy {
        appContext.resources.configuration.locales.get(0)
    }
    private val device: DeviceProfile by lazy {
        DeviceRegistry.parse("native", NativeDeviceProperties.read(appContext))
    }
    private val sessions: PlaySessions by lazy {
        DefaultPlaySessions(
            engine = engine,
            device = device,
            locale = locale,
            additionalLocales = additionalLocales(),
            authenticated = null
        )
    }
    private val playClient: PlayClient by lazy {
        PlayClient(engine, sessions)
    }
    private val webClient: WebPlayClient by lazy {
        WebPlayClient(engine, locale)
    }

    suspend fun search(query: String): List<PlayApp> = withContext(Dispatchers.IO) {
        val bundle = webClient.search.results(query)
        bundle.clusters
            .flatMap { it.apps }
            .map { it.toPlayApp() }
            .distinctBy { it.packageName }
            .take(50)
    }

    suspend fun resolveDownload(packageName: String): PendingDownload =
        withContext(Dispatchers.IO) {
            val app = playClient.apps.details(packageName)
            val delivery = playClient.delivery.resolveDelivery(
                packageName = app.packageName,
                versionCode = app.versionCode,
                offerType = app.offerType,
                patchFormats = emptyList()
            )
            ApkDownloadPlan.create(app, delivery)
        }

    suspend fun download(
        pending: PendingDownload,
        onProgress: (DownloadProgress) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        val published = mutableListOf<Uri>()
        var completedBytes = 0L
        try {
            pending.files.forEachIndexed { index, file ->
                onProgress(
                    DownloadProgress(
                        fileName = file.name,
                        fileIndex = index + 1,
                        fileCount = pending.files.size,
                        bytesDownloaded = completedBytes,
                        totalBytes = pending.totalBytes
                    )
                )
                val temp = File.createTempFile("aurora-download-", ".apk", appContext.cacheDir)
                try {
                    transfer(file, pending.cookies, temp) { fileBytes ->
                        onProgress(
                            DownloadProgress(
                                fileName = file.name,
                                fileIndex = index + 1,
                                fileCount = pending.files.size,
                                bytesDownloaded = completedBytes + fileBytes,
                                totalBytes = pending.totalBytes
                            )
                        )
                    }
                    published += publish(pending, file, temp)
                    completedBytes += temp.length()
                } finally {
                    temp.delete()
                }
            }
            published.size
        } catch (error: Exception) {
            published.forEach { uri ->
                appContext.contentResolver.delete(uri, null, null)
            }
            throw error
        }
    }

    fun close() {
        listOf(apiClient, downloadClient).forEach { client ->
            client.dispatcher.executorService.shutdown()
            client.connectionPool.evictAll()
            client.cache?.close()
        }
    }

    private fun additionalLocales(): List<Locale> {
        val locales = appContext.resources.configuration.locales
        return (1 until locales.size()).map { locales.get(it) }
    }

    private suspend fun transfer(
        file: ApkDownloadFile,
        cookies: List<DownloadCookie>,
        destination: File,
        onBytes: (Long) -> Unit
    ) = suspendCancellableCoroutine<Unit> { continuation ->
        val cookieHeader = cookies.joinToString("; ") { "${it.name}=${it.value}" }
        val request = Request.Builder()
            .url(file.url)
            .cacheControl(CacheControl.Builder().noStore().build())
            .apply {
                if (cookieHeader.isNotEmpty()) {
                    header("Cookie", cookieHeader)
                }
            }
            .get()
            .build()
        val call = downloadClient.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        Dispatchers.IO.asExecutor().execute {
            continuation.resumeWith(runCatching {
                transferBlocking(call, file, destination, onBytes)
            })
        }
    }

    private fun transferBlocking(
        call: Call,
        file: ApkDownloadFile,
        destination: File,
        onBytes: (Long) -> Unit
    ) {
        val digest = MessageDigest.getInstance(ApkDownloadPlan.digestAlgorithm(file))
        var totalBytes = 0L
        call.execute().use { response ->
            if (!response.isSuccessful) {
                throw DownloadException("Download von ${file.name} fehlgeschlagen (HTTP ${response.code}).")
            }
            response.body.byteStream().use { input ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                        totalBytes += count
                        onBytes(totalBytes)
                    }
                }
            }
        }
        ApkDownloadPlan.verifyDownload(file, totalBytes, digest.digest().toHex())
    }

    private fun publish(
        pending: PendingDownload,
        file: ApkDownloadFile,
        temp: File
    ): Uri {
        val resolver = appContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName(pending, file))
            put(MediaStore.MediaColumns.MIME_TYPE, APK_MIME_TYPE)
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                "${Environment.DIRECTORY_DOWNLOADS}/ApkSourceBrowser/${pending.app.packageName}"
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values)
            ?: throw DownloadException("Der Download-Ordner ist nicht verfügbar.")
        try {
            val output = resolver.openOutputStream(uri, "w")
                ?: throw DownloadException("Die Zieldatei konnte nicht geöffnet werden.")
            output.use { stream ->
                temp.inputStream().use { input -> input.copyTo(stream) }
            }
            val updated = resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                null,
                null
            )
            if (updated != 1) {
                throw DownloadException("Die Datei konnte nicht fertiggestellt werden.")
            }
            return uri
        } catch (error: Exception) {
            resolver.delete(uri, null, null)
            if (error is DownloadException) throw error
            throw DownloadException("Die Datei konnte nicht im Download-Ordner gespeichert werden.")
        }
    }

    private fun ByteArray.toHex(): String {
        val digits = "0123456789abcdef"
        val result = CharArray(size * 2)
        forEachIndexed { index, byte ->
            val value = byte.toInt() and 0xff
            result[index * 2] = digits[value ushr 4]
            result[index * 2 + 1] = digits[value and 0x0f]
        }
        return String(result)
    }

    companion object {
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    }
}
