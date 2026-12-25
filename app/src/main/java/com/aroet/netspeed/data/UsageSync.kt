package com.aroet.netspeed.data

import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import com.aroet.netspeed.util.AppUsageProvider
import com.aroet.netspeed.util.Days
import kotlin.math.max

/**
 * Fills gaps in the daily history from Android's own network statistics (needs "usage access").
 *
 * The foreground meter only counts while it is running, so traffic during reboots or while the service
 * was stopped would otherwise be lost. The system keeps its own hourly records; this copies them into
 * the database, raising a day's numbers but never lowering them.
 */
@Suppress("DEPRECATION")
object UsageSync {

    private const val DAYS_BACK = 30
    private const val MIN_INTERVAL_MS = 10 * 60_000L
    private const val KEEP_DAYS = 400

    /** Returns true when a sync actually ran. Blocking: call from a background thread. */
    @Synchronized
    fun sync(context: Context, db: UsageDb, store: SettingsStore, force: Boolean = false): Boolean {
        if (!AppUsageProvider.hasUsagePermission(context)) return false
        val nowMs = System.currentTimeMillis()
        if (!force && nowMs - store.lastUsageSync() < MIN_INTERVAL_MS) return false
        val nsm = context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager ?: return false

        val baseline = store.state.value.usageBaselineMillis
        val today = Days.today(nowMs)
        val mobileQuery = AppUsageProvider.mobileQuery()
        val lastSyncMs = store.lastUsageSync()
        val startDay = if (lastSyncMs > 0L) max(today - DAYS_BACK, Days.today(lastSyncMs) - 1) else (today - DAYS_BACK)

        for (day in startDay..today) {
            val start = max(Days.startOfDayMillis(day), baseline)
            val end = if (day == today) nowMs else Days.startOfDayMillis(day + 1)
            if (end <= start) continue
            val wifi = deviceBytes(nsm, ConnectivityManager.TYPE_WIFI, null, start, end)
            val mobile = if (mobileQuery.supported) {
                deviceBytes(nsm, ConnectivityManager.TYPE_MOBILE, mobileQuery.subscriberId, start, end)
            } else {
                0L
            }
            if (wifi > 0L || mobile > 0L) db.raiseDay(day, mobile, wifi)
        }
        db.pruneOlderThan(today - KEEP_DAYS)
        store.setLastUsageSync(nowMs)
        return true
    }

    private fun deviceBytes(nsm: NetworkStatsManager, type: Int, subscriberId: String?, start: Long, end: Long): Long =
        try {
            val bucket = nsm.querySummaryForDevice(type, subscriberId, start, end)
            bucket.rxBytes + bucket.txBytes
        } catch (_: Exception) {
            0L
        }
}
