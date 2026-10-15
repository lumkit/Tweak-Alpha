package io.github.lumkit.tweak.ui.screen.settings.wallpaper

import androidx.lifecycle.viewModelScope
import io.github.lumkit.tweak.common.base.BaseViewModel
import io.github.lumkit.tweak.common.utils.TweakDataStore
import io.github.lumkit.tweak.model.WALLPAPER_BLUR_DEFAULT
import io.github.lumkit.tweak.model.WallpaperEdit
import io.github.lumkit.tweak.model.WallpaperHistoryEntry
import io.github.lumkit.tweak.model.applyWallpaperSelection
import io.github.lumkit.tweak.model.coerceWallpaperAlpha
import io.github.lumkit.tweak.model.coerceWallpaperBlur
import io.github.lumkit.tweak.model.coerceWallpaperDim
import io.github.lumkit.tweak.model.copyGalleryWallpaper
import io.github.lumkit.tweak.model.copySystemWallpaper
import io.github.lumkit.tweak.model.deletePrivateWallpaper
import io.github.lumkit.tweak.model.wallpaperDraftFileToDelete
import io.github.lumkit.tweak.model.wallpaperEditDirty
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import okio.FileSystem
import okio.Path.Companion.toPath

enum class WallpaperNotice {
    ImportFailed,
    SystemFailed,
    Missing,
}

private data class WallpaperSession(
    val saved: WallpaperEdit,
    val draft: WallpaperEdit,
)

private val initialEdit = WallpaperEdit(
    path = null,
    alpha = 1f,
    blur = WALLPAPER_BLUR_DEFAULT,
    dim = 0f,
    enabled = true,
)

class WallpaperViewModel : BaseViewModel() {

    private val importLock = Mutex()
    private val saveLock = Mutex()
    private val _session = MutableStateFlow(WallpaperSession(initialEdit, initialEdit))

    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    private val _saving = MutableStateFlow(false)
    val saving = _saving.asStateFlow()

    private val _notice = MutableSharedFlow<WallpaperNotice>(extraBufferCapacity = 1)
    val notice = _notice.asSharedFlow()

    val draft = _session
        .map { it.draft }
        .stateIn(viewModelScope, SharingStarted.Eagerly, initialEdit)

    val dirty = _session
        .map { wallpaperEditDirty(it.saved, it.draft) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val history = TweakDataStore.wallpaperHistoryFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    init {
        viewModelScope.launch {
            val saved = WallpaperEdit(
                path = TweakDataStore.backgroundImagePathFlow().first(),
                alpha = TweakDataStore.wallpaperAlphaFlow().first(),
                blur = TweakDataStore.wallpaperBlurFlow().first(),
                dim = TweakDataStore.wallpaperDimFlow().first(),
                enabled = TweakDataStore.wallpaperEnabledFlow().first(),
            )
            _session.update { current ->
                if (current.saved == initialEdit && current.draft == initialEdit) {
                    WallpaperSession(saved, saved)
                } else {
                    current.copy(saved = saved)
                }
            }
        }
    }

    fun setAlpha(value: Float) = updateDraft { it.copy(alpha = coerceWallpaperAlpha(value)) }

    fun setBlur(value: Float) = updateDraft { it.copy(blur = coerceWallpaperBlur(value)) }

    fun setDim(value: Float) = updateDraft { it.copy(dim = coerceWallpaperDim(value)) }

    fun setEnabled(enabled: Boolean) = updateDraft { it.copy(enabled = enabled) }

    fun stageGallery(uri: String, onReady: (String) -> Unit) {
        viewModelScope.launch {
            if (!importLock.tryLock()) return@launch
            _busy.value = true
            try {
                onReady(copyGalleryWallpaper(uri, System.currentTimeMillis()))
            } catch (_: Throwable) {
                _notice.emit(WallpaperNotice.ImportFailed)
            } finally {
                _busy.value = false
                importLock.unlock()
            }
        }
    }

    fun useCroppedWallpaper(path: String) {
        viewModelScope.launch {
            if (!wallpaperFileExists(path)) {
                _notice.emit(WallpaperNotice.Missing)
                return@launch
            }
            replaceDraftPath(path)
        }
    }

    fun importSystemWallpaper() {
        import(WallpaperNotice.SystemFailed) {
            copySystemWallpaper(System.currentTimeMillis())
        }
    }

    fun selectHistory(entry: WallpaperHistoryEntry) {
        viewModelScope.launch {
            if (!wallpaperFileExists(entry.path)) {
                _notice.emit(WallpaperNotice.Missing)
                return@launch
            }
            replaceDraftPath(entry.path)
        }
    }

    fun deleteHistory(entry: WallpaperHistoryEntry) {
        viewModelScope.launch {
            val history = TweakDataStore.wallpaperHistoryFlow().first()
                .filterNot { it.path == entry.path }
            val clearSaved = _session.value.saved.path == entry.path
            TweakDataStore.saveWallpaperHistory(history, clearBackground = clearSaved)
            _session.update { current ->
                current.copy(
                    saved = if (current.saved.path == entry.path) current.saved.copy(path = null) else current.saved,
                    draft = if (current.draft.path == entry.path) current.draft.copy(path = null) else current.draft,
                )
            }
            val current = _session.value
            if (current.saved.path != entry.path && current.draft.path != entry.path) {
                deletePrivateWallpaper(entry.path)
            }
        }
    }

    suspend fun save() {
        if (!saveLock.tryLock()) return
        _saving.value = true
        try {
            val session = _session.value
            val draft = session.draft
            val path = draft.path
            val history = if (path.isNullOrBlank()) {
                null
            } else {
                val applied = applyWallpaperSelection(
                    history = TweakDataStore.wallpaperHistoryFlow().first(),
                    path = path,
                    addedAt = System.currentTimeMillis(),
                )
                applied.removedPaths.forEach(::deletePrivateWallpaper)
                applied.history
            }
            TweakDataStore.saveWallpaper(
                path = path,
                alpha = draft.alpha,
                blur = draft.blur,
                dim = draft.dim,
                enabled = draft.enabled,
                history = history,
            )
            _session.value = _session.value.copy(saved = draft)
        } finally {
            _saving.value = false
            saveLock.unlock()
        }
    }

    suspend fun discardDraft() {
        val session = _session.value
        val disposable = wallpaperDraftFileToDelete(
            savedPath = session.saved.path,
            draftPath = session.draft.path,
            historyPaths = TweakDataStore.wallpaperHistoryFlow().first().map { it.path }.toSet(),
        )
        _session.value = session.copy(draft = session.saved)
        if (disposable != null) deletePrivateWallpaper(disposable)
    }

    private fun import(failure: WallpaperNotice, copy: suspend () -> String) {
        viewModelScope.launch {
            if (!importLock.tryLock()) return@launch
            _busy.value = true
            try {
                replaceDraftPath(copy())
            } catch (_: Throwable) {
                _notice.emit(failure)
            } finally {
                _busy.value = false
                importLock.unlock()
            }
        }
    }

    private suspend fun replaceDraftPath(path: String) {
        val session = _session.value
        val disposable = wallpaperDraftFileToDelete(
            savedPath = session.saved.path,
            draftPath = session.draft.path,
            historyPaths = TweakDataStore.wallpaperHistoryFlow().first().map { it.path }.toSet(),
        )
        updateDraft { it.copy(path = path) }
        if (disposable != null && disposable != path) deletePrivateWallpaper(disposable)
    }

    private fun updateDraft(transform: (WallpaperEdit) -> WallpaperEdit) {
        val session = _session.value
        _session.value = session.copy(draft = transform(session.draft))
    }
}

private fun wallpaperFileExists(path: String): Boolean {
    return runCatching { FileSystem.SYSTEM.exists(path.toPath()) }.getOrDefault(false)
}
