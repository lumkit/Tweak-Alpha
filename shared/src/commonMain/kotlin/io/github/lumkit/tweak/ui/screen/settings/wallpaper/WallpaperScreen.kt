package io.github.lumkit.tweak.ui.screen.settings.wallpaper

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import coil3.compose.AsyncImage
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.shapes.Capsule
import com.kyant.shapes.copy
import io.github.lumkit.tweak.LocalSnackBarHostState
import io.github.lumkit.tweak.common.component.AlertDialog
import io.github.lumkit.tweak.common.component.LocalBackdrop
import io.github.lumkit.tweak.common.component.LocalWallpaperBackdrop
import io.github.lumkit.tweak.common.component.LocalWallpaperVisible
import io.github.lumkit.tweak.common.component.ScreenSurface
import io.github.lumkit.tweak.common.component.TopBar
import io.github.lumkit.tweak.common.component.WallpaperLayer
import io.github.lumkit.tweak.common.component.WallpaperScaffold
import io.github.lumkit.tweak.common.component.rememberScreenCornerRadius
import io.github.lumkit.tweak.common.component.rememberWallpaperGlass
import io.github.lumkit.tweak.common.utils.formatDateTime
import io.github.lumkit.tweak.model.WALLPAPER_ALPHA_MAX
import io.github.lumkit.tweak.model.WALLPAPER_ALPHA_MIN
import io.github.lumkit.tweak.model.WALLPAPER_BLUR_MAX
import io.github.lumkit.tweak.model.WALLPAPER_BLUR_MIN
import io.github.lumkit.tweak.model.WALLPAPER_DIM_MAX
import io.github.lumkit.tweak.model.WALLPAPER_DIM_MIN
import io.github.lumkit.tweak.model.WallpaperHistoryEntry
import io.github.lumkit.tweak.model.rememberOpenGallery
import io.github.lumkit.tweak.navigation.LocalNavigator
import io.github.lumkit.tweak.navigation.Screen
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.ToolbarPosition
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.menu.OverlayDropdownMenu
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import tweak_alpha.shared.generated.resources.Res
import tweak_alpha.shared.generated.resources.text_choose_wallpaper
import tweak_alpha.shared.generated.resources.text_choose_wallpaper_file
import tweak_alpha.shared.generated.resources.text_dialog_confirm
import tweak_alpha.shared.generated.resources.text_go_back
import tweak_alpha.shared.generated.resources.text_use_sys_wp
import tweak_alpha.shared.generated.resources.text_wallpaper
import tweak_alpha.shared.generated.resources.text_wallpaper_alpha
import tweak_alpha.shared.generated.resources.text_wallpaper_blur
import tweak_alpha.shared.generated.resources.text_wallpaper_dim
import tweak_alpha.shared.generated.resources.text_wallpaper_discard
import tweak_alpha.shared.generated.resources.text_wallpaper_enabled
import tweak_alpha.shared.generated.resources.text_wallpaper_enabled_summary
import tweak_alpha.shared.generated.resources.text_wallpaper_history
import tweak_alpha.shared.generated.resources.text_wallpaper_history_delete
import tweak_alpha.shared.generated.resources.text_wallpaper_history_delete_summary
import tweak_alpha.shared.generated.resources.text_wallpaper_history_empty
import tweak_alpha.shared.generated.resources.text_wallpaper_import_failed
import tweak_alpha.shared.generated.resources.text_wallpaper_missing
import tweak_alpha.shared.generated.resources.text_wallpaper_save
import tweak_alpha.shared.generated.resources.text_wallpaper_system_failed
import tweak_alpha.shared.generated.resources.text_wallpaper_unsaved

@Composable
fun WallpaperScreen(wallpaper: Screen.Wallpaper) {
    val scrollBehavior = MiuixScrollBehavior()
    val navigator = LocalNavigator.current
    val direction = LocalLayoutDirection.current

    val viewModel = viewModel { WallpaperViewModel() }
    val scope = rememberCoroutineScope()
    val dirty by viewModel.dirty.collectAsStateWithLifecycle()
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    var showLeaveDialog by remember { mutableStateOf(false) }
    val backState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)

    fun tryLeave() {
        if (dirty) showLeaveDialog = true else navigator.goBack()
    }

    NavigationBackHandler(
        state = backState,
        isBackEnabled = dirty && !showLeaveDialog,
        onBackCompleted = { showLeaveDialog = true },
    )

    AlertDialog(
        show = showLeaveDialog,
        summary = stringResource(Res.string.text_wallpaper_unsaved),
        confirmText = stringResource(Res.string.text_wallpaper_save),
        cancelText = stringResource(Res.string.text_wallpaper_discard),
        onDismissRequest = { showLeaveDialog = false },
        onConfirm = {
            showLeaveDialog = false
            scope.launch {
                viewModel.save()
                navigator.goBack()
            }
        },
        onCancel = {
            showLeaveDialog = false
            scope.launch {
                viewModel.discardDraft()
                navigator.goBack()
            }
        },
    )

    ScreenSurface {
        WallpaperScaffold(
            topBar = {
                val backdrop = LocalBackdrop.current
                TopBar(
                    title = stringResource(Res.string.text_wallpaper),
                    scrollBehavior = scrollBehavior,
                    backdrop = backdrop,
                    navigationIcon = {
                        IconButton(onClick = ::tryLeave) {
                            Icon(
                                MiuixIcons.Back,
                                contentDescription = stringResource(Res.string.text_go_back),
                            )
                        }
                    },
                    actions = {
                        if (dirty) {
                            Button(
                                onClick = { scope.launch { viewModel.save() } },
                                enabled = !saving,
                                colors = ButtonDefaults.buttonColorsPrimary(),
                            ) {
                                Text(stringResource(Res.string.text_wallpaper_save))
                            }
                        }
                    },
                )
            },
            showWallPaper = false,
            floatingToolbarPosition = ToolbarPosition.BottomEnd,
        ) { padding ->
            val backdrop = LocalBackdrop.current

            val contentPadding = remember(padding, direction) {
                PaddingValues(
                    start = padding.calculateStartPadding(direction) + 16.dp,
                    top = padding.calculateTopPadding() + 12.dp,
                    end = padding.calculateEndPadding(direction) + 16.dp,
                    bottom = padding.calculateBottomPadding() + 16.dp,
                )
            }

            LazyColumn(
                modifier = Modifier
                    .layerBackdrop(backdrop)
                    .fillMaxSize()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = contentPadding,
            ) {
                previewContent(viewModel)

                item {
                    Spacer(modifier = Modifier.height(24.dp))
                }

                item {
                    WallpaperControls(viewModel)
                }
            }
        }
    }
}

private fun LazyListScope.previewContent(viewModel: WallpaperViewModel) {

    item {
        WallpaperPreview(viewModel)
    }

}

@Composable
private fun WallpaperPreview(viewModel: WallpaperViewModel) {
    val density = LocalDensity.current
    val screenCornerRadius = rememberScreenCornerRadius()
    val windowInfo = LocalWindowInfo.current
    val previewWidth = 180.dp
    val previewHeight = wallpaperPreviewHeight(
        previewWidth = previewWidth,
        screenWidthPx = windowInfo.containerSize.width,
        screenHeightPx = windowInfo.containerSize.height,
    )
    val radius = remember(screenCornerRadius, density, windowInfo, previewWidth) {
        with(density) {
            val radius =
                (screenCornerRadius * previewWidth.roundToPx() / windowInfo.containerSize.width).toDp()
            max(4.dp, radius)
        }
    }

    val draft by viewModel.draft.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.clip(
                Capsule().copy(cornerRadius = radius)
            )
                .width(previewWidth)
                .height(previewHeight)
                .border(
                    width = 1.dp,
                    color = MiuixTheme.colorScheme.outline,
                    shape = Capsule().copy(cornerRadius = radius)
                )
                .background(MiuixTheme.colorScheme.surfaceContainer)
        ) {
            val backdrop = rememberLayerBackdrop()

            CompositionLocalProvider(
                LocalWallpaperBackdrop provides backdrop,
                LocalWallpaperVisible provides true,
            ) {
                WallpaperLayer(
                    path = draft.path,
                    alpha = draft.alpha,
                    blur = draft.blur,
                    dim = draft.dim,
                    modifier = Modifier.fillMaxSize()
                        .layerBackdrop(backdrop),
                )

                PreviewGrid(radius)
            }
        }
    }
}

@Composable
private fun PreviewGrid(radius: Dp) {
    var show by remember { mutableStateOf(true) }

    val alpha by animateFloatAsState(
        targetValue = if (show) {
            1f
        } else {
            0f
        },
        animationSpec = tween(durationMillis = 1000)
    )
    val glass = rememberWallpaperGlass(
        color = MiuixTheme.colorScheme.surfaceContainer.copy(.9f),
        shape = Capsule().copy(cornerRadius = 8.dp)
    )

    Box(
        modifier = Modifier.fillMaxSize()
            .clickable(
                indication = null,
                interactionSource = null,
            ) {
                show = !show
            }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .alpha(alpha)
                .padding(vertical = radius + 16.dp, horizontal = 16.dp),
        ) {
            val columns = 4
            val rows = 7
            val gap = 8.dp
            val side = min(
                (maxWidth - gap * (columns - 1)) / columns,
                (maxHeight - gap * (rows - 1)) / rows,
            ).coerceAtLeast(0.dp)
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                repeat(rows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        repeat(columns) {
                            Card(
                                modifier = Modifier
                                    .size(side)
                                    .then(glass.modifier),
                                colors = CardDefaults.defaultColors(color = glass.color),
                                cornerRadius = 8.dp,
                            ) {}
                        }
                    }
                }
            }
        }
    }
}

internal fun wallpaperPreviewHeight(
    previewWidth: Dp,
    screenWidthPx: Int,
    screenHeightPx: Int,
): Dp {
    if (screenWidthPx <= 0 || screenHeightPx <= 0) return previewWidth
    return previewWidth * (screenHeightPx.toFloat() / screenWidthPx.toFloat())
}

@Composable
private fun WallpaperControls(viewModel: WallpaperViewModel) {
    val snackbarHostState = LocalSnackBarHostState.current
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    var showHistory by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<WallpaperHistoryEntry?>(null) }
    var sliderBlur by remember(draft.blur) { mutableStateOf(draft.blur) }
    val importFailed = stringResource(Res.string.text_wallpaper_import_failed)
    val systemFailed = stringResource(Res.string.text_wallpaper_system_failed)
    val missing = stringResource(Res.string.text_wallpaper_missing)
    val chooseFile = stringResource(Res.string.text_choose_wallpaper_file)
    val useSystemWallpaper = stringResource(Res.string.text_use_sys_wp)

    val openCrop = rememberWallpaperCropLauncher { path ->
        viewModel.useCroppedWallpaper(path)
    }
    val openGallery = rememberOpenGallery { uri ->
        viewModel.stageGallery(uri, openCrop::launch)
    }

    LaunchedEffect(viewModel) {
        viewModel.notice.collect { notice ->
            val message = when (notice) {
                WallpaperNotice.ImportFailed -> importFailed
                WallpaperNotice.SystemFailed -> systemFailed
                WallpaperNotice.Missing -> missing
            }
            snackbarHostState.showSnackbar(message)
        }
    }

    val glass = rememberWallpaperGlass()
    Card(
        modifier = glass.modifier,
        colors = CardDefaults.defaultColors(color = glass.color),
    ) {
        SwitchPreference(
            title = stringResource(Res.string.text_wallpaper_enabled),
            summary = stringResource(Res.string.text_wallpaper_enabled_summary),
            checked = draft.enabled,
            onCheckedChange = viewModel::setEnabled,
        )
        OverlayDropdownMenu(
            title = stringResource(Res.string.text_choose_wallpaper),
            entry = DropdownEntry(
                items = listOf(
                    DropdownItem(
                        text = chooseFile,
                        onClick = {
                            if (busy) return@DropdownItem
                            openGallery()
                        },
                        selected = false,
                    ),
                    DropdownItem(
                        text = useSystemWallpaper,
                        onClick = {
                            if (busy) return@DropdownItem
                            viewModel.importSystemWallpaper()
                        },
                        selected = false,
                    ),
                ),
            ),
        )
        SliderPreference(
            value = draft.alpha,
            onValueChange = viewModel::setAlpha,
            title = stringResource(Res.string.text_wallpaper_alpha),
            valueRange = WALLPAPER_ALPHA_MIN..WALLPAPER_ALPHA_MAX,
            endActions = {
                Text(text = "${(draft.alpha * 100).toInt()}%")
            },
        )
        SliderPreference(
            value = sliderBlur,
            onValueChange = { sliderBlur = it },
            onValueChangeFinished = { viewModel.setBlur(sliderBlur) },
            title = stringResource(Res.string.text_wallpaper_blur),
            valueRange = WALLPAPER_BLUR_MIN..WALLPAPER_BLUR_MAX,
            endActions = {
                Text(text = "${(sliderBlur * 100).toInt()}%")
            },
        )
        SliderPreference(
            value = draft.dim,
            onValueChange = viewModel::setDim,
            title = stringResource(Res.string.text_wallpaper_dim),
            valueRange = WALLPAPER_DIM_MIN..WALLPAPER_DIM_MAX,
            endActions = {
                Text(text = "${(draft.dim * 100).toInt()}%")
            },
        )
        ArrowPreference(
            title = stringResource(Res.string.text_wallpaper_history),
            onClick = { showHistory = true },
        )
    }

    OverlayBottomSheet(
        show = showHistory,
        title = stringResource(Res.string.text_wallpaper_history),
        startAction = {
            IconButton(onClick = { showHistory = false }) {
                Icon(
                    imageVector = MiuixIcons.Close,
                    contentDescription = stringResource(Res.string.text_go_back),
                )
            }
        },
        onDismissRequest = { showHistory = false },
    ) {
        LazyColumn(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .fillMaxWidth()
                .heightIn(max = 520.dp),
        ) {
            if (history.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(Res.string.text_wallpaper_history_empty),
                            color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        )
                    }
                }
            } else {
                items(history, key = { it.path }) { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.selectHistory(entry)
                                showHistory = false
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AsyncImage(
                            model = entry.path,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.path.substringAfterLast('/'),
                                color = if (entry.path == draft.path) {
                                    MiuixTheme.colorScheme.primary
                                } else {
                                    MiuixTheme.colorScheme.onSurface
                                },
                            )
                            Text(
                                text = formatDateTime(entry.addedAt, "yyyy/MM/dd HH:mm"),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            )
                        }
                        IconButton(
                            onClick = { pendingDelete = entry },
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Close,
                                contentDescription = stringResource(Res.string.text_wallpaper_history_delete),
                            )
                        }
                    }
                }
            }
        }
    }

    AlertDialog(
        show = pendingDelete != null,
        title = stringResource(Res.string.text_wallpaper_history_delete),
        summary = stringResource(Res.string.text_wallpaper_history_delete_summary),
        confirmText = stringResource(Res.string.text_dialog_confirm),
        onDismissRequest = { pendingDelete = null },
        onConfirm = {
            pendingDelete?.let(viewModel::deleteHistory)
            pendingDelete = null
        },
        onCancel = { pendingDelete = null },
    )
}
