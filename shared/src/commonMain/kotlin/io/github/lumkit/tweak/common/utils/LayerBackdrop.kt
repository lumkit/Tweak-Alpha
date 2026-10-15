package io.github.lumkit.tweak.common.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import io.github.lumkit.tweak.ThemeViewModel
import io.github.lumkit.tweak.common.component.wallpaperImageModel
import io.github.lumkit.tweak.model.wallpaperDisplayedDim
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun rememberLayerBackdropColor(
    drawWallpaper: Boolean = true,
): LayerBackdrop {
    val drawState = remember { BackdropWallpaperDraw() }
    drawState.background = MiuixTheme.colorScheme.surface

    val viewModel = viewModel { ThemeViewModel() }
    val enabled by viewModel.enabledBackgroundImage.collectAsStateWithLifecycle()
    val path by viewModel.backgroundImagePath.collectAsStateWithLifecycle()
    val alpha by viewModel.wallpaperAlpha.collectAsStateWithLifecycle()
    val blur by viewModel.wallpaperBlur.collectAsStateWithLifecycle()
    val dim by viewModel.wallpaperDim.collectAsStateWithLifecycle()
    val isDark by viewModel.isDark.collectAsStateWithLifecycle()
    val context = LocalPlatformContext.current
    val imagePath = path
    val active = drawWallpaper && enabled && !imagePath.isNullOrBlank()
    val model = remember(imagePath, blur, context, active) {
        if (!active || imagePath.isNullOrBlank()) {
            null
        } else {
            wallpaperImageModel(context, imagePath, blur)
        }
    }
    val painter = rememberAsyncImagePainter(
        model = model,
        contentScale = ContentScale.Crop,
    )
    drawState.painter = if (active) painter else null
    drawState.alpha = alpha
    drawState.dim = wallpaperDisplayedDim(dim, isDark)

    val onDraw = remember<(ContentDrawScope.() -> Unit)>(drawState) {
        {
            drawRect(drawState.background)
            val image = drawState.painter
            if (image != null) {
                with(image) {
                    draw(size = size, alpha = drawState.alpha)
                }
                val dimAmount = drawState.dim
                if (dimAmount > 0f) {
                    drawRect(Color.Black.copy(alpha = dimAmount))
                }
            }
            drawContent()
        }
    }
    return rememberLayerBackdrop(onDraw = onDraw)
}

private class BackdropWallpaperDraw {
    var background by mutableStateOf(Color.Unspecified)
    var painter by mutableStateOf<Painter?>(null)
    var alpha by mutableStateOf(1f)
    var dim by mutableStateOf(0f)
}
