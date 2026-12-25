package com.aroet.netspeed.data

/** The few storage operations [UsageTracker] needs. Lets the tracker be unit-tested without SQLite. */
interface UsageStore {
    fun add(day: Long, mobile: Long, wifi: Long)
    fun get(day: Long): DayUsage
    fun sumMobile(from: Long, to: Long): Long
    fun clearUsage()
}
