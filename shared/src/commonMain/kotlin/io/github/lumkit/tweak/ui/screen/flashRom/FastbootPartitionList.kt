package io.github.lumkit.tweak.ui.screen.flashRom

/**
 * 从 `fastboot getvar all` 的原始 INFO 行解析设备分区名。
 *
 * Bootloader 一般按分区表逐条输出，例如：
 * ```
 * partition-size:boot_a: 0x0000000006000000
 * partition-type:boot_a: raw
 * has-slot:boot: yes
 * is-logical:system: yes
 * ```
 * 不同平台暴露的字段并不完全一致，这里把上述字段都视为“该分区存在”的证据，
 * 只取分区名部分，去重后按名称排序。
 *
 * @return 去重并排序后的分区名；无法解析时返回空列表。
 */
fun parseFastbootPartitions(varLines: List<String>): List<String> {
    if (varLines.isEmpty()) {
        return emptyList()
    }
    val names = linkedSetOf<String>()
    for (line in varLines) {
        val name = parsePartitionName(line) ?: continue
        names += name
    }
    return names.sortedBy { it.lowercase() }
}

/** 能证明“分区存在”的 getvar 字段。 */
private val PARTITION_VAR_KEYS = setOf("partition-size", "partition-type", "is-logical", "has-slot")

/** 兼容部分实现带 `(bootloader)` 之类前缀的回包。 */
private val RESPONSE_TAG = Regex("""^\([^)]*\)\s*""")

private fun parsePartitionName(line: String): String? {
    val cleaned = line.trim().replaceFirst(RESPONSE_TAG, "").trim()
    val separator = cleaned.indexOf(':')
    if (separator <= 0) {
        return null
    }
    val key = cleaned.substring(0, separator).trim().lowercase()
    if (key !in PARTITION_VAR_KEYS) {
        return null
    }
    val remainder = cleaned.substring(separator + 1).trim()
    // `partition-size:boot_a: 0x...` 取第一段；也兼容 `partition-size: boot_a` 的写法
    val name = remainder.substringBefore(':').trim()
    return name.takeIf { it.isValidPartitionName() }
}

private fun String.isValidPartitionName(): Boolean {
    if (isEmpty() || startsWith("0x", ignoreCase = true)) {
        return false
    }
    return all { it.isLetterOrDigit() || it == '_' || it == '-' || it == '.' }
}
