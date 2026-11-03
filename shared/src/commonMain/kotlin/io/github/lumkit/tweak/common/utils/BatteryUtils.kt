package io.github.lumkit.tweak.common.utils

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlin.time.Clock

/**
 * 电池信息工具类。
 *
 * 通过读取 sysfs 节点获取电池状态信息，底层自动根据运行模式选择
 * Root IPC 或用户态方式读取文件。
 *
 * 所有读取操作共享 500ms 缓存窗口，在窗口期内多次调用不会产生重复 IO。
 */
object BatteryUtils {

    private const val CACHE_DURATION_MS = 500L

    /** 由电荷量反推电流的最小/最大采样窗口。 */
    private const val CHARGE_COUNTER_MIN_WINDOW_MS = 2_000L
    private const val CHARGE_COUNTER_MAX_WINDOW_MS = 60_000L

    /** 电荷量差值反推的合理上限，过滤驱动重同步导致的跳变。 */
    private const val MAX_PLAUSIBLE_CURRENT_MA = 20_000

    private val mutex = Mutex()

    @Volatile
    private var cachedSnapshot: BatterySnapshot? = null

    @Volatile
    private var cacheTimestamp: Long = 0L

    private var lastChargeCounterUah: Long? = null
    private var lastChargeCounterAtMs: Long = 0L

    /**
     * 获取当前电池电压，单位：mV
     */
    suspend fun getVoltage(): Int? = getSnapshot().voltageMv

    /**
     * 获取当前电池电流，单位：mA
     * 正值表示充电，负值表示放电。
     */
    suspend fun getCurrent(): Int? = getSnapshot().currentMa

    /**
     * 获取当前电池温度，单位：°C
     */
    suspend fun getTemperature(): Float? = getSnapshot().temperatureCelsius

    /**
     * 获取当前电池循环次数。
     */
    suspend fun getCycleCount(): Int? = getSnapshot().cycleCount

    /**
     * 获取当前电池电量百分比（0-100）。
     */
    suspend fun getCapacityPercent(): Int? = getSnapshot().capacityPercent

    /**
     * 获取电池设计容量，单位：mAh
     */
    suspend fun getDesignCapacity(): Int? = getSnapshot().designCapacityMah

    /**
     * 获取电池当前最大容量，单位：mAh
     */
    suspend fun getCurrentFullCapacity(): Int? = getSnapshot().currentFullCapacityMah

    /**
     * 获取当前电池输出功率，单位：mW
     * 计算方式：|电压(mV) * 电流(mA)| / 1000
     */
    suspend fun getPower(): Int? {
        val snapshot = getSnapshot()
        val voltage = snapshot.voltageMv ?: return null
        val current = snapshot.currentMa ?: return null
        return (voltage.toLong() * current.toLong() / 1000L).toInt()
    }

    /**
     * 获取完整的电池快照数据。
     * 受 500ms 缓存保护，窗口期内不会重复读取。
     */
    suspend fun getSnapshot(): BatterySnapshot {
        val now = currentTimeMillis()
        cachedSnapshot?.let { snapshot ->
            if (now - cacheTimestamp < CACHE_DURATION_MS) {
                return snapshot
            }
        }
        return mutex.withLock {
            val nowInLock = currentTimeMillis()
            cachedSnapshot?.let { snapshot ->
                if (nowInLock - cacheTimestamp < CACHE_DURATION_MS) {
                    return snapshot
                }
            }
            val snapshot = readBatterySnapshot()
            cachedSnapshot = snapshot
            cacheTimestamp = currentTimeMillis()
            snapshot
        }
    }

    /**
     * 清除缓存，下次调用将强制重新读取。
     */
    fun invalidateCache() {
        cachedSnapshot = null
        cacheTimestamp = 0L
    }

    private suspend fun readBatterySnapshot(): BatterySnapshot {
        val snapshot = BatterySnapshotCore.readSnapshot { path ->
            when (val result = Files.readText(path)) {
                is NativeFileResult.Success -> result.value.takeIf { it.isNotBlank() }
                is NativeFileResult.Failure -> null
            }
        }
        val currentMa = snapshot.currentMa
        if (currentMa == null || currentMa == 0) {
            // 平台与 sysfs 都给不出电流时，用剩余电荷量的变化反推
            currentFromChargeCounter()?.let { derived ->
                return snapshot.copy(currentMa = derived)
            }
        }
        return snapshot
    }

    private fun currentFromChargeCounter(): Int? {
        val counter = PlatformBatterySource.getChargeCounter() ?: return null
        val now = currentTimeMillis()
        val last = lastChargeCounterUah
        val lastAt = lastChargeCounterAtMs
        if (last == null || lastAt <= 0L || now - lastAt > CHARGE_COUNTER_MAX_WINDOW_MS) {
            lastChargeCounterUah = counter
            lastChargeCounterAtMs = now
            return null
        }
        val elapsed = now - lastAt
        if (elapsed < CHARGE_COUNTER_MIN_WINDOW_MS) {
            return null
        }
        val delta = counter - last
        if (delta == 0L) {
            // 计数器还没刷新，保留旧基准继续累计
            return null
        }
        lastChargeCounterUah = counter
        lastChargeCounterAtMs = now
        return BatteryCurrentDerivation.fromChargeDelta(delta, elapsed)
            ?.takeIf { kotlin.math.abs(it) <= MAX_PLAUSIBLE_CURRENT_MA }
    }

    private fun currentTimeMillis(): Long = Clock.System.now().toEpochMilliseconds()
}

/**
 * 电池状态快照，所有字段均可能为 null（表示该节点不可读）。
 * @param voltageMv 电压，单位 mV
 * @param currentMa 电流，单位 mA。正值充电，负值放电
 * @param temperatureCelsius 温度，单位 °C
 * @param cycleCount 循环次数
 * @param capacityPercent 电量百分比 0-100
 * @param designCapacityMah 设计容量，单位 mAh
 * @param currentFullCapacityMah 当前最大容量，单位 mAh
 */
@Serializable
data class BatterySnapshot(
    /** 电压，单位 mV */
    val voltageMv: Int?,
    /** 电流，单位 mA。正值充电，负值放电 */
    val currentMa: Int?,
    /** 温度，单位 °C */
    val temperatureCelsius: Float?,
    /** 循环次数 */
    val cycleCount: Int?,
    /** 电量百分比 0-100 */
    val capacityPercent: Int?,
    /** 设计容量，单位 mAh */
    val designCapacityMah: Int?,
    /** 当前最大容量，单位 mAh */
    val currentFullCapacityMah: Int?,
)

/**
 * 平台侧电池数据源，通过系统 API 获取标准化电池信息。
 */
internal expect object PlatformBatterySource {
    /**
     * 获取当前电池电流，单位 µA。
     * 返回 null 表示不可用。
     */
    fun getCurrentNow(): Long?

    /**
     * 获取电池剩余电荷量，单位 µAh。
     * 返回 null 表示不可用。
     */
    fun getChargeCounter(): Long?

    /**
     * 获取电池电压，单位 mV。
     * 返回 null 表示不可用。
     */
    fun getVoltage(): Int?

    /**
     * 获取电池温度，单位 0.1°C（需除以10得到摄氏度）。
     * 返回 null 表示不可用。
     */
    fun getTemperature(): Int?

    /**
     * 获取电池电量百分比 0-100。
     * 返回 null 表示不可用。
     */
    fun getCapacity(): Int?
}
