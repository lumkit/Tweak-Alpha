package io.github.lumkit.tweak.common.feature

import io.github.lumkit.tweak.common.utils.AppState
import kotlin.test.Test
import kotlin.test.assertEquals

class SystemUpdaterTest {

    @Test
    fun installedUpdaterLeavesTheSwitchOff() {
        val status = resolveSystemUpdaterStatus(
            packageStates = mapOf(
                SYSTEM_UPDATER_PACKAGE to AppState.ENABLED,
                "com.android.settings" to AppState.ENABLED,
            ),
            refreshing = false,
        )
        assertEquals(SystemUpdaterStatus(blocked = false, present = true, ready = true), status)
    }

    @Test
    fun uninstalledUpdaterTurnsTheSwitchOn() {
        val status = resolveSystemUpdaterStatus(
            packageStates = mapOf(SYSTEM_UPDATER_PACKAGE to AppState.UNINSTALLED),
            refreshing = false,
        )
        assertEquals(SystemUpdaterStatus(blocked = true, present = true, ready = true), status)
    }

    @Test
    fun disabledUpdaterIsStillInstalled() {
        val status = resolveSystemUpdaterStatus(
            packageStates = mapOf(SYSTEM_UPDATER_PACKAGE to AppState.DISABLED),
            refreshing = false,
        )
        assertEquals(false, status.blocked)
        assertEquals(true, status.present)
    }

    @Test
    fun missingPackageAfterLoadIsUnavailable() {
        val status = resolveSystemUpdaterStatus(
            packageStates = mapOf("com.android.settings" to AppState.ENABLED),
            refreshing = false,
        )
        assertEquals(SystemUpdaterStatus(blocked = false, present = false, ready = true), status)
    }

    @Test
    fun emptyListStaysLoading() {
        val status = resolveSystemUpdaterStatus(emptyMap(), refreshing = false)
        assertEquals(false, status.ready)
    }
}
