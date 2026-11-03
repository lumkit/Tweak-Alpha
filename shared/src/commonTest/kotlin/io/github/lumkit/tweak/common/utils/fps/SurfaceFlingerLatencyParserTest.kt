package io.github.lumkit.tweak.common.utils.fps

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SurfaceFlingerLatencyParserTest {

    private val parser = SurfaceFlingerLatencyParser()

    @Test
    fun parsesSteadyFrameRateFromActualColumn() {
        val now = 20_000_000_000L
        val period = 11_111_111L // 90Hz
        val buffer = buffer(period, steady(now, period))

        assertEquals(90f, parser.parse(buffer, buffer.size, 2, now)!!, 1f)
    }

    @Test
    fun fallsBackToDesiredColumnWhenActualIsZero() {
        val now = 20_000_000_000L
        val period = 11_111_111L
        val rows = steady(now, period).map { (ts, _) -> ts to 0L }
        val buffer = buffer(period, rows)

        assertEquals(90f, parser.parse(buffer, buffer.size, 2, now)!!, 1f)
    }

    @Test
    fun fallsBackToActualColumnWhenDesiredIsZero() {
        val now = 20_000_000_000L
        val period = 16_666_666L
        val rows = steady(now, period).map { (_, ts) -> 0L to ts }
        val buffer = buffer(period, rows)

        assertEquals(60f, parser.parse(buffer, buffer.size, 1, now)!!, 1f)
    }

    @Test
    fun handlesSpaceSeparatorsAndCrLf() {
        val now = 20_000_000_000L
        val period = 16_666_666L
        val buffer = buffer(period, steady(now, period), separator = " ", lineEnding = "\r\n")

        assertEquals(60f, parser.parse(buffer, buffer.size, 2, now)!!, 1f)
    }

    @Test
    fun staleFramesReportZero() {
        val now = 20_000_000_000L
        val period = 16_666_666L
        val lastFrame = now - 2_000_000_000L
        val buffer = buffer(period, steady(lastFrame, period))

        assertEquals(0f, parser.parse(buffer, buffer.size, 2, now)!!, 0.001f)
    }

    @Test
    fun returnsNullWhenEveryTimestampIsZero() {
        val now = 20_000_000_000L
        val rows = List(127) { 0L to 0L }
        val buffer = buffer(16_666_666L, rows)

        assertNull(parser.parse(buffer, buffer.size, 2, now))
    }

    @Test
    fun lowFrameRateUsesLastTwoFrames() {
        val now = 20_000_000_000L
        val rows = listOf(now - 500_000_000L to now - 500_000_000L, now to now)
        val buffer = buffer(16_666_666L, rows)

        assertEquals(2f, parser.parse(buffer, buffer.size, 2, now)!!, 0.1f)
    }

    @Test
    fun clampsFrameRateToRefreshRate() {
        val now = 20_000_000_000L
        val framePeriod = 8_000_000L // 125fps
        val buffer = buffer(16_666_666L, steady(now, framePeriod)) // 60Hz 面板

        assertEquals(120f, parser.parse(buffer, buffer.size, 2, now)!!, 1f)
    }

    @Test
    fun singleFrameReportsZero() {
        val now = 20_000_000_000L
        val buffer = buffer(16_666_666L, listOf(now to now))

        assertEquals(0f, parser.parse(buffer, buffer.size, 2, now)!!, 0.001f)
    }

    private fun steady(now: Long, period: Long, count: Int = 127): List<Pair<Long, Long>> {
        return List(count) { index ->
            val ts = now - (count - 1 - index) * period
            ts to ts
        }
    }

    private fun buffer(
        periodNanos: Long,
        rows: List<Pair<Long, Long>>,
        separator: String = "\t",
        lineEnding: String = "\n",
    ): ByteArray {
        val sb = StringBuilder()
        if (periodNanos > 0L) {
            sb.append(periodNanos).append(lineEnding)
        }
        for ((desired, actual) in rows) {
            sb.append(0L)
                .append(separator)
                .append(desired)
                .append(separator)
                .append(actual)
                .append(lineEnding)
        }
        return sb.toString().toByteArray()
    }
}
