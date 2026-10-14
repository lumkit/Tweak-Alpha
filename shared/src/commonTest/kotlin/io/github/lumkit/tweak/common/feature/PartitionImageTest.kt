package io.github.lumkit.tweak.common.feature

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PartitionImageTest {

    @Test
    fun partitionNamesKeepSlotSuffixAndDropJunk() {
        val listing = """
            /dev/block/by-name/boot_a
            /dev/block/by-name/boot_b
            countrycode_a
            dbg
            not a name
            ../escape
        """.trimIndent()
        assertEquals(
            listOf("boot_a", "boot_b", "countrycode_a", "dbg"),
            parseBlockPartitionNames(listing),
        )
    }

    @Test
    fun imagePathRequiresImgSuffix() {
        assertTrue(isPartitionImagePath("/storage/Download/kernelsu_patched.img"))
        assertTrue(isPartitionImagePath("/storage/Download/BOOT.IMG"))
        assertFalse(isPartitionImagePath("/storage/Download/boot.zip"))
    }

    @Test
    fun dfAvailableBytesUsesTheFourthColumn() {
        val output = """
            Filesystem     1K-blocks      Used Available Use% Mounted on
            /dev/fuse      200000000  10000000 180000000  10% /data
        """.trimIndent()
        assertEquals(180000000L * 1024L, parseDfAvailableBytes(output))
        assertNull(parseDfAvailableBytes("Filesystem 1K-blocks"))
    }

    @Test
    fun progressAndResultMarkers() {
        assertEquals(2 to 4, parsePartitionProgress("PROGRESS:2:4"))
        assertNull(parsePartitionProgress("copied"))
        assertEquals(0, parsePartitionDone("PROGRESS:1:2\nPARTITION_DONE:0"))
        assertEquals("too_large", parsePartitionFailure("FAIL:too_large\nPARTITION_DONE:1"))
    }

    @Test
    fun scriptsTargetTheNamedNode() {
        val flash = partitionFlashScript("/sdcard/boot.img", "boot_a")
        assertTrue(flash.contains("/boot_a"))
        assertTrue(flash.contains("'/sdcard/boot.img'"))
        assertTrue(flash.contains("PARTITION_DONE:"))
        val backup = partitionBackupScript("vendor_boot_b", "/storage/emulated/0/Download/partition-backup")
        assertTrue(backup.contains("/vendor_boot_b.img"))
        assertFalse(partitionFlashScript("/sdcard/a.img", "boot a").contains("dd if="))
    }
}
