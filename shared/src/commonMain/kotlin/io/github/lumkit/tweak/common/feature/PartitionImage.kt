package io.github.lumkit.tweak.common.feature

import io.github.lumkit.tweak.common.shell.ReusableShells
import io.github.lumkit.tweak.common.utils.KernelProps
import io.github.lumkit.tweak.common.utils.SDK_RELEASE
import io.github.lumkit.tweak.common.utils.formatMemorySize

private val partitionNamePattern = Regex("^[A-Za-z0-9._-]{1,64}$")

internal const val PARTITION_PROGRESS_MARK = "PROGRESS:"
internal const val PARTITION_FAIL_MARK = "FAIL:"
internal const val PARTITION_DONE_MARK = "PARTITION_DONE:"

internal const val PARTITION_FAIL_MISSING = "missing"
internal const val PARTITION_FAIL_IMAGE = "image"
internal const val PARTITION_FAIL_TOO_LARGE = "too_large"
internal const val PARTITION_FAIL_SPACE = "space"
internal const val PARTITION_FAIL_COPY = "copy"

data class PartitionDeviceInfo(
    val slot: String = "--",
    val freeSpace: String = "--",
    val systemVersion: String = "--",
    val kernel: String = "--",
)

fun isPartitionNodeName(name: String): Boolean = partitionNamePattern.matches(name)

fun isPartitionImagePath(path: String): Boolean =
    path.substringAfterLast('/').substringAfterLast('\\').endsWith(".img", ignoreCase = true)

fun shellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

/**
 * 从 by-name 目录列表取出分区节点名。带槽位后缀的节点保持原名，例如 `boot_a`。
 */
fun parseBlockPartitionNames(listing: String): List<String> {
    val names = linkedSetOf<String>()
    listing.lineSequence().forEach { raw ->
        val token = raw.trim().substringAfterLast('/').trim().removeSuffix(":")
        if (token.isEmpty() || token.contains(' ') || raw.contains("..")) return@forEach
        if (isPartitionNodeName(token)) {
            names += token
        }
    }
    return names.toList()
}

fun parseDfAvailableBytes(output: String): Long? {
    val line = output.lineSequence()
        .map { it.trim() }
        .firstOrNull { row ->
            val columns = row.split(Regex("\\s+"))
            columns.size >= 4 && columns[3].toLongOrNull() != null && columns[0] != "Filesystem"
        } ?: return null
    val availableKb = line.split(Regex("\\s+")).getOrNull(3)?.toLongOrNull() ?: return null
    return availableKb * 1024L
}

fun parsePartitionProgress(line: String): Pair<Int, Int>? {
    val trimmed = line.trim()
    if (!trimmed.startsWith(PARTITION_PROGRESS_MARK)) return null
    val parts = trimmed.removePrefix(PARTITION_PROGRESS_MARK).split(':')
    val current = parts.getOrNull(0)?.toIntOrNull() ?: return null
    val total = parts.getOrNull(1)?.toIntOrNull() ?: return null
    if (total <= 0) return null
    return current to total
}

fun parsePartitionDone(output: String): Int? =
    output.lineSequence().mapNotNull { line ->
        val trimmed = line.trim()
        trimmed.takeIf { it.startsWith(PARTITION_DONE_MARK) }
            ?.removePrefix(PARTITION_DONE_MARK)
            ?.toIntOrNull()
    }.lastOrNull()

fun parsePartitionFailure(output: String): String? =
    output.lineSequence().map { it.trim() }
        .lastOrNull { it.startsWith(PARTITION_FAIL_MARK) }
        ?.removePrefix(PARTITION_FAIL_MARK)
        ?.takeIf(String::isNotBlank)

suspend fun listBlockPartitions(): List<String> {
    val listing = ReusableShells.execSync(
        "ls -1 /dev/block/by-name /dev/block/bootdevice/by-name 2>/dev/null"
    )
    return parseBlockPartitionNames(listing)
}

suspend fun loadPartitionDeviceInfo(): PartitionDeviceInfo {
    val slot = KernelProps.getSystemProp("ro.boot.slot_suffix").trim().ifBlank { "--" }
    val display = KernelProps.getSystemProp("ro.build.version.incremental").trim()
    val release = SDK_RELEASE.trim()
    val systemVersion = listOf("Android $release", display)
        .filter { it.isNotBlank() && it != "Android" }
        .joinToString(" ")
        .ifBlank { "--" }
    val kernel = ReusableShells.execSync("cat /proc/version 2>/dev/null || uname -a")
        .lineSequence()
        .map { it.trim() }
        .firstOrNull { it.isNotEmpty() }
        .orEmpty()
        .ifBlank { "--" }
    val freeBytes = parseDfAvailableBytes(
        ReusableShells.execSync("df -k /data 2>/dev/null || df -k /storage/emulated/0")
    )
    return PartitionDeviceInfo(
        slot = slot,
        freeSpace = freeBytes?.formatMemorySize(" ") ?: "--",
        systemVersion = systemVersion,
        kernel = kernel,
    )
}

internal fun partitionFlashScript(imagePath: String, partition: String): String {
    val image = shellQuote(imagePath)
    val node = partition.takeIf(::isPartitionNodeName)
        ?: return "echo ${PARTITION_FAIL_MARK}${PARTITION_FAIL_MISSING}\necho ${PARTITION_DONE_MARK}1"
    return """
        dev=""
        for base in /dev/block/by-name /dev/block/bootdevice/by-name; do
          if [ -e "${'$'}base/$node" ]; then dev="${'$'}base/$node"; break; fi
        done
        if [ -z "${'$'}dev" ]; then
          echo ${PARTITION_FAIL_MARK}${PARTITION_FAIL_MISSING}
          echo ${PARTITION_DONE_MARK}1
          exit 0
        fi
        img_size=${'$'}(stat -c %s $image 2>/dev/null || echo 0)
        part_size=${'$'}(blockdev --getsize64 "${'$'}dev" 2>/dev/null || echo 0)
        if [ "${'$'}img_size" -le 0 ]; then
          echo ${PARTITION_FAIL_MARK}${PARTITION_FAIL_IMAGE}
          echo ${PARTITION_DONE_MARK}1
          exit 0
        fi
        if [ "${'$'}part_size" -gt 0 ] && [ "${'$'}img_size" -gt "${'$'}part_size" ]; then
          echo ${PARTITION_FAIL_MARK}${PARTITION_FAIL_TOO_LARGE}
          echo ${PARTITION_DONE_MARK}1
          exit 0
        fi
        blockdev --setrw "${'$'}dev" >/dev/null 2>&1
        bs=8388608
        blocks=${'$'}(( (img_size + bs - 1) / bs ))
        i=0
        status=0
        while [ "${'$'}i" -lt "${'$'}blocks" ]; do
          dd if=$image of="${'$'}dev" bs=${'$'}bs count=1 skip=${'$'}i seek=${'$'}i conv=notrunc status=none || status=1
          if [ "${'$'}status" -ne 0 ]; then
            echo ${PARTITION_FAIL_MARK}${PARTITION_FAIL_COPY}
            break
          fi
          i=${'$'}((i + 1))
          echo ${PARTITION_PROGRESS_MARK}${'$'}i:${'$'}blocks
        done
        sync
        if [ "${'$'}status" -ne 0 ]; then
          echo ${PARTITION_DONE_MARK}1
        else
          echo ${PARTITION_DONE_MARK}0
        fi
    """.trimIndent()
}

internal fun partitionBackupScript(partition: String, outputDir: String): String {
    val node = partition.takeIf(::isPartitionNodeName)
        ?: return "echo ${PARTITION_FAIL_MARK}${PARTITION_FAIL_MISSING}\necho ${PARTITION_DONE_MARK}1"
    val dir = shellQuote(outputDir.trimEnd('/'))
    val output = shellQuote(outputDir.trimEnd('/') + "/$node.img")
    return """
        dev=""
        for base in /dev/block/by-name /dev/block/bootdevice/by-name; do
          if [ -e "${'$'}base/$node" ]; then dev="${'$'}base/$node"; break; fi
        done
        if [ -z "${'$'}dev" ]; then
          echo ${PARTITION_FAIL_MARK}${PARTITION_FAIL_MISSING}
          echo ${PARTITION_DONE_MARK}1
          exit 0
        fi
        mkdir -p $dir || {
          echo ${PARTITION_FAIL_MARK}${PARTITION_FAIL_SPACE}
          echo ${PARTITION_DONE_MARK}1
          exit 0
        }
        part_size=${'$'}(blockdev --getsize64 "${'$'}dev" 2>/dev/null || echo 0)
        if [ "${'$'}part_size" -le 0 ]; then
          echo ${PARTITION_FAIL_MARK}${PARTITION_FAIL_MISSING}
          echo ${PARTITION_DONE_MARK}1
          exit 0
        fi
        avail_kb=${'$'}(df -k $dir 2>/dev/null | awk 'NR==2 {print ${'$'}4}')
        if [ -n "${'$'}avail_kb" ] && [ "${'$'}avail_kb" -gt 0 ]; then
          avail=${'$'}((avail_kb * 1024))
          if [ "${'$'}part_size" -gt "${'$'}avail" ]; then
            echo ${PARTITION_FAIL_MARK}${PARTITION_FAIL_SPACE}
            echo ${PARTITION_DONE_MARK}1
            exit 0
          fi
        fi
        : > $output || {
          echo ${PARTITION_FAIL_MARK}${PARTITION_FAIL_COPY}
          echo ${PARTITION_DONE_MARK}1
          exit 0
        }
        bs=8388608
        blocks=${'$'}(( (part_size + bs - 1) / bs ))
        i=0
        status=0
        while [ "${'$'}i" -lt "${'$'}blocks" ]; do
          dd if="${'$'}dev" of=$output bs=${'$'}bs count=1 skip=${'$'}i seek=${'$'}i conv=notrunc status=none || status=1
          if [ "${'$'}status" -ne 0 ]; then
            echo ${PARTITION_FAIL_MARK}${PARTITION_FAIL_COPY}
            break
          fi
          i=${'$'}((i + 1))
          echo ${PARTITION_PROGRESS_MARK}${'$'}i:${'$'}blocks
        done
        sync
        if [ "${'$'}status" -ne 0 ]; then
          echo ${PARTITION_DONE_MARK}1
        else
          echo ${PARTITION_DONE_MARK}0
        fi
    """.trimIndent()
}
