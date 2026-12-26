package com.aroet.netspeed.util

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Process
import android.provider.Settings

data class AppUsageInfo(
    /** Empty for the combined "system and other apps" row. */
    val packageName: String,
    val appName: String,
    val wifiBytes: Long,
    val mobileBytes: Long,
) {
    val total: Long get() = wifiBytes + mobileBytes
}

/** Where mobile statistics can be read from on this device. */
data class MobileQuery(val supported: Boolean, val subscriberId: String?)

/** Per-app data usage from the system's [NetworkStatsManager]. Needs "usage access". */
@Suppress("DEPRECATION")
object AppUsageProvider {

    fun hasUsagePermission(context: Context): Boolean {
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        @Suppress("DEPRECATION")
        val mode = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun usageAccessIntent(context: Context): Intent {
        val base = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val withPackage = Intent(base).setData(Uri.parse("package:${context.packageName}"))
        return if (withPackage.resolveActivity(context.packageManager) != null) withPackage else base
    }

    /** Query all mobile networks without reading the subscriber's restricted SIM identifier. */
    fun mobileQuery(): MobileQuery = MobileQuery(supported = true, subscriberId = null)

    /** Usage per app between [startMillis] and [endMillis], biggest first. Call from a background thread. */
    fun load(context: Context, startMillis: Long, endMillis: Long, limit: Int = 60): List<AppUsageInfo> {
        val nsm = context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
            ?: return emptyList()
        val wifi = collect(nsm, ConnectivityManager.TYPE_WIFI, null, startMillis, endMillis)
        val mq = mobileQuery()
        val mobile = if (mq.supported) {
            collect(nsm, ConnectivityManager.TYPE_MOBILE, mq.subscriberId, startMillis, endMillis)
        } else {
            emptyMap()
        }

        val pm = context.packageManager
        val result = ArrayList<AppUsageInfo>()
        var otherWifi = 0L
        var otherMobile = 0L
        for (uid in (wifi.keys + mobile.keys).distinct()) {
            val w = wifi[uid] ?: 0L
            val m = mobile[uid] ?: 0L
            if (w + m <= 0L) continue
            val label = labelForUid(pm, uid)
            if (label == null) {
                otherWifi += w
                otherMobile += m
            } else {
                result.add(AppUsageInfo(label.first, label.second, w, m))
            }
        }
        // The same package can appear under several uids (work profile, shared uid). Merge them.
        val merged = result.groupBy { it.packageName }.map { (pkg, rows) ->
            AppUsageInfo(pkg, rows.first().appName, rows.sumOf { it.wifiBytes }, rows.sumOf { it.mobileBytes })
        }.toMutableList()
        if (otherWifi + otherMobile > 0L) merged.add(AppUsageInfo("", "Other apps", otherWifi, otherMobile))
        return merged.sortedByDescending { it.total }.take(limit)
    }

    private fun collect(
        nsm: NetworkStatsManager,
        type: Int,
        subscriberId: String?,
        start: Long,
        end: Long,
    ): Map<Int, Long> {
        val totals = HashMap<Int, Long>()
        var stats: NetworkStats? = null
        try {
            stats = nsm.querySummary(type, subscriberId, start, end)
            val bucket = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                stats.getNextBucket(bucket)
                totals[bucket.uid] = (totals[bucket.uid] ?: 0L) + bucket.rxBytes + bucket.txBytes
            }
        } catch (_: Exception) {
            // Statistics unavailable for this transport; report what we have.
        } finally {
            try {
                stats?.close()
            } catch (_: Exception) {
            }
        }
        return totals
    }

    /** (package, label) for a uid, or null when the system hides it from us. */
    private fun labelForUid(pm: PackageManager, uid: Int): Pair<String, String>? {
        if (uid < 0) return null
        val packages = pm.getPackagesForUid(uid) ?: return null
        for (pkg in packages) {
            try {
                val info = pm.getApplicationInfo(pkg, 0)
                return pkg to pm.getApplicationLabel(info).toString()
            } catch (_: PackageManager.NameNotFoundException) {
            }
        }
        return null
    }
}
