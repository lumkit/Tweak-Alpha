package io.github.lumkit.tweak.common.utils

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BatteryCurrentPickerTest {

    private val normalize: (Long) -> Int = { raw -> (raw / 1000L).toInt() }

    @Test
    fun prefersPlatformWhenItHasNonZeroReading() {
        assertEquals(
            -12_000L,
            BatteryCurrentPicker.pick(
                platformUa = -12_000L,
                sysfsUa = -450_000L,
                ueventUa = null,
                normalize = normalize,
            ),
        )
    }

    @Test
    fun fallsBackToSysfsWhenPlatformIsZero() {
        assertEquals(
            -450_000L,
            BatteryCurrentPicker.pick(
                platformUa = 0L,
                sysfsUa = -450_000L,
                ueventUa = null,
                normalize = normalize,
            ),
        )
    }

    @Test
    fun fallsBackToSysfsWhenPlatformRoundsToZeroMa() {
        // 平台按 mA 上报（-450），默认 ÷1000 后是 0mA；sysfs 的 µA 读数才有效
        assertEquals(
            -450_000L,
            BatteryCurrentPicker.pick(
                platformUa = -450L,
                sysfsUa = -450_000L,
                ueventUa = null,
                normalize = normalize,
            ),
        )
    }

    @Test
    fun fallsBackToUeventWhenNodesAreMissing() {
        assertEquals(
            -120_000L,
            BatteryCurrentPicker.pick(
                platformUa = null,
                sysfsUa = null,
                ueventUa = -120_000L,
                normalize = normalize,
            ),
        )
    }

    @Test
    fun prefersUeventWhenPlatformAndSysfsAreZero() {
        assertEquals(
            -120_000L,
            BatteryCurrentPicker.pick(
                platformUa = 0L,
                sysfsUa = 0L,
                ueventUa = -120_000L,
                normalize = normalize,
            ),
        )
    }

    @Test
    fun keepsZeroWhenEverySourceIsZero() {
        assertEquals(
            0L,
            BatteryCurrentPicker.pick(
                platformUa = 0L,
                sysfsUa = 0L,
                ueventUa = 0L,
                normalize = normalize,
            ),
        )
    }

    @Test
    fun keepsPlatformZeroWhenOtherSourcesAreUnavailable() {
        assertEquals(
            0L,
            BatteryCurrentPicker.pick(
                platformUa = 0L,
                sysfsUa = null,
                ueventUa = null,
                normalize = normalize,
            ),
        )
    }

    @Test
    fun returnsNullWhenNoSourceIsAvailable() {
        assertNull(
            BatteryCurrentPicker.pick(
                platformUa = null,
                sysfsUa = null,
                ueventUa = null,
                normalize = normalize,
            ),
        )
    }

    @Test
    fun keepsSmallPlatformReadingWhenItRoundsToZero() {
        assertEquals(
            -450L,
            BatteryCurrentPicker.pick(
                platformUa = -450L,
                sysfsUa = null,
                ueventUa = null,
                normalize = normalize,
            ),
        )
    }
}
