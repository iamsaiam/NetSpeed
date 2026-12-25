package com.aroet.netspeed.data

import com.aroet.netspeed.util.Stats
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL

internal data class PingResult(val median: Long, val jitter: Long, val loss: Int)

internal object SpeedTestPingEngine {
    private const val PING_SAMPLES = 16
    private val PING_TARGETS = listOf("1.1.1.1" to 443, "8.8.8.8" to 443, "speed.cloudflare.com" to 443)

internal suspend fun measurePing(
    servers: List<SpeedTestServer>,
    onStep: (fraction: Float) -> Unit,
): PingResult {
    var attempts = 0
    val maxAttempts = (PING_TARGETS.size * PING_SAMPLES + minOf(servers.size, 3) * 4).coerceAtLeast(1)
    fun reportStep() {
        attempts++
        onStep((attempts.toFloat() / maxAttempts).coerceIn(0f, 1f))
    }

    for ((host, port) in PING_TARGETS) {
        val address = try {
            InetAddress.getByName(host)
        } catch (_: Exception) {
            continue
        }
        val samples = ArrayList<Long>()
        var failed = 0
        for (i in 0 until PING_SAMPLES) {
            currentCoroutineContext().ensureActive()
            val ms = tcpConnectMs(address, port)
            if (ms >= 0L) samples.add(ms) else failed++
            reportStep()
            // Give up on an unreachable host quickly and try the next one.
            if (i == 2 && samples.size < 2) break
            delay(60)
        }
        if (samples.size >= 3) {
            return PingResult(
                median = Stats.median(samples),
                jitter = Stats.jitter(samples),
                loss = Stats.lossPercent(failed, samples.size + failed),
            )
        }
    }
    // HTTPS fallback is bounded and uses endpoints already verified for this network.
    val httpResults = ArrayList<PingResult>()
    for (server in servers.take(3)) {
        val httpSamples = ArrayList<Long>()
        var httpFailed = 0
        var consecutiveFailures = 0
        for (i in 0 until 4) {
            currentCoroutineContext().ensureActive()
            val ms = SpeedTestServerDiscovery.measureServerLatency(server.downloadUrl, SpeedTestServerDiscovery.SERVER_PROBE_TIMEOUT_MS)
            if (ms >= 0L) {
                httpSamples.add(ms)
                consecutiveFailures = 0
            } else {
                httpFailed++
                consecutiveFailures++
            }
            reportStep()
            if (consecutiveFailures >= 2) break
            delay(60)
        }
        if (httpSamples.isNotEmpty()) {
            httpResults.add(
                PingResult(
                    median = Stats.median(httpSamples),
                    jitter = Stats.jitter(httpSamples),
                    loss = Stats.lossPercent(httpFailed, httpSamples.size + httpFailed),
                )
            )
        }
    }
    httpResults.firstOrNull()?.let { return it }
    throw SpeedTestException(SpeedTestError.NoServer)
}

/** Best-effort TCP latency to a server that actually delivered test data. */
internal suspend fun measureTcpPing(url: String?): PingResult? {
    if (url == null) return null
    val endpoint = try {
        URL(url)
    } catch (_: Exception) {
        return null
    }
    val address = try {
        InetAddress.getByName(endpoint.host)
    } catch (_: Exception) {
        return null
    }
    val port = endpoint.port.takeIf { it > 0 } ?: endpoint.defaultPort.takeIf { it > 0 } ?: 443
    val samples = ArrayList<Long>()
    var failed = 0
    for (i in 0 until PING_SAMPLES) {
        currentCoroutineContext().ensureActive()
        val ms = tcpConnectMs(address, port)
        if (ms >= 0L) samples.add(ms) else failed++
        if (i == 2 && samples.size < 2) break
        delay(60)
    }
    if (samples.isEmpty()) return null
    return PingResult(
        median = Stats.median(samples),
        jitter = Stats.jitter(samples),
        loss = Stats.lossPercent(failed, samples.size + failed),
    )
}

/** Milliseconds to establish a TCP connection, or -1 when it failed. */
private fun tcpConnectMs(address: InetAddress, port: Int): Long {
    val socket = Socket()
    return try {
        val start = System.nanoTime()
        socket.connect(InetSocketAddress(address, port), 1_000)
        ((System.nanoTime() - start + 500_000L) / 1_000_000L).coerceAtLeast(1L)
    } catch (_: Exception) {
        -1L
    } finally {
        try {
            socket.close()
        } catch (_: Exception) {
        }
    }
}
}
