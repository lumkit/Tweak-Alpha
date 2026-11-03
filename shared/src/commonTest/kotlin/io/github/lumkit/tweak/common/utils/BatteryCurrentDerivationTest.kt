package io.github.lumkit.tweak.common.utils

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BatteryCurrentDerivationTest {

    @Test
    fun derivesMilliampsFromChargeDelta() {
        // 1Ah / 1h = 1000mA
        assertEquals(1_000, BatteryCurrentDerivation.fromChargeDelta(1_000_000L, 3_600_000L))
        // 放电：电荷量下降为负
        assertEquals(-500, BatteryCurrentDerivation.fromChargeDelta(-500_000L, 3_600_000L))
        // 5000µAh / 2s = 9000mA
        assertEquals(9_000, BatteryCurrentDerivation.fromChargeDelta(5_000L, 2_000L))
    }

    @Test
    fun returnsNullForZeroDelta() {
        assertNull(BatteryCurrentDerivation.fromChargeDelta(0L, 2_000L))
    }

    @Test
    fun returnsNullForInvalidWindow() {
        assertNull(BatteryCurrentDerivation.fromChargeDelta(1_000L, 0L))
        assertNull(BatteryCurrentDerivation.fromChargeDelta(1_000L, -1L))
    }

    @Test
    fun returnsNullWhenRoundsToZero() {
        assertNull(BatteryCurrentDerivation.fromChargeDelta(1L, 3_600_000L))
    }
}
