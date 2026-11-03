package io.github.lumkit.tweak.ui.screen.partition

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.kyant.backdrop.backdrops.layerBackdrop
import io.github.lumkit.tweak.LocalSnackBarHostState
import io.github.lumkit.tweak.common.base.BaseViewModel
import io.github.lumkit.tweak.common.component.LocalBackdrop
import io.github.lumkit.tweak.common.component.ScreenSurface
import io.github.lumkit.tweak.common.component.TopBar
import io.github.lumkit.tweak.common.component.WallpaperScaffold
import io.github.lumkit.tweak.common.component.rememberWallpaperGlass
import io.github.lumkit.tweak.common.feature.PartitionDeviceInfo
import io.github.lumkit.tweak.common.feature.commitBackupPartitions
import io.github.lumkit.tweak.common.feature.commitFlashPartition
import io.github.lumkit.tweak.common.feature.isPartitionImagePath
import io.github.lumkit.tweak.common.feature.listBlockPartitions
import io.github.lumkit.tweak.common.feature.loadPartitionDeviceInfo
import io.github.lumkit.tweak.common.utils.TweakDataStore
import io.github.lumkit.tweak.navigation.LocalNavigator
import io.github.lumkit.tweak.navigation.Screen
import io.github.lumkit.tweak.ui.screen.feature.FeatureProvider
import io.github.lumkit.tweak.ui.screen.feature.model.Capability
import io.github.lumkit.tweak.ui.screen.feature.model.Feature
import io.github.lumkit.tweak.ui.screen.feature.model.FeatureState
import io.github.lumkit.tweak.ui.screen.filePicker.FilePickerAction
import io.github.lumkit.tweak.ui.screen.filePicker.rememberFilePickerLauncher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.ToolbarPosition
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.window.WindowDialog
import tweak_alpha.shared.generated.resources.Res
import tweak_alpha.shared.generated.resources.ic_partition_manager
import tweak_alpha.shared.generated.resources.text_dialog_cancel
import tweak_alpha.shared.generated.resources.text_dialog_confirm
import tweak_alpha.shared.generated.resources.text_feature_rule_description_update_sys
import tweak_alpha.shared.generated.resources.text_go_back
import tweak_alpha.shared.generated.resources.text_partition_backup_background
import tweak_alpha.shared.generated.resources.text_partition_backup_confirm_message
import tweak_alpha.shared.generated.resources.text_partition_backup_confirm_title
import tweak_alpha.shared.generated.resources.text_partition_backup_running
import tweak_alpha.shared.generated.resources.text_partition_backup_summary
import tweak_alpha.shared.generated.resources.text_partition_backup_task
import tweak_alpha.shared.generated.resources.text_partition_backup_title
import tweak_alpha.shared.generated.resources.text_partition_busy
import tweak_alpha.shared.generated.resources.text_partition_current_slot
import tweak_alpha.shared.generated.resources.text_partition_device_info
import tweak_alpha.shared.generated.resources.text_partition_flash_progress
import tweak_alpha.shared.generated.resources.text_partition_flash_summary
import tweak_alpha.shared.generated.resources.text_partition_flash_title
import tweak_alpha.shared.generated.resources.text_partition_flash_warning
import tweak_alpha.shared.generated.resources.text_partition_flashing
import tweak_alpha.shared.generated.resources.text_partition_free_space
import tweak_alpha.shared.generated.resources.text_partition_image_file
import tweak_alpha.shared.generated.resources.text_partition_image_invalid
import tweak_alpha.shared.generated.resources.text_partition_kernel_version
import tweak_alpha.shared.generated.resources.text_partition_list_empty
import tweak_alpha.shared.generated.resources.text_partition_manager
import tweak_alpha.shared.generated.resources.text_partition_manager_description
import tweak_alpha.shared.generated.resources.text_partition_search
import tweak_alpha.shared.generated.resources.text_partition_select
import tweak_alpha.shared.generated.resources.text_partition_select_file
import tweak_alpha.shared.generated.resources.text_partition_system_version

internal val PartitionManagerProvider = object : FeatureProvider {
    override val feature: Feature
        get() = Feature(
            key = "PartitionManagerProvider",
            title = Res.string.text_partition_manager,
            icon = Res.drawable.ic_partition_manager,
            description = Res.string.text_partition_manager_description,
            capabilities = setOf(Capability.ROOT_ONLY),
            route = Screen.PartitionManager,
            defaultState = FeatureState.ENABLED,
            ruleDescription = { stringResource(Res.string.text_feature_rule_description_update_sys) },
        )

    @Composable
    override fun Content() {
        PartitionManagerScreen()
    }
}

private sealed interface StoredPicker {
    val names: List<String>

    data class Flash(
        val imagePath: String,
        override val names: List<String>,
    ) : StoredPicker

    data class Backup(
        override val names: List<String>,
    ) : StoredPicker
}

private class PartitionManagerViewModel : BaseViewModel() {
    private val _info = MutableStateFlow(PartitionDeviceInfo())
    val info = _info.asStateFlow()

    private val _picker = MutableStateFlow<StoredPicker?>(null)
    val picker = _picker.asStateFlow()

    private val _loadingPartitions = MutableStateFlow(false)
    val loadingPartitions = _loadingPartitions.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice = _notice.asStateFlow()

    init {
        viewModelScope.launch {
            _info.value = loadPartitionDeviceInfo()
        }
    }

    /**
     * 文件选择器确认时本页已离开 Composition，加载必须放在 ViewModel 里，
     * 回到页面后才能接着弹出分区列表。
     */
    fun prepareFlash(path: String) {
        viewModelScope.launch {
            if (!isPartitionImagePath(path)) {
                _notice.value = getString(Res.string.text_partition_image_invalid)
                return@launch
            }
            openPicker { names -> StoredPicker.Flash(imagePath = path, names = names) }
        }
    }

    fun prepareBackup() {
        viewModelScope.launch {
            openPicker { names -> StoredPicker.Backup(names) }
        }
    }

    fun notifyBusy() {
        viewModelScope.launch {
            _notice.value = getString(Res.string.text_partition_busy)
        }
    }

    fun dismissPicker() {
        _picker.value = null
    }

    fun consumeNotice() {
        _notice.value = null
    }

    private suspend fun openPicker(build: (List<String>) -> StoredPicker) {
        if (PartitionImageSession.isRunning()) {
            _notice.value = getString(Res.string.text_partition_busy)
            return
        }
        _loadingPartitions.value = true
        val names = listBlockPartitions()
        _loadingPartitions.value = false
        if (names.isEmpty()) {
            _notice.value = getString(Res.string.text_partition_list_empty)
            return
        }
        _picker.value = build(names)
    }
}

private sealed interface PartitionPicker {
    data class Flash(val imagePath: String) : PartitionPicker
    data object Backup : PartitionPicker
}

@Composable
private fun PartitionManagerScreen(
    viewModel: PartitionManagerViewModel = viewModel { PartitionManagerViewModel() },
) {
    val scrollBehavior = MiuixScrollBehavior()
    val navigator = LocalNavigator.current
    val direction = LocalLayoutDirection.current
    val snackbarHostState = LocalSnackBarHostState.current
    val scope = rememberCoroutineScope()
    val info by viewModel.info.collectAsStateWithLifecycle()
    val storedPicker by viewModel.picker.collectAsStateWithLifecycle()
    val loadingPartitions by viewModel.loadingPartitions.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val task by PartitionImageSession.state.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var backupConfirm by remember { mutableStateOf<List<String>?>(null) }

    val filePicker = rememberFilePickerLauncher { paths ->
        val path =
            paths.firstOrNull()?.takeIf(String::isNotBlank) ?: return@rememberFilePickerLauncher
        viewModel.prepareFlash(path)
    }

    LaunchedEffect(storedPicker) {
        query = ""
        selected = emptySet()
    }

    LaunchedEffect(notice) {
        val message = notice?.takeIf(String::isNotBlank) ?: return@LaunchedEffect
        viewModel.consumeNotice()
        snackbarHostState.showSnackbar(message)
    }

    LaunchedEffect(task.snackbarMessage) {
        val message = task.snackbarMessage?.takeIf(String::isNotBlank) ?: return@LaunchedEffect
        PartitionImageSession.consumeSnackbarMessage()
        snackbarHostState.showSnackbar(message)
    }

    ScreenSurface {
        WallpaperScaffold(
            topBar = {
                val backdrop = LocalBackdrop.current
                TopBar(
                    title = stringResource(Res.string.text_partition_manager),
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
            floatingToolbarPosition = ToolbarPosition.BottomEnd,
        ) { padding ->
            val backdrop = LocalBackdrop.current
            Column(
                modifier = Modifier.layerBackdrop(backdrop)
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .overScrollVertical()
                    .verticalScroll(rememberScrollState())
                    .fillMaxSize()
                    .padding(
                        PaddingValues(
                            start = padding.calculateStartPadding(direction) + 16.dp,
                            top = padding.calculateTopPadding() + 12.dp,
                            end = padding.calculateEndPadding(direction) + 16.dp,
                            bottom = padding.calculateBottomPadding() + 16.dp,
                        ),
                    ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                InfoCard(info)
                ActionCard(
                    title = stringResource(Res.string.text_partition_flash_title),
                    summary = stringResource(Res.string.text_partition_flash_summary),
                    warning = stringResource(Res.string.text_partition_flash_warning),
                    button = stringResource(Res.string.text_partition_select_file),
                    enabled = !loadingPartitions,
                    onClick = {
                        if (PartitionImageSession.isRunning()) {
                            viewModel.notifyBusy()
                            return@ActionCard
                        }
                        filePicker.launch(FilePickerAction.File)
                    },
                )
                ActionCard(
                    title = stringResource(Res.string.text_partition_backup_title),
                    summary = stringResource(Res.string.text_partition_backup_summary),
                    warning = null,
                    button = stringResource(Res.string.text_partition_select),
                    enabled = !loadingPartitions,
                    onClick = viewModel::prepareBackup,
                )
            }
        }
    }

    val currentPicker = storedPicker
    if (currentPicker != null) {
        val dialogPicker = when (currentPicker) {
            is StoredPicker.Flash -> PartitionPicker.Flash(currentPicker.imagePath)
            is StoredPicker.Backup -> PartitionPicker.Backup
        }
        PartitionPickerDialog(
            picker = dialogPicker,
            names = currentPicker.names,
            query = query,
            onQueryChange = { query = it },
            selected = selected,
            onToggle = { name ->
                selected = when (currentPicker) {
                    is StoredPicker.Flash -> setOf(name)
                    is StoredPicker.Backup -> if (name in selected) selected - name else selected + name
                }
            },
            onCancel = viewModel::dismissPicker,
            onConfirm = {
                val chosen = currentPicker.names.filter { it in selected }
                if (chosen.isEmpty()) return@PartitionPickerDialog
                when (currentPicker) {
                    is StoredPicker.Flash -> {
                        viewModel.dismissPicker()
                        commitFlashPartition(currentPicker.imagePath, chosen.first())
                    }

                    is StoredPicker.Backup -> {
                        viewModel.dismissPicker()
                        backupConfirm = chosen
                    }
                }
            },
        )
    }

    val pendingBackup = backupConfirm
    if (pendingBackup != null) {
        BackupConfirmDialog(
            partitions = pendingBackup,
            onCancel = { backupConfirm = null },
            onConfirm = {
                scope.launch {
                    val dir = TweakDataStore.partitionBackupDir()
                    backupConfirm = null
                    commitBackupPartitions(pendingBackup, dir)
                }
            },
        )
    }

    PartitionTaskDialog(task)
}

@Composable
private fun InfoCard(info: PartitionDeviceInfo) {
    SelectionContainer {
        SectionCard {
            SmallTitle(
                text = stringResource(Res.string.text_partition_device_info),
                insideMargin = PaddingValues(bottom = 12.dp)
            )
            InfoLine(stringResource(Res.string.text_partition_current_slot), info.slot)
            InfoLine(stringResource(Res.string.text_partition_free_space), info.freeSpace)
            InfoLine(stringResource(Res.string.text_partition_system_version), info.systemVersion)
            InfoLine(stringResource(Res.string.text_partition_kernel_version), info.kernel)
        }
    }
}

@Composable
private fun ActionCard(
    title: String,
    summary: String,
    warning: String?,
    button: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    SectionCard {
        SmallTitle(text = title, insideMargin = PaddingValues(bottom = 12.dp))
        Text(
            text = summary,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.75f),
        )
        if (warning != null) {
            Text(
                text = warning,
                style = MiuixTheme.textStyles.body2,
                color = Color(0xFFE65100),
            )
        }
        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = onClick,
            enabled = enabled,
            colors = ButtonDefaults.buttonColorsPrimary(),
        ) {
            Text(text = button)
        }
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    val glass = rememberWallpaperGlass()
    Column(
        modifier = Modifier.fillMaxWidth()
            .then(glass.modifier)
            .clip(RoundedCornerShape(16.dp))
            .background(glass.color)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content()
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        )
        Text(
            text = value,
            style = MiuixTheme.textStyles.body2,
        )
    }
}

@Composable
private fun PartitionPickerDialog(
    picker: PartitionPicker,
    names: List<String>,
    query: String,
    onQueryChange: (String) -> Unit,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val filtered = names.filter { name ->
        query.isBlank() || name.contains(query.trim(), ignoreCase = true)
    }
    OverlayDialog(
        title = stringResource(Res.string.text_partition_select),
        summary = (picker as? PartitionPicker.Flash)?.let {
            stringResource(Res.string.text_partition_image_file, it.imagePath)
        },
        show = true,
        onDismissRequest = onCancel,
    ) {
        Column(modifier = Modifier.fillMaxWidth().height(480.dp)) {
            PartitionSearchField(
                query = query,
                onQueryChange = onQueryChange,
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier.fillMaxSize().weight(1f),
            ) {
                items(filtered, key = { it }) { name ->
                    PartitionCheckRow(
                        title = name,
                        checked = name in selected,
                        onCheckedChange = { onToggle(name) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = onConfirm,
                    enabled = selected.isNotEmpty(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(text = stringResource(Res.string.text_dialog_confirm))
                }
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = onCancel,
                ) {
                    Text(text = stringResource(Res.string.text_dialog_cancel))
                }
            }
        }
    }
}

@Composable
private fun PartitionSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    var fieldValue by remember { mutableStateOf(TextFieldValue(query)) }
    LaunchedEffect(query) {
        if (query != fieldValue.text) {
            fieldValue = TextFieldValue(query, TextRange(query.length))
        }
    }
    val hint = stringResource(Res.string.text_partition_search)
    Box(modifier = Modifier.fillMaxWidth()) {
        TextField(
            value = fieldValue,
            onValueChange = { updated ->
                fieldValue = updated
                if (updated.text != query) onQueryChange(updated.text)
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        if (fieldValue.text.isEmpty()) {
            Text(
                text = hint,
                modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 16.dp),
                color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                style = MiuixTheme.textStyles.main,
            )
        }
    }
}

@Composable
private fun PartitionCheckRow(
    title: String,
    checked: Boolean,
    onCheckedChange: () -> Unit,
) {
    val state = if (checked) ToggleableState.On else ToggleableState.Off
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(onClick = onCheckedChange)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Checkbox(state = state, onClick = null)
        Text(text = title, style = MiuixTheme.textStyles.main)
    }
}

@Composable
private fun BackupConfirmDialog(
    partitions: List<String>,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val dir by TweakDataStore.partitionBackupDirFlow().collectAsStateWithLifecycle(
        initialValue = TweakDataStore.DEFAULT_PARTITION_BACKUP_DIR,
    )
    OverlayDialog(
        title = stringResource(Res.string.text_partition_backup_confirm_title),
        summary = stringResource(
            Res.string.text_partition_backup_confirm_message,
            dir,
            partitions.joinToString("、"),
        ),
        show = true,
        onDismissRequest = onCancel,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                modifier = Modifier.weight(1f),
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(text = stringResource(Res.string.text_dialog_confirm))
            }
            Button(
                modifier = Modifier.weight(1f),
                onClick = onCancel,
            ) {
                Text(text = stringResource(Res.string.text_dialog_cancel))
            }
        }
    }
}

@Composable
private fun PartitionTaskDialog(task: PartitionImageSession.State) {
    val show = task.showDialog
    WindowDialog(
        show = show,
        enableWindowDim = true,
        onDismissRequest = null,
    ) {
        val blockBackState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
        NavigationBackHandler(
            state = blockBackState,
            isBackEnabled = show,
            onBackCompleted = { },
        )
        when (task.kind) {
            PartitionTaskKind.Flash -> FlashProgress(task)
            PartitionTaskKind.Backup -> BackupProgress(task)
        }
    }
}

@Composable
private fun FlashProgress(task: PartitionImageSession.State) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        InfiniteProgressIndicator()
        Text(
            text = if (task.progress > 0) {
                stringResource(Res.string.text_partition_flash_progress, task.label, task.progress)
            } else {
                stringResource(Res.string.text_partition_flashing, task.label)
            },
            style = MiuixTheme.textStyles.main,
            textAlign = TextAlign.Center,
        )
        LinearProgressIndicator(
            progress = task.progress / 100f,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun BackupProgress(task: PartitionImageSession.State) {
    val index = (task.currentIndex + 1).coerceIn(1, task.totalCount)
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.text_partition_backup_running),
            style = MiuixTheme.textStyles.main,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(
                Res.string.text_partition_backup_task,
                task.label.ifBlank { "--" },
                index,
                task.totalCount,
            ),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.75f),
        )
        LinearProgressIndicator(
            progress = task.progress / 100f,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = PartitionImageSession::dismissDialog,
        ) {
            Text(text = stringResource(Res.string.text_partition_backup_background))
        }
    }
}
