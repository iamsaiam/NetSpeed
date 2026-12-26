package com.aroet.netspeed.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

data class PingTarget(
    val name: String,
    val category: String,
    val host: String,
    val port: Int = 443,
)

data class PingTargetResult(
    val target: PingTarget,
    val latencyMs: Long,
    val isSuccess: Boolean,
)

/**
 * Robust PingTester for Games and DNS servers.
 * Uses multi-sample TCP handshake measurement with port & domain fallbacks.
 */
object PingTester {

    val TARGETS = listOf(
        PingTarget("PUBG Mobile", "Game", "pubgmobile.com", 443),
        PingTarget("Free Fire", "Game", "freefiremobile.com", 443),
        PingTarget("Valorant / League", "Game", "riotgames.com", 443),
        PingTarget("Steam / Valve", "Game", "steampowered.com", 443),
        PingTarget("Cloudflare DNS", "DNS", "1.1.1.1", 53),
        PingTarget("Google DNS", "DNS", "8.8.8.8", 53),
        PingTarget("Quad9 DNS", "DNS", "9.9.9.9", 53),
        PingTarget("AdGuard DNS", "DNS", "94.140.14.14", 53),
    )

    suspend fun testAll(): List<PingTargetResult> = withContext(Dispatchers.IO) {
        TARGETS.map { target ->
            async {
                val latency = pingSingle(target.host, target.port)
                PingTargetResult(
                    target = target,
                    latencyMs = latency,
                    isSuccess = latency >= 0L
                )
            }
        }.awaitAll()
    }

    private fun pingSingle(host: String, port: Int): Long {
        val address = try {
            InetAddress.getByName(host)
        } catch (_: Exception) {
            return -1L
        }
        val portsToTry = if (port == 53) listOf(53, 443, 853) else listOf(port, 443)
        var bestLatency = -1L

        for (p in portsToTry.distinct()) {
            val samples = mutableListOf<Long>()
            repeat(3) {
                val socket = Socket()
                try {
                    val start = System.nanoTime()
                    socket.connect(InetSocketAddress(address, p), 1_800)
                    val elapsedMs = ((System.nanoTime() - start + 500_000L) / 1_000_000L).coerceAtLeast(1L)
                    samples.add(elapsedMs)
                } catch (_: Exception) {
                } finally {
                    try { socket.close() } catch (_: Exception) {}
                }
            }
            if (samples.isNotEmpty()) {
                val minSample = samples.minOrNull() ?: -1L
                if (minSample in 1L until 3_000L) {
                    if (bestLatency == -1L || minSample < bestLatency) {
                        bestLatency = minSample
                    }
                }
            }
        }
        return bestLatency
    }
}
