package io.github.lumkit.tweak.common.feature

import io.github.lumkit.tweak.common.utils.AppState

internal const val SYSTEM_UPDATER_PACKAGE = "com.android.updater"

internal data class SystemUpdaterStatus(
    val blocked: Boolean,
    val present: Boolean,
    val ready: Boolean,
)

internal fun resolveSystemUpdaterStatus(
    packageStates: Map<String, AppState>,
    refreshing: Boolean,
): SystemUpdaterStatus {
    val state = packageStates[SYSTEM_UPDATER_PACKAGE]
    return when {
        state != null -> SystemUpdaterStatus(
            blocked = state == AppState.UNINSTALLED,
            present = true,
            ready = true,
        )
        refreshing || packageStates.isEmpty() -> SystemUpdaterStatus(
            blocked = false,
            present = false,
            ready = false,
        )
        else -> SystemUpdaterStatus(
            blocked = false,
            present = false,
            ready = true,
        )
    }
}
