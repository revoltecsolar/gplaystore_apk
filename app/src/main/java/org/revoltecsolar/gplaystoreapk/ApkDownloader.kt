package org.revoltecsolar.gplaystoreapk

import android.app.DownloadManager
import android.content.Context
import android.os.Environment
import androidx.core.net.toUri

class ApkDownloader(context: Context) {
    private val appContext = context.applicationContext

    fun enqueue(app: PlayApp, url: String): Long {
        val fileName = app.packageName.replace(Regex("[^A-Za-z0-9_.-]"), "_") + ".apk"
        val request = DownloadManager.Request(url.toUri())
            .setTitle(app.name)
            .setDescription(app.packageName)
            .setMimeType(APK_MIME_TYPE)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
        val manager = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        return manager.enqueue(request)
    }

    companion object {
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    }
}
