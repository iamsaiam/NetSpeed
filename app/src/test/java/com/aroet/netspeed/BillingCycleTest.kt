package com.aroet.netspeed

import com.aroet.netspeed.data.AppSettings
import com.aroet.netspeed.data.BillingCycle
import com.aroet.netspeed.data.CycleMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BillingCycleTest {

    private fun day(y: Int, m: Int, d: Int) = BillingCycle.daysFromCivil(y, m, d)

    @Test
    fun civilConversionRoundTrips() {
        assertEquals(0L, day(1970, 1, 1))
        assertEquals(11017L, day(2000, 3, 1))
        var z = -1000L
        while (z < 40_000L) {
            val (y, m, d) = BillingCycle.civilFromDays(z)
            assertEquals(z, day(y, m, d))
            z += 37
        }
        assertEquals(Triple(2000, 3, 1), BillingCycle.civilFromDays(11017))
        assertEquals(Triple(2024, 2, 29), BillingCycle.civilFromDays(day(2024, 2, 29)))
    }

    @Test
    fun calendarMonthStartsOnTheFirst() {
        val s = AppSettings()
        assertEquals(day(2026, 3, 1), BillingCycle.start(s, day(2026, 3, 10)))
        assertEquals(day(2026, 3, 1), BillingCycle.start(s, day(2026, 3, 1)))
        assertEquals(day(2026, 4, 1), BillingCycle.nextStart(s, day(2026, 3, 10)))
        assertEquals(22, BillingCycle.daysLeft(s, day(2026, 3, 10)))
        assertTrue(BillingCycle.isCalendarMonth(s))
    }

    @Test
    fun customResetDayHandlesMonthAndYearWrap() {
        val s = AppSettings(cycleResetDay = 15)
        assertEquals(day(2026, 2, 15), BillingCycle.start(s, day(2026, 3, 10)))
        assertEquals(day(2026, 3, 15), BillingCycle.start(s, day(2026, 3, 15)))
        assertEquals(day(2025, 12, 15), BillingCycle.start(s, day(2026, 1, 5)))
        assertEquals(day(2026, 3, 15), BillingCycle.nextStart(s, day(2026, 3, 10)))
        assertEquals(day(2027, 1, 15), BillingCycle.nextStart(s, day(2026, 12, 20)))
        assertFalse(BillingCycle.isCalendarMonth(s))
    }

    @Test
    fun resetDayIsClampedToTwentyEight() {
        val s = AppSettings(cycleResetDay = 31)
        assertEquals(day(2026, 2, 28), BillingCycle.start(s, day(2026, 3, 10)))
    }

    @Test
    fun packCyclesRepeatFromTheStartDay() {
        val start = day(2026, 3, 1)
        val s = AppSettings(cycleMode = CycleMode.Pack, cyclePackDays = 30, cyclePackStartDay = start)
        assertEquals(start, BillingCycle.start(s, start))
        assertEquals(start, BillingCycle.start(s, start + 29))
        assertEquals(start + 30, BillingCycle.start(s, start + 30))
        assertEquals(start + 30, BillingCycle.nextStart(s, start + 5))
        assertEquals(25, BillingCycle.daysLeft(s, start + 5))
        assertEquals(start, BillingCycle.start(s, start - 3))
        assertFalse(BillingCycle.isCalendarMonth(s))
    }

    @Test
    fun packWithoutStartFallsBackToMonthly() {
        val s = AppSettings(cycleMode = CycleMode.Pack, cyclePackDays = 7, cyclePackStartDay = 0)
        assertEquals(day(2026, 3, 1), BillingCycle.start(s, day(2026, 3, 10)))
        assertTrue(BillingCycle.isCalendarMonth(s))
    }
}
