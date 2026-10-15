package io.github.lumkit.tweak.model

import kotlin.math.abs
import kotlin.math.roundToInt

data class WallpaperEdit(
    val path: String?,
    val alpha: Float,
    val blur: Float,
    val dim: Float,
    val enabled: Boolean = true,
)

internal fun wallpaperEditDirty(saved: WallpaperEdit, draft: WallpaperEdit): Boolean {
    if (saved.enabled != draft.enabled) return true
    if (saved.path != draft.path) return true
    if (!sameAppearance(saved.alpha, draft.alpha)) return true
    if (!sameAppearance(saved.blur, draft.blur)) return true
    if (!sameAppearance(saved.dim, draft.dim)) return true
    return false
}

internal fun wallpaperDraftFileToDelete(
    savedPath: String?,
    draftPath: String?,
    historyPaths: Set<String>,
): String? {
    if (draftPath.isNullOrBlank() || draftPath == savedPath) return null
    if (draftPath in historyPaths) return null
    return draftPath
}

internal fun wallpaperBlurRadius(fraction: Float, minSide: Int): Int {
    if (minSide <= 0) return 0
    val amount = coerceWallpaperBlur(fraction)
    if (amount <= 0f) return 0
    val maxRadius = (minSide * 0.08f).toInt().coerceIn(8, 64)
    return (amount * maxRadius).roundToInt().coerceAtLeast(1)
}

internal fun quantizeWallpaperBlur(fraction: Float): Float {
    return (coerceWallpaperBlur(fraction) * 100).roundToInt() / 100f
}

internal fun boxBlurArgb(
    pixels: IntArray,
    width: Int,
    height: Int,
    radius: Int,
    passes: Int = 3,
): IntArray {
    if (radius <= 0 || width <= 0 || height <= 0 || pixels.size < width * height) return pixels
    val current = pixels.copyOf()
    val other = IntArray(width * height)
    repeat(passes.coerceAtLeast(1)) {
        blurHorizontal(current, other, width, height, radius)
        blurVertical(other, current, width, height, radius)
    }
    return current
}

private fun sameAppearance(saved: Float, draft: Float): Boolean = abs(saved - draft) < 0.001f

private fun blurHorizontal(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int) {
    val window = radius * 2 + 1
    for (y in 0 until height) {
        val row = y * width
        var alpha = 0
        var red = 0
        var green = 0
        var blue = 0
        for (offset in -radius..radius) {
            val color = src[row + offset.coerceIn(0, width - 1)]
            alpha += color ushr 24
            red += (color ushr 16) and 0xFF
            green += (color ushr 8) and 0xFF
            blue += color and 0xFF
        }
        for (x in 0 until width) {
            dst[row + x] = argb(alpha / window, red / window, green / window, blue / window)
            val outgoing = src[row + (x - radius).coerceIn(0, width - 1)]
            val incoming = src[row + (x + radius + 1).coerceIn(0, width - 1)]
            alpha += (incoming ushr 24) - (outgoing ushr 24)
            red += ((incoming ushr 16) and 0xFF) - ((outgoing ushr 16) and 0xFF)
            green += ((incoming ushr 8) and 0xFF) - ((outgoing ushr 8) and 0xFF)
            blue += (incoming and 0xFF) - (outgoing and 0xFF)
        }
    }
}

private fun blurVertical(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int) {
    val window = radius * 2 + 1
    for (x in 0 until width) {
        var alpha = 0
        var red = 0
        var green = 0
        var blue = 0
        for (offset in -radius..radius) {
            val color = src[offset.coerceIn(0, height - 1) * width + x]
            alpha += color ushr 24
            red += (color ushr 16) and 0xFF
            green += (color ushr 8) and 0xFF
            blue += color and 0xFF
        }
        for (y in 0 until height) {
            dst[y * width + x] = argb(alpha / window, red / window, green / window, blue / window)
            val outgoing = src[(y - radius).coerceIn(0, height - 1) * width + x]
            val incoming = src[(y + radius + 1).coerceIn(0, height - 1) * width + x]
            alpha += (incoming ushr 24) - (outgoing ushr 24)
            red += ((incoming ushr 16) and 0xFF) - ((outgoing ushr 16) and 0xFF)
            green += ((incoming ushr 8) and 0xFF) - ((outgoing ushr 8) and 0xFF)
            blue += (incoming and 0xFF) - (outgoing and 0xFF)
        }
    }
}

private fun argb(alpha: Int, red: Int, green: Int, blue: Int): Int {
    return (alpha shl 24) or (red shl 16) or (green shl 8) or blue
}
