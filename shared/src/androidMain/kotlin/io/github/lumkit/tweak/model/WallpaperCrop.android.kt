package io.github.lumkit.tweak.model

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Matrix
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import io.github.lumkit.tweak.application
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

internal actual suspend fun readWallpaperImageSize(uri: String): WallpaperImageSize {
    return withContext(Dispatchers.IO) {
        val (rawWidth, rawHeight) = decodeBounds(uri)
        val (width, height) = wallpaperOrientedSize(rawWidth, rawHeight, readOrientation(uri))
        if (width <= 0 || height <= 0) error("unreadable wallpaper")
        WallpaperImageSize(width, height)
    }
}

internal actual suspend fun cropWallpaper(
    uri: String,
    crop: WallpaperCropRect,
    now: Long,
): String {
    return withContext(Dispatchers.IO) {
        val (rawWidth, rawHeight) = decodeBounds(uri)
        val orientation = readOrientation(uri)
        val raw = mapOrientedCropToRaw(rawWidth, rawHeight, orientation, crop)
        val decoded = decodeCrop(uri, raw)
        val upright = applyOrientation(decoded, orientation)
        try {
            writePng(upright, now)
        } finally {
            upright.recycle()
        }
    }
}

private fun decodeBounds(uri: String): Pair<Int, Int> {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    openStream(uri).use { input ->
        BitmapFactory.decodeStream(input, null, options)
    }
    if (options.outWidth <= 0 || options.outHeight <= 0) error("unreadable wallpaper")
    return options.outWidth to options.outHeight
}

private fun readOrientation(uri: String): Int {
    val file = File(uri)
    if (file.isFile) {
        return runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    }
    return runCatching {
        openStream(uri).use { input ->
            ExifInterface(input).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
}

private fun decodeCrop(uri: String, raw: WallpaperRawCrop): Bitmap {
    val options = BitmapFactory.Options().apply {
        inPreferredConfig = Bitmap.Config.ARGB_8888
        inScaled = false
        inDither = false
    }
    val region = runCatching {
        openStream(uri).use { input ->
            val decoder = newRegionDecoder(input) ?: return@use null
            try {
                decoder.decodeRegion(
                    Rect(raw.left, raw.top, raw.left + raw.width, raw.top + raw.height),
                    options,
                )
            } finally {
                decoder.recycle()
            }
        }
    }.getOrNull()
    if (region != null) return region
    val full = openStream(uri).use { input ->
        BitmapFactory.decodeStream(input, null, options)
    } ?: error("unreadable wallpaper")
    val left = raw.left.coerceIn(0, (full.width - 1).coerceAtLeast(0))
    val top = raw.top.coerceIn(0, (full.height - 1).coerceAtLeast(0))
    val width = raw.width.coerceAtMost(full.width - left).coerceAtLeast(1)
    val height = raw.height.coerceAtMost(full.height - top).coerceAtLeast(1)
    val cropped = Bitmap.createBitmap(full, left, top, width, height)
    if (cropped !== full) full.recycle()
    return cropped
}

private fun newRegionDecoder(input: InputStream): BitmapRegionDecoder? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        BitmapRegionDecoder.newInstance(input)
    } else {
        @Suppress("DEPRECATION")
        BitmapRegionDecoder.newInstance(input, false)
    }
}

private fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    val width = bitmap.width.toFloat()
    val height = bitmap.height.toFloat()
    when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> {
            matrix.setScale(-1f, 1f)
            matrix.postTranslate(width, 0f)
        }
        ExifInterface.ORIENTATION_ROTATE_180 -> {
            matrix.setRotate(180f)
            matrix.postTranslate(width, height)
        }
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
            matrix.setScale(1f, -1f)
            matrix.postTranslate(0f, height)
        }
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.setRotate(90f)
            matrix.postTranslate(height, 0f)
            matrix.postScale(-1f, 1f)
            matrix.postTranslate(height, 0f)
        }
        ExifInterface.ORIENTATION_ROTATE_90 -> {
            matrix.setRotate(90f)
            matrix.postTranslate(height, 0f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.setRotate(270f)
            matrix.postTranslate(0f, width)
            matrix.postScale(-1f, 1f)
            matrix.postTranslate(height, 0f)
        }
        ExifInterface.ORIENTATION_ROTATE_270 -> {
            matrix.setRotate(270f)
            matrix.postTranslate(0f, width)
        }
        else -> return bitmap
    }
    val oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, false)
    if (oriented !== bitmap) bitmap.recycle()
    return oriented
}

private fun writePng(bitmap: Bitmap, now: Long): String {
    val destination = File(wallpaperCropDirectory(), "$now.png")
    FileOutputStream(destination).use { output ->
        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
            destination.delete()
            error("empty wallpaper")
        }
    }
    if (destination.length() <= 0L) {
        destination.delete()
        error("empty wallpaper")
    }
    return destination.absolutePath
}

private fun wallpaperCropDirectory(): File {
    return File(application.filesDir, "wallpapers").apply { mkdirs() }
}

private fun openStream(uri: String): InputStream {
    val parsed = Uri.parse(uri)
    if (parsed.scheme == "content" || parsed.scheme == "file") {
        application.contentResolver.openInputStream(parsed)?.let { return it }
    }
    val file = File(uri)
    if (file.isFile) return file.inputStream()
    error("unreadable wallpaper")
}
