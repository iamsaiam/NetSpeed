package com.aroet.netspeed.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.aroet.netspeed.util.NetworkInspector
import com.aroet.netspeed.util.PublicIpLookup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Keeps a live [NetworkSnapshot] up to date.
 *
 * While the app is visible it listens for network changes. Local facts (Wi-Fi signal, link type, gateway)
 * refresh immediately; the internet lookup (public IP, provider, DNS time) runs only when the network really
 * changed, the data is stale, or the user asks for a refresh. This replaces the old one-shot lookups that were
 * repeated on every tab switch and never refreshed afterwards.
 */
class NetworkRepository(context: Context) {

    private val appContext = context.applicationContext ?: context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(NetworkSnapshot())
    val state: StateFlow<NetworkSnapshot> = _state.asStateFlow()

    private var callback: ConnectivityManager.NetworkCallback? = null
    private var refreshJob: Job? = null

    @Volatile private var networkKey = ""
    @Volatile private var lastAttempt = 0L

    @Synchronized
    fun start() {
        if (callback != null) return
        val cm = appContext.getSystemService(ConnectivityManager::class.java)
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = schedule()
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = schedule()
            override fun onLost(network: Network) = schedule()
        }
        try {
            cm.registerDefaultNetworkCallback(cb)
            callback = cb
        } catch (_: Exception) {
            callback = null
        }
        schedule()
    }

    @Synchronized
    fun stop() {
        val cb = callback ?: return
        try {
            appContext.getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(cb)
        } catch (_: Exception) {
        }
        callback = null
        refreshJob?.cancel()
        _state.update { it.copy(loading = false) }
    }

    /** Debounced refresh used by network callbacks and screen resume. */
    fun schedule() {
        launchRefresh(force = false, debounceMs = DEBOUNCE_MS)
    }

    /** Immediate refresh asked for by the user. */
    fun refresh() {
        launchRefresh(force = true, debounceMs = 0L)
    }

    @Synchronized
    private fun launchRefresh(force: Boolean, debounceMs: Long) {
        refreshJob?.cancel()
        refreshJob = scope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            doRefresh(force)
        }
    }

    private suspend fun doRefresh(force: Boolean) {
        val local = NetworkInspector.inspect(appContext)
        val previous = _state.value
        val changed = local.networkKey != networkKey
        val now = System.currentTimeMillis()

        val base = previous.copy(
            link = local.link,
            vpn = local.vpn,
            carrierName = local.carrierName,
            wifi = local.wifi,
            gatewayIp = local.gatewayIp,
        )

        if (local.link == LinkType.None) {
            networkKey = local.networkKey
            _state.value = base.copy(
                publicIp = null,
                dnsLatencyMs = null,
                loading = false,
                lookupFailed = false,
                updatedAt = now,
            )
            return
        }

        val stale = now - previous.updatedAt > TTL_MS
        val retryDue = now - lastAttempt > RETRY_MS
        val needRemote = force || changed || (retryDue && (stale || previous.publicIp == null))
        if (!needRemote) {
            _state.value = base.copy(loading = false)
            return
        }

        lastAttempt = now
        _state.value = base.copy(
            loading = true,
            lookupFailed = false,
            publicIp = if (changed) null else previous.publicIp,
            dnsLatencyMs = if (changed) null else previous.dnsLatencyMs,
        )

        val ip = PublicIpLookup.fetch()
        networkKey = local.networkKey
        _state.update {
            it.copy(
                publicIp = ip ?: if (!changed) previous.publicIp else null,
                loading = false,
                lookupFailed = ip == null,
                updatedAt = System.currentTimeMillis(),
            )
        }

        if (ip != null) {
            val dns = NetworkInspector.dnsLatencyMs()
            _state.update { it.copy(dnsLatencyMs = dns) }
        }
    }

    private companion object {
        const val DEBOUNCE_MS = 600L
        const val TTL_MS = 3 * 60_000L
        const val RETRY_MS = 15_000L
    }
}
