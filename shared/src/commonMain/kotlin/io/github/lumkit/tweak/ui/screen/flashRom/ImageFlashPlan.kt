package io.github.lumkit.tweak.ui.screen.flashRom

fun imageFlashTargets(items: List<FlashImageItem>): List<FlashImageItem> {
    return items.map { it.copy(partition = it.partition.trim()) }
}

fun imageFlashFailureMessage(
    partition: String,
    path: String,
    fastbootMessage: String,
): String {
    return "镜像刷入失败\n分区: $partition\n文件: $path\n$fastbootMessage"
}
