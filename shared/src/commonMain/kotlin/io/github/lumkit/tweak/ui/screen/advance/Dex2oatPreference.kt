package io.github.lumkit.tweak.ui.screen.advance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.lumkit.tweak.LocalSnackBarHostState
import io.github.lumkit.tweak.common.feature.Dex2oatMode
import io.github.lumkit.tweak.common.feature.commitStartDex2oat
import io.github.lumkit.tweak.common.feature.dex2oatMode
import io.github.lumkit.tweak.common.feature.dex2oatSupported
import io.github.lumkit.tweak.ui.screen.feature.model.Capability
import io.github.lumkit.tweak.ui.screen.feature.model.FeatureState
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog
import tweak_alpha.shared.generated.resources.Res
import tweak_alpha.shared.generated.resources.ic_index
import tweak_alpha.shared.generated.resources.text_dex2oat_background
import tweak_alpha.shared.generated.resources.text_dex2oat_busy
import tweak_alpha.shared.generated.resources.text_dex2oat_compiling
import tweak_alpha.shared.generated.resources.text_dex2oat_compiling_detail
import tweak_alpha.shared.generated.resources.text_dex2oat_dialog_summary
import tweak_alpha.shared.generated.resources.text_dex2oat_dialog_title
import tweak_alpha.shared.generated.resources.text_dex2oat_force
import tweak_alpha.shared.generated.resources.text_dex2oat_rule_description
import tweak_alpha.shared.generated.resources.text_dex2oat_summary

internal suspend fun dex2oatPreferenceProvider() = Feature(
    title = getString(Res.string.text_dex2oat_force),
    summary = getString(Res.string.text_dex2oat_summary),
    item = {
        Dex2oatPreference(it)
    },
    icon = Res.drawable.ic_index,
    capabilities = setOf(
        Capability.ROOT_ONLY,
    ),
    defaultState = FeatureState.ENABLED,
    rule = { dex2oatSupported() },
    ruleDescription = getString(Res.string.text_dex2oat_rule_description),
)

@Composable
private fun Dex2oatPreference(feature: Feature) {
    val snackbarHostState = LocalSnackBarHostState.current
    var lock by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var show by rememberSaveable { mutableStateOf(false) }
    val compileState by Dex2oatSession.state.collectAsStateWithLifecycle()

    ArrowPreference(
        title = feature.title,
        summary = feature.summary,
        onClick = {
            if (lock) return@ArrowPreference
            lock = true
            scope.launch {
                try {
                    if (feature.rule()) {
                        show = true
                    } else {
                        launch {
                            feature.ruleDescription?.let { snackbarHostState.showSnackbar(it) }
                        }
                    }
                } finally {
                    lock = false
                }
            }
        },
        enabled = !lock,
        startAction = feature.icon?.let {
            {
                Icon(
                    painter = painterResource(it),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    )

    OverlayDialog(
        title = stringResource(Res.string.text_dex2oat_dialog_title),
        summary = stringResource(Res.string.text_dex2oat_dialog_summary),
        show = show,
        onDismissRequest = { show = false }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
                    .weight(1f, false)
                    .verticalScroll(rememberScrollState())
            ) {
                Dex2oatMode.entries.forEach { mode ->
                    ArrowPreference(
                        title = stringResource(mode.title),
                        summary = stringResource(mode.summary),
                        onClick = {
                            if (Dex2oatSession.state.value.running) {
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        getString(Res.string.text_dex2oat_busy),
                                    )
                                }
                                show = false
                                return@ArrowPreference
                            }
                            show = false
                            commitStartDex2oat(mode)
                        }
                    )
                }
            }
        }
    }

    Dex2oatCompilingDialog(
        show = compileState.showDialog,
        modeId = compileState.modeId,
        processed = compileState.processed,
        detail = compileState.detail,
        onBackground = Dex2oatSession::dismissDialog,
    )
}

@Composable
private fun Dex2oatCompilingDialog(
    show: Boolean,
    modeId: String,
    processed: Int,
    detail: String,
    onBackground: () -> Unit,
) {
    val mode = dex2oatMode(modeId)
    val modeTitle = mode?.let { stringResource(it.title) }.orEmpty()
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
                text = detail.ifBlank {
                    stringResource(Res.string.text_dex2oat_compiling, modeTitle)
                },
                style = MiuixTheme.textStyles.main,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (processed > 0) {
                Text(
                    text = stringResource(Res.string.text_dex2oat_compiling_detail, processed),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                    textAlign = TextAlign.Center,
                )
            }
            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = onBackground,
            ) {
                Text(text = stringResource(Res.string.text_dex2oat_background))
            }
        }
    }
}
