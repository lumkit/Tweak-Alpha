package io.github.lumkit.tweak.ui.screen.filePicker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.backdrops.layerBackdrop
import io.github.lumkit.tweak.LocalSnackBarHostState
import io.github.lumkit.tweak.common.Const
import io.github.lumkit.tweak.common.component.ScreenSurface
import io.github.lumkit.tweak.common.component.TopBar
import io.github.lumkit.tweak.common.utils.FileEntry
import io.github.lumkit.tweak.common.component.LocalBackdrop
import io.github.lumkit.tweak.navigation.LocalNavigator
import io.github.lumkit.tweak.navigation.Screen
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import io.github.lumkit.tweak.common.component.rememberWallpaperGlass
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import io.github.lumkit.tweak.common.component.WallpaperScaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import top.yukonga.miuix.kmp.icon.extended.ListView
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import tweak_alpha.shared.generated.resources.Res
import tweak_alpha.shared.generated.resources.ic_file
import tweak_alpha.shared.generated.resources.ic_folder
import tweak_alpha.shared.generated.resources.text_file_picker_confirm
import tweak_alpha.shared.generated.resources.text_file_picker_empty
import tweak_alpha.shared.generated.resources.text_file_picker_load_failed
import tweak_alpha.shared.generated.resources.text_file_picker_max_selection
import tweak_alpha.shared.generated.resources.text_file_picker_open_folder
import tweak_alpha.shared.generated.resources.text_file_picker_parent
import tweak_alpha.shared.generated.resources.text_file_picker_select_current_folder
import tweak_alpha.shared.generated.resources.text_file_picker_title_file
import tweak_alpha.shared.generated.resources.text_file_picker_title_files
import tweak_alpha.shared.generated.resources.text_file_picker_title_folder
import tweak_alpha.shared.generated.resources.text_file_picker_title_folders
import tweak_alpha.shared.generated.resources.text_go_back
import java.util.concurrent.atomic.AtomicBoolean
import androidx.compose.ui.graphics.Color

@Composable
fun FilePickerScreen(route: Screen.FilePicker) {
    val navigator = LocalNavigator.current
    val scrollBehavior = MiuixScrollBehavior()
    val direction = LocalLayoutDirection.current
    val density = LocalDensity.current

    val rootPath = remember { Const.Path.externalStorage.trimEnd('/') }
    var currentPath by remember { mutableStateOf(rootPath) }
    val listingScope = rememberCoroutineScope()
    val snackbarScope = rememberCoroutineScope()
    val hostState = LocalSnackBarHostState.current
    val listing = remember(listingScope) { DirectoryListing(listingScope) }
    val entries by listing.entries.collectAsStateWithLifecycle()
    val loading by listing.loading.collectAsStateWithLifecycle()
    val errorMessage by listing.errorMessage.collectAsStateWithLifecycle()
    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var buttonHeight by remember { mutableStateOf(0.dp) }
    val delivered = remember { AtomicBoolean(false) }

    // 用户未确认直接返回时清除 pending，避免回调永久滞留
    DisposableEffect(route.requestId) {
        onDispose {
            if (!delivered.get()) {
                FilePickerResultRegistry.clearPending(route.requestId)
            }
        }
    }

    val title = stringResource(
        when (route.action) {
            FilePickerAction.File -> Res.string.text_file_picker_title_file
            FilePickerAction.Files -> Res.string.text_file_picker_title_files
            FilePickerAction.Folder -> Res.string.text_file_picker_title_folder
            FilePickerAction.Folders -> Res.string.text_file_picker_title_folders
        }
    )

    LaunchedEffect(currentPath) {
        listing.load(currentPath)
    }

    val canGoUp = remember(currentPath) {
        currentPath != "/" && currentPath.isNotBlank()
    }
    val currentSelected = currentPath in selectedPaths
    val confirmEnabled = selectedPaths.isNotEmpty() &&
        !(route.maxSelection > 0 && selectedPaths.size > route.maxSelection)

    val togglePath: (String) -> Unit = { path ->
        val update = toggleFileSelection(
            current = selectedPaths,
            path = path,
            multiSelect = route.action.isMultiSelect,
            maxSelection = route.maxSelection,
        )
        selectedPaths = update.paths
        if (route.maxSelection > 0 && update.rejected) {
            snackbarScope.launch {
                hostState.showSnackbar(
                    getString(Res.string.text_file_picker_max_selection, route.maxSelection),
                )
            }
        }
    }

    ScreenSurface {
        WallpaperScaffold(
            topBar = {
                val backdrop = LocalBackdrop.current
                TopBar(
                    title = title,
                    subTitle = currentPath,
                    scrollBehavior = scrollBehavior,
                    backdrop = backdrop,
                    navigationIcon = {
                        IconButton(onClick = navigator::goBack) {
                            Icon(
                                MiuixIcons.Back,
                                contentDescription = stringResource(Res.string.text_go_back),
                            )
                        }
                    },
                )
            },
        ) { padding ->
            val backdrop = LocalBackdrop.current
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier
                        .layerBackdrop(backdrop)
                        .fillMaxSize()
                        .overScrollVertical()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = padding.calculateStartPadding(direction) + 16.dp,
                        top = padding.calculateTopPadding() + 8.dp,
                        end = padding.calculateEndPadding(direction) + 16.dp,
                        bottom = padding.calculateBottomPadding() + 32.dp + buttonHeight,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (route.action.selectsDirectory) {
                        item {
                            val glass = rememberWallpaperGlass()
                            Card(
                                modifier = glass.modifier,
                                colors = CardDefaults.defaultColors(color = glass.color),
                            ) {
                                BasicComponent(
                                    title = stringResource(Res.string.text_file_picker_select_current_folder),
                                    summary = currentPath,
                                    endActions = {
                                        Checkbox(
                                            state = if (currentSelected) {
                                                ToggleableState.On
                                            } else {
                                                ToggleableState.Off
                                            },
                                            onClick = null,
                                        )
                                    },
                                    onClick = { togglePath(currentPath) },
                                )
                            }
                        }
                    }

                    if (canGoUp) {
                        item {
                            val glass = rememberWallpaperGlass()
                            Card(
                                modifier = glass.modifier,
                                colors = CardDefaults.defaultColors(color = glass.color),
                            ) {
                                BasicComponent(
                                    title = stringResource(Res.string.text_file_picker_parent),
                                    startAction = {
                                        Icon(
                                            imageVector = MiuixIcons.ListView,
                                            contentDescription = null,
                                            tint = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                                            modifier = Modifier.size(22.dp),
                                        )
                                    },
                                    endActions = {
                                        Icon(
                                            imageVector = MiuixIcons.ChevronForward,
                                            contentDescription = null,
                                            tint = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    onClick = {
                                        currentPath = parentPath(currentPath) ?: currentPath
                                    },
                                )
                            }
                        }
                    }

                    when {
                        loading -> Unit
                        errorMessage != null -> {
                            item {
                                Text(
                                    text = stringResource(
                                        Res.string.text_file_picker_load_failed,
                                        errorMessage.orEmpty(),
                                    ),
                                    color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                    style = MiuixTheme.textStyles.body2,
                                    modifier = Modifier.padding(vertical = 24.dp),
                                )
                            }
                        }

                        entries.isEmpty() -> {
                            item {
                                Text(
                                    text = stringResource(Res.string.text_file_picker_empty),
                                    color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                    style = MiuixTheme.textStyles.body2,
                                    modifier = Modifier.padding(vertical = 24.dp)
                                        .fillMaxWidth(),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }

                        else -> {
                            items(
                                items = entries,
                                key = { it.path },
                            ) { entry ->
                                FilePickerEntryItem(
                                    entry = entry,
                                    action = route.action,
                                    selected = entry.path in selectedPaths,
                                    onOpenDirectory = { currentPath = entry.path },
                                    onToggle = { togglePath(entry.path) },
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        if (!confirmEnabled) return@Button
                        delivered.set(true)
                        FilePickerResultRegistry.deliver(
                            requestId = route.requestId,
                            paths = selectedPaths.toList().sorted(),
                        )
                        navigator.goBack()
                    },
                    enabled = confirmEnabled,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = padding.calculateBottomPadding() + 16.dp)
                        .padding(start = padding.calculateStartPadding(direction) + 16.dp)
                        .padding(end = padding.calculateEndPadding(direction) + 16.dp)
                        .fillMaxWidth()
                        .onSizeChanged {
                            buttonHeight = with(density) { it.height.toDp() }
                        },
                ) {
                    Text(text = stringResource(Res.string.text_file_picker_confirm))
                }
            }
        }
    }
}

@Composable
private fun FilePickerEntryItem(
    entry: FileEntry,
    action: FilePickerAction,
    selected: Boolean,
    onOpenDirectory: () -> Unit,
    onToggle: () -> Unit,
) {
    val selectable = if (action.selectsDirectory) entry.isDirectory else !entry.isDirectory

    val glass = rememberWallpaperGlass()
    Card(
        modifier = glass.modifier,
        colors = CardDefaults.defaultColors(color = glass.color),
    ) {
        BasicComponent(
            title = entry.name,
            startAction = {
                Icon(
                    painter = if (entry.isDirectory) {
                        painterResource(Res.drawable.ic_folder)
                    } else {
                        painterResource(Res.drawable.ic_file)
                    },
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                    modifier = Modifier.size(24.dp),
                )
            },
            endActions = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (selectable) {
                        Checkbox(
                            state = if (selected) ToggleableState.On else ToggleableState.Off,
                            onClick = null,
                        )
                    }
                    if (entry.isDirectory) {
                        IconButton(onClick = onOpenDirectory) {
                            Icon(
                                imageVector = MiuixIcons.ChevronForward,
                                contentDescription = stringResource(Res.string.text_file_picker_open_folder),
                                tint = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            },
            onClick = {
                when {
                    selectable -> onToggle()
                    entry.isDirectory -> onOpenDirectory()
                }
            },
        )
    }
}

private fun parentPath(path: String): String? {
    val normalized = path.trimEnd('/')
    if (normalized.isEmpty() || normalized == "/") return null
    val parent = normalized.substringBeforeLast('/', missingDelimiterValue = "")
    return when {
        parent.isEmpty() -> "/"
        else -> parent
    }
}
