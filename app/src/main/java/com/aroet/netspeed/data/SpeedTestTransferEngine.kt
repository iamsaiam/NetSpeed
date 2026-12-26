package com.aroet.netspeed.data

import com.aroet.netspeed.util.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

internal typealias TransferWorker = (AtomicLong, AtomicBoolean, ConcurrentLinkedQueue<HttpURLConnection>) -> Unit

internal object SpeedTestTransferEngine {
    internal const val UPLOAD_CHUNK_BYTES = 64 * 1024
    internal const val UPLOAD_RESPONSE_GRACE_MS = 3_000L

    private const val SAMPLE_EVERY_MS = 100L
    private const val DOWNLOAD_CONNECT_TIMEOUT_MS = 3_000
    private const val DOWNLOAD_READ_TIMEOUT_MS = 5_000
    private const val METERED_DOWNLOAD_BUFFER_BYTES = 8 * 1024

internal fun openSpeedTestConnection(
        url: String,
        connectTimeoutMs: Int = 5_000,
        readTimeoutMs: Int = 12_000,
    ): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            useCaches = false
            instanceFollowRedirects = true
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("Accept-Encoding", "identity")
            setRequestProperty("User-Agent", "Mozilla/5.0 NetSpeed/1.0")
        }

internal suspend fun transferPhase(
    streams: Int,
    durationMs: Long,
    warmupMs: Long,
    noDataTimeoutMs: Long = 4_000L,
    maxBytes: Long? = null,
    drainWorkersMs: Long = 0L,
    worker: TransferWorker,
    onSample: (instantBps: Long, fraction: Float, tryingAlternateServer: Boolean) -> Unit,
): Long = coroutineScope {
    val counter = AtomicLong()
    val stop = AtomicBoolean(false)
    val activeWorkers = AtomicInteger(streams)
    val conns = ConcurrentLinkedQueue<HttpURLConnection>()
    val workers = (0 until streams).map {
        launch(Dispatchers.IO) {
            try {
                worker(counter, stop, conns)
            } finally {
                activeWorkers.decrementAndGet()
            }
        }
    }

    val startNs = System.nanoTime()
    val initialDeadlineNs = startNs + durationMs * 1_000_000L
    var phaseDeadlineNs = initialDeadlineNs
    var firstDataNs = 0L
    var lateMeasurementStartNs = 0L
    var measureStartNs = 0L
    var measureStartBytes = 0L
    val window = ArrayDeque<Pair<Long, Long>>()

    try {
        while (true) {
            delay(SAMPLE_EVERY_MS)
            val nowNs = System.nanoTime()
            val bytes = counter.get()
            val elapsedMs = (nowNs - startNs) / 1_000_000L
            val capReached = maxBytes != null && bytes >= maxBytes
            if (bytes > 0L && firstDataNs == 0L) {
                firstDataNs = nowNs
                if (nowNs >= initialDeadlineNs) {
                    // A late fallback still gets a full measurement window.
                    phaseDeadlineNs = nowNs + durationMs * 1_000_000L
                    lateMeasurementStartNs = nowNs
                }
            }

            window.addLast(nowNs to bytes)
            while (window.size > 2 && nowNs - window.first().first > 1_000_000_000L) window.removeFirst()
            val oldest = window.first()
            val instant = Stats.bytesPerSecond(bytes - oldest.second, nowNs - oldest.first)

            if (measureStartNs == 0L && capReached) {
                // Keep very fast metered links measurable even if they hit the byte cap during warmup.
                measureStartNs = startNs
                measureStartBytes = 0L
            } else if (measureStartNs == 0L && elapsedMs >= warmupMs && bytes > 0L) {
                measureStartNs = nowNs
                measureStartBytes = bytes
            }
            val tryingAlternateServer = noDataTimeoutMs > durationMs &&
                elapsedMs >= durationMs && bytes == 0L
            val fraction = when {
                capReached -> 1f
                lateMeasurementStartNs > 0L ->
                    ((nowNs - lateMeasurementStartNs).toFloat() / (durationMs * 1_000_000L)).coerceIn(0f, 1f)
                else -> (elapsedMs.toFloat() / durationMs).coerceIn(0f, 1f)
            }
            onSample(instant, fraction, tryingAlternateServer)

            if (capReached || (bytes > 0L && nowNs >= phaseDeadlineNs)) {
                if (drainWorkersMs > 0L) {
                    // Let in-flight upload requests finish and receive their server response.
                    stop.set(true)
                    val drainDeadlineNs = System.nanoTime() + drainWorkersMs * 1_000_000L
                    while (activeWorkers.get() > 0 && System.nanoTime() < drainDeadlineNs) delay(25L)
                }
                break
            }
            if (bytes == 0L && activeWorkers.get() == 0) break
            // Stop when the configured no-data/failover window is exhausted.
            if (elapsedMs >= noDataTimeoutMs && bytes == 0L) break
        }
    } finally {
        // Disconnect incomplete requests, then wait for failed uploads to roll back their bytes.
        withContext(NonCancellable) {
            stop.set(true)
            for (c in conns) {
                try {
                    c.disconnect()
                } catch (_: Exception) {
                }
            }
            workers.joinAll()
        }
    }

    // Read the final counter only after incomplete or rejected uploads have been rolled back.
    val endNs = System.nanoTime()
    val totalBytes = counter.get()
    val totalElapsedMs = (endNs - startNs) / 1_000_000L
    if (measureStartNs != 0L && endNs > measureStartNs && (totalBytes - measureStartBytes) > 0) {
        Stats.bytesPerSecond(totalBytes - measureStartBytes, endNs - measureStartNs)
    } else if (totalBytes > 0 && totalElapsedMs > 0) {
        Stats.bytesPerSecond(totalBytes, totalElapsedMs)
    } else {
        0L
    }
}

internal fun downloadWorker(
    urls: List<String>,
    counter: AtomicLong,
    stop: AtomicBoolean,
    conns: ConcurrentLinkedQueue<HttpURLConnection>,
    usedUrls: MutableSet<String>,
    maxBytes: Long?,
) {
    if (urls.isEmpty()) return
    val buffer = ByteArray(if (maxBytes == null) 64 * 1024 else METERED_DOWNLOAD_BUFFER_BYTES)
    var failures = 0
    var urlIndex = 0
    val maxConsecutiveFailures = urls.size.coerceAtLeast(1)

    while (!stop.get() && failures < maxConsecutiveFailures) {
        var conn: HttpURLConnection? = null
        val currentUrl = urls[urlIndex % urls.size]
        try {
            conn = openSpeedTestConnection(
                currentUrl,
                connectTimeoutMs = DOWNLOAD_CONNECT_TIMEOUT_MS,
                readTimeoutMs = DOWNLOAD_READ_TIMEOUT_MS,
            )
            conns.add(conn)
            if (stop.get()) break
            if (conn.responseCode !in 200..299) {
                failures++
                urlIndex++
                continue
            }
            var receivedAny = false
            conn.inputStream.use { input ->
                while (!stop.get()) {
                    val remaining = maxBytes?.minus(counter.get())
                    if (remaining != null && remaining <= 0L) {
                        stop.set(true)
                        break
                    }
                    val readSize = if (remaining == null) buffer.size else minOf(buffer.size.toLong(), remaining).toInt()
                    val n = input.read(buffer, 0, readSize)
                    if (n < 0) break
                    val totalBytes = counter.addAndGet(n.toLong())
                    receivedAny = true
                    usedUrls.add(currentUrl)
                    failures = 0 // Reset failures on successful data read
                    if (maxBytes != null && totalBytes >= maxBytes) stop.set(true)
                }
            }
            if (!receivedAny) {
                failures++
                urlIndex++
            }
        } catch (e: Exception) {
            if (e is kotlin.coroutines.cancellation.CancellationException) throw e
            failures++
            urlIndex++ // Rotate to next CDN mirror
            if (!stop.get()) sleepQuietly(100)
        } finally {
            try {
                conn?.let {
                    conns.remove(it)
                    it.disconnect()
                }
            } catch (_: Exception) {
            }
        }
    }
}

internal fun uploadWorker(
    urls: List<String>,
    payload: ByteArray,
    counter: AtomicLong,
    stop: AtomicBoolean,
    conns: ConcurrentLinkedQueue<HttpURLConnection>,
    maxBytes: Long?,
    reservedBytes: AtomicLong,
) {
    if (urls.isEmpty()) return
    var failures = 0
    var urlIndex = 0
    val maxConsecutiveFailures = urls.size.coerceAtLeast(1)
    while (!stop.get() && failures < maxConsecutiveFailures) {
        val requestBytes = reserveUploadBytes(maxBytes, reservedBytes)
        if (requestBytes <= 0) break

        var conn: HttpURLConnection? = null
        var sent = 0
        var accepted = false
        try {
            conn = openSpeedTestConnection(urls[urlIndex % urls.size], connectTimeoutMs = 5_000, readTimeoutMs = 12_000)
            conns.add(conn)
            conn.doOutput = true
            conn.requestMethod = "POST"
            conn.setRequestProperty("Content-Type", "application/octet-stream")
            conn.setFixedLengthStreamingMode(requestBytes)
            conn.outputStream.use { out ->
                // Finish the current small request even if the measurement window ends mid-write.
                while (sent < requestBytes) {
                    val n = minOf(payload.size, requestBytes - sent)
                    out.write(payload, 0, n)
                    sent += n
                    counter.addAndGet(n.toLong())
                }
            }
            if (conn.responseCode in 200..299) {
                accepted = true
                failures = 0
            } else {
                failures++
                urlIndex++
            }
        } catch (e: Exception) {
            if (e is kotlin.coroutines.cancellation.CancellationException) throw e
            failures++
            urlIndex++
            if (!stop.get()) sleepQuietly(100)
        } finally {
            // Only bytes in a fully accepted request remain in the final measurement.
            if (!accepted && sent > 0) counter.addAndGet(-sent.toLong())
            try {
                conn?.let {
                    conns.remove(it)
                    it.disconnect()
                }
            } catch (_: Exception) {
            }
        }
    }
}

private fun reserveUploadBytes(maxBytes: Long?, reservedBytes: AtomicLong): Int {
    if (maxBytes == null) return UPLOAD_CHUNK_BYTES
    while (true) {
        val reserved = reservedBytes.get()
        val remaining = maxBytes - reserved
        if (remaining <= 0L) return 0
        val requestBytes = minOf(UPLOAD_CHUNK_BYTES.toLong(), remaining).toInt()
        if (reservedBytes.compareAndSet(reserved, reserved + requestBytes)) return requestBytes
    }
}

private fun sleepQuietly(ms: Long) {
    try {
        Thread.sleep(ms)
    } catch (_: InterruptedException) {
    }
}
}
