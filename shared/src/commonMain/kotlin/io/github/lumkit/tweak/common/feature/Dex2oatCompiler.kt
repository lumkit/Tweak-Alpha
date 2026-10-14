package io.github.lumkit.tweak.common.feature

import io.github.lumkit.tweak.common.utils.SDK_INT
import org.jetbrains.compose.resources.StringResource
import tweak_alpha.shared.generated.resources.Res
import tweak_alpha.shared.generated.resources.text_dex2oat_mode_compact
import tweak_alpha.shared.generated.resources.text_dex2oat_mode_compact_summary
import tweak_alpha.shared.generated.resources.text_dex2oat_mode_everything
import tweak_alpha.shared.generated.resources.text_dex2oat_mode_everything_summary
import tweak_alpha.shared.generated.resources.text_dex2oat_mode_reset
import tweak_alpha.shared.generated.resources.text_dex2oat_mode_reset_summary
import tweak_alpha.shared.generated.resources.text_dex2oat_mode_speed
import tweak_alpha.shared.generated.resources.text_dex2oat_mode_speed_profile
import tweak_alpha.shared.generated.resources.text_dex2oat_mode_speed_profile_summary
import tweak_alpha.shared.generated.resources.text_dex2oat_mode_speed_summary

enum class Dex2oatMode {
    SpeedProfile,
    Speed,
    Everything,
    Reset,
    Compact,
    ;

    val title: StringResource
        get() = when (this) {
            SpeedProfile -> Res.string.text_dex2oat_mode_speed_profile
            Speed -> Res.string.text_dex2oat_mode_speed
            Everything -> Res.string.text_dex2oat_mode_everything
            Reset -> Res.string.text_dex2oat_mode_reset
            Compact -> Res.string.text_dex2oat_mode_compact
        }

    val summary: StringResource
        get() = when (this) {
            SpeedProfile -> Res.string.text_dex2oat_mode_speed_profile_summary
            Speed -> Res.string.text_dex2oat_mode_speed_summary
            Everything -> Res.string.text_dex2oat_mode_everything_summary
            Reset -> Res.string.text_dex2oat_mode_reset_summary
            Compact -> Res.string.text_dex2oat_mode_compact_summary
        }

    fun command(): String = when (this) {
        SpeedProfile -> "cmd package compile -m speed-profile -f -a"
        Speed -> "cmd package compile -m speed -f -a"
        Everything -> "cmd package compile -m everything -f -a"
        Reset -> "cmd package compile --reset -a"
        Compact -> "cmd package compile -m space-profile -f -a || cmd package compile -m space -f -a"
    }
}

fun dex2oatMode(id: String): Dex2oatMode? =
    Dex2oatMode.entries.firstOrNull { it.name == id }

internal const val DEX2OAT_MIN_SDK = 24
internal const val DEX2OAT_DONE_MARK = "DEX2OAT_DONE:"

/**
 * 与 vtools [DexCompileAddin.isSupport] 一致：`cmd package compile` 从 Android 7.0 起可用。
 */
internal fun dex2oatSupported(sdkInt: Int = SDK_INT): Boolean = sdkInt >= DEX2OAT_MIN_SDK

internal fun parseDex2oatExit(output: String): Int? =
    output.lineSequence().mapNotNull { line ->
        val trimmed = line.trim()
        trimmed.takeIf { it.startsWith(DEX2OAT_DONE_MARK) }
            ?.removePrefix(DEX2OAT_DONE_MARK)
            ?.toIntOrNull()
    }.lastOrNull()

internal fun dex2oatCommandScript(mode: Dex2oatMode): String =
    "${mode.command()}\necho ${DEX2OAT_DONE_MARK}$?"
