package com.aroet.netspeed.util

import com.aroet.netspeed.data.DayUsage
import com.aroet.netspeed.data.LiveState
import kotlin.math.max

/**
 * Builds a gap-free, ascending list of days from [from] to [to].
 * Today's row prefers the service's in-memory counters so it ticks live.
 */
fun buildSeries(
    history: Map<Long, DayUsage>,
    from: Long,
    to: Long,
    live: LiveState,
    today: Long = Days.today(),
): List<DayUsage> = (from..to).map { d ->
    val stored = history[d] ?: DayUsage(d, 0L, 0L)
    if (d == today && live.running && live.day == today) {
        DayUsage(d, max(stored.mobile, live.todayMobile), max(stored.wifi, live.todayWifi))
    } else {
        stored
    }
}
