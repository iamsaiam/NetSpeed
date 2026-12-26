package com.aroet.netspeed.util

import com.aroet.netspeed.data.SpeedUnit
import java.util.Locale
import kotlin.math.ln

/** Number formatting for speeds and data sizes. Values and units are returned separately so the UI can style them. */
object Fmt {

    private val BYTE_SPEED = listOf("B/s", "KB/s", "MB/s", "GB/s")
    private val BIT_SPEED = listOf("bps", "Kbps", "Mbps", "Gbps")
    private val SIZE = listOf("B", "KB", "MB", "GB", "TB")

    private fun f(pattern: String, v: Double) = String.format(Locale.US, pattern, v)

    private fun compactNumber(v: Double): String = when {
        v < 0.05 -> "0"
        v < 9.95 -> f("%.1f", v)
        else -> f("%.0f", v)
    }

    /** Speed split into value and unit, e.g. ("2.4", "MB/s"). */
    fun speed(bytesPerSec: Long, unit: SpeedUnit): Pair<String, String> {
        val bytes = unit == SpeedUnit.Bytes
        val base = if (bytes) 1024.0 else 1000.0
        val names = if (bytes) BYTE_SPEED else BIT_SPEED
        var v = if (bytes) bytesPerSec.toDouble() else bytesPerSec * 8.0
        var i = 0
        while (i < names.lastIndex && v >= 999.5) {
            v /= base
            i++
        }
        val text = if (i < 2) f("%.0f", v) else compactNumber(v)
        return text to names[i]
    }

    fun speedText(bytesPerSec: Long, unit: SpeedUnit): String {
        val (v, u) = speed(bytesPerSec, unit)
        return "$v $u"
    }

    /** Max three characters of number, used on the status-bar icon. */
    fun statusIcon(bytesPerSec: Long, unit: SpeedUnit): Pair<String, String> = speed(bytesPerSec, unit)

    /** Data size split into value and unit. Never goes below MB, so tables stay calm. */
    fun bytes(b: Long): Pair<String, String> {
        if (b <= 0L) return "0" to "MB"
        var v = b / 1_048_576.0
        var i = 2
        while (i < SIZE.lastIndex && v >= 999.5) {
            v /= 1024.0
            i++
        }
        val text = when {
            v < 0.005 -> "0"
            v < 10 -> f("%.2f", v)
            v < 100 -> f("%.1f", v)
            else -> f("%.0f", v)
        }
        return text to SIZE[i]
    }

    fun bytesText(b: Long): String {
        val (v, u) = bytes(b)
        return "$v $u"
    }

    /** Data size that is allowed to go down to bytes and KB, used for the small per-app numbers. */
    fun bytesFine(b: Long): Pair<String, String> {
        if (b <= 0L) return "0" to "B"
        var v = b.toDouble()
        var i = 0
        while (i < SIZE.lastIndex && v >= 1023.5) {
            v /= 1024.0
            i++
        }
        val text = when {
            i == 0 -> f("%.0f", v)
            v < 10 -> f("%.2f", v)
            v < 100 -> f("%.1f", v)
            else -> f("%.0f", v)
        }
        return text to SIZE[i]
    }

    fun bytesFineText(b: Long): String {
        val (v, u) = bytesFine(b)
        return "$v $u"
    }

    /** Speed-test results are always shown in bits per second (Mbps), the way providers advertise them. */
    fun testSpeed(bytesPerSec: Long): Pair<String, String> {
        val bits = bytesPerSec.coerceAtLeast(0L) * 8.0
        return when {
            bits >= 1e9 -> testNumber(bits / 1e9) to "Gbps"
            bits >= 1e6 -> testNumber(bits / 1e6) to "Mbps"
            bits >= 1e3 -> f("%.0f", bits / 1e3) to "Kbps"
            else -> f("%.0f", bits) to "bps"
        }
    }

    fun testSpeedText(bytesPerSec: Long): String {
        val (v, u) = testSpeed(bytesPerSec)
        return "$v $u"
    }

    private fun testNumber(v: Double): String = if (v < 100.0) f("%.1f", v) else f("%.0f", v)

    /**
     * Position of a speed on the meter, 0..1, on a logarithmic scale so that both
     * slow and fast connections move the needle visibly. Dynamically expands hi cap
     * if [peakBps] exceeds default 100 MB/s / 1 Gbps.
     */
    fun level(bytesPerSec: Long, unit: SpeedUnit, peakBps: Long = 0L): Float {
        val lo = if (unit == SpeedUnit.Bytes) 1024.0 else 1250.0
        val hi = maxCap(maxOf(bytesPerSec, peakBps), unit)
        if (bytesPerSec <= lo || hi <= lo) return 0f
        val f = ln(bytesPerSec / lo) / ln(hi / lo)
        if (f.isNaN() || f.isInfinite()) return 0f
        return f.toFloat().coerceIn(0f, 1f)
    }

    private fun maxCap(bytesPerSec: Long, unit: SpeedUnit): Double {
        val defaultHi = if (unit == SpeedUnit.Bytes) 1000.0 * 1048576.0 else 1_000_000_000.0
        val bps = bytesPerSec.toDouble()
        if (bps <= defaultHi) return defaultHi
        var cap = defaultHi
        while (cap < bps) {
            cap *= 5.0
        }
        return cap
    }

    fun scaleStart(unit: SpeedUnit) = if (unit == SpeedUnit.Bytes) "1 KB/s" else "10 Kbps"
    fun scaleEnd(unit: SpeedUnit, peakBps: Long = 0L): String {
        val hi = maxCap(peakBps, unit)
        val (num, u) = speed(hi.toLong(), unit)
        return "$num $u"
    }
}
