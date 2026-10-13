package io.github.lumkit.tweak.common.feature

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KeepPartitionTest {
    @Test
    fun listsBaseNamesPresentOnBothSlots() {
        val listing = """
            /dev/block/by-name:
            boot_a
            boot_b
            dtbo_a
            super
            userdata
            vbmeta_system_a
            vbmeta_system_b

            /dev/block/mapper:
            system_a
            vendor_b
        """.trimIndent()

        assertEquals(
            listOf("boot", "vbmeta_system"),
            parseSlotPartitionNames(listing),
        )
    }

    @Test
    fun rejectsUnsafePartitionNames() {
        assertTrue(isKeepPartitionName("init_boot"))
        assertFalse(isKeepPartitionName("boot;rm"))
        assertFalse(isKeepPartitionName("../boot"))
        assertEquals(emptyList(), parseSlotPartitionNames("boot;rm_a\nboot;rm_b"))
    }
}
