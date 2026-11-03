package io.github.lumkit.tweak.common.utils

/**
 * 电池快照读取核心（App [BatteryUtils] 与 tweak_server 共用）。
 *
 * 电流：平台 `CURRENT_NOW`（µA）优先，读不到或折算为 0 时回退 sysfs / uevent 的
 * `POWER_SUPPLY_CURRENT_NOW`，再经 [BatteryReadingNormalize.normalizeCurrent]（含用户校准）。
 * 电压：平台广播 mV，或 sysfs µV → [BatteryReadingNormalize.normalizeVoltage]。
 * 不混入 CURRENT_AVERAGE / CONSTANT_CHARGE_CURRENT。
 *
 * @param readText 按路径读取 sysfs 文本；失败或空串返回 null。
 */
object BatterySnapshotCore {

    suspend fun readSnapshot(
        readText: suspend (String) -> String?,
    ): BatterySnapshot {
        val designCapacityRaw =
            readFirstAvailable(readText, BatterySysfsPaths.designCapacityPaths)?.toLongOrNull()
        val currentFullCapacityRaw =
            readFirstAvailable(readText, BatterySysfsPaths.currentCapacityPaths)?.toLongOrNull()

        val cycleCount =
            readFirstAvailable(readText, BatterySysfsPaths.cycleCountPaths)?.toIntOrNull()

        // 电压：优先平台（广播 mV），再 sysfs（µV→mV）
        val voltageMv = PlatformBatterySource.getVoltage()
            ?: readFirstAvailable(readText, BatterySysfsPaths.voltageNowPaths)?.toLongOrNull()
                ?.let(BatteryReadingNormalize::normalizeVoltage)

        val temperatureCelsius = PlatformBatterySource.getTemperature()?.let { raw ->
            raw / 10f
        } ?: readFirstAvailable(readText, BatterySysfsPaths.temperaturePaths)?.toIntOrNull()
            ?.let(::normalizeTemperatureToCelsius)

        // 电流：平台读数可用且折算后非 0 时直接用；否则回退 sysfs / uevent
        val platformCurrentUa = PlatformBatterySource.getCurrentNow()
        val currentUa = if (platformCurrentUa != null &&
            BatteryReadingNormalize.normalizeCurrent(platformCurrentUa) != 0
        ) {
            platformCurrentUa
        } else {
            BatteryCurrentPicker.pick(
                platformUa = platformCurrentUa,
                sysfsUa = readSysfsCurrentUa(readText),
                ueventUa = readUeventCurrentUa(readText),
                normalize = BatteryReadingNormalize::normalizeCurrent,
            )
        }
        val currentMa = currentUa?.let(BatteryReadingNormalize::normalizeCurrent)

        val capacity = PlatformBatterySource.getCapacity()
            ?: readFirstAvailable(readText, BatterySysfsPaths.capacityPaths)?.toIntOrNull()

        return BatterySnapshot(
            voltageMv = voltageMv,
            currentMa = currentMa,
            temperatureCelsius = temperatureCelsius,
            cycleCount = cycleCount,
            capacityPercent = capacity,
            designCapacityMah = designCapacityRaw?.let(::normalizeCapacityToMah),
            currentFullCapacityMah = currentFullCapacityRaw?.let(::normalizeCapacityToMah),
        )
    }

    /** 依次尝试所有 `current_now` 节点，优先返回非 0 值。 */
    private suspend fun readSysfsCurrentUa(
        readText: suspend (String) -> String?,
    ): Long? {
        var zeroCandidate: Long? = null
        for (path in BatterySysfsPaths.currentNowPaths) {
            val value = readText(path)?.trim()?.toLongOrNull() ?: continue
            if (value != 0L) return value
            zeroCandidate = value
        }
        return zeroCandidate
    }

    /** 读取 uevent 的 `POWER_SUPPLY_CURRENT_NOW`，优先非 0 值。 */
    private suspend fun readUeventCurrentUa(
        readText: suspend (String) -> String?,
    ): Long? {
        var zeroCandidate: Long? = null
        for (path in BatterySysfsPaths.ueventPaths) {
            val text = readText(path) ?: continue
            val value = text.lineSequence()
                .firstOrNull { it.startsWith("POWER_SUPPLY_CURRENT_NOW=") }
                ?.substringAfter('=')
                ?.trim()
                ?.toLongOrNull() ?: continue
            if (value != 0L) return value
            zeroCandidate = value
        }
        return zeroCandidate
    }

    private suspend fun readFirstAvailable(
        readText: suspend (String) -> String?,
        paths: List<String>,
    ): String? {
        for (path in paths) {
            val text = readText(path)?.trim()
            if (!text.isNullOrEmpty()) return text
        }
        return null
    }

    private fun normalizeTemperatureToCelsius(raw: Int): Float = when {
        raw > 1000 || raw < -1000 -> raw / 1000f
        raw > 200 || raw < -200 -> raw / 10f
        else -> raw.toFloat()
    }

    private fun normalizeCapacityToMah(raw: Long): Int =
        if (raw > 100_000L) (raw / 1000L).toInt() else raw.toInt()
}
