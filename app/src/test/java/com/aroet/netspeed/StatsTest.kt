package com.aroet.netspeed

import com.aroet.netspeed.util.Stats
import org.junit.Assert.assertEquals
import org.junit.Test

class StatsTest {

    @Test
    fun medianHandlesEdgeCases() {
        assertEquals(0L, Stats.median(emptyList()))
        assertEquals(5L, Stats.median(listOf(5L)))
        assertEquals(2L, Stats.median(listOf(1L, 3L, 2L)))
        assertEquals(2L, Stats.median(listOf(1L, 2L, 3L, 4L)))
    }

    @Test
    fun jitterIsMeanOfSuccessiveDifferences() {
        assertEquals(3L, Stats.jitter(listOf(10L, 12L, 9L)))
        assertEquals(0L, Stats.jitter(listOf(5L)))
        assertEquals(0L, Stats.jitter(listOf(7L, 7L, 7L)))
    }

    @Test
    fun lossPercentIsRounded() {
        assertEquals(25, Stats.lossPercent(2, 8))
        assertEquals(0, Stats.lossPercent(0, 0))
        assertEquals(33, Stats.lossPercent(1, 3))
        assertEquals(100, Stats.lossPercent(5, 5))
    }

    @Test
    fun rateIsBytesPerSecond() {
        assertEquals(2_000_000L, Stats.bytesPerSecond(1_000_000, 500_000_000))
        assertEquals(0L, Stats.bytesPerSecond(1_000_000, 0))
        assertEquals(0L, Stats.bytesPerSecond(0, 1_000_000_000))
    }
}
