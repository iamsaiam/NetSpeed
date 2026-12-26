package com.aroet.netspeed.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import com.aroet.netspeed.data.LinkType
import com.aroet.netspeed.data.WifiDetails
import java.net.Inet4Address
import java.net.InetAddress
import java.net.UnknownHostException
import kotlin.random.Random

/** Reads the current connection from the system. Everything here is local and cheap, except [dnsLatencyMs]. */
object NetworkInspector {

    data class Local(
        val link: LinkType,
        val vpn: Boolean,
        val carrierName: String,
        val wifi: WifiDetails?,
        val gatewayIp: String?,
        /** Changes whenever the device joins a different network, so cached lookups can be dropped. */
        val networkKey: String,
    )

    private val OFFLINE = Local(LinkType.None, false, "", null, null, "none")

    fun inspect(context: Context): Local {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return OFFLINE
        val active = cm.activeNetwork ?: return OFFLINE
        val activeCaps = cm.getNetworkCapabilities(active) ?: return OFFLINE
        val vpn = activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)

        val physical = physicalNetwork(cm, active, activeCaps)
        val link = if (physical == null) {
            LinkType.Other
        } else {
            linkOf(physical.second)
        }

        val carrier = if (link == LinkType.Mobile) carrierName(context) else ""
        val wifi = if (link == LinkType.Wifi && physical != null) wifiDetails(context, physical.second) else null
        val gateway = physical?.let { gatewayOf(cm, it.first) }

        return Local(
            link = link,
            vpn = vpn,
            carrierName = carrier,
            wifi = wifi,
            gatewayIp = gateway,
            networkKey = "${active.networkHandle}:${link.name}:$vpn",
        )
    }

    /** The real network underneath a VPN, or the active network itself when no VPN is on. */
    private fun physicalNetwork(
        cm: ConnectivityManager,
        active: Network,
        activeCaps: NetworkCapabilities,
    ): Pair<Network, NetworkCapabilities>? {
        if (!activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return active to activeCaps
        @Suppress("DEPRECATION")
        val all = cm.allNetworks
        for (n in all) {
            val c = cm.getNetworkCapabilities(n) ?: continue
            if (c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue
            if (!c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) continue
            return n to c
        }
        return null
    }

    private fun linkOf(caps: NetworkCapabilities): LinkType = when {
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> LinkType.Wifi
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> LinkType.Mobile
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> LinkType.Ethernet
        else -> LinkType.Other
    }

    private fun wifiInfo(context: Context, caps: NetworkCapabilities): WifiInfo? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val info = caps.transportInfo
            if (info is WifiInfo) return info
        }
        val wm = (context.applicationContext ?: context).getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return null
        @Suppress("DEPRECATION")
        return wm.connectionInfo
    }

    private fun wifiDetails(context: Context, caps: NetworkCapabilities): WifiDetails? {
        val info = wifiInfo(context, caps) ?: return null
        val rssi = info.rssi
        if (rssi >= 0 || rssi <= -127) return null
        val freq = info.frequency
        return WifiDetails(
            signalPercent = WifiMath.signalPercent(rssi),
            rssiDbm = rssi,
            linkSpeedMbps = info.linkSpeed,
            band = if (freq > 0) WifiMath.band(freq) else "",
            channel = if (freq > 0) WifiMath.channel(freq) else 0,
        )
    }

    /** The router's address, taken from the default route. Null when the system has none. */
    private fun gatewayOf(cm: ConnectivityManager, network: Network): String? {
        val routes = cm.getLinkProperties(network)?.routes ?: return null
        val gateways = routes
            .filter { it.isDefaultRoute }
            .mapNotNull { it.gateway }
            .filter { !it.isAnyLocalAddress }
        val best: InetAddress = gateways.firstOrNull { it is Inet4Address } ?: gateways.firstOrNull() ?: return null
        return best.hostAddress?.substringBefore('%')
    }

    /** Carrier of the SIM that carries mobile data (matters on dual-SIM phones). */
    private fun carrierName(context: Context): String {
        val base = context.getSystemService(TelephonyManager::class.java) ?: return ""
        val tm = try {
            val id = SubscriptionManager.getDefaultDataSubscriptionId()
            if (id != SubscriptionManager.INVALID_SUBSCRIPTION_ID) base.createForSubscriptionId(id) else base
        } catch (_: Exception) {
            base
        }
        val name = tm.networkOperatorName.orEmpty().ifBlank { tm.simOperatorName.orEmpty() }
        if (name.isNotBlank() && !name.all { it.isDigit() }) return name.trim()
        val code = tm.networkOperator.orEmpty().ifEmpty { tm.simOperator.orEmpty() }
        return CarrierNames.fromMccMnc(code)
    }

    /**
     * Time for the device's DNS resolver to answer a name it has not cached. Random sub-domains are used on
     * purpose: they are never in the cache, so the number reflects a real round trip. Blocking.
     */
    fun dnsLatencyMs(): Long? {
        val samples = ArrayList<Long>(3)
        repeat(3) {
            val host = "x" + Random.nextLong(0L, Long.MAX_VALUE).toString(36) + ".google.com"
            val start = System.nanoTime()
            try {
                InetAddress.getByName(host)
            } catch (_: UnknownHostException) {
                // Expected: the name does not exist. The time to the answer is what we measure.
            } catch (_: Exception) {
                return null
            }
            samples.add((System.nanoTime() - start) / 1_000_000L)
        }
        return Stats.median(samples).coerceAtLeast(1L)
    }
}

/** Fallback names when the phone reports only numeric operator codes. */
object CarrierNames {
    private val BANGLADESH = mapOf(
        "47001" to "Grameenphone",
        "47002" to "Robi",
        "47003" to "Banglalink",
        "47004" to "Teletalk",
        "47005" to "Citycell",
        "47007" to "Airtel",
    )

    fun fromMccMnc(code: String): String = BANGLADESH[code] ?: code
}
