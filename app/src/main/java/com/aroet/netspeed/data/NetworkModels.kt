package com.aroet.netspeed.data

/** The kind of link the device is using. [None] means offline. */
enum class LinkType {
    Wifi, Mobile, Ethernet, Other, None;

    companion object {
        /** Reads both the enum names and the English labels that older versions stored. */
        fun fromStored(value: String?): LinkType {
            val v = value?.lowercase().orEmpty()
            return when {
                v.isEmpty() -> Other
                v.contains("wi") -> Wifi
                v.contains("mobile") || v.contains("cell") -> Mobile
                v.contains("ethernet") -> Ethernet
                v == "none" -> None
                else -> Other
            }
        }
    }
}

data class PublicIpInfo(
    val ip: String,
    val org: String = "",
    val city: String = "",
    val country: String = "",
)

data class WifiDetails(
    val signalPercent: Int,
    val rssiDbm: Int,
    /** Negotiated link speed in Mbps, or -1 when unknown. */
    val linkSpeedMbps: Int,
    /** "2.4 GHz", "5 GHz", "6 GHz" or empty when unknown. */
    val band: String,
    val channel: Int,
)

/** Live picture of the current network. Everything here is read from the device or the internet, nothing is assumed. */
data class NetworkSnapshot(
    val link: LinkType = LinkType.None,
    val vpn: Boolean = false,
    val carrierName: String = "",
    val publicIp: PublicIpInfo? = null,
    val wifi: WifiDetails? = null,
    val gatewayIp: String? = null,
    val dnsLatencyMs: Long? = null,
    val loading: Boolean = true,
    val lookupFailed: Boolean = false,
    val updatedAt: Long = 0L,
) {
    /** Internet provider name: the registered organisation of the public IP, or the SIM carrier as a fallback. */
    val ispName: String
        get() = if (link == LinkType.Mobile && carrierName.isNotBlank()) {
            carrierName
        } else {
            publicIp?.org?.takeIf { it.isNotBlank() } ?: carrierName
        }
}
