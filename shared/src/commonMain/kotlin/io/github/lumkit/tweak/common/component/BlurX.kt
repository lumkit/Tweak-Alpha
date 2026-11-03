package io.github.lumkit.tweak.common.component

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Rectangle
import com.kyant.shapes.copy
import io.github.lumkit.tweak.ThemeViewModel
import io.github.lumkit.tweak.common.utils.TweakDataStore
import io.github.lumkit.tweak.common.utils.isAdvancedBackdropEffectSupported
import io.github.lumkit.tweak.common.utils.isAdvancedRenderEffectSupported
import io.github.lumkit.tweak.model.AppearanceSettingsStore
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.sign

expect fun ImageBitmap.scale(width: Int, height: Int): ImageBitmap

@Composable
fun Modifier.glassBlur(
    backdrop: Backdrop,
    backgroundColor: Color = MiuixTheme.colorScheme.surface,
    shape: Shape = RoundedCornerShape(0.dp),
    shadow: Shadow = Shadow(radius = 0.dp)
) = composed {
    val themeViewModel = viewModel { ThemeViewModel() }
    val darkTheme by themeViewModel.isDark.collectAsStateWithLifecycle()
    val enabled by AppearanceSettingsStore.enabledBlur.collectAsStateWithLifecycle()
    val supported = remember { isAdvancedRenderEffectSupported() }
    val advancedBackdropEffectSupported = remember { isAdvancedBackdropEffectSupported() }
    val fallbackSurface = glassFallbackColor(backgroundColor)
    val enableWallpaperLiquidGlass by TweakDataStore.wallpaperLiquidGlassFlow().collectAsStateWithLifecycle(false)
    val luminance = if (darkTheme) .2f else .4f

    this.drawBackdrop(
        backdrop = rememberGlassBackdrop(backdrop),
        shape = {
            shape
        },
        effects = {
            val l = (luminance * 2f - 1f).let { sign(it) * it * it }
            if (enableWallpaperLiquidGlass && enabled) {
                colorControls(
                    brightness =
                        if (l > 0f) lerp(0.1f, 0.5f, l)
                        else lerp(0.1f, -0.2f, -l),
                    contrast =
                        if (l > 0f) lerp(1f, 0f, l)
                        else 1f,
                    saturation = 1.5f
                )
            }

            if (supported && enabled) {
                blur(
                    if (l > 0f) lerp(8f.dp.toPx(), 16f.dp.toPx(), l)
                    else lerp(8f.dp.toPx(), 2f.dp.toPx(), -l)
                )
            }
            if (advancedBackdropEffectSupported && enabled && enableWallpaperLiquidGlass) {
                lens(24f.dp.toPx(), size.minDimension / 2.5f, depthEffect = true, chromaticAberration = true)
            }
        },
        shadow = { shadow },
        onDrawSurface = {
            if (supported && enabled) {
                drawRect(backgroundColor.copy(.4f))
            } else {
                drawRect(fallbackSurface)
            }
        },
        highlight = {
            if (enableWallpaperLiquidGlass && enabled) {
                Highlight.Plain
            } else {
                null
            }
        },
    )
}

/**
 * 壁纸和模糊都开启时，用单独录制的壁纸层给卡片做 [glassBlur]。
 * 卡片在页面录制层里面，不能模糊 [LocalBackdrop]。
 *
 * 生效时 [WallpaperGlass.color] 为透明，模糊和半透明底色画在 [WallpaperGlass.modifier] 上。
 * 未生效时 modifier 为空；设备不支持模糊但显示了壁纸时，底色统一用 60% 不透明度，
 * 其余情况沿用传入的底色。
 */
@Composable
fun rememberWallpaperGlass(
    color: Color = MiuixTheme.colorScheme.surfaceContainer,
    shape: Shape = Rectangle.copy(cornerRadius = CardDefaults.CornerRadius),
    shadow: Shadow = Shadow(radius = 0.dp),
): WallpaperGlass {
    val wallpaperBackdrop = LocalWallpaperBackdrop.current
    val themeViewModel = viewModel { ThemeViewModel() }
    val wallpaperEnabled by themeViewModel.enabledBackgroundImage.collectAsStateWithLifecycle()
    val blurEnabled by AppearanceSettingsStore.enabledBlur.collectAsStateWithLifecycle()
    val renderEffectSupported = remember { isAdvancedRenderEffectSupported() }
    // 不支持模糊的设备上不再逐卡片录制壁纸层，直接用 60% 透明底色让壁纸透出来
    val backdrop = wallpaperBackdrop?.takeIf { wallpaperEnabled && blurEnabled && renderEffectSupported }
    return if (backdrop != null) {
        WallpaperGlass(
            active = true,
            modifier = Modifier.glassBlur(
                backdrop = backdrop,
                backgroundColor = color,
                shape = shape,
                shadow = shadow,
            ),
            color = Color.Transparent,
            shape = shape,
        )
    } else {
        WallpaperGlass(
            active = false,
            modifier = Modifier,
            color = glassFallbackColor(color),
            shape = shape,
        )
    }
}

/**
 * 不支持 RenderEffect 模糊的设备上，只要当前显示了壁纸，玻璃底色统一用 60% 不透明度，
 * 与“模糊”开关无关；其余情况保持传入颜色。
 */
@Composable
fun glassFallbackColor(color: Color): Color {
    val wallpaperVisible = LocalWallpaperVisible.current
    val renderEffectSupported = remember { isAdvancedRenderEffectSupported() }
    return if (!renderEffectSupported && wallpaperVisible) {
        color.copy(alpha = 0.6f)
    } else {
        color
    }
}

/**
 * 内容层不含壁纸和底色，直接采样会得到透明背景。
 *
 * 这里按 AndroidLiquidGlass 的嵌套 backdrop 做法，把内容层和“底色 + 壁纸”合成；
 * 卡片这类直接采样壁纸层的玻璃保持原样。
 */
@Composable
private fun rememberGlassBackdrop(backdrop: Backdrop): Backdrop {
    val underlay = LocalGlassUnderlay.current ?: return backdrop
    val contentBackdrop = LocalBackdrop.current
    if (backdrop !== contentBackdrop) {
        return backdrop
    }
    return rememberCombinedBackdrop(underlay, backdrop)
}

@Immutable
class WallpaperGlass(
    val active: Boolean,
    val modifier: Modifier,
    val color: Color,
    val shape: Shape,
)