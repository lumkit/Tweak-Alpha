package io.github.lumkit.tweak.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WallpaperSettingsTest {

    @Test
    fun appearanceValuesStayInsideTheSliderRange() {
        assertEquals(0f, coerceWallpaperAlpha(-1f))
        assertEquals(1f, coerceWallpaperAlpha(2f))
        assertEquals(0f, coerceWallpaperBlur(-4f))
        assertEquals(WALLPAPER_BLUR_MAX, coerceWallpaperBlur(100f))
        assertEquals(1f, WALLPAPER_BLUR_DEFAULT)
        assertEquals(0f, coerceWallpaperDim(-1f))
        assertEquals(1f, coerceWallpaperDim(3f))
    }

    @Test
    fun darkModeAddsTwentyPercentDimOnTopOfTheSlider() {
        assertEquals(0f, wallpaperDisplayedDim(0f, dark = false))
        assertEquals(0.4f, wallpaperDisplayedDim(0.4f, dark = false))
        assertEquals(0.2f, wallpaperDisplayedDim(0f, dark = true))
        assertEquals(0.6f, wallpaperDisplayedDim(0.5f, dark = true), 0.001f)
        assertEquals(1f, wallpaperDisplayedDim(1f, dark = true))
    }

    @Test
    fun historyIsNewestFirstAndDropsDuplicates() {
        val history = sortedWallpaperHistory(
            listOf(
                WallpaperHistoryEntry("/a", 1),
                WallpaperHistoryEntry("/b", 3),
                WallpaperHistoryEntry("/a", 2),
                WallpaperHistoryEntry(" ", 9),
            )
        )

        assertEquals(listOf("/b", "/a"), history.map { it.path })
        assertEquals(2L, history.first { it.path == "/a" }.addedAt)
    }

    @Test
    fun selectingAWallpaperMovesItToTheFrontAndEvictsTheOldest() {
        val existing = (1..WALLPAPER_HISTORY_LIMIT).map { index ->
            WallpaperHistoryEntry("/old-$index", index.toLong())
        }
        val applied = applyWallpaperSelection(existing, "/new", addedAt = 100)

        assertEquals("/new", applied.path)
        assertEquals("/new", applied.history.first().path)
        assertEquals(WALLPAPER_HISTORY_LIMIT, applied.history.size)
        assertEquals(listOf("/old-1"), applied.removedPaths)
    }

    @Test
    fun historyRoundTripsThroughStorage() {
        val history = listOf(
            WallpaperHistoryEntry("/wallpapers/2.jpg", 20),
            WallpaperHistoryEntry("/wallpapers/1.jpg", 10),
        )

        assertEquals(history, decodeWallpaperHistory(encodeWallpaperHistory(history)))
        assertTrue(decodeWallpaperHistory("not-json").isEmpty())
        assertTrue(decodeWallpaperHistory(null).isEmpty())
    }

    @Test
    fun fullBlurUsesTheStrongestRadiusAndZeroStaysSharp() {
        assertEquals(0, wallpaperBlurRadius(0f, 1080))
        assertEquals(64, wallpaperBlurRadius(1f, 1080))
        assertEquals(32, wallpaperBlurRadius(0.5f, 1080))
        assertEquals(0.5f, normalizeStoredWallpaperBlur(12f))
    }

    @Test
    fun blurSpreadsABrightPixelAcrossItsNeighbors() {
        val blurred = boxBlurArgb(
            pixels = intArrayOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFF000000.toInt()),
            width = 3,
            height = 1,
            radius = 1,
        )
        assertEquals(listOf(0xFF555555.toInt(), 0xFF555555.toInt(), 0xFF555555.toInt()), blurred.toList())
    }

    @Test
    fun unsavedEditsStayLocalUntilTheyDifferFromTheSavedWallpaper() {
        val saved = WallpaperEdit(path = "/saved.jpg", alpha = 1f, blur = 1f, dim = 0f)
        assertFalse(wallpaperEditDirty(saved, saved))
        assertTrue(wallpaperEditDirty(saved, saved.copy(path = "/new.jpg")))
        assertTrue(wallpaperEditDirty(saved, saved.copy(blur = 0.4f)))
        assertTrue(wallpaperEditDirty(saved, saved.copy(enabled = false)))
        assertNull(wallpaperDraftFileToDelete("/saved.jpg", "/saved.jpg", emptySet()))
        assertEquals(
            "/new.jpg",
            wallpaperDraftFileToDelete("/saved.jpg", "/new.jpg", emptySet()),
        )
        assertNull(wallpaperDraftFileToDelete("/saved.jpg", "/history.jpg", setOf("/history.jpg")))
    }
}
