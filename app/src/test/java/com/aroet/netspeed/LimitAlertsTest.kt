package com.aroet.netspeed

import com.aroet.netspeed.data.LimitAlerts
import org.junit.Assert.assertEquals
import org.junit.Test

class LimitAlertsTest {

    @Test
    fun percentIsSafe() {
        assertEquals(50, LimitAlerts.percent(50, 100))
        assertEquals(0, LimitAlerts.percent(50, 0))
        assertEquals(0, LimitAlerts.percent(-10, 100))
        assertEquals(150, LimitAlerts.percent(150, 100))
    }

    @Test
    fun announcesEachStepOnce() {
        assertEquals(0, LimitAlerts.nextThreshold(79, 0))
        assertEquals(80, LimitAlerts.nextThreshold(80, 0))
        assertEquals(0, LimitAlerts.nextThreshold(85, 80))
        assertEquals(90, LimitAlerts.nextThreshold(95, 80))
        assertEquals(100, LimitAlerts.nextThreshold(100, 90))
        assertEquals(0, LimitAlerts.nextThreshold(130, 100))
    }

    @Test
    fun jumpingPastSeveralStepsReportsTheHighest() {
        assertEquals(100, LimitAlerts.nextThreshold(100, 0))
        assertEquals(90, LimitAlerts.nextThreshold(92, 0))
    }
}
