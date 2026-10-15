package io.github.lumkit.tweak.common.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import io.github.lumkit.tweak.ThemeViewModel
import io.github.lumkit.tweak.model.wallpaperDisplayedDim

@Composable
fun WallpaperLayer(
    path: String?,
    alpha: Float,
    blur: Float,
    dim: Float,
    modifier: Modifier = Modifier,
) {
    val context = LocalPlatformContext.current
    val isDark by viewModel { ThemeViewModel() }.isDark.collectAsStateWithLifecycle()
    val shownDim = wallpaperDisplayedDim(dim, isDark)
    val model = remember(path, blur, context) {
        if (path.isNullOrBlank()) {
            null
        } else {
            wallpaperImageModel(context, path, blur)
        }
    }
    Box(modifier) {
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { this.alpha = alpha },
            )
        }
        if (shownDim > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = shownDim)),
            )
        }
    }
}
