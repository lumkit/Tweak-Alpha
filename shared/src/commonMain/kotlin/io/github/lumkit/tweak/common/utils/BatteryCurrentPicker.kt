package io.github.lumkit.tweak.common.utils

/**
 * 电流来源选择。
 *
 * 平台读数（BatteryManager，µA）通常首选，但部分设备的 `CURRENT_NOW` 会返回 0，
 * 或者按 mA 上报，导致默认校准（÷1000）后恒为 0mA。
 * 这类情况下回退到 sysfs / uevent 的 `POWER_SUPPLY_CURRENT_NOW`。
 *
 * 0 是有效读数（充满、涓流），只有所有来源都为 0/不可用时才保留它。
 */
internal object BatteryCurrentPicker {

    /**
     * @param platformUa 平台读数（µA），null 表示不可用
     * @param sysfsUa sysfs `current_now` 读数（µA）
     * @param ueventUa `POWER_SUPPLY_CURRENT_NOW` 读数（µA）
     * @param normalize 原始 µA → mA（含用户校准），用于判断“折算后是否为 0”
     * @return 选中的原始 µA；全部不可用时返回 null
     */
    fun pick(
        platformUa: Long?,
        sysfsUa: Long?,
        ueventUa: Long?,
        normalize: (Long) -> Int,
    ): Long? {
        val platformMa = platformUa?.let(normalize)
        if (platformMa != null && platformMa != 0) {
            return platformUa
        }
        val sysfsMa = sysfsUa?.let(normalize)
        if (sysfsMa != null && sysfsMa != 0) {
            return sysfsUa
        }
        val ueventMa = ueventUa?.let(normalize)
        if (ueventMa != null && ueventMa != 0) {
            return ueventUa
        }
        // 都折算为 0：保留平台/节点给出的 0，而不是报不可用
        return platformUa ?: sysfsUa ?: ueventUa
    }
}
