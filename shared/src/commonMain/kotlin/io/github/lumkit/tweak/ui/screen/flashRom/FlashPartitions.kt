package io.github.lumkit.tweak.ui.screen.flashRom

/**
 * 常见可刷写分区。
 *
 * 部分 bootloader（例如小米 6 这类基于 Qualcomm LK 的旧实现）的
 * `fastboot getvar all` 只会上报带文件系统的 cache/system/userdata，
 * 不会暴露 boot/recovery 等分区，因此这里提供一组常见分区作为补充候选。
 */
val COMMON_FLASH_PARTITIONS: List<String> = listOf(
    "boot",
    "init_boot",
    "recovery",
    "vendor_boot",
    "system",
    "system_ext",
    "vendor",
    "product",
    "odm",
    "cust",
    "persist",
    "modem",
    "dsp",
    "misc",
    "splash",
    "logo",
    "cache",
    "userdata",
    "metadata",
    "vbmeta",
    "dtbo",
    "super",
).sorted()

private val COMMON_FLASH_PARTITION_SET = COMMON_FLASH_PARTITIONS.toSet()

/**
 * 设备没有上报 boot 时，认为 bootloader 的分区列表不完整，补充常见分区候选。
 *
 * 已经上报过的分区会被排除，避免同一分区出现两次。
 */
fun commonPartitionCandidates(reportedPartitions: List<String>): List<String> {
    val bootReported = reportedPartitions.any { it == "boot" || it.startsWith("boot_") }
    if (bootReported) {
        return emptyList()
    }
    val reported = reportedPartitions.mapTo(mutableSetOf()) { it.lowercase() }
    return COMMON_FLASH_PARTITIONS.filter { it !in reported }
}

/**
 * 从镜像文件名推断目标分区，用作选择分区时的默认值。
 *
 * - `boot.img`、`vbmeta.img`：文件名本身就是分区名
 * - `mi6_boot.img`、`sagit_recovery.img`：取最后一段
 * - `boot_a.img`：保留 slot 后缀
 *
 * 无法可靠判断时返回空字符串，不猜测。
 */
fun inferPartitionFromFileName(path: String): String {
    val fileName = path.substringAfterLast('/').substringAfterLast('\\')
    val stem = fileName.substringBeforeLast('.').trim().lowercase()
    if (stem.isEmpty()) {
        return ""
    }
    if (stem in COMMON_FLASH_PARTITION_SET) {
        return stem
    }
    val tokens = stem.split('_', '-', '.', ' ')
    val lastToken = tokens.lastOrNull().orEmpty()
    if (lastToken in COMMON_FLASH_PARTITION_SET) {
        return lastToken
    }
    val slotStripped = when {
        stem.endsWith("_a") -> stem.removeSuffix("_a")
        stem.endsWith("_b") -> stem.removeSuffix("_b")
        else -> stem
    }
    if (slotStripped != stem && slotStripped in COMMON_FLASH_PARTITION_SET) {
        return stem
    }
    return ""
}
