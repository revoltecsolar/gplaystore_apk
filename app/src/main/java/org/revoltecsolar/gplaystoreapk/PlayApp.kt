package org.revoltecsolar.gplaystoreapk

data class PlayApp(
    val packageName: String,
    val name: String,
    val developer: String?,
    val iconUrl: String?,
    val playStoreUrl: String,
    val versionCode: Long = 0L,
    val versionName: String = "",
    val isFree: Boolean = true
)
