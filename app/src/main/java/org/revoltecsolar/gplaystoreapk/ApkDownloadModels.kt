package org.revoltecsolar.gplaystoreapk

data class ApkDownloadFile(
    val name: String,
    val url: String,
    val size: Long,
    val sha256: String,
    val sha1: String,
    val isSplit: Boolean
)

data class DownloadCookie(
    val name: String,
    val value: String
)

data class PendingDownload(
    val app: PlayApp,
    val files: List<ApkDownloadFile>,
    val cookies: List<DownloadCookie>,
    val totalBytes: Long
)

data class DownloadProgress(
    val fileName: String,
    val fileIndex: Int,
    val fileCount: Int,
    val bytesDownloaded: Long,
    val totalBytes: Long
) {
    val fraction: Float
        get() = if (totalBytes <= 0L) {
            0f
        } else {
            (bytesDownloaded.toDouble() / totalBytes.toDouble())
                .coerceIn(0.0, 1.0)
                .toFloat()
        }

    val percent: Int
        get() = (fraction * 100).toInt()
}

class DownloadException(message: String) : Exception(message)
