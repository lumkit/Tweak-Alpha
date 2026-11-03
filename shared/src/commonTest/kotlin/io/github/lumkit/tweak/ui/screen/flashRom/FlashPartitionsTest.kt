package io.github.lumkit.tweak.ui.screen.flashRom

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FlashPartitionsTest {

    @Test
    fun infersPartitionFromExactFileName() {
        assertEquals("boot", inferPartitionFromFileName("/sdcard/boot.img"))
        assertEquals("vbmeta", inferPartitionFromFileName("/sdcard/vbmeta.img"))
        assertEquals("system_ext", inferPartitionFromFileName("/sdcard/system_ext.img"))
    }

    @Test
    fun infersPartitionFromTrailingToken() {
        assertEquals("boot", inferPartitionFromFileName("/sdcard/mi6_boot.img"))
        assertEquals("recovery", inferPartitionFromFileName("/sdcard/sagit-recovery.img"))
    }

    @Test
    fun keepsSlotSuffixForAbImages() {
        assertEquals("boot_a", inferPartitionFromFileName("/sdcard/boot_a.img"))
    }

    @Test
    fun returnsEmptyWhenFileNameIsAmbiguous() {
        assertEquals("", inferPartitionFromFileName("/sdcard/twrp-3.7.0-sagit.img"))
        assertEquals("", inferPartitionFromFileName("/sdcard/magisk_patched-27000.img"))
        // bootloader 不是可刷写分区名，不能被推断成 boot
        assertEquals("", inferPartitionFromFileName("/sdcard/bootloader.img"))
    }

    @Test
    fun addsCommonCandidatesWhenBootIsMissing() {
        val common = commonPartitionCandidates(listOf("cache", "system", "userdata"))
        assertTrue("boot" in common)
        assertTrue("recovery" in common)
        assertFalse("cache" in common)
        assertFalse("system" in common)
    }

    @Test
    fun commonCandidatesAreEmptyWhenBootWasReported() {
        assertTrue(commonPartitionCandidates(listOf("boot", "system", "userdata")).isEmpty())
        assertTrue(commonPartitionCandidates(listOf("boot_a", "boot_b")).isEmpty())
    }
}
