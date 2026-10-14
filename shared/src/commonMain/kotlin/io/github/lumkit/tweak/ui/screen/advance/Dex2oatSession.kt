package io.github.lumkit.tweak.ui.screen.advance

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * dex2oat 编译会话。弹窗关闭后任务继续，进度和结果由通知承接。
 */
object Dex2oatSession {

    data class State(
        val running: Boolean = false,
        val dialogVisible: Boolean = false,
        val modeId: String = "",
        val processed: Int = 0,
        val detail: String = "",
    ) {
        val showDialog: Boolean get() = running && dialogVisible
    }

    private val _state = MutableStateFlow(State())
    val state = _state.asStateFlow()

    fun begin(modeId: String) {
        _state.value = State(
            running = true,
            dialogVisible = true,
            modeId = modeId,
        )
    }

    fun dismissDialog() {
        _state.update { it.copy(dialogVisible = false) }
    }

    fun onOutput(line: String) {
        val text = line.trim()
        if (text.isEmpty() || text.startsWith("DEX2OAT_DONE:")) return
        _state.update { state ->
            if (!state.running) return@update state
            state.copy(
                processed = state.processed + 1,
                detail = text.take(160),
            )
        }
    }

    fun finish() {
        _state.value = State()
    }
}
