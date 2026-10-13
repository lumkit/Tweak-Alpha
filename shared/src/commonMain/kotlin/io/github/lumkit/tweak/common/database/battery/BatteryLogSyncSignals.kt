package io.github.lumkit.tweak.common.database.battery

import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 客户端把 server 电池日志导入 Room 期间的界面信号。
 * 实时尾部追加不走这里，避免采集过程中反复遮罩和通知。
 */
object BatteryLogSyncSignals {
    /** 短于此时长的同步不弹遮罩，统计页触发的完成通知也不发。 */
    val noticeMinDuration = 700.milliseconds

    private val mutex = Mutex()
    private var depth = 0
    private var imported = false

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    private val _completed = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val completed: SharedFlow<Unit> = _completed.asSharedFlow()

    /**
     * @param gateNotice 统计页触发的同步：短于 [noticeMinDuration] 时不发完成通知。
     */
    suspend fun track(gateNotice: Boolean, block: suspend () -> Boolean) {
        val started = TimeSource.Monotonic.markNow()
        mutex.withLock {
            depth++
            _syncing.value = true
        }
        var didImport = false
        try {
            didImport = block()
        } finally {
            val notify = mutex.withLock {
                if (didImport) imported = true
                depth = (depth - 1).coerceAtLeast(0)
                val finished = depth == 0
                if (finished) _syncing.value = false
                val longEnough = !gateNotice || started.elapsedNow() >= noticeMinDuration
                val shouldNotify = finished && imported && longEnough
                if (finished) imported = false
                shouldNotify
            }
            if (notify) _completed.emit(Unit)
        }
    }
}
