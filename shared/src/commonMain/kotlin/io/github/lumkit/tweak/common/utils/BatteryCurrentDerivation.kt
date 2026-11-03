package io.github.lumkit.tweak.common.utils

/**
 * 用电池剩余电荷量（`CHARGE_COUNTER`，µAh）差值估算电流。
 *
 * 部分设备的 `CURRENT_NOW` 恒为 0，sysfs 又被 SELinux 拒绝，
 * 此时只能靠电荷量随时间的变化反推平均电流。
 */
internal object BatteryCurrentDerivation {

    /**
     * @param deltaUah 采样窗口内的电荷变化（µAh），充电为正
     * @param elapsedMs 采样窗口长度（毫秒）
     * @return 估算电流（mA）；窗口无效或变化为 0 时返回 null
     */
    fun fromChargeDelta(deltaUah: Long, elapsedMs: Long): Int? {
        if (elapsedMs <= 0L || deltaUah == 0L) {
            return null
        }
        // µAh / ms → mA：delta * 3600 / elapsedMs
        val milliamps = deltaUah.toDouble() * 3600.0 / elapsedMs.toDouble()
        if (!milliamps.isFinite()) {
            return null
        }
        return milliamps.toInt().takeIf { it != 0 }
    }
}
