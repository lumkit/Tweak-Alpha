package io.github.lumkit.tweak.ui.screen.settings.wallpaper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import io.github.lumkit.tweak.navigation.LocalNavigator
import io.github.lumkit.tweak.navigation.Screen
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class WallpaperCropLauncher internal constructor(
    private val onLaunch: (String) -> Unit,
) {
    fun launch(source: String) {
        onLaunch(source)
    }
}

@Composable
fun rememberWallpaperCropLauncher(
    onCropped: (String) -> Unit,
): WallpaperCropLauncher {
    val navigator = LocalNavigator.current
    val requestId = remember { UUID.randomUUID().toString() }
    val onCroppedState = rememberUpdatedState(onCropped)

    DisposableEffect(requestId) {
        WallpaperCropResultRegistry.register(requestId) { path ->
            onCroppedState.value(path)
        }
        onDispose {
            WallpaperCropResultRegistry.unregister(requestId)
        }
    }

    return remember(navigator, requestId, onCroppedState) {
        WallpaperCropLauncher { source ->
            WallpaperCropResultRegistry.register(requestId) { path ->
                onCroppedState.value(path)
            }
            WallpaperCropResultRegistry.markPending(requestId)
            navigator.navigate(Screen.WallpaperCrop(requestId = requestId, source = source))
        }
    }
}

internal object WallpaperCropResultRegistry {
    private val callbacks = ConcurrentHashMap<String, (String) -> Unit>()
    private val pending = ConcurrentHashMap.newKeySet<String>()

    fun register(requestId: String, callback: (String) -> Unit) {
        callbacks[requestId] = callback
    }

    fun markPending(requestId: String) {
        pending.add(requestId)
    }

    fun unregister(requestId: String) {
        if (requestId in pending) return
        callbacks.remove(requestId)
    }

    fun deliver(requestId: String, path: String) {
        pending.remove(requestId)
        callbacks.remove(requestId)?.invoke(path)
    }
}
