package io.github.lumkit.tweak.common.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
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
import io.github.lumkit.tweak.ThemeViewModel
import org.jetbrains.compose.resources.Font
import tweak_alpha.shared.generated.resources.Res
import tweak_alpha.shared.generated.resources.jet_brains_mono_regular

/**
 * 带 SweetLine 高亮的代码编辑器。
 *
 * [value] 在编辑器就绪后写入文档。外部再次传入不同文本时会重新加载。
 * 用户编辑通过 [onValueChanged] 回传整篇文本，不是单次增量。
 */
@Composable
fun Editor(
    value: String,
    modifier: Modifier = Modifier,
    onValueChanged: ((String) -> Unit)? = null,
    viewModel: ThemeViewModel = viewModel { ThemeViewModel() },
    readOnly: Boolean = false,
    fileName: String = "Main.kt",
    languageId: String = "kotlin",
    fontFamily: FontFamily = FontFamily(Font(Res.font.jet_brains_mono_regular)),
) {
    val isDark by viewModel.isDark.collectAsStateWithLifecycle()
    val controller = rememberSweetEditorController(initialText = value)
    var echoedText by remember { mutableStateOf(value) }
    val highlight = remember(fileName, languageId) {
        SweetLineHighlight(
            SweetLineHighlightConfig(
                document = HighlightDocumentDescriptor(
                    fileName = fileName,
                    languageId = languageId,
                ),
                features = HighlightFeatureFlags(
                    syntaxHighlight = true,
                    indentGuides = false,
                    bracketGuides = false,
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

    LaunchedEffect(highlight, isDark) {
        highlight.updateTheme(
            when {
                isDark -> HighlightTheme.dark()
                else -> HighlightTheme.light()
            },
        )
    }

    LaunchedEffect(controller, value) {
        if (value == echoedText) return@LaunchedEffect
        controller.whenReady {
            if (controller.getDocument().text != value) {
                controller.loadDocument(value)
            }
            echoedText = value
        }
    }

    DisposableEffect(controller) {
        val unsubscribe = controller.onTextChanged {
            val text = controller.getDocument().text
            echoedText = text
            onValueChanged?.invoke(text)
        }
        onDispose {
            unsubscribe()
        }
    }

    SweetEditor(
        modifier = modifier,
        controller = controller,
        theme = when {
            isDark -> EditorTheme.dark()
            else -> EditorTheme.light()
        }.copy(
            fontFamily = fontFamily,
        ),
        settings = controller.getSettings().copy(
            readOnly = readOnly,
        ),
    )
}
