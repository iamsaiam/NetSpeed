package com.aroet.netspeed.data

import com.aroet.netspeed.util.Days
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Owns the in-memory counters that sit between the meter and the database.
 *
 * Bytes are collected in memory and written to the store every few seconds. After every write the
 * counters are re-read from the store, so changes made elsewhere (system statistics back-fill,
 * "clear history") are picked up and can never be overwritten by stale numbers.
 * All methods are thread-safe: the service, the UI and the widget share one instance.
 */
class UsageTracker(
    private val store: UsageStore,
    private val today: () -> Long = { Days.today() },
) {

    data class Snapshot(
        val day: Long,
        val todayMobile: Long,
        val todayWifi: Long,
        val cycleStart: Long,
        val cycleMobile: Long,
    )

    private val lock = Any()
    private var day = Long.MIN_VALUE
    private var baseMobile = 0L
    private var baseWifi = 0L
    private var pendingMobile = 0L
    private var pendingWifi = 0L
    private var cycleStart = Long.MIN_VALUE
    private var cycleBase = 0L
    private var ticks = 0

    private val _revision = MutableStateFlow(0)

    /** Increases whenever stored usage changed. The UI reloads history when it changes. */
    val revision: StateFlow<Int> = _revision.asStateFlow()

    /** (Re)loads everything from the store. Call when metering starts. */
    fun begin(settings: AppSettings): Snapshot = synchronized(lock) {
        pendingMobile = 0L
        pendingWifi = 0L
        day = today()
        cycleStart = BillingCycle.start(settings, day)
        reloadLocked()
        ticks = 0
        snapshotLocked()
    }

    /** Adds the bytes moved since the last call and returns the up-to-date counters. */
    fun record(deltaMobile: Long, deltaWifi: Long, settings: AppSettings): Snapshot = synchronized(lock) {
        val now = today()
        if (day == Long.MIN_VALUE || now != day) {
            flushLocked()
            day = now
            cycleStart = BillingCycle.start(settings, day)
            reloadLocked()
        } else {
            val cs = BillingCycle.start(settings, day)
            if (cs != cycleStart) {
                flushLocked()
                cycleStart = cs
                reloadLocked()
            }
        }
        pendingMobile += deltaMobile.coerceAtLeast(0L)
        pendingWifi += deltaWifi.coerceAtLeast(0L)
        ticks++
        if (ticks % FLUSH_EVERY == 0) flushLocked()
        snapshotLocked()
    }

    fun flush() = synchronized(lock) { flushLocked() }

    /** Wipes stored usage and the in-memory counters together. */
    fun clearAll() = synchronized(lock) {
        pendingMobile = 0L
        pendingWifi = 0L
        baseMobile = 0L
        baseWifi = 0L
        cycleBase = 0L
        store.clearUsage()
        _revision.update { it + 1 }
    }

    /** Tell listeners that something outside the tracker changed the stored usage. */
    fun notifyExternalChange() {
        _revision.update { it + 1 }
    }

    private fun flushLocked() {
        val hadPending = pendingMobile > 0L || pendingWifi > 0L
        if (hadPending && day != Long.MIN_VALUE) {
            store.add(day, pendingMobile, pendingWifi)
            pendingMobile = 0L
            pendingWifi = 0L
        }
        if (day != Long.MIN_VALUE) reloadLocked()
        if (hadPending) _revision.update { it + 1 }
    }

    private fun reloadLocked() {
        val row = store.get(day)
        baseMobile = row.mobile
        baseWifi = row.wifi
        cycleBase = store.sumMobile(cycleStart, day)
    }

    private fun snapshotLocked() = Snapshot(
        day = day,
        todayMobile = baseMobile + pendingMobile,
        todayWifi = baseWifi + pendingWifi,
        cycleStart = cycleStart,
        cycleMobile = cycleBase + pendingMobile,
    )

    private companion object {
        const val FLUSH_EVERY = 5
    }
}
