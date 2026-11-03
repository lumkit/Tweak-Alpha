package io.github.lumkit.tweak.common.utils.fps

/**
 * 解析 `dumpsys SurfaceFlinger --latency <layer>` 输出并计算实时帧率。
 *
 * 与“按轮询间隔数新帧”相比：
 * - 帧率只由帧时间戳决定，不受 dumpsys 耗时和轮询抖动影响；
 * - 时间戳落后超过 [STALE_AFTER_NANOS] 直接判 0，静止画面不会残留旧帧率；
 * - 兼容 tab / 空格 / CRLF，以及只上报 desired 或只上报 actual 的设备；
 * - 用首行刷新周期做上限，过滤时间戳异常导致的离谱数值。
 *
 * 该类持有复用的解析缓冲，实例本身不可跨线程共享（采样器已串行化调用）。
 */
internal class SurfaceFlingerLatencyParser {

    private val desired = LongArray(MAX_SAMPLES)
    private val actual = LongArray(MAX_SAMPLES)
    private val fieldStarts = IntArray(MAX_FIELDS)
    private val fieldEnds = IntArray(MAX_FIELDS)

    /**
     * @param buffer `--latency` 原始输出
     * @param length 有效字节数
     * @param latencySource 1=第二列 desired present，2=第三列 actual present
     * @param nowNanos 当前 CLOCK_MONOTONIC 时间（[System.nanoTime]）
     * @return 最近 1s 的帧率；整段没有任何有效帧时返回 null（可尝试下一层）
     */
    fun parse(
        buffer: ByteArray,
        length: Int,
        latencySource: Int,
        nowNanos: Long,
    ): Float? {
        if (length <= 0) return null

        var refreshFps = 0f
        var headerConsumed = false
        var desiredCount = 0
        var actualCount = 0
        var lineStart = 0

        while (lineStart < length) {
            var lineEnd = lineStart
            while (lineEnd < length && buffer[lineEnd] != LF) lineEnd++
            var end = lineEnd
            if (end > lineStart && buffer[end - 1] == CR) end--

            var fieldCount = 0
            var p = lineStart
            while (p < end && fieldCount < MAX_FIELDS) {
                while (p < end && !isDigit(buffer[p])) p++
                if (p >= end) break
                val start = p
                while (p < end && isDigit(buffer[p])) p++
                fieldStarts[fieldCount] = start
                fieldEnds[fieldCount] = p
                fieldCount++
            }

            if (fieldCount == 0) {
                lineStart = lineEnd + 1
                continue
            }

            // 首行只有一列时是刷新周期，不是帧时间戳
            if (!headerConsumed && fieldCount == 1) {
                headerConsumed = true
                val period = parseNumber(buffer, fieldStarts[0], fieldEnds[0])
                if (period in MIN_REFRESH_NANOS..MAX_REFRESH_NANOS) {
                    refreshFps = 1_000_000_000f / period
                }
                lineStart = lineEnd + 1
                continue
            }
            headerConsumed = true

            if (fieldCount >= 2 && desiredCount < MAX_SAMPLES) {
                desired[desiredCount++] = parseNumber(buffer, fieldStarts[1], fieldEnds[1])
            }
            if (fieldCount >= 3 && actualCount < MAX_SAMPLES) {
                actual[actualCount++] = parseNumber(buffer, fieldStarts[2], fieldEnds[2])
            }

            lineStart = lineEnd + 1
        }

        if (desiredCount == 0 && actualCount == 0) return null

        val desiredMax = maxValid(desired, desiredCount)
        val actualMax = maxValid(actual, actualCount)
        // 配置列整列为空时自动换另一列，覆盖只上报 desired / actual 的设备
        val useActual = if (latencySource == 1) {
            desiredMax <= 0L && actualMax > 0L
        } else {
            actualMax > 0L || desiredMax <= 0L
        }
        val values = if (useActual) actual else desired
        val count = if (useActual) actualCount else desiredCount
        val maxTs = if (useActual) actualMax else desiredMax
        if (maxTs <= 0L) return null

        return computeFps(values, count, maxTs, refreshFps, nowNanos)
    }

    private fun computeFps(
        values: LongArray,
        count: Int,
        maxTs: Long,
        refreshFps: Float,
        nowNanos: Long,
    ): Float {
        val delta = nowNanos - maxTs
        // 时间戳基准正常时才能用“当前时间”判断静止；异常基准退化为按最后一帧时间对齐
        val comparable = delta in -5_000_000_000L..86_400_000_000_000L
        if (comparable && delta > STALE_AFTER_NANOS) return 0f

        val end = if (comparable) maxOf(nowNanos, maxTs) else maxTs
        val windowStart = end - WINDOW_NANOS
        var frames = 0
        var minTs = Long.MAX_VALUE
        var lastTs = 0L
        for (i in 0 until count) {
            val ts = values[i]
            if (!isValidTimestamp(ts)) continue
            if (ts < windowStart || ts > end) continue
            frames++
            if (ts < minTs) minTs = ts
            if (ts > lastTs) lastTs = ts
        }

        var fps = 0f
        if (frames >= 2 && lastTs > minTs) {
            fps = (frames - 1) * 1_000_000_000f / (lastTs - minTs)
        } else if (comparable && delta <= STALE_AFTER_NANOS) {
            // 低帧率场景窗口内不足两帧：用最后两帧的间隔
            var last = 0L
            var prev = 0L
            for (i in 0 until count) {
                val ts = values[i]
                if (!isValidTimestamp(ts)) continue
                if (ts > last) {
                    prev = last
                    last = ts
                } else if (ts > prev) {
                    prev = ts
                }
            }
            if (prev > 0L && last > prev) {
                fps = 1_000_000_000f / (last - prev)
            }
        }

        if (!fps.isFinite() || fps <= 0f) return 0f
        // 刷新周期只做粗粒度上限（部分设备首行是旧的显示模式周期，留 2 倍余量）
        val upper = if (refreshFps in 10f..600f) refreshFps * 2f else MAX_PLAUSIBLE_FPS
        return fps.coerceAtMost(upper)
    }

    private fun maxValid(values: LongArray, count: Int): Long {
        var max = 0L
        for (i in 0 until count) {
            val value = values[i]
            if (isValidTimestamp(value) && value > max) max = value
        }
        return max
    }

    private fun parseNumber(buffer: ByteArray, start: Int, end: Int): Long {
        var value = 0L
        for (i in start until end) {
            value = value * 10 + (buffer[i] - DIGIT_0)
            if (value < 0L) return 0L
        }
        return value
    }

    private fun isValidTimestamp(ts: Long): Boolean = ts > 0L && ts != Long.MAX_VALUE

    private fun isDigit(value: Byte): Boolean = value in DIGIT_0..DIGIT_9

    private companion object {
        const val LF: Byte = 10
        const val CR: Byte = 13
        const val DIGIT_0: Byte = 48
        const val DIGIT_9: Byte = 57
        const val MAX_FIELDS = 4
        const val MAX_SAMPLES = 256

        /** 实时帧率统计窗口。 */
        const val WINDOW_NANOS = 1_000_000_000L

        /** 超过该时长没有新帧即视为静止。 */
        const val STALE_AFTER_NANOS = 1_500_000_000L

        const val MIN_REFRESH_NANOS = 2_000_000L
        const val MAX_REFRESH_NANOS = 100_000_000L
        const val MAX_PLAUSIBLE_FPS = 1_000f
    }
}
