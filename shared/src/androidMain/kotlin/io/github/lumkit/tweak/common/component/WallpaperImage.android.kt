package io.github.lumkit.tweak.common.component

import android.graphics.Bitmap as AndroidBitmap
import coil3.Bitmap
import coil3.PlatformContext
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.transformations
import coil3.size.Size
import coil3.transform.Transformation
import io.github.lumkit.tweak.model.boxBlurArgb
import io.github.lumkit.tweak.model.quantizeWallpaperBlur
import io.github.lumkit.tweak.model.wallpaperBlurRadius

internal actual fun wallpaperImageModel(
    context: PlatformContext,
    path: String,
    blur: Float,
): Any {
    val fraction = quantizeWallpaperBlur(blur)
    val request = ImageRequest.Builder(context)
        .data(path)
        .allowHardware(false)
    if (fraction > 0f) {
        request.transformations(WallpaperBlurTransformation(fraction))
    }
    return request.build()
}

private class WallpaperBlurTransformation(
    private val fraction: Float,
) : Transformation() {

    override val cacheKey: String = "wallpaper-blur-${(fraction * 100).toInt()}"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val radius = wallpaperBlurRadius(fraction, minOf(input.width, input.height))
        if (radius <= 0) return input
        val bitmap = input.copy(AndroidBitmap.Config.ARGB_8888, true) ?: return input
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val blurred = boxBlurArgb(pixels, bitmap.width, bitmap.height, radius)
        bitmap.setPixels(blurred, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return bitmap
    }
}
