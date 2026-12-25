package com.aroet.netspeed

import com.aroet.netspeed.util.Days
import org.junit.Assert.assertEquals
import org.junit.Test

class DaysTest {

    @Test
    fun isoFormatsEpochDays() {
        assertEquals("1970-01-01", Days.iso(0))
        assertEquals("2000-03-01", Days.iso(11017))
    }

    @Test
    fun labelsUseSuppliedWords() {
        assertEquals("Today", Days.label(500, 500, "Today", "Yesterday"))
        assertEquals("Yesterday", Days.label(499, 500, "Today", "Yesterday"))
        assertEquals("\u0986\u099C", Days.label(500, 500, "\u0986\u099C", "\u0997\u09A4\u0995\u09BE\u09B2"))
    }

    @Test
    fun startOfDayRoundTrips() {
        val day = 20_000L
        assertEquals(day, Days.today(Days.startOfDayMillis(day)))
        assertEquals(day - 1, Days.today(Days.startOfDayMillis(day) - 1))
    }
}
