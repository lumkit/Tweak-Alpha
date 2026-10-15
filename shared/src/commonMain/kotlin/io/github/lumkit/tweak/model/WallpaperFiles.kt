package io.github.lumkit.tweak.model

internal expect suspend fun copyGalleryWallpaper(uri: String, now: Long): String

internal expect suspend fun copySystemWallpaper(now: Long): String

internal expect fun deletePrivateWallpaper(path: String)
