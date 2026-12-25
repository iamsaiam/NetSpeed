package com.aroet.netspeed

import com.aroet.netspeed.data.DayUsage
import com.aroet.netspeed.util.CsvExport
import org.junit.Assert.assertEquals
import org.junit.Test

class CsvExportTest {

    @Test
    fun exportsSortedDailyRows() {
        val csv = CsvExport.usageCsv(listOf(DayUsage(11018, 5, 7), DayUsage(11017, 1, 2)))
        assertEquals(
            "date,wifi_bytes,mobile_bytes,total_bytes\n2000-03-01,2,1,3\n2000-03-02,7,5,12\n",
            csv,
        )
    }

    @Test
    fun emptyExportHasOnlyTheHeader() {
        assertEquals("date,wifi_bytes,mobile_bytes,total_bytes\n", CsvExport.usageCsv(emptyList()))
    }
}
