package com.aroet.netspeed.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import com.aroet.netspeed.MainActivity
import com.aroet.netspeed.R
import com.aroet.netspeed.data.AppSettings
import com.aroet.netspeed.data.LimitAlerts
import com.aroet.netspeed.data.LiveState
import com.aroet.netspeed.data.UsageTracker
import com.aroet.netspeed.util.Fmt

internal const val SPEED_CHANNEL_ID = "speed_meter"
internal const val ALERT_CHANNEL_ID = "limit_alerts"

/** Owns foreground speed notifications, their channel, icon cache, and pause action. */
internal class SpeedNotificationController(
    private val service: Service,
    private val notificationManager: NotificationManager,
    private val currentSettings: () -> AppSettings,
    private val pauseAction: String,
) {
    private var lastNotificationKey = ""
    private var lastIconKey = ""
    private var lastIcon: Bitmap? = null

    fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val speed = NotificationChannel(
            SPEED_CHANNEL_ID, service.getString(R.string.channel_speed), NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = service.getString(R.string.channel_speed_desc)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
            enableLights(false)
        }
        val alerts = NotificationChannel(
            ALERT_CHANNEL_ID, service.getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = service.getString(R.string.channel_alerts_desc)
        }
        notificationManager.createNotificationChannel(speed)
        notificationManager.createNotificationChannel(alerts)
    }

    fun foregroundNotification(state: LiveState): Notification = buildNotification(
        state.downBps, state.upBps, state.todayMobile, state.todayWifi, state.cycleMobile
    )

    /** Only touches the notification when visible values change. */
    fun postNotification(down: Long, up: Long, snap: UsageTracker.Snapshot) {
        val cfg = currentSettings()
        val (value, unitLabel) = Fmt.statusIcon(down + up, cfg.speedUnit)
        val key = listOf(
            value, unitLabel,
            Fmt.speedText(down, cfg.speedUnit), Fmt.speedText(up, cfg.speedUnit),
            Fmt.bytesText(snap.todayWifi), Fmt.bytesText(snap.todayMobile),
            LimitAlerts.percent(snap.cycleMobile, cfg.monthlyLimitBytes),
            cfg.showUpDown, cfg.hideOnLockScreen, cfg.accent.name,
        ).joinToString("|")
        if (key == lastNotificationKey) return
        lastNotificationKey = key
        notificationManager.notify(
            NOTIFICATION_ID,
            buildNotification(down, up, snap.todayMobile, snap.todayWifi, snap.cycleMobile),
        )
    }

    fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        service,
        0,
        Intent(service, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun pauseIntent(): PendingIntent {
        val intent = Intent(service, SpeedService::class.java).setAction(pauseAction)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PendingIntent.getForegroundService(service, 1, intent, flags)
        } else {
            PendingIntent.getService(service, 1, intent, flags)
        }
    }

    private fun statusIcon(value: String, unitLabel: String): Bitmap {
        val key = "$value|$unitLabel"
        val cached = lastIcon
        if (cached != null && key == lastIconKey && !cached.isRecycled) return cached
        cached?.takeIf { !it.isRecycled }?.recycle()
        return StatusIcon.render(value, unitLabel).also {
            lastIcon = it
            lastIconKey = key
        }
    }

    fun clear() {
        lastIcon?.takeIf { !it.isRecycled }?.recycle()
        lastIcon = null
        lastIconKey = ""
        lastNotificationKey = ""
    }

    private fun buildNotification(
        down: Long,
        up: Long,
        todayMobile: Long,
        todayWifi: Long,
        cycleMobile: Long,
    ): Notification {
        val cfg = currentSettings()
        val unit = cfg.speedUnit
        val (value, unitLabel) = Fmt.statusIcon(down + up, unit)
        val icon = IconCompat.createWithBitmap(statusIcon(value, unitLabel))
        val title = if (cfg.showUpDown) {
            service.getString(R.string.notif_title_updown, Fmt.speedText(down, unit), Fmt.speedText(up, unit))
        } else {
            service.getString(R.string.notif_title_total, Fmt.speedText(down + up, unit))
        }
        var text = service.getString(R.string.notif_today, Fmt.bytesText(todayWifi), Fmt.bytesText(todayMobile))
        if (cfg.monthlyLimitBytes > 0L) {
            text += " · " + service.getString(R.string.notif_limit, LimitAlerts.percent(cycleMobile, cfg.monthlyLimitBytes))
        }

        return NotificationCompat.Builder(service, SPEED_CHANNEL_ID)
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setColor(cfg.accent.downDark)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(
                if (cfg.hideOnLockScreen) NotificationCompat.VISIBILITY_SECRET else NotificationCompat.VISIBILITY_PUBLIC
            )
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openAppIntent())
            .addAction(R.drawable.ic_pause, service.getString(R.string.action_pause), pauseIntent())
            .build()
    }

    private companion object {
        const val NOTIFICATION_ID = 1001
    }
}
