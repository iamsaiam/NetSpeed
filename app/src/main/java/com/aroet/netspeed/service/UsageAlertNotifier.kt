package com.aroet.netspeed.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import androidx.core.app.NotificationCompat
import com.aroet.netspeed.R
import com.aroet.netspeed.data.AppSettings
import com.aroet.netspeed.data.LimitAlerts
import com.aroet.netspeed.data.SettingsStore
import com.aroet.netspeed.data.UsageTracker
import com.aroet.netspeed.util.Fmt

/** Handles daily and billing-cycle data-limit thresholds and their notifications. */
internal class UsageAlertNotifier(
    private val service: Service,
    private val notificationManager: NotificationManager,
    private val openAppIntent: () -> PendingIntent,
) {
    fun check(snap: UsageTracker.Snapshot, cfg: AppSettings, store: SettingsStore) {
        if (cfg.monthlyLimitBytes > 0L) {
            val percent = LimitAlerts.percent(snap.cycleMobile, cfg.monthlyLimitBytes)
            val last = if (store.cycleAlertKey() == snap.cycleStart) store.cycleAlertPercent() else 0
            val threshold = LimitAlerts.nextThreshold(percent, last)
            if (threshold > 0) {
                store.setCycleAlert(snap.cycleStart, threshold)
                notifyLimit(
                    id = ALERT_CYCLE_ID + threshold,
                    threshold = threshold,
                    textRes = R.string.alert_cycle_text,
                    used = snap.cycleMobile,
                    limit = cfg.monthlyLimitBytes,
                )
            } else if (store.cycleAlertKey() != snap.cycleStart) {
                store.setCycleAlert(snap.cycleStart, 0)
            }
        }

        if (cfg.dailyLimitBytes > 0L) {
            val percent = LimitAlerts.percent(snap.todayMobile, cfg.dailyLimitBytes)
            val last = if (store.dailyAlertKey() == snap.day) store.dailyAlertPercent() else 0
            val threshold = LimitAlerts.nextThreshold(percent, last)
            if (threshold > 0) {
                store.setDailyAlert(snap.day, threshold)
                notifyLimit(
                    id = ALERT_DAILY_ID + threshold,
                    threshold = threshold,
                    textRes = R.string.alert_daily_text,
                    used = snap.todayMobile,
                    limit = cfg.dailyLimitBytes,
                )
            } else if (store.dailyAlertKey() != snap.day) {
                store.setDailyAlert(snap.day, 0)
            }
        }
    }

    private fun notifyLimit(id: Int, threshold: Int, textRes: Int, used: Long, limit: Long) {
        if (!notificationManager.areNotificationsEnabled()) return
        val title = if (threshold >= 100) {
            service.getString(R.string.alert_title_reached)
        } else {
            service.getString(R.string.alert_title_warning, threshold)
        }
        val text = service.getString(textRes, Fmt.bytesText(used), Fmt.bytesText(limit))
        val alert = NotificationCompat.Builder(service, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mobile)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openAppIntent())
            .build()
        notificationManager.notify(id, alert)
    }

    private companion object {
        const val ALERT_CYCLE_ID = 1100
        const val ALERT_DAILY_ID = 1200
    }
}
