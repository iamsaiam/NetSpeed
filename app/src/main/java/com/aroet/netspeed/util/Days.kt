package com.aroet.netspeed.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Local calendar-day helpers. A "day" is the number of local days since 1970-01-01. */
object Days {
    private const val DAY_MS = 86_400_000L

    fun today(now: Long = System.currentTimeMillis()): Long {
        val offset = TimeZone.getDefault().getOffset(now)
        return Math.floorDiv(now + offset, DAY_MS)
    }

    /** Local midnight at the start of [day], in epoch milliseconds. */
    fun startOfDayMillis(day: Long): Long {
        val utcMidnight = day * DAY_MS
        return utcMidnight - TimeZone.getDefault().getOffset(utcMidnight)
    }

    fun format(day: Long, pattern: String, locale: Locale = Locale.getDefault()): String {
        val f = SimpleDateFormat(pattern, locale)
        f.timeZone = TimeZone.getTimeZone("UTC")
        return f.format(Date(day * DAY_MS))
    }

    /** yyyy-MM-dd with Latin digits, for files. */
    fun iso(day: Long): String = format(day, "yyyy-MM-dd", Locale.US)

    /** Day label with localised words for today and yesterday supplied by the caller. */
    fun label(day: Long, today: Long, todayLabel: String, yesterdayLabel: String): String = when (day) {
        today -> todayLabel
        today - 1 -> yesterdayLabel
        else -> format(day, "MMM d, EEE")
    }
}
