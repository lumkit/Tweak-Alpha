package io.github.lumkit.tweak.ui.screen.crash

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.lumkit.sweeteditor.EditorTheme
import io.github.lumkit.sweeteditor.SweetEditor
import io.github.lumkit.sweeteditor.highlight.HighlightDocumentDescriptor
import io.github.lumkit.sweeteditor.highlight.HighlightFeatureFlags
import io.github.lumkit.sweeteditor.highlight.HighlightTheme
import io.github.lumkit.sweeteditor.highlight.SweetLineHighlight
import io.github.lumkit.sweeteditor.highlight.SweetLineHighlightConfig
import io.github.lumkit.sweeteditor.rememberSweetEditorController
import io.github.lumkit.tweak.LocalSnackBarHostState
import io.github.lumkit.tweak.ThemeViewModel
import io.github.lumkit.tweak.common.component.ScreenSurface
import io.github.lumkit.tweak.common.component.SmallTopAppBar
import io.github.lumkit.tweak.common.utils.Files
import io.github.lumkit.tweak.common.utils.copyTextToClipboard
import io.github.lumkit.tweak.common.utils.getOrNull
import io.github.lumkit.tweak.common.utils.rememberLayerBackdropColor
import io.github.lumkit.tweak.navigation.LocalNavigator
import io.github.lumkit.tweak.navigation.Screen
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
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

@Composable
fun CrashHistoryDetailScreen(detail: Screen.CrashDetail) {
    val path = remember(detail) { detail.path }

    val viewModel: ThemeViewModel = viewModel { ThemeViewModel() }
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberLayerBackdropColor()
    val snackbarHostState = LocalSnackBarHostState.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val copyLabel = stringResource(Res.string.text_crash_copy)
    val copySuccess = stringResource(Res.string.text_crash_copy_success)

    val isDark by viewModel.isDark.collectAsStateWithLifecycle()

    var report: String? by remember { mutableStateOf(null) }
    val controller = rememberSweetEditorController(initialText = report.orEmpty())
    val highlight = remember(isDark) {
        SweetLineHighlight(
            SweetLineHighlightConfig(
                document = HighlightDocumentDescriptor(
                    fileName = "Main.kt",
                    languageId = "kotlin",
                ),
                theme = when {
                    isDark -> HighlightTheme.dark()
                    else -> HighlightTheme.light()
                },
                features = HighlightFeatureFlags(
                    syntaxHighlight = true,
                    indentGuides = false,
                    matchedBrackets = true,
                    rainbowBrackets = true,
                ),
            ),
        )
    }

    DisposableEffect(controller, highlight) {
        val binding = highlight.bind(controller)
        onDispose {
            binding.close()
        }
    }

    LaunchedEffect(path) {
        report = Files.openRead(path).getOrNull()?.use {  `is` ->
            `is`.bufferedReader().use { br ->
                br.readText()
            }
        }
        controller.loadDocument(report.orEmpty())
    }

    ScreenSurface {
        Scaffold(
            topBar = {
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
            containerColor = MiuixTheme.colorScheme.surface,
        ) { padding ->

            SweetEditor(
                modifier = Modifier.padding(padding)
                    .fillMaxSize(),
                controller = controller,
                theme = when {
                    isDark -> EditorTheme.dark()
                    else -> EditorTheme.light()
                },
                settings = controller.getSettings().copy(
                    readOnly = true
                )
            )
        }
    }
}