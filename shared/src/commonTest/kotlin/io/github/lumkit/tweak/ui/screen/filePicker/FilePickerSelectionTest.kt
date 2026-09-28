package io.github.lumkit.tweak.ui.screen.filePicker

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FilePickerSelectionTest {
    @Test
    fun multiSelectRejectsPastMax() {
        val current = (1..200).map { "/img/$it.img" }.toSet()
        val update = toggleFileSelection(current, "/img/extra.img", multiSelect = true, maxSelection = 200)
        assertTrue(update.rejected)
        assertEquals(200, update.paths.size)
    }

    @Test
    fun deselectStillWorksAtMax() {
        val current = setOf("/img/1.img", "/img/2.img")
        val update = toggleFileSelection(current, "/img/1.img", multiSelect = true, maxSelection = 200)
        assertFalse(update.rejected)
        assertEquals(setOf("/img/2.img"), update.paths)
    }

    @Test
    fun zeroMaxDoesNotLimit() {
        val update = toggleFileSelection(setOf("/a"), "/b", multiSelect = true, maxSelection = 0)
        assertFalse(update.rejected)
        assertEquals(setOf("/a", "/b"), update.paths)
    }
}
