package io.github.lumkit.tweak.common.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext

@Composable
fun WallpaperLayer(
    path: String?,
    alpha: Float,
    blur: Float,
    dim: Float,
    modifier: Modifier = Modifier,
) {
    val context = LocalPlatformContext.current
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
        if (dim > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = dim)),
            )
        }
    }
}
