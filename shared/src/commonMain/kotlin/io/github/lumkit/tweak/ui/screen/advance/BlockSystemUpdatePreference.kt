package io.github.lumkit.tweak.ui.screen.advance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.lumkit.tweak.LocalSnackBarHostState
import io.github.lumkit.tweak.common.feature.SYSTEM_UPDATER_PACKAGE
import io.github.lumkit.tweak.common.utils.AppOperationResult
import io.github.lumkit.tweak.common.utils.AppsHelper
import io.github.lumkit.tweak.ui.screen.appManager.AppManagerViewModel
import io.github.lumkit.tweak.ui.screen.feature.model.Capability
import io.github.lumkit.tweak.ui.screen.feature.model.FeatureState
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog
import tweak_alpha.shared.generated.resources.Res
import tweak_alpha.shared.generated.resources.ic_disable_update
import tweak_alpha.shared.generated.resources.text_block_system_update
import tweak_alpha.shared.generated.resources.text_block_system_update_failed
import tweak_alpha.shared.generated.resources.text_block_system_update_missing
import tweak_alpha.shared.generated.resources.text_block_system_update_summary
import tweak_alpha.shared.generated.resources.text_dialog_running_task

internal suspend fun blockSystemUpdatePreferenceProvider() = Feature(
    title = getString(Res.string.text_block_system_update),
    summary = getString(Res.string.text_block_system_update_summary),
    item = {
        BlockSystemUpdatePreference(it)
    },
    icon = Res.drawable.ic_disable_update,
    capabilities = setOf(Capability.SHIZUKU_OR_ROOT),
    defaultState = FeatureState.ENABLED,
    ruleDescription = null,
)

@Composable
private fun BlockSystemUpdatePreference(
    feature: Feature,
    viewModel: AppManagerViewModel = viewModel { AppManagerViewModel() },
) {
    val snackbarHostState = LocalSnackBarHostState.current
    val scope = rememberCoroutineScope()
    val status by viewModel.systemUpdaterStatus.collectAsStateWithLifecycle()
    var busy by remember { mutableStateOf(false) }

    SwitchPreference(
        title = feature.title,
        summary = if (status.ready && !status.present) {
            stringResource(Res.string.text_block_system_update_missing)
        } else {
            feature.summary
        },
        checked = status.blocked,
        enabled = status.ready && status.present && !busy,
        onCheckedChange = { wantDisabled ->
            if (busy || status.blocked == wantDisabled) return@SwitchPreference
            busy = true
            scope.launch {
                val result = runCatching {
                    if (wantDisabled) {
                        AppsHelper.uninstall(SYSTEM_UPDATER_PACKAGE)
                    } else {
                        AppsHelper.restoreSystemApp(SYSTEM_UPDATER_PACKAGE)
                    }
                }
                val failure = result.exceptionOrNull() != null || result.getOrNull() is AppOperationResult.Failure
                if (failure) {
                    launch {
                        snackbarHostState.showSnackbar(getString(Res.string.text_block_system_update_failed))
                    }
                }
                busy = false
            }
        },
        startAction = feature.icon?.let { icon ->
            {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                )
            }
        },
    )

    SystemUpdaterLoadingDialog(show = busy)
}

@Composable
private fun SystemUpdaterLoadingDialog(show: Boolean) {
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
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfiniteProgressIndicator()
            Text(
                text = stringResource(Res.string.text_dialog_running_task),
                style = MiuixTheme.textStyles.main,
                textAlign = TextAlign.Center,
            )
        }
    }
}
