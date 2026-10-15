package io.github.lumkit.tweak.model

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

internal data class WallpaperImageSize(
    val width: Int,
    val height: Int,
)

internal data class WallpaperCropGesture(
    val offsetX: Float,
    val offsetY: Float,
    val zoom: Float,
)

internal data class WallpaperCropRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

internal data class WallpaperRawCrop(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
)

internal const val WALLPAPER_CROP_MAX_ZOOM = 8f

internal fun wallpaperCropFrameSize(
    availableWidth: Float,
    availableHeight: Float,
    aspectWidthOverHeight: Float,
): Pair<Float, Float> {
    if (availableWidth <= 0f || availableHeight <= 0f || aspectWidthOverHeight <= 0f) {
        return 0f to 0f
    }
    var height = availableHeight
    var width = height * aspectWidthOverHeight
    if (width > availableWidth) {
        width = availableWidth
        height = width / aspectWidthOverHeight
    }
    return width to height
}

internal fun wallpaperCoverScale(
    frameWidth: Float,
    frameHeight: Float,
    imageWidth: Float,
    imageHeight: Float,
): Float {
    if (frameWidth <= 0f || frameHeight <= 0f || imageWidth <= 0f || imageHeight <= 0f) return 1f
    return max(frameWidth / imageWidth, frameHeight / imageHeight)
}

internal fun centerWallpaperCrop(
    frameWidth: Float,
    frameHeight: Float,
    imageWidth: Float,
    imageHeight: Float,
): WallpaperCropGesture {
    val scale = wallpaperCoverScale(frameWidth, frameHeight, imageWidth, imageHeight)
    return WallpaperCropGesture(
        offsetX = (frameWidth - imageWidth * scale) / 2f,
        offsetY = (frameHeight - imageHeight * scale) / 2f,
        zoom = 1f,
    )
}

internal fun moveWallpaperCrop(
    frameWidth: Float,
    frameHeight: Float,
    imageWidth: Float,
    imageHeight: Float,
    current: WallpaperCropGesture,
    centroidX: Float,
    centroidY: Float,
    panX: Float,
    panY: Float,
    zoomChange: Float,
): WallpaperCropGesture {
    val newZoom = (current.zoom * zoomChange).coerceIn(1f, WALLPAPER_CROP_MAX_ZOOM)
    val applied = if (current.zoom == 0f) 1f else newZoom / current.zoom
    val (offsetX, offsetY) = constrainWallpaperOffset(
        frameWidth = frameWidth,
        frameHeight = frameHeight,
        imageWidth = imageWidth,
        imageHeight = imageHeight,
        offsetX = centroidX - (centroidX - current.offsetX) * applied + panX,
        offsetY = centroidY - (centroidY - current.offsetY) * applied + panY,
        zoom = newZoom,
    )
    return WallpaperCropGesture(offsetX, offsetY, newZoom)
}

internal fun constrainWallpaperOffset(
    frameWidth: Float,
    frameHeight: Float,
    imageWidth: Float,
    imageHeight: Float,
    offsetX: Float,
    offsetY: Float,
    zoom: Float,
): Pair<Float, Float> {
    val scale = wallpaperCoverScale(frameWidth, frameHeight, imageWidth, imageHeight) *
        zoom.coerceAtLeast(1f)
    val displayWidth = imageWidth * scale
    val displayHeight = imageHeight * scale
    val minX = frameWidth - displayWidth
    val minY = frameHeight - displayHeight
    val x = if (minX <= 0f) offsetX.coerceIn(minX, 0f) else minX / 2f
    val y = if (minY <= 0f) offsetY.coerceIn(minY, 0f) else minY / 2f
    return x to y
}

internal fun wallpaperVisibleCrop(
    frameWidth: Float,
    frameHeight: Float,
    imageWidth: Float,
    imageHeight: Float,
    gesture: WallpaperCropGesture,
): WallpaperCropRect {
    val scale = wallpaperCoverScale(frameWidth, frameHeight, imageWidth, imageHeight) *
        gesture.zoom.coerceAtLeast(1f)
    val width = (frameWidth / scale).coerceAtMost(imageWidth).coerceAtLeast(1f)
    val height = (frameHeight / scale).coerceAtMost(imageHeight).coerceAtLeast(1f)
    val left = (-gesture.offsetX / scale).coerceIn(0f, (imageWidth - width).coerceAtLeast(0f))
    val top = (-gesture.offsetY / scale).coerceIn(0f, (imageHeight - height).coerceAtLeast(0f))
    return WallpaperCropRect(left, top, width, height)
}

internal fun wallpaperOrientedSize(
    rawWidth: Int,
    rawHeight: Int,
    orientation: Int,
): Pair<Int, Int> {
    return if (orientation == 5 || orientation == 6 || orientation == 7 || orientation == 8) {
        rawHeight to rawWidth
    } else {
        rawWidth to rawHeight
    }
}

internal fun mapOrientedCropToRaw(
    rawWidth: Int,
    rawHeight: Int,
    orientation: Int,
    crop: WallpaperCropRect,
): WallpaperRawCrop {
    val right = crop.left + crop.width
    val bottom = crop.top + crop.height
    val (rawLeft, rawTop, rawRight, rawBottom) = when (orientation) {
        2 -> Quad(rawWidth - right, crop.top, rawWidth - crop.left, bottom)
        3 -> Quad(rawWidth - right, rawHeight - bottom, rawWidth - crop.left, rawHeight - crop.top)
        4 -> Quad(crop.left, rawHeight - bottom, right, rawHeight - crop.top)
        5 -> Quad(crop.top, crop.left, bottom, right)
        6 -> Quad(crop.top, rawHeight - right, bottom, rawHeight - crop.left)
        7 -> Quad(rawWidth - bottom, rawHeight - right, rawWidth - crop.top, rawHeight - crop.left)
        8 -> Quad(rawWidth - bottom, crop.left, rawWidth - crop.top, right)
        else -> Quad(crop.left, crop.top, right, bottom)
    }
    val leftEdge = min(rawLeft, rawRight)
    val topEdge = min(rawTop, rawBottom)
    val rightEdge = max(rawLeft, rawRight)
    val bottomEdge = max(rawTop, rawBottom)
    val left = floor(leftEdge).toInt().coerceIn(0, (rawWidth - 1).coerceAtLeast(0))
    val top = floor(topEdge).toInt().coerceIn(0, (rawHeight - 1).coerceAtLeast(0))
    val rightBound = ceil(rightEdge).toInt().coerceIn(left + 1, rawWidth.coerceAtLeast(left + 1))
    val bottomBound = ceil(bottomEdge).toInt().coerceIn(top + 1, rawHeight.coerceAtLeast(top + 1))
    return WallpaperRawCrop(
        left = left,
        top = top,
        width = rightBound - left,
        height = bottomBound - top,
    )
}

private data class Quad(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)
