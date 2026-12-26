package com.aroet.netspeed.service

import android.content.ComponentName
import android.service.quicksettings.TileService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import com.aroet.netspeed.MainActivity
import com.aroet.netspeed.R
import com.aroet.netspeed.app
import com.aroet.netspeed.data.AppSettings
import com.aroet.netspeed.data.LimitAlerts
import com.aroet.netspeed.data.LinkType
import com.aroet.netspeed.data.SpeedRepository
import com.aroet.netspeed.data.UsageSync
import com.aroet.netspeed.data.UsageTracker
import com.aroet.netspeed.util.Fmt
import com.aroet.netspeed.widget.NetSpeedWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

/**
 * Foreground service that samples [TrafficStats] once per second, keeps the live state up to date,
 * stores daily totals through [UsageTracker], and draws the speed into a status-bar notification.
 */
class SpeedService : Service() {

    private data class TrafficCounters(val rx: Long, val tx: Long, val source: String)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var meterJob: Job? = null
    private var settingsJob: Job? = null

    @Volatile
    private var settings = AppSettings()

    private lateinit var nm: NotificationManager
    private lateinit var cm: ConnectivityManager
    private lateinit var tracker: UsageTracker
    private lateinit var notificationController: SpeedNotificationController
    private lateinit var alertNotifier: UsageAlertNotifier
    private var networkCallbackRegistered = false


    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            val type = when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> LinkType.Wifi
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> LinkType.Mobile
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> LinkType.Ethernet
                else -> LinkType.Other
            }
            SpeedRepository.update { it.copy(conn = type) }
        }

        override fun onLost(network: Network) {
            if (cm.activeNetwork == null) SpeedRepository.update { it.copy(conn = LinkType.None) }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        nm = getSystemService(NotificationManager::class.java)
        cm = getSystemService(ConnectivityManager::class.java)
        tracker = app.usageTracker
        settings = app.settings.state.value
        notificationController = SpeedNotificationController(this, nm, { settings }, ACTION_PAUSE)
        alertNotifier = UsageAlertNotifier(this, nm, notificationController::openAppIntent)
        notificationController.createChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // A service started with startForegroundService must always call startForeground first.
        enterForeground()
        if (intent?.action == ACTION_PAUSE) {
            app.settings.update { it.copy(monitoring = false) }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (meterJob == null) {
            registerNetworkCallback()
            settingsJob = scope.launch { app.settings.state.collect { settings = it } }
            meterJob = scope.launch { runMeter() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        meterJob?.cancel()
        meterJob = null
        settingsJob?.cancel()
        settingsJob = null
        try {
            // Counters are guarded by the tracker's lock, so this is safe even if the meter loop is mid-tick.
            tracker.flush()
        } catch (e: Exception) {
            Log.w(TAG, "Final flush failed", e)
        }
        scope.cancel()
        if (networkCallbackRegistered) {
            try {
                cm.unregisterNetworkCallback(networkCallback)
            } catch (_: Exception) {
            }
            networkCallbackRegistered = false
        }
        SpeedRepository.update { it.copy(running = false, downBps = 0L, upBps = 0L) }
        notificationController.clear()
        // Widgets and the Quick Settings tile must not keep showing a running meter.
        runCatching { NetSpeedWidgetProvider.updateAllWidgets(this) }
        runCatching { TileService.requestListeningState(this, ComponentName(this, MeterTileService::class.java)) }
        super.onDestroy()
    }

    // region metering

    private suspend fun runMeter() {
        val pm = getSystemService(PowerManager::class.java)

        // Fill any gap since the last run from the system's own statistics before counting.
        try {
            UsageSync.sync(applicationContext, app.usageDb, app.settings)
        } catch (e: Exception) {
            Log.w(TAG, "Usage sync failed", e)
        }

        var snap = tracker.begin(settings)
        val downHistory = ArrayDeque<Long>()
        val upHistory = ArrayDeque<Long>()
        var peak = 0L

        var prevTraffic = readTrafficCounters()
        var prevMobile = mobileRx() + mobileTx()
        var prevTime = SystemClock.elapsedRealtime()
        var ticks = 0

        SpeedRepository.update {
            it.copy(
                running = true,
                day = snap.day,
                todayMobile = snap.todayMobile,
                todayWifi = snap.todayWifi,
                cycleMobile = snap.cycleMobile,
                cycleStart = snap.cycleStart,
            )
        }

        try {
            while (scope.isActive) {
                val interactive = pm.isInteractive
                // Slow down while the screen is off; nobody is watching the number.
                delay(if (interactive) 1_000L else 5_000L)
                if (!scope.isActive) break
                try {
                    val now = SystemClock.elapsedRealtime()
                    val dt = max(now - prevTime, 1L)
                    prevTime = now

                    val curTraffic = readTrafficCounters()
                    val curMobile = mobileRx() + mobileTx()

                    // Network switches can change the counter source, so take a fresh baseline first.
                    val sameSource = curTraffic.source == prevTraffic.source
                    val dRx = if (sameSource) max(0L, curTraffic.rx - prevTraffic.rx) else 0L
                    val dTx = if (sameSource) max(0L, curTraffic.tx - prevTraffic.tx) else 0L
                    val dMobileRaw = max(0L, curMobile - prevMobile)
                    prevTraffic = curTraffic
                    prevMobile = curMobile

                    val down = dRx * 1000L / dt
                    val up = dTx * 1000L / dt
                    val dMobile = min(dMobileRaw, dRx + dTx)
                    val dWifi = dRx + dTx - dMobile

                    snap = tracker.record(dMobile, dWifi, settings)

                    peak = max(peak, down)
                    downHistory.addLast(down)
                    upHistory.addLast(up)
                    while (downHistory.size > HISTORY) downHistory.removeFirst()
                    while (upHistory.size > HISTORY) upHistory.removeFirst()

                    val state = SpeedRepository.update {
                        it.copy(
                            running = true,
                            day = snap.day,
                            downBps = down,
                            upBps = up,
                            peakDownBps = peak,
                            downHistory = downHistory.toList(),
                            upHistory = upHistory.toList(),
                            todayMobile = snap.todayMobile,
                            todayWifi = snap.todayWifi,
                            cycleMobile = snap.cycleMobile,
                            cycleStart = snap.cycleStart,
                        )
                    }
                    notificationController.postNotification(state.downBps, state.upBps, snap)
                    alertNotifier.check(snap, settings, app.settings)
                    ticks++
                    if (interactive && ticks % WIDGET_EVERY == 0) {
                        NetSpeedWidgetProvider.updateAllWidgets(this@SpeedService)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Meter tick failed", e)
                }
            }
        } finally {
            SpeedRepository.update { it.copy(running = false, downBps = 0L, upBps = 0L) }
            try {
                tracker.flush()
            } catch (e: Exception) {
                Log.w(TAG, "Final flush failed", e)
            }
        }
    }

    /**
     * Prefer the VPN tunnel interface counters when Android exposes them. A fixed divisor on the
     * device-wide counters assumes every VPN duplicates exactly the same amount of traffic.
     * Older Android versions, or VPNs without interface counters, use the unscaled total instead.
     */
    private fun readTrafficCounters(): TrafficCounters {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val network = cm.activeNetwork
            val caps = network?.let { cm.getNetworkCapabilities(it) }
            if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) {
                val iface = network?.let { cm.getLinkProperties(it)?.interfaceName }
                if (!iface.isNullOrBlank()) {
                    val rx = TrafficStats.getRxBytes(iface)
                    val tx = TrafficStats.getTxBytes(iface)
                    if (rx >= 0L && tx >= 0L) return TrafficCounters(rx, tx, "vpn:$iface")
                }
            }
        }
        return TrafficCounters(rx(), tx(), "total")
    }

    private fun rx() = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
    private fun tx() = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
    private fun mobileRx() = TrafficStats.getMobileRxBytes().coerceAtLeast(0L)
    private fun mobileTx() = TrafficStats.getMobileTxBytes().coerceAtLeast(0L)

    private fun registerNetworkCallback() {
        try {
            cm.registerDefaultNetworkCallback(networkCallback)
            networkCallbackRegistered = true
        } catch (e: Exception) {
            Log.w(TAG, "Could not register network callback", e)
        }
    }

    // endregion

    private fun enterForeground() {
        val state = SpeedRepository.state.value
        val notification = notificationController.foregroundNotification(state)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private companion object {
        const val TAG = "SpeedService"
        const val ACTION_PAUSE = "com.aroet.netspeed.action.PAUSE"
        const val NOTIFICATION_ID = 1001
        const val HISTORY = 60
        const val WIDGET_EVERY = 3
    }
}
