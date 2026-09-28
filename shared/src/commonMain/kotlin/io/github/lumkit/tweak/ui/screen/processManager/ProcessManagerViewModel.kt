package io.github.lumkit.tweak.ui.screen.processManager

import androidx.lifecycle.viewModelScope
import io.github.lumkit.tweak.common.base.BaseViewModel
import io.github.lumkit.tweak.common.utils.ProcessUtils
import io.github.lumkit.tweak.common.utils.TweakDataStore
import io.github.lumkit.tweak.model.ProcessInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.time.Duration.Companion.seconds

enum class ProcessFilterMode {
    AndroidUser,
    AndroidSystem,
    Android,
    Other,
    All,
}

enum class ProcessSortMode {
    Cpu,
    Res,
    Pid,
    /** 保持采样原始顺序，不额外排序 */
    None,
}

@OptIn(ExperimentalAtomicApi::class)
class ProcessManagerViewModel : BaseViewModel() {
    private val _supported = MutableStateFlow(false)
    val supported = _supported.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading = _loading.asStateFlow()

    private val _processes = MutableStateFlow<List<ProcessInfo>>(emptyList())
    val processes = _processes.asStateFlow()

    private val _filterMode = MutableStateFlow(ProcessFilterMode.AndroidUser)
    val filterMode = _filterMode.asStateFlow()

    private val _sortMode = MutableStateFlow(ProcessSortMode.Cpu)
    val sortMode = _sortMode.asStateFlow()

    private val _searchMode = MutableStateFlow(false)
    val searchMode = _searchMode.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _detail = MutableStateFlow<ProcessInfo?>(null)
    val detail = _detail.asStateFlow()

    private val _detailLoading = MutableStateFlow(false)
    val detailLoading = _detailLoading.asStateFlow()

    val filteredProcesses = combine(
        _processes,
        _filterMode,
        _searchQuery,
    ) { list, filter, query ->
        list.filter { matchesFilter(it, filter) && matchesQuery(it, query) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private var refreshJob: Job? = null
    private var hasCompletedInitialRefresh = false

    private val detailGeneration = AtomicInt(0)

    init {
        viewModelScope.launch {
            val ordinal = TweakDataStore.processManagerFilterModeOrdinalFlow().first()
            _filterMode.value = ProcessFilterMode.entries.getOrNull(ordinal)
                ?: ProcessFilterMode.AndroidUser
        }
    }

    fun setFilterMode(mode: ProcessFilterMode, persist: Boolean = true) {
        _filterMode.value = mode
        if (persist) {
            viewModelScope.launch {
                TweakDataStore.setProcessManagerFilterModeOrdinal(mode.ordinal)
            }
        }
    }

    fun setSortMode(mode: ProcessSortMode) {
        _sortMode.value = mode
    }

    fun setSearchMode(enabled: Boolean) {
        _searchMode.value = enabled
        if (!enabled) {
            _searchQuery.value = ""
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun startAutoRefresh() {
        if (refreshJob?.isActive == true) {
            return
        }
        refreshJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                refreshOnceInternal()
                delay(3.seconds)
            }
        }
    }

    fun onResume() {
        refreshOnce()
        startAutoRefresh()
    }

    fun stopAutoRefresh() {
        refreshJob?.cancel()
        refreshJob = null
    }

    fun refreshOnce() {
        viewModelScope.launch(Dispatchers.IO) {
            refreshOnceInternal()
        }
    }

    fun openDetail(process: ProcessInfo) {
        val generation = detailGeneration.fetchAndAdd(1) + 1
        // 列表行已经够显示。详情补全失败或卡住时，不能把整张表留在转圈。
        _detail.value = process
        _detailLoading.value = true
        viewModelScope.launch {
            delay(8.seconds)
            if (generation == detailGeneration.load()) {
                _detailLoading.value = false
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = try {
                ProcessUtils.getProcessDetail(process.pid)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                null
            }
            if (generation != detailGeneration.load()) {
                return@launch
            }
            if (loaded != null) {
                _detail.value = loaded
            }
            _detailLoading.value = false
        }
    }

    fun dismissDetail() {
        detailGeneration.fetchAndAdd(1)
        _detail.value = null
        _detailLoading.value = false
    }

    fun killProcess(pid: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            ProcessUtils.killProcess(pid)
            dismissDetail()
            refreshOnce()
        }
    }

    fun killApp(process: ProcessInfo) {
        viewModelScope.launch(Dispatchers.IO) {
            ProcessUtils.killProcess(process)
            dismissDetail()
            refreshOnce()
        }
    }

    fun indexOfTarget(
        list: List<ProcessInfo>,
        scrollToPackage: String,
        scrollToPid: Int,
    ): Int {
        if (scrollToPid > 0) {
            val byPid = list.indexOfFirst { it.pid == scrollToPid }
            if (byPid >= 0) {
                return byPid
            }
        }
        if (scrollToPackage.isNotBlank()) {
            val byPackage = list.indexOfFirst {
                it.appPackageName == scrollToPackage || it.name.startsWith("$scrollToPackage:")
            }
            if (byPackage >= 0) {
                return byPackage
            }
        }
        return -1
    }

    private fun matchesFilter(info: ProcessInfo, filter: ProcessFilterMode): Boolean {
        return when (filter) {
            ProcessFilterMode.AndroidUser -> info.isAndroidUserProcess
            ProcessFilterMode.AndroidSystem -> info.isSystemProcess
            ProcessFilterMode.Android -> info.isAndroidProcess
            ProcessFilterMode.Other -> info.isOtherProcess
            ProcessFilterMode.All -> true
        }
    }

    private fun matchesQuery(info: ProcessInfo, query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) {
            return true
        }
        return info.displayName.contains(q, ignoreCase = true) ||
            info.name.contains(q, ignoreCase = true) ||
            info.user.contains(q, ignoreCase = true) ||
            info.command.contains(q, ignoreCase = true) ||
            info.cmdline.contains(q, ignoreCase = true) ||
            info.pid.toString().contains(q)
    }

    private suspend fun refreshOnceInternal() {
        val shouldShowLoading = !hasCompletedInitialRefresh && _processes.value.isEmpty()
        if (shouldShowLoading) {
            _loading.value = true
        }
        try {
            val isSupported = ProcessUtils.supported()
            _supported.value = isSupported
            if (!isSupported) {
                if (!hasCompletedInitialRefresh) {
                    _processes.value = emptyList()
                }
                return
            }
            _processes.value = ProcessUtils.getAllProcess()
        } catch (_: Throwable) {
            ProcessUtils.reset()
            if (!hasCompletedInitialRefresh) {
                _supported.value = false
                _processes.value = emptyList()
            }
        } finally {
            hasCompletedInitialRefresh = true
            _loading.value = false
        }
    }

    fun sortProcesses(list: List<ProcessInfo>, sort: ProcessSortMode): List<ProcessInfo> {
        return when (sort) {
            ProcessSortMode.None -> list
            else -> list.sortedWith(sortComparator(sort))
        }
    }

    private fun sortComparator(sort: ProcessSortMode): Comparator<ProcessInfo> {
        return when (sort) {
            ProcessSortMode.Cpu -> compareByDescending { it.cpu }
            ProcessSortMode.Res -> compareByDescending { it.res }
            ProcessSortMode.Pid -> compareByDescending { it.pid }
            ProcessSortMode.None -> compareBy { 0 }
        }
    }
}
