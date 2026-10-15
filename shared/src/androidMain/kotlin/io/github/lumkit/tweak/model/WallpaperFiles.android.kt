package io.github.lumkit.tweak.model

import android.app.WallpaperManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.webkit.MimeTypeMap
import io.github.lumkit.tweak.application
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

private const val WALLPAPER_DIR = "wallpapers"

private fun wallpaperDirectory(): File {
    return File(application.filesDir, WALLPAPER_DIR).apply { mkdirs() }
}

internal actual suspend fun copyGalleryWallpaper(uri: String, now: Long): String {
    return withContext(Dispatchers.IO) {
        val parsed = Uri.parse(uri)
        val resolver = application.contentResolver
        val extension = resolver.getType(parsed)
            ?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
            ?.takeIf { it.isNotBlank() }
            ?: "jpg"
        val destination = File(wallpaperDirectory(), "$now.$extension")
        resolver.openInputStream(parsed)?.use { input ->
            FileOutputStream(destination).use { output -> input.copyTo(output) }
        } ?: error("unreadable wallpaper")
        if (destination.length() <= 0L) {
            destination.delete()
            error("empty wallpaper")
        }
        destination.absolutePath
    }
}

internal actual suspend fun copySystemWallpaper(now: Long): String {
    return withContext(Dispatchers.IO) {
        val manager = WallpaperManager.getInstance(application)
        val descriptor = runCatching {
            manager.getWallpaperFile(WallpaperManager.FLAG_SYSTEM)
        }.getOrNull()
        if (descriptor != null) {
            descriptor.use { parcel ->
                FileInputStream(parcel.fileDescriptor).use { input ->
                    val header = ByteArray(16)
                    val read = input.read(header)
                    val extension = imageExtension(header, read)
                    val destination = File(wallpaperDirectory(), "$now.$extension")
                    FileOutputStream(destination).use { output ->
                        if (read > 0) output.write(header, 0, read)
                        input.copyTo(output)
                    }
                    if (destination.length() <= 0L) {
                        destination.delete()
                        error("empty system wallpaper")
                    }
                    destination.absolutePath
                }
            }
        } else {
            val drawable = manager.drawable ?: error("missing system wallpaper")
            val bitmap = if (drawable is BitmapDrawable) {
                drawable.bitmap
            } else {
                val width = drawable.intrinsicWidth.coerceAtLeast(1)
                val height = drawable.intrinsicHeight.coerceAtLeast(1)
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { created ->
                    val canvas = Canvas(created)
                    drawable.setBounds(0, 0, canvas.width, canvas.height)
                    drawable.draw(canvas)
                }
            }
            val destination = File(wallpaperDirectory(), "$now.jpg")
            FileOutputStream(destination).use { output ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)
            }
            if (drawable !is BitmapDrawable) bitmap.recycle()
            if (destination.length() <= 0L) {
                destination.delete()
                error("empty system wallpaper")
            }
            destination.absolutePath
        }
    }
}

internal actual fun deletePrivateWallpaper(path: String) {
    val directory = wallpaperDirectory().canonicalFile
    val file = File(path).canonicalFile
    if (file.isFile && file.path.startsWith(directory.path + File.separator)) {
        file.delete()
    }
}

private fun imageExtension(header: ByteArray, read: Int): String {
    if (read >= 4 &&
        header[0] == 0x89.toByte() &&
        header[1] == 0x50.toByte() &&
        header[2] == 0x4E.toByte() &&
        header[3] == 0x47.toByte()
    ) {
        return "png"
    }
    if (read >= 3 && header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte()) {
        return "jpg"
    }
    if (read >= 12 &&
        header[0] == 'R'.code.toByte() &&
        header[1] == 'I'.code.toByte() &&
        header[2] == 'F'.code.toByte() &&
        header[3] == 'F'.code.toByte()
    ) {
        return "webp"
    }
    return "jpg"
}
