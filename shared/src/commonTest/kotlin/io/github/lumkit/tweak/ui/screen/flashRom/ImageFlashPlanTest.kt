package io.github.lumkit.tweak.ui.screen.flashRom

import kotlin.test.Test
import kotlin.test.assertEquals

class ImageFlashPlanTest {
    @Test
    fun targetsKeepPartitionTextAndOrder() {
        val items = listOf(
            FlashImageItem("/img/init_boot.img", "init_boot_a"),
            FlashImageItem("/img/boot.img", " boot "),
        )
        val targets = imageFlashTargets(items)
        assertEquals(listOf("init_boot_a", "boot"), targets.map { it.partition })
        assertEquals(listOf("/img/init_boot.img", "/img/boot.img"), targets.map { it.path })
    }

    @Test
    fun failureMessageIncludesPartitionPathAndFastbootText() {
        val message = imageFlashFailureMessage(
            partition = "init_boot_a",
            path = "/img/init_boot.img",
            fastbootMessage = "FAILED (remote: 'partition not found')",
        )
        assertEquals(
            "镜像刷入失败\n分区: init_boot_a\n文件: /img/init_boot.img\nFAILED (remote: 'partition not found')",
            message,
        )
    }
}
