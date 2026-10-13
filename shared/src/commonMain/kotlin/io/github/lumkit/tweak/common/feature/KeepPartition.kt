package io.github.lumkit.tweak.common.feature

import io.github.lumkit.tweak.common.shell.ReusableShells
import io.github.lumkit.tweak.common.utils.KernelProps
import io.github.lumkit.tweak.common.utils.logE
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

private val partitionNamePattern = Regex("^[A-Za-z0-9._-]{1,64}$")

/**
 * 从 `ls` 输出里取出两侧槽位都存在的分区名，去掉 `_a` / `_b`。
 */
fun parseSlotPartitionNames(listing: String): List<String> {
    val slots = linkedMapOf<String, MutableSet<Char>>()
    listing.lineSequence().forEach { raw ->
        val token = raw.trim().substringAfterLast('/').trim().removeSuffix(":")
        if (token.isEmpty() || token.contains(' ')) return@forEach
        val slot = when {
            token.endsWith("_a") -> 'a'
            token.endsWith("_b") -> 'b'
            else -> return@forEach
        }
        val base = token.dropLast(2)
        if (!isKeepPartitionName(base)) return@forEach
        slots.getOrPut(base) { linkedSetOf() }.add(slot)
    }
    return slots.filterValues { 'a' in it && 'b' in it }.keys.toList()
}

fun isKeepPartitionName(name: String): Boolean = partitionNamePattern.matches(name)

/**
 * 把当前正在运行的槽位镜像写到另一侧。
 * 更新完成、尚未重启时，另一侧就是这次 OTA 写入、下次要启动的槽。
 */
suspend fun installPartitionsToInactiveSlot(names: List<String>): Boolean {
    val safe = names.map { it.trim() }.filter(::isKeepPartitionName).distinct()
    if (safe.isEmpty()) return false
    val current = readCurrentSlotSuffix() ?: return false
    val target = oppositeSlot(current)
    val script = buildString {
        appendLine("keep_failed=0")
        safe.forEach { name ->
            appendLine(copyPartitionScript(name, current, target))
        }
        appendLine("sync")
        appendLine("echo EXIT:${'$'}keep_failed")
    }
    repeat(3) { attempt ->
        val output = ReusableShells.execSync(script)
        if (output.lineSequence().any { it.trim() == "EXIT:0" }) {
            return true
        }
        logE(
            "keep partition copy attempt ${attempt + 1} current=$current target=$target\n$output",
            null,
            "KeepPartition",
        )
        if (attempt < 2) {
            delay(1.seconds)
        }
    }
    return false
}

suspend fun listSlotPartitions(): List<String> {
    val listing = ReusableShells.execSync(
        "ls -1 /dev/block/by-name /dev/block/bootdevice/by-name /dev/block/mapper 2>/dev/null"
    )
    return parseSlotPartitionNames(listing)
}

private fun oppositeSlot(suffix: String): String = if (suffix == "_a") "_b" else "_a"

private suspend fun readCurrentSlotSuffix(): String? {
    val suffix = KernelProps.getSystemProp("ro.boot.slot_suffix").trim()
    if (suffix == "_a" || suffix == "_b") return suffix
    return when (KernelProps.getSystemProp("ro.boot.slot").trim().lowercase()) {
        "a" -> "_a"
        "b" -> "_b"
        else -> null
    }
}

private fun copyPartitionScript(name: String, current: String, target: String): String {
    return """
        src=""
        dst=""
        for base in /dev/block/by-name /dev/block/bootdevice/by-name /dev/block/mapper; do
          if [ -z "${'$'}src" ] && [ -e "${'$'}base/$name$current" ]; then src="${'$'}base/$name$current"; fi
          if [ -z "${'$'}dst" ] && [ -e "${'$'}base/$name$target" ]; then dst="${'$'}base/$name$target"; fi
        done
        if [ -z "${'$'}src" ] || [ -z "${'$'}dst" ]; then
          echo "MISSING $name src=${'$'}src dst=${'$'}dst"
          keep_failed=1
        else
          blockdev --setrw "${'$'}dst" >/dev/null 2>&1
          dd if="${'$'}src" of="${'$'}dst" bs=4096
          copy_status=${'$'}?
          if [ "${'$'}copy_status" -ne 0 ]; then
            echo "DD_FAIL $name ${'$'}copy_status ${'$'}src -> ${'$'}dst"
            keep_failed=1
          else
            echo "COPIED $name ${'$'}src -> ${'$'}dst"
          fi
        fi
    """.trimIndent()
}
