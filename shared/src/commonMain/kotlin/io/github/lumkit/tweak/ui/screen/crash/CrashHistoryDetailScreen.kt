package io.github.lumkit.tweak.ui.screen.crash

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.lumkit.tweak.LocalSnackBarHostState
import io.github.lumkit.tweak.common.component.Editor
import io.github.lumkit.tweak.common.component.ScreenSurface
import io.github.lumkit.tweak.common.component.SmallTopAppBar
import io.github.lumkit.tweak.common.utils.Files
import io.github.lumkit.tweak.common.utils.copyTextToClipboard
import io.github.lumkit.tweak.common.utils.getOrNull
import io.github.lumkit.tweak.navigation.LocalNavigator
import io.github.lumkit.tweak.navigation.Screen
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import io.github.lumkit.tweak.common.component.WallpaperScaffold
import top.yukonga.miuix.kmp.basic.TooltipBox
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.icon.extended.Copy
import top.yukonga.miuix.kmp.theme.MiuixTheme
import tweak_alpha.shared.generated.resources.Res
import tweak_alpha.shared.generated.resources.text_crash_copy
import tweak_alpha.shared.generated.resources.text_crash_copy_success
import tweak_alpha.shared.generated.resources.text_crash_detail
import tweak_alpha.shared.generated.resources.text_go_back
import androidx.compose.ui.graphics.Color
import io.github.lumkit.tweak.common.component.LocalBackdrop

@Composable
fun CrashHistoryDetailScreen(detail: Screen.CrashDetail) {
    val path = remember(detail) { detail.path }

    val scrollBehavior = MiuixScrollBehavior()
    val snackbarHostState = LocalSnackBarHostState.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val copyLabel = stringResource(Res.string.text_crash_copy)
    val copySuccess = stringResource(Res.string.text_crash_copy_success)

    var report: String? by remember { mutableStateOf(null) }

    LaunchedEffect(path) {
        report = Files.openRead(path).getOrNull()?.use {  `is` ->
            `is`.bufferedReader().use { br ->
                br.readText()
            }
        }
    }

    ScreenSurface {
        WallpaperScaffold(
            topBar = {
                val backdrop = LocalBackdrop.current
                SmallTopAppBar(
                    title = stringResource(Res.string.text_crash_detail),
                    scrollBehavior = scrollBehavior,
                    backdrop = backdrop,
                    actions = {
                        TooltipBox(text = copyLabel) {
                            IconButton(
                                onClick = {
                                    val text = report.orEmpty()
                                    if (text.isBlank()) {
                                        return@IconButton
                                    }
                                    copyTextToClipboard(text = text, label = copyLabel)
                                    scope.launch {
                                        snackbarHostState.showSnackbar(copySuccess)
                                    }
                                },
                                enabled = report != null,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Copy,
                                    contentDescription = copyLabel,
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = navigator::goBack
                        ) {
                            Icon(
                                MiuixIcons.Back,
                                contentDescription = stringResource(Res.string.text_go_back),
                            )
                        }
                    },
                )
            },
        ) { padding ->

            Editor(
                value = report.orEmpty(),
                modifier = Modifier.padding(padding)
                    .fillMaxSize(),
                readOnly = true,
            )
        }
    }
}