package io.github.lumkit.tweak.model

import kotlin.test.Test
import kotlin.test.assertEquals

class WallpaperCropTest {

    @Test
    fun frameUsesRemainingHeightUntilWidthRunsOut() {
        assertEquals(400f to 800f, wallpaperCropFrameSize(400f, 800f, 0.5f))
        assertEquals(400f to 400f, wallpaperCropFrameSize(400f, 800f, 1f))
    }

    @Test
    fun centeredCoverCropsTheMiddleOfAWiderImage() {
        val gesture = centerWallpaperCrop(50f, 100f, 200f, 100f)
        val crop = wallpaperVisibleCrop(50f, 100f, 200f, 100f, gesture)
        assertEquals(75f, crop.left, 0.01f)
        assertEquals(0f, crop.top, 0.01f)
        assertEquals(50f, crop.width, 0.01f)
        assertEquals(100f, crop.height, 0.01f)
    }

    @Test
    fun matchingAspectKeepsTheWholeImage() {
        val gesture = centerWallpaperCrop(50f, 100f, 100f, 200f)
        val crop = wallpaperVisibleCrop(50f, 100f, 100f, 200f, gesture)
        assertEquals(0f, crop.left, 0.01f)
        assertEquals(0f, crop.top, 0.01f)
        assertEquals(100f, crop.width, 0.01f)
        assertEquals(200f, crop.height, 0.01f)
    }

    @Test
    fun zoomInShrinksTheVisibleCrop() {
        val centered = centerWallpaperCrop(50f, 100f, 100f, 200f)
        val zoomed = moveWallpaperCrop(
            frameWidth = 50f,
            frameHeight = 100f,
            imageWidth = 100f,
            imageHeight = 200f,
            current = centered,
            centroidX = 25f,
            centroidY = 50f,
            panX = 0f,
            panY = 0f,
            zoomChange = 2f,
        )
        val crop = wallpaperVisibleCrop(50f, 100f, 100f, 200f, zoomed)
        assertEquals(2f, zoomed.zoom, 0.01f)
        assertEquals(50f, crop.width, 0.01f)
        assertEquals(100f, crop.height, 0.01f)
    }

    @Test
    fun rotate90MapsTheTopOfTheOrientedImageToTheLeftOfTheRawFile() {
        val raw = mapOrientedCropToRaw(
            rawWidth = 200,
            rawHeight = 100,
            orientation = 6,
            crop = WallpaperCropRect(left = 0f, top = 0f, width = 100f, height = 100f),
        )
        assertEquals(0, raw.left)
        assertEquals(0, raw.top)
        assertEquals(100, raw.width)
        assertEquals(100, raw.height)
    }
}
