package com.aroet.netspeed.util

/** Wi-Fi conversions that need no location permission. */
object WifiMath {

    /** Maps -100 dBm (unusable) .. -50 dBm (excellent) onto 0..100. */
    fun signalPercent(rssiDbm: Int): Int = ((rssiDbm + 100) * 2).coerceIn(0, 100)

    fun band(frequencyMhz: Int): String = when {
        frequencyMhz in 2400..2500 -> "2.4 GHz"
        frequencyMhz in 4900..5900 -> "5 GHz"
        frequencyMhz in 5925..7125 -> "6 GHz"
        else -> ""
    }

    fun channel(frequencyMhz: Int): Int = when {
        frequencyMhz == 2484 -> 14
        frequencyMhz in 2400..2500 -> (frequencyMhz - 2407) / 5
        frequencyMhz in 4900..5900 -> (frequencyMhz - 5000) / 5
        frequencyMhz in 5925..7125 -> (frequencyMhz - 5950) / 5
        else -> 0
    }
}
