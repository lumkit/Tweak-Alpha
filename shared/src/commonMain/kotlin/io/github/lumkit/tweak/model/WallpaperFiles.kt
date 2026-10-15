package io.github.lumkit.tweak.model

import androidx.compose.runtime.Composable

internal expect suspend fun copyGalleryWallpaper(uri: String, now: Long): String

internal expect suspend fun copySystemWallpaper(now: Long): String

internal expect suspend fun readWallpaperImageSize(uri: String): WallpaperImageSize

internal expect suspend fun cropWallpaper(
    uri: String,
    crop: WallpaperCropRect,
    now: Long,
): String

internal expect fun deletePrivateWallpaper(path: String)

internal expect fun hasFullGalleryAccess(): Boolean

internal expect suspend fun grantGalleryAccessPrivileged(): Boolean

@Composable
internal expect fun rememberOpenGallery(onPicked: (String) -> Unit): () -> Unit
