package io.github.lumkit.tweak.ui.screen.partition

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class PartitionTaskKind {
    Flash,
    Backup,
}

/**
 * 分区刷入与备份会话。刷入弹窗不可关闭；备份弹窗关闭后任务继续。
 */
object PartitionImageSession {

    data class State(
        val running: Boolean = false,
        val dialogVisible: Boolean = false,
        val kind: PartitionTaskKind = PartitionTaskKind.Flash,
        val label: String = "",
        val progress: Int = 0,
        val currentIndex: Int = 0,
        val totalCount: Int = 1,
        val message: String = "",
        val snackbarMessage: String? = null,
    ) {
        val showDialog: Boolean get() = running && dialogVisible
    }

    private val _state = MutableStateFlow(State())
    val state = _state.asStateFlow()

    fun begin(
        kind: PartitionTaskKind,
        label: String,
        totalCount: Int,
        message: String,
    ) {
        _state.value = State(
            running = true,
            dialogVisible = true,
            kind = kind,
            label = label,
            progress = 0,
            currentIndex = 0,
            totalCount = totalCount.coerceAtLeast(1),
            message = message,
        )
    }

    fun startItem(index: Int, label: String) {
        _state.update { state ->
            if (!state.running) return@update state
            state.copy(
                currentIndex = index,
                label = label,
                progress = 0,
            )
        }
    }

    fun onProgress(current: Int, total: Int) {
        val percent = if (total <= 0) 0 else ((current * 100.0) / total).toInt().coerceIn(0, 100)
        _state.update { state ->
            if (!state.running) return@update state
            state.copy(progress = percent)
        }
    }

    fun dismissDialog() {
        _state.update { state ->
            if (state.kind == PartitionTaskKind.Backup) {
                state.copy(dialogVisible = false)
            } else {
                state
            }
        }
    }

    fun finish(snackbarMessage: String) {
        _state.value = State(snackbarMessage = snackbarMessage)
    }

    fun consumeSnackbarMessage() {
        _state.update { it.copy(snackbarMessage = null) }
    }

    fun isRunning(): Boolean = _state.value.running
}
