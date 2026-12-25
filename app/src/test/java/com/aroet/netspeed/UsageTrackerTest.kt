package com.aroet.netspeed

import com.aroet.netspeed.data.AppSettings
import com.aroet.netspeed.data.BillingCycle
import com.aroet.netspeed.data.DayUsage
import com.aroet.netspeed.data.UsageStore
import com.aroet.netspeed.data.UsageTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageTrackerTest {

    private class FakeStore : UsageStore {
        val rows = HashMap<Long, DayUsage>()
        override fun add(day: Long, mobile: Long, wifi: Long) {
            val r = rows[day] ?: DayUsage(day, 0, 0)
            rows[day] = DayUsage(day, r.mobile + mobile, r.wifi + wifi)
        }
        override fun get(day: Long) = rows[day] ?: DayUsage(day, 0, 0)
        override fun sumMobile(from: Long, to: Long) = rows.values.filter { it.day in from..to }.sumOf { it.mobile }
        override fun clearUsage() = rows.clear()
    }

    private val settings = AppSettings()
    private val day0 = BillingCycle.daysFromCivil(2026, 3, 10)

    @Test
    fun accumulatesTodayAndWritesEveryFifthTick() {
        val store = FakeStore()
        val tracker = UsageTracker(store) { day0 }
        tracker.begin(settings)
        val rev = tracker.revision.value
        repeat(4) { tracker.record(10, 20, settings) }
        assertEquals(DayUsage(day0, 0, 0), store.get(day0))
        val snap = tracker.record(10, 20, settings)
        assertEquals(50L, snap.todayMobile)
        assertEquals(100L, snap.todayWifi)
        assertEquals(DayUsage(day0, 50, 100), store.get(day0))
        assertTrue(tracker.revision.value > rev)
    }

    @Test
    fun rolloverClosesTheOldDay() {
        val store = FakeStore()
        var today = day0
        val tracker = UsageTracker(store) { today }
        tracker.begin(settings)
        tracker.record(100, 200, settings)
        today = day0 + 1
        val snap = tracker.record(5, 6, settings)
        assertEquals(DayUsage(day0, 100, 200), store.get(day0))
        assertEquals(day0 + 1, snap.day)
        assertEquals(5L, snap.todayMobile)
        assertEquals(6L, snap.todayWifi)
    }

    @Test
    fun cycleUsageIncludesEarlierDaysOfTheCycle() {
        val store = FakeStore()
        store.rows[BillingCycle.daysFromCivil(2026, 3, 2)] = DayUsage(BillingCycle.daysFromCivil(2026, 3, 2), 500, 0)
        store.rows[BillingCycle.daysFromCivil(2026, 2, 20)] = DayUsage(BillingCycle.daysFromCivil(2026, 2, 20), 9999, 0)
        val tracker = UsageTracker(store) { day0 }
        val begin = tracker.begin(settings)
        assertEquals(500L, begin.cycleMobile)
        assertEquals(BillingCycle.daysFromCivil(2026, 3, 1), begin.cycleStart)
        assertEquals(600L, tracker.record(100, 0, settings).cycleMobile)
    }

    @Test
    fun changingTheCycleRecomputesTheBase() {
        val store = FakeStore()
        val feb = BillingCycle.daysFromCivil(2026, 2, 20)
        store.rows[feb] = DayUsage(feb, 700, 0)
        val tracker = UsageTracker(store) { day0 }
        assertEquals(0L, tracker.begin(settings).cycleMobile)
        val custom = settings.copy(cycleResetDay = 15)
        assertEquals(700L, tracker.record(0, 0, custom).cycleMobile)
    }

    @Test
    fun clearAllWipesStoreAndCounters() {
        val store = FakeStore()
        val tracker = UsageTracker(store) { day0 }
        tracker.begin(settings)
        repeat(7) { tracker.record(10, 10, settings) }
        tracker.clearAll()
        assertTrue(store.rows.isEmpty())
        val snap = tracker.record(1, 2, settings)
        assertEquals(1L, snap.todayMobile)
        assertEquals(2L, snap.todayWifi)
        assertEquals(1L, snap.cycleMobile)
    }

    @Test
    fun externalChangesAreAdoptedAfterTheNextWrite() {
        val store = FakeStore()
        val tracker = UsageTracker(store) { day0 }
        tracker.begin(settings)
        store.rows[day0] = DayUsage(day0, 1000, 0)
        repeat(4) { tracker.record(1, 0, settings) }
        val snap = tracker.record(1, 0, settings)
        assertEquals(1005L, snap.todayMobile)
        assertEquals(1005L, store.get(day0).mobile)
    }

    @Test
    fun flushWritesPendingBytes() {
        val store = FakeStore()
        val tracker = UsageTracker(store) { day0 }
        tracker.begin(settings)
        tracker.record(3, 4, settings)
        tracker.flush()
        assertEquals(DayUsage(day0, 3, 4), store.get(day0))
    }
}
