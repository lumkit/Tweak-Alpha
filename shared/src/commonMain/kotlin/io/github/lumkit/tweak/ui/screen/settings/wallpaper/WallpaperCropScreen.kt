package io.github.lumkit.tweak.ui.screen.settings.wallpaper

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.shapes.Capsule
import com.kyant.shapes.copy
import io.github.lumkit.tweak.LocalSnackBarHostState
import io.github.lumkit.tweak.common.component.LocalBackdrop
import io.github.lumkit.tweak.common.component.ScreenSurface
import io.github.lumkit.tweak.common.component.TopBar
import io.github.lumkit.tweak.common.component.WallpaperScaffold
import io.github.lumkit.tweak.common.component.rememberScreenCornerRadius
import io.github.lumkit.tweak.model.WallpaperCropRect
import io.github.lumkit.tweak.model.WallpaperImageSize
import io.github.lumkit.tweak.model.centerWallpaperCrop
import io.github.lumkit.tweak.model.cropWallpaper
import io.github.lumkit.tweak.model.deletePrivateWallpaper
import io.github.lumkit.tweak.model.moveWallpaperCrop
import io.github.lumkit.tweak.model.readWallpaperImageSize
import io.github.lumkit.tweak.model.wallpaperCoverScale
import io.github.lumkit.tweak.model.wallpaperCropFrameSize
import io.github.lumkit.tweak.model.wallpaperVisibleCrop
import io.github.lumkit.tweak.navigation.LocalNavigator
import io.github.lumkit.tweak.navigation.Screen
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.window.WindowDialog
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme
import tweak_alpha.shared.generated.resources.Res
import tweak_alpha.shared.generated.resources.text_dialog_confirm
import tweak_alpha.shared.generated.resources.text_go_back
import tweak_alpha.shared.generated.resources.text_wallpaper_crop
import tweak_alpha.shared.generated.resources.text_wallpaper_crop_failed
import tweak_alpha.shared.generated.resources.text_wallpaper_cropping
import kotlin.math.roundToInt

@Composable
fun WallpaperCropScreen(route: Screen.WallpaperCrop) {
    val navigator = LocalNavigator.current
    val snackbarHostState = LocalSnackBarHostState.current
    val scrollBehavior = MiuixScrollBehavior()
    val scope = rememberCoroutineScope()
    val failed = stringResource(Res.string.text_wallpaper_crop_failed)
    val backState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    var imageSize by remember { mutableStateOf<WallpaperImageSize?>(null) }
    var crop by remember { mutableStateOf<WallpaperCropRect?>(null) }
    var cropping by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }

    fun cancel() {
        if (cropping || finished) return
        finished = true
        deletePrivateWallpaper(route.source)
        navigator.goBack()
    }

    NavigationBackHandler(
        state = backState,
        isBackEnabled = !cropping,
        onBackCompleted = { cancel() },
    )

    LaunchedEffect(route.source) {
        imageSize = runCatching { readWallpaperImageSize(route.source) }.getOrElse {
            snackbarHostState.showSnackbar(failed)
            finished = true
            deletePrivateWallpaper(route.source)
            navigator.goBack()
            null
        }
    }

    WindowDialog(
        show = cropping,
        enableWindowDim = true,
        onDismissRequest = null,
    ) {
        val blockBackState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
        NavigationBackHandler(
            state = blockBackState,
            isBackEnabled = cropping,
            onBackCompleted = {},
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfiniteProgressIndicator()
            Text(
                text = stringResource(Res.string.text_wallpaper_cropping),
                style = MiuixTheme.textStyles.main,
                textAlign = TextAlign.Center,
            )
        }
    }

    ScreenSurface {
        WallpaperScaffold(
            topBar = {
                val backdrop = LocalBackdrop.current
                TopBar(
                    title = stringResource(Res.string.text_wallpaper_crop),
                    scrollBehavior = scrollBehavior,
                    backdrop = backdrop,
                    navigationIcon = {
                        IconButton(onClick = ::cancel, enabled = !cropping) {
                            Icon(
                                MiuixIcons.Back,
                                contentDescription = stringResource(Res.string.text_go_back),
                            )
                        }
                    },
                    actions = {
                        val currentCrop = crop
                        Button(
                            onClick = {
                                if (cropping || currentCrop == null) return@Button
                                cropping = true
                                scope.launch {
                                    val path = runCatching {
                                        cropWallpaper(
                                            uri = route.source,
                                            crop = currentCrop,
                                            now = System.currentTimeMillis(),
                                        )
                                    }.getOrNull()
                                    if (path == null) {
                                        cropping = false
                                        snackbarHostState.showSnackbar(failed)
                                    } else {
                                        finished = true
                                        deletePrivateWallpaper(route.source)
                                        WallpaperCropResultRegistry.deliver(route.requestId, path)
                                        navigator.goBack()
                                    }
                                }
                            },
                            enabled = !cropping && currentCrop != null,
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            Text(stringResource(Res.string.text_dialog_confirm))
                        }
                    },
                )
            },
            showWallPaper = false,
        ) { padding ->
            val backdrop = LocalBackdrop.current
            val size = imageSize
            Box(
                modifier = Modifier
                    .layerBackdrop(backdrop)
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (size != null) {
                    WallpaperCropFrame(
                        source = route.source,
                        imageSize = size,
                        onCropChange = { crop = it },
                    )
                }
            }
        }
    }
}

@Composable
private fun WallpaperCropFrame(
    source: String,
    imageSize: WallpaperImageSize,
    onCropChange: (WallpaperCropRect) -> Unit,
) {
    val density = LocalDensity.current
    val windowInfo = LocalWindowInfo.current
    val screenCornerRadius = rememberScreenCornerRadius()
    val context = LocalPlatformContext.current
    val aspect = if (windowInfo.containerSize.width > 0 && windowInfo.containerSize.height > 0) {
        windowInfo.containerSize.width.toFloat() / windowInfo.containerSize.height.toFloat()
    } else {
        1f
    }
    BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val (frameWidthDp, frameHeightDp) = wallpaperCropFrameSize(
            availableWidth = maxWidth.value,
            availableHeight = maxHeight.value,
            aspectWidthOverHeight = aspect,
        )
        val frameWidth = frameWidthDp.dp
        val frameHeight = frameHeightDp.dp
        val frameWidthPx = with(density) { frameWidth.toPx() }
        val frameHeightPx = with(density) { frameHeight.toPx() }
        val radius = remember(screenCornerRadius, density, windowInfo, frameWidth) {
            with(density) {
                val windowWidth = windowInfo.containerSize.width
                if (windowWidth <= 0) return@with 16.dp
                val scaled = (screenCornerRadius * frameWidth.roundToPx() / windowWidth).toDp()
                max(4.dp, scaled)
            }
        }
        val shape = Capsule().copy(cornerRadius = radius)
        var gesture by remember(imageSize, frameWidthPx, frameHeightPx) {
            mutableStateOf(
                centerWallpaperCrop(
                    frameWidth = frameWidthPx,
                    frameHeight = frameHeightPx,
                    imageWidth = imageSize.width.toFloat(),
                    imageHeight = imageSize.height.toFloat(),
                ),
            )
        }
        val scale = wallpaperCoverScale(
            frameWidth = frameWidthPx,
            frameHeight = frameHeightPx,
            imageWidth = imageSize.width.toFloat(),
            imageHeight = imageSize.height.toFloat(),
        ) * gesture.zoom
        val displayWidthPx = imageSize.width * scale
        val displayHeightPx = imageSize.height * scale
        LaunchedEffect(gesture, frameWidthPx, frameHeightPx, imageSize) {
            onCropChange(
                wallpaperVisibleCrop(
                    frameWidth = frameWidthPx,
                    frameHeight = frameHeightPx,
                    imageWidth = imageSize.width.toFloat(),
                    imageHeight = imageSize.height.toFloat(),
                    gesture = gesture,
                ),
            )
        }
        Box(
            modifier = Modifier
                .size(frameWidth, frameHeight)
                .clip(shape)
                .border(1.dp, MiuixTheme.colorScheme.outline, shape)
                .background(MiuixTheme.colorScheme.surfaceContainer)
                .pointerInput(imageSize, frameWidthPx, frameHeightPx) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        gesture = moveWallpaperCrop(
                            frameWidth = frameWidthPx,
                            frameHeight = frameHeightPx,
                            imageWidth = imageSize.width.toFloat(),
                            imageHeight = imageSize.height.toFloat(),
                            current = gesture,
                            centroidX = centroid.x,
                            centroidY = centroid.y,
                            panX = pan.x,
                            panY = pan.y,
                            zoomChange = zoom,
                        )
                    }
                },
        ) {
            AsyncImage(
                model = remember(source, context) {
                    ImageRequest.Builder(context)
                        .data(source)
                        .allowHardware(false)
                        .build()
                },
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.layout { measurable, constraints ->
                    val placeable = measurable.measure(
                        Constraints.fixed(
                            displayWidthPx.roundToInt().coerceAtLeast(1),
                            displayHeightPx.roundToInt().coerceAtLeast(1),
                        ),
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(gesture.offsetX.roundToInt(), gesture.offsetY.roundToInt())
                    }
                },
            )
        }
    }
}
