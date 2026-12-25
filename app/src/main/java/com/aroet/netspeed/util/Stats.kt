package com.aroet.netspeed.util

import kotlin.math.abs

/** Small pure helpers used by the speed test and its tests. */
object Stats {

    fun median(values: List<Long>): Long {
        if (values.isEmpty()) return 0L
        val s = values.sorted()
        val mid = s.size / 2
        return if (s.size % 2 == 1) s[mid] else (s[mid - 1] + s[mid]) / 2L
    }

    /** Mean absolute difference between consecutive samples. */
    fun jitter(values: List<Long>): Long {
        if (values.size < 2) return 0L
        var sum = 0L
        for (i in 1 until values.size) sum += abs(values[i] - values[i - 1])
        return Math.round(sum.toDouble() / (values.size - 1)).coerceAtLeast(0L)
    }

    fun lossPercent(failed: Int, total: Int): Int {
        if (total <= 0) return 0
        return Math.round(failed * 100.0 / total).toInt().coerceIn(0, 100)
    }

    fun bytesPerSecond(bytes: Long, nanos: Long): Long {
        if (nanos <= 0L || bytes <= 0L) return 0L
        return (bytes * 1_000_000_000.0 / nanos).toLong()
    }
}
