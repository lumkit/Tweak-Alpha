package io.github.lumkit.tweak.common.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberContentBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import io.github.lumkit.tweak.ThemeViewModel
import top.yukonga.miuix.kmp.basic.FabPosition
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.ToolbarPosition
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost

@Composable
expect fun rememberScreenCornerRadius(): Int

@Composable
fun ScreenSurface(
    modifier: Modifier = Modifier,
    transparentBackground: Boolean = false,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val screenCornerRadius = rememberScreenCornerRadius()
    val radius = remember(screenCornerRadius) { with(density) { screenCornerRadius.toDp() } }
    Surface(
        modifier = modifier.squircleClip(
            cornerRadius = radius,
        ),
        color = if (!transparentBackground) MiuixTheme.colorScheme.surface else Color.Transparent,
    ) {
        content()
    }
}

/**
 * 页面内容的录制层（单层 backdrop）。
 *
 * 玻璃组件通过它采样“身后”的滚动内容；它只录制内容本身，不含壁纸和底色。
 */
val LocalBackdrop = staticCompositionLocalOf<LayerBackdrop> { error("not backdrop provided.") }

/**
 * 单独录制的壁纸层。
 *
 * 卡片等只需要模糊壁纸的玻璃直接采样这一层，避免读到正在录制的内容层。
 */
val LocalWallpaperBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

/**
 * 玻璃的下层：系统底色 + 壁纸。
 *
 * 内容层不含背景，顶栏、底栏这类玻璃需要把 [LocalBackdrop] 和它合成，
 * 才是完整的“背景 + 内容”（对应 AndroidLiquidGlass 的嵌套 backdrop）。
 */
val LocalGlassUnderlay = staticCompositionLocalOf<Backdrop?> { null }

/**
 * 当前页面是否真的显示了壁纸（壁纸功能开启且页面没有强制关闭壁纸）。
 *
 * 不支持 RenderEffect 的设备靠它把玻璃底色降到 60% 不透明度，让壁纸透出来。
 */
val LocalWallpaperVisible = staticCompositionLocalOf { false }

@Composable
fun WallpaperScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    floatingActionButtonPosition: FabPosition = FabPosition.End,
    floatingToolbar: @Composable () -> Unit = {},
    floatingToolbarPosition: ToolbarPosition = ToolbarPosition.BottomCenter,
    snackbarHost: @Composable () -> Unit = {},
    popupHost: @Composable () -> Unit = { MiuixPopupHost() },
    containerColor: Color = Color.Transparent,
    contentWindowInsets: WindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
    viewModel: ThemeViewModel = viewModel { ThemeViewModel() },
    showWallPaper: Boolean = true,
    content: @Composable (PaddingValues) -> Unit,
) {
    val backdrop = rememberContentBackdrop()
    val wallpaperBackdrop = rememberLayerBackdrop()

    val enabledBackgroundImage by viewModel.enabledBackgroundImage.collectAsStateWithLifecycle()
    val backGroundImagePath by viewModel.backgroundImagePath.collectAsStateWithLifecycle()
    val wallpaperAlpha by viewModel.wallpaperAlpha.collectAsStateWithLifecycle()
    val wallpaperBlur by viewModel.wallpaperBlur.collectAsStateWithLifecycle()
    val wallpaperDim by viewModel.wallpaperDim.collectAsStateWithLifecycle()

    val baseColor = MiuixTheme.colorScheme.surface
    val baseOnDraw: DrawScope.() -> Unit = remember(baseColor) {
        { drawRect(baseColor) }
    }
    val baseBackdrop = rememberCanvasBackdrop(baseOnDraw)
    val glassUnderlay = rememberCombinedBackdrop(baseBackdrop, wallpaperBackdrop)
    val wallpaperVisible = enabledBackgroundImage && showWallPaper

    CompositionLocalProvider(
        LocalBackdrop provides backdrop,
        LocalWallpaperBackdrop provides wallpaperBackdrop,
        LocalGlassUnderlay provides glassUnderlay,
        LocalWallpaperVisible provides wallpaperVisible,
    ) {
        Scaffold(
            modifier = modifier,
            topBar = topBar,
            bottomBar = bottomBar,
            floatingActionButton = floatingActionButton,
            floatingActionButtonPosition = floatingActionButtonPosition,
            floatingToolbar = floatingToolbar,
            floatingToolbarPosition = floatingToolbarPosition,
            snackbarHost = snackbarHost,
            popupHost = popupHost,
            containerColor = containerColor,
            contentWindowInsets = contentWindowInsets,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AnimatedContent(
                    targetState = enabledBackgroundImage && showWallPaper,
                    transitionSpec = { fadeIn().togetherWith(fadeOut()) }
                ) { enabled ->
                    if (enabled) {
                        WallpaperLayer(
                            path = backGroundImagePath,
                            alpha = wallpaperAlpha,
                            blur = wallpaperBlur,
                            dim = wallpaperDim,
                            modifier = Modifier.fillMaxSize().layerBackdrop(wallpaperBackdrop),
                        )
                    } else {
                        // 关闭壁纸时录制一次空图层，清掉上一次残留的壁纸内容
                        Box(modifier = Modifier.fillMaxSize().layerBackdrop(wallpaperBackdrop))
                    }
                }
            }

            content(it)
        }
    }
}
