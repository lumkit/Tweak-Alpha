package io.github.lumkit.tweak.ui.screen.flashRom

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FlashImageSelectionTest {
    @Test
    fun admitStopsAtPageLimitAndReportsDropped() {
        val existing = List(998) { FlashImageItem("/a/$it.img", "boot") }
        val result = admitFlashImages(
            existing = existing,
            incomingPaths = listOf("/new/1.img", "/new/2.img", "/new/3.img"),
        )
        assertEquals(1000, result.items.size)
        assertEquals(1, result.dropped)
        assertEquals("", result.items.last().partition)
        assertEquals("/new/2.img", result.items.last().path)
    }

    @Test
    fun admitSkipsPathsAlreadyPresent() {
        val existing = listOf(FlashImageItem("/a/boot.img", "boot_a"))
        val result = admitFlashImages(existing, listOf("/a/boot.img", "/a/vbmeta.img"))
        assertEquals(listOf("/a/boot.img", "/a/vbmeta.img"), result.items.map { it.path })
        assertEquals(0, result.dropped)
        assertEquals("boot_a", result.items.first().partition)
    }

    @Test
    fun admitInfersPartitionFromFileName() {
        val result = admitFlashImages(
            existing = emptyList(),
            incomingPaths = listOf("/a/mi6_boot.img", "/a/random.img"),
        )
        assertEquals(listOf("boot", ""), result.items.map { it.partition })
    }

    @Test
    fun blankRenameKeepsOldPartition() {
        val items = listOf(FlashImageItem("/a/boot.img", "init_boot_a"))
        val renamed = renameFlashImage(items, "/a/boot.img", "  ")
        assertEquals("init_boot_a", renamed.single().partition)
        val changed = renameFlashImage(items, "/a/boot.img", " init_boot_b ")
        assertEquals("init_boot_b", changed.single().partition)
    }

    @Test
    fun removeDropsOnlyThatPath() {
        val items = listOf(
            FlashImageItem("/a/boot.img", "boot"),
            FlashImageItem("/a/vbmeta.img", "vbmeta"),
        )
        assertEquals(listOf("/a/vbmeta.img"), removeFlashImage(items, "/a/boot.img").map { it.path })
    }

    @Test
    fun startRequiresDeviceAndEveryPartition() {
        val ready = listOf(FlashImageItem("/a/boot.img", "init_boot_a"))
        assertTrue(canStartImageFlash(hasDevice = true, items = ready))
        assertFalse(canStartImageFlash(hasDevice = false, items = ready))
        assertFalse(canStartImageFlash(hasDevice = true, items = listOf(FlashImageItem("/a/boot.img", ""))))
        assertFalse(canStartImageFlash(hasDevice = true, items = emptyList()))
    }
}
