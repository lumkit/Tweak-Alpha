package io.github.lumkit.tweak.ui.screen.flashRom

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FastbootPartitionListTest {

    @Test
    fun parsesQualcommStylePartitionLines() {
        val lines = listOf(
            "partition-size:boot_a: 0x0000000006000000",
            "partition-type:boot_a: raw",
            "partition-size:system_a: 0x0000000010000000",
            "partition-type:system_a: ext4",
            "partition-size:userdata: 0x0000000100000000",
        )

        assertEquals(
            listOf("boot_a", "system_a", "userdata"),
            parseFastbootPartitions(lines),
        )
    }

    @Test
    fun deduplicatesPartitionsReportedByMultipleFields() {
        val lines = listOf(
            "partition-size:boot: 0x0000000006000000",
            "partition-type:boot: raw",
            "has-slot:boot: yes",
        )

        assertEquals(listOf("boot"), parseFastbootPartitions(lines))
    }

    @Test
    fun parsesLogicalAndSlotOnlyPartitions() {
        val lines = listOf(
            "is-logical:system: yes",
            "is-logical:vendor: yes",
            "has-slot:dtbo: yes",
        )

        assertEquals(
            listOf("dtbo", "system", "vendor"),
            parseFastbootPartitions(lines),
        )
    }

    @Test
    fun ignoresUnrelatedVars() {
        val lines = listOf(
            "product:lahaina",
            "secure:yes",
            "current-slot:a",
            "slot-count:2",
        )

        assertTrue(parseFastbootPartitions(lines).isEmpty())
    }

    @Test
    fun ignoresMalformedOrEmptyEntries() {
        val lines = listOf(
            "",
            "partition-size",
            "partition-size:",
            "partition-size: 0x0000000006000000",
            "partition-size:bad name: 0x10",
        )

        assertTrue(parseFastbootPartitions(lines).isEmpty())
    }

    @Test
    fun stripsBootloaderResponseTag() {
        val lines = listOf(
            "(bootloader) partition-size:boot: 0x0000000006000000",
            "(bootloader) partition-type:boot: raw",
        )

        assertEquals(listOf("boot"), parseFastbootPartitions(lines))
    }

    @Test
    fun sortsPartitionNamesIgnoringCase() {
        val lines = listOf(
            "partition-size:vendor: 0x10",
            "partition-size:Boot: 0x10",
            "partition-size:aboot: 0x10",
        )

        assertEquals(
            listOf("aboot", "Boot", "vendor"),
            parseFastbootPartitions(lines),
        )
    }

    @Test
    fun returnsEmptyForEmptyInput() {
        assertTrue(parseFastbootPartitions(emptyList()).isEmpty())
    }
}
