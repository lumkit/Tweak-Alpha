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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import io.github.lumkit.tweak.ThemeViewModel
import io.github.lumkit.tweak.common.utils.isAdvancedBackdropEffectSupported
import io.github.lumkit.tweak.common.utils.rememberLayerBackdropColor
import top.yukonga.miuix.kmp.basic.FabPosition
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.ToolbarPosition
import top.yukonga.miuix.kmp.basic.TopAppBar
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

val LocalBackdrop = staticCompositionLocalOf<LayerBackdrop> { error("not backdrop provided.") }

/**
 * 壁纸单独录制的一层。卡片可以模糊这一层。
 * 页面内容录进 [LocalBackdrop]，卡片如果再去模糊那一层，会在录制过程中读取同一张显存。
 */
val LocalWallpaperBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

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
    layerBackdrop: LayerBackdrop? = null,
    viewModel: ThemeViewModel = viewModel { ThemeViewModel() },
    showWallPaper: Boolean = true,
    content: @Composable (PaddingValues) -> Unit,
) {
    val backdrop = layerBackdrop ?: rememberLayerBackdropColor(drawWallpaper = showWallPaper)
    val wallpaperBackdrop = rememberLayerBackdrop()

    val enabledBackgroundImage by viewModel.enabledBackgroundImage.collectAsStateWithLifecycle()
    val backGroundImagePath by viewModel.backgroundImagePath.collectAsStateWithLifecycle()
    val wallpaperAlpha by viewModel.wallpaperAlpha.collectAsStateWithLifecycle()
    val wallpaperBlur by viewModel.wallpaperBlur.collectAsStateWithLifecycle()
    val wallpaperDim by viewModel.wallpaperDim.collectAsStateWithLifecycle()

    CompositionLocalProvider(
        LocalBackdrop provides backdrop,
        LocalWallpaperBackdrop provides wallpaperBackdrop,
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(wallpaperBackdrop),
            ) {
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
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            content(it)
        }
    }
}

@Composable
private fun Topbar(
    title: String,
    scrollBehavior: ScrollBehavior,
    backdrop: LayerBackdrop,
) {
    val advancedBackdropEffectSupported = remember { isAdvancedBackdropEffectSupported() }
    val background = MiuixTheme.colorScheme.surface

    TopAppBar(
        title = title,
        scrollBehavior = scrollBehavior,
        color = if (advancedBackdropEffectSupported) {
            Color.Transparent
        } else {
            background
        },
        modifier = Modifier.fillMaxWidth()
            .glassBlur(backdrop)
    )
}