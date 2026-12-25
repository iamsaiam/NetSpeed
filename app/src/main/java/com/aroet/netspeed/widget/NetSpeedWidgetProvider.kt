package com.aroet.netspeed.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.widget.RemoteViews
import com.aroet.netspeed.MainActivity
import com.aroet.netspeed.R
import com.aroet.netspeed.app
import com.aroet.netspeed.data.AppSettings
import com.aroet.netspeed.data.LinkType
import com.aroet.netspeed.data.SpeedRepository
import com.aroet.netspeed.data.ThemeMode
import com.aroet.netspeed.util.Days
import com.aroet.netspeed.util.Fmt

/**
 * Home-screen widget: live speed, today's Wi-Fi and mobile usage. It follows the app's theme and accent
 * colour and is refreshed by the foreground service while the screen is on.
 */
class NetSpeedWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        private const val TEXT_DARK = 0xFFE9EEF5.toInt()
        private const val MUTED_DARK = 0xFF8D9BAD.toInt()
        private const val TEXT_LIGHT = 0xFF0F1722.toInt()
        private const val MUTED_LIGHT = 0xFF5F6B7A.toInt()

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val component = ComponentName(context, NetSpeedWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component) ?: return
            for (id in ids) {
                updateWidget(context, manager, id)
            }
        }

        private fun isDark(context: Context, settings: AppSettings): Boolean = when (settings.themeMode) {
            ThemeMode.Dark -> true
            ThemeMode.Light -> false
            ThemeMode.System ->
                (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }

        private fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val app = context.app
            val settings = app.settings.state.value
            val live = SpeedRepository.state.value
            val dark = isDark(context, settings)
            val today = Days.today()

            // Use the live counters while the meter runs, the database otherwise.
            val usage = if (live.running && live.day == today) {
                live.todayWifi to live.todayMobile
            } else {
                val row = app.usageDb.get(today)
                row.wifi to row.mobile
            }

            val text = if (dark) TEXT_DARK else TEXT_LIGHT
            val muted = if (dark) MUTED_DARK else MUTED_LIGHT
            val down = if (dark) settings.accent.downDark else settings.accent.downLight
            val up = if (dark) settings.accent.upDark else settings.accent.upLight

            val views = RemoteViews(context.packageName, R.layout.widget_layout)
            views.setInt(
                R.id.widget_root,
                "setBackgroundResource",
                if (dark) R.drawable.widget_bg_dark else R.drawable.widget_bg_light,
            )

            val connLabel = when (live.conn) {
                LinkType.Wifi -> R.string.link_wifi
                LinkType.Mobile -> R.string.link_mobile
                LinkType.Ethernet -> R.string.link_ethernet
                LinkType.Other -> R.string.link_other
                LinkType.None -> R.string.link_offline
            }
            views.setTextViewText(R.id.widget_conn, context.getString(connLabel))
            views.setTextColor(R.id.widget_conn, muted)
            views.setTextColor(R.id.widget_title, text)

            views.setTextViewText(R.id.widget_down, if (live.running) Fmt.speedText(live.downBps, settings.speedUnit) else "\u2014")
            views.setTextViewText(R.id.widget_up, if (live.running) Fmt.speedText(live.upBps, settings.speedUnit) else "\u2014")
            views.setTextColor(R.id.widget_down, down)
            views.setTextColor(R.id.widget_up, up)
            views.setTextColor(R.id.widget_down_label, muted)
            views.setTextColor(R.id.widget_up_label, muted)

            views.setTextViewText(R.id.widget_wifi_usage, Fmt.bytesText(usage.first))
            views.setTextViewText(R.id.widget_mobile_usage, Fmt.bytesText(usage.second))
            views.setTextColor(R.id.widget_wifi_usage, down)
            views.setTextColor(R.id.widget_mobile_usage, up)
            views.setTextColor(R.id.widget_wifi_label, muted)
            views.setTextColor(R.id.widget_mobile_label, muted)
            views.setInt(R.id.widget_divider, "setBackgroundColor", if (dark) 0x33FFFFFF else 0x22000000)

            val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            manager.updateAppWidget(widgetId, views)
        }
    }
}
