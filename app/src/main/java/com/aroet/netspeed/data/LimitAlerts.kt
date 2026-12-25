package com.aroet.netspeed.data

/** Threshold logic for the data-limit alerts (80 %, 90 % and 100 %). */
object LimitAlerts {

    private val STEPS = intArrayOf(80, 90, 100)

    fun percent(used: Long, limit: Long): Int {
        if (limit <= 0L) return 0
        return (used.coerceAtLeast(0L) * 100L / limit).coerceAtMost(999L).toInt()
    }

    /** The highest step that has been reached and not yet announced, or 0 when there is nothing new. */
    fun nextThreshold(percent: Int, lastAlerted: Int): Int {
        for (i in STEPS.indices.reversed()) {
            val step = STEPS[i]
            if (percent >= step && lastAlerted < step) return step
        }
        return 0
    }
}
