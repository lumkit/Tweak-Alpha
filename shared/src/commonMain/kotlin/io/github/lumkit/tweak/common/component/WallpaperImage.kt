package io.github.lumkit.tweak.common.component

import coil3.PlatformContext

internal expect fun wallpaperImageModel(
    context: PlatformContext,
    path: String,
    blur: Float,
): Any
