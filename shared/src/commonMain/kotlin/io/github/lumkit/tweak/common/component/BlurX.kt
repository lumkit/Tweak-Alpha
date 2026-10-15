package io.github.lumkit.tweak.common.component

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.shadow.Shadow
import io.github.lumkit.tweak.ThemeViewModel
import io.github.lumkit.tweak.common.utils.isAdvancedBackdropEffectSupported
import io.github.lumkit.tweak.common.utils.isAdvancedRenderEffectSupported
import io.github.lumkit.tweak.model.AppearanceSettingsStore
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun Modifier.glassBlur(
    backdrop: Backdrop,
    backgroundColor: Color = MiuixTheme.colorScheme.surface,
    shape: Shape = RoundedCornerShape(0.dp),
    shadow: Shadow = Shadow(radius = 0.dp)
) = composed {
    val enabled by AppearanceSettingsStore.enabledBlur.collectAsStateWithLifecycle()
    val supported = remember { isAdvancedRenderEffectSupported() }
    val advancedBackdropEffectSupported = remember { isAdvancedBackdropEffectSupported() }

    this.drawBackdrop(
        backdrop = backdrop,
        shape = {
            shape
        },
        effects = {
            if (advancedBackdropEffectSupported && enabled) {
                vibrancy()
            }
            if (supported && enabled) {
                blur(8f.dp.toPx())
            }
            if (advancedBackdropEffectSupported && enabled) {
                lens(8f.dp.toPx(), 8f.dp.toPx())
            }
        },
        shadow = { shadow },
        onDrawSurface = {
            if (supported && enabled) {
                drawRect(backgroundColor.copy(.4f))
            } else {
                drawRect(backgroundColor)
            }
        },
        highlight = { null }
    )
}

/**
 * 壁纸和模糊都开启时，用单独录制的壁纸层给卡片做 [glassBlur]。
 * 卡片在页面录制层里面，不能模糊 [LocalBackdrop]。
 *
 * 生效时 [WallpaperGlass.color] 为透明，模糊和半透明底色画在 [WallpaperGlass.modifier] 上。
 * 未生效时 modifier 为空，[WallpaperGlass.color] 仍是传入的底色。
 */
@Composable
fun rememberWallpaperGlass(
    color: Color = MiuixTheme.colorScheme.surfaceContainer,
    shape: Shape = RoundedCornerShape(CardDefaults.CornerRadius),
    shadow: Shadow = Shadow(radius = 0.dp),
): WallpaperGlass {
    val wallpaperBackdrop = LocalWallpaperBackdrop.current
    val themeViewModel = viewModel { ThemeViewModel() }
    val wallpaperEnabled by themeViewModel.enabledBackgroundImage.collectAsStateWithLifecycle()
    val blurEnabled by AppearanceSettingsStore.enabledBlur.collectAsStateWithLifecycle()
    val backdrop = wallpaperBackdrop?.takeIf { wallpaperEnabled && blurEnabled }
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
            color = color,
            shape = shape,
        )
    }
}

@Immutable
class WallpaperGlass(
    val active: Boolean,
    val modifier: Modifier,
    val color: Color,
    val shape: Shape,
)