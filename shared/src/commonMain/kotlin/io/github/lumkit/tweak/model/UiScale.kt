package io.github.lumkit.tweak.model

import androidx.compose.runtime.staticCompositionLocalOf

/** 界面按这个宽度设计。更窄的屏幕默认把密度缩小，让布局宽度接近设计宽度。 */
internal const val UI_DESIGN_WIDTH_DP = 411f

internal const val UI_SCALE_MIN = 0.8f
internal const val UI_SCALE_MAX = 1.1f

/**
 * 未缩放时的默认界面缩放。设置页在已经套用缩放的密度里，读这个值，避免用缩放后的宽度再算一遍。
 */
val LocalDefaultUiScale = staticCompositionLocalOf { 1f }

/** 短边达到这个宽度后不再缩小，默认缩放保持 1。 */
internal const val UI_SCALE_NARROW_WIDTH_DP = 420f

internal fun defaultUiScale(smallestWidthDp: Float): Float {
    if (smallestWidthDp <= 0f || smallestWidthDp >= UI_SCALE_NARROW_WIDTH_DP) return 1f
    return (smallestWidthDp / UI_DESIGN_WIDTH_DP).coerceIn(UI_SCALE_MIN, UI_SCALE_MAX)
}
