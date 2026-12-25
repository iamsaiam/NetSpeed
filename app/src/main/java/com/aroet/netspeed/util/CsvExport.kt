package com.aroet.netspeed.util

import com.aroet.netspeed.data.DayUsage

/** Plain-text exports. Pure functions so they can be unit-tested. */
object CsvExport {

    /** One line per day, oldest first, with Latin digits and ISO dates so spreadsheets read it everywhere. */
    fun usageCsv(rows: List<DayUsage>): String {
        val sb = StringBuilder("date,wifi_bytes,mobile_bytes,total_bytes\n")
        for (r in rows.sortedBy { it.day }) {
            sb.append(Days.iso(r.day)).append(',')
                .append(r.wifi).append(',')
                .append(r.mobile).append(',')
                .append(r.total).append('\n')
        }
        return sb.toString()
    }
}
