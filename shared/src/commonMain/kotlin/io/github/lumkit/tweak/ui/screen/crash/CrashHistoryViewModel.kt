package io.github.lumkit.tweak.ui.screen.crash

import androidx.lifecycle.viewModelScope
import io.github.lumkit.tweak.common.base.BaseViewModel
import io.github.lumkit.tweak.common.crash.CrashLogEntry
import io.github.lumkit.tweak.common.crash.CrashLogStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class CrashHistoryViewModel : BaseViewModel() {
    private val _items = MutableStateFlow<List<CrashLogEntry>>(emptyList())
    val items = _items.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading = _loading.asStateFlow()
    
    init {
        viewModelScope.launch(Dispatchers.IO) {
            _items.value = runCatching { CrashLogStore.list() }.getOrDefault(emptyList())
            _loading.value = false
        }
    }
}