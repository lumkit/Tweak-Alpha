package io.github.lumkit.tweak.ui.screen.filePicker

data class FileSelectionUpdate(
    val paths: Set<String>,
    val rejected: Boolean,
)

fun toggleFileSelection(
    current: Set<String>,
    path: String,
    multiSelect: Boolean,
    maxSelection: Int = 0,
): FileSelectionUpdate {
    if (!multiSelect) {
        val next = if (path in current) emptySet() else setOf(path)
        return FileSelectionUpdate(next, rejected = false)
    }
    if (path in current) {
        return FileSelectionUpdate(current - path, rejected = false)
    }
    if (maxSelection > 0 && current.size >= maxSelection) {
        return FileSelectionUpdate(current, rejected = true)
    }
    return FileSelectionUpdate(current + path, rejected = false)
}
