package com.aroet.netspeed.data

/**
 * Pure date maths for the data-limit cycle. Days are "local epoch days" (days since 1970-01-01 in the
 * device time zone), the same unit the usage database uses. No java.time so it works on API 24.
 */
object BillingCycle {

    fun daysFromCivil(year: Int, month: Int, day: Int): Long {
        val y = if (month <= 2) year - 1 else year
        val era = Math.floorDiv(y, 400)
        val yoe = y - era * 400
        val mp = (month + 9) % 12
        val doy = (153 * mp + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era.toLong() * 146097L + doe - 719468L
    }

    /** Returns (year, month 1..12, day 1..31). */
    fun civilFromDays(epochDay: Long): Triple<Int, Int, Int> {
        val z = epochDay + 719468L
        val era = Math.floorDiv(z, 146097L)
        val doe = (z - era * 146097L).toInt()
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val y = yoe + era * 400L
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = if (mp < 10) mp + 3 else mp - 9
        val year = (y + (if (m <= 2) 1 else 0)).toInt()
        return Triple(year, m, d)
    }

    fun start(s: AppSettings, today: Long): Long =
        start(s.cycleMode, s.cycleResetDay, s.cyclePackDays, s.cyclePackStartDay, today)

    /** First day of the cycle that contains [today]. */
    fun start(mode: CycleMode, resetDay: Int, packDays: Int, packStartDay: Long, today: Long): Long {
        if (mode == CycleMode.Pack && packStartDay > 0L && packDays > 0) {
            if (today < packStartDay) return packStartDay
            return packStartDay + Math.floorDiv(today - packStartDay, packDays.toLong()) * packDays
        }
        val rd = resetDay.coerceIn(1, 28)
        val (y, m, d) = civilFromDays(today)
        if (d >= rd) return daysFromCivil(y, m, rd)
        val pm = if (m == 1) 12 else m - 1
        val py = if (m == 1) y - 1 else y
        return daysFromCivil(py, pm, rd)
    }

    fun nextStart(s: AppSettings, today: Long): Long {
        val cycleStart = start(s, today)
        if (s.cycleMode == CycleMode.Pack && s.cyclePackStartDay > 0L && s.cyclePackDays > 0) {
            return cycleStart + s.cyclePackDays
        }
        val (y, m, _) = civilFromDays(cycleStart)
        val nm = if (m == 12) 1 else m + 1
        val ny = if (m == 12) y + 1 else y
        return daysFromCivil(ny, nm, s.cycleResetDay.coerceIn(1, 28))
    }

    /** Days remaining in the current cycle, counting today. */
    fun daysLeft(s: AppSettings, today: Long): Int = (nextStart(s, today) - today).toInt().coerceAtLeast(1)

    /** True when the cycle is simply "this calendar month". */
    fun isCalendarMonth(s: AppSettings): Boolean =
        !(s.cycleMode == CycleMode.Pack && s.cyclePackStartDay > 0L && s.cyclePackDays > 0) && s.cycleResetDay.coerceIn(1, 28) == 1
}
