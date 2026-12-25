package com.aroet.netspeed

import com.aroet.netspeed.data.DayUsage
import com.aroet.netspeed.data.LiveState
import com.aroet.netspeed.util.buildSeries
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageSeriesTest {

    private val today = 1000L
    private val history = mapOf(
        today to DayUsage(today, mobile = 30, wifi = 100),
        today - 2 to DayUsage(today - 2, mobile = 7, wifi = 9),
    )

    @Test
    fun fillsGapsWithZero() {
        val series = buildSeries(history, today - 2, today, LiveState(), today)
        assertEquals(3, series.size)
        assertEquals(DayUsage(today - 1, 0, 0), series[1])
        assertEquals(today - 2, series.first().day)
        assertEquals(today, series.last().day)
    }

    @Test
    fun liveCountersWinWhenLargerAndMeterRuns() {
        val live = LiveState(running = true, day = today, todayMobile = 50, todayWifi = 10)
        val series = buildSeries(history, today, today, live, today)
        assertEquals(DayUsage(today, mobile = 50, wifi = 100), series.single())
    }

    @Test
    fun liveCountersIgnoredWhenStoppedOrOtherDay() {
        val stopped = LiveState(running = false, day = today, todayMobile = 50, todayWifi = 500)
        assertEquals(DayUsage(today, 30, 100), buildSeries(history, today, today, stopped, today).single())
        val staleDay = LiveState(running = true, day = today - 1, todayMobile = 50, todayWifi = 500)
        assertEquals(DayUsage(today, 30, 100), buildSeries(history, today, today, staleDay, today).single())
    }
}
