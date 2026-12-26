package com.aroet.netspeed.data

import kotlin.coroutines.cancellation.CancellationException
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

/** Coordinates server discovery, latency, download, and upload measurements. */
object SpeedTestEngine {
    private const val DOWNLOAD_MS = 8_000L
    private const val DOWNLOAD_WARMUP_MS = 1_500L
    private const val DOWNLOAD_STREAMS = 6
    private const val UPLOAD_MS = 7_000L
    private const val UPLOAD_WARMUP_MS = 1_500L
    private const val UPLOAD_STREAMS = 4
    private const val DOWNLOAD_NO_DATA_TIMEOUT_MS = 18_000L
    private const val METERED_DOWNLOAD_LIMIT_BYTES = 40L * 1024 * 1024
    private const val METERED_UPLOAD_LIMIT_BYTES = 10L * 1024 * 1024
    private const val METERED_DOWNLOAD_STREAMS = 4
    private const val METERED_UPLOAD_STREAMS = 2

    /** Runs the whole test. [onProgress] may be called from background threads. */
    suspend fun run(
        context: Context,
        onProgress: (SpeedTestProgress) -> Unit,
        allowFullTestOnMetered: Boolean = false,
    ): RawSpeedTest = withContext(Dispatchers.IO) {
        ensureOnline(context)
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val capabilities = connectivity?.let { cm -> cm.activeNetwork?.let { cm.getNetworkCapabilities(it) } }
        val networkMetered = connectivity?.isActiveNetworkMetered == true ||
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val dataCapped = !allowFullTestOnMetered && networkMetered
        val downloadByteLimit = if (dataCapped) METERED_DOWNLOAD_LIMIT_BYTES else null
        val uploadByteLimit = if (dataCapped) METERED_UPLOAD_LIMIT_BYTES else null

        onProgress(SpeedTestProgress(stage = SpeedTestStage.CheckingServers, dataCapped = dataCapped))
        val serverPool = SpeedTestServerDiscovery.loadServerPool(context)
        val (reachableServers, fallbackServers) = SpeedTestServerDiscovery.probeDownloadServers(serverPool)
        val orderedServers = (reachableServers + fallbackServers).distinctBy { it.downloadUrl }
        val uploadUrls = (
            orderedServers.take(SpeedTestServerDiscovery.MAX_UPLOAD_PROBES).mapNotNull { it.uploadUrl } +
                SpeedTestServerDiscovery.UPLOAD_MIRRORS +
                orderedServers.drop(SpeedTestServerDiscovery.MAX_UPLOAD_PROBES).mapNotNull { it.uploadUrl }
            ).distinct()
        val uploadCandidates = (
            SpeedTestServerDiscovery.probeUploadUrls(uploadUrls.take(SpeedTestServerDiscovery.MAX_UPLOAD_PROBES)) +
                uploadUrls.drop(SpeedTestServerDiscovery.MAX_UPLOAD_PROBES)
            ).take(SpeedTestServerDiscovery.MAX_UPLOAD_CANDIDATES)

        onProgress(SpeedTestProgress(stage = SpeedTestStage.TestingPing, dataCapped = dataCapped))
        val ping = if (reachableServers.isEmpty()) {
            onProgress(SpeedTestProgress(stage = SpeedTestStage.TestingPing, fraction = 1f, dataCapped = dataCapped))
            PingResult(median = 0L, jitter = 0L, loss = -1)
        } else {
            try {
                SpeedTestPingEngine.measurePing(orderedServers) { fraction ->
                    onProgress(
                        SpeedTestProgress(
                            stage = SpeedTestStage.TestingPing,
                            fraction = fraction,
                            dataCapped = dataCapped,
                        )
                    )
                }
            } catch (error: SpeedTestException) {
                if (error.error != SpeedTestError.NoServer) throw error
                onProgress(SpeedTestProgress(stage = SpeedTestStage.TestingPing, fraction = 1f, dataCapped = dataCapped))
                PingResult(median = 0L, jitter = 0L, loss = -1)
            }
        }

        val downloadCandidates = orderedServers.take(SpeedTestServerDiscovery.MAX_DOWNLOAD_CANDIDATES)
            .map { it.downloadUrl }
        val downloadSources = ConcurrentHashMap.newKeySet<String>()
        val download = SpeedTestTransferEngine.transferPhase(
            streams = if (dataCapped) METERED_DOWNLOAD_STREAMS else DOWNLOAD_STREAMS,
            durationMs = DOWNLOAD_MS,
            warmupMs = DOWNLOAD_WARMUP_MS,
            noDataTimeoutMs = DOWNLOAD_NO_DATA_TIMEOUT_MS,
            maxBytes = downloadByteLimit,
            worker = { counter, stop, conns ->
                SpeedTestTransferEngine.downloadWorker(
                    downloadCandidates,
                    counter,
                    stop,
                    conns,
                    downloadSources,
                    downloadByteLimit,
                )
            },
            onSample = { bps, fraction, tryingAlternateServer ->
                onProgress(
                    SpeedTestProgress(
                        stage = SpeedTestStage.TestingDownload,
                        currentBps = bps,
                        fraction = fraction,
                        pingMs = ping.median,
                        dataCapped = dataCapped,
                        tryingAlternateServer = tryingAlternateServer,
                    )
                )
            },
        )
        if (download <= 0L) throw SpeedTestException(SpeedTestError.NoServer)
        val measuredPing = if (ping.median > 0L) {
            ping
        } else {
            SpeedTestPingEngine.measureTcpPing(downloadSources.firstOrNull()) ?: ping
        }
        val serverLabel = SpeedTestServerDiscovery.downloadServerLabel(orderedServers, downloadSources)

        val upload = if (uploadCandidates.isNotEmpty()) {
            try {
                val payload = ByteArray(SpeedTestTransferEngine.UPLOAD_CHUNK_BYTES).also { Random.nextBytes(it) }
                val reservedUploadBytes = AtomicLong()
                SpeedTestTransferEngine.transferPhase(
                    streams = if (dataCapped) METERED_UPLOAD_STREAMS else UPLOAD_STREAMS,
                    durationMs = UPLOAD_MS,
                    warmupMs = UPLOAD_WARMUP_MS,
                    maxBytes = uploadByteLimit,
                    drainWorkersMs = SpeedTestTransferEngine.UPLOAD_RESPONSE_GRACE_MS,
                    worker = { counter, stop, conns ->
                        SpeedTestTransferEngine.uploadWorker(
                            uploadCandidates,
                            payload,
                            counter,
                            stop,
                            conns,
                            uploadByteLimit,
                            reservedUploadBytes,
                        )
                    },
                    onSample = { bps, fraction, _ ->
                        onProgress(
                            SpeedTestProgress(
                                stage = SpeedTestStage.TestingUpload,
                                currentBps = bps,
                                fraction = fraction,
                                pingMs = measuredPing.median,
                                downloadBps = download,
                                dataCapped = dataCapped,
                            )
                        )
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                0L
            }
        } else {
            0L
        }

        onProgress(
            SpeedTestProgress(
                stage = SpeedTestStage.Completed,
                fraction = 1f,
                pingMs = measuredPing.median,
                downloadBps = download,
                dataCapped = dataCapped,
            )
        )
        RawSpeedTest(
            pingMs = measuredPing.median,
            jitterMs = measuredPing.jitter,
            lossPercent = measuredPing.loss,
            downloadBps = download,
            uploadBps = upload.coerceAtLeast(0L),
            server = serverLabel,
            dataCapped = dataCapped,
        )
    }

    private fun ensureOnline(context: Context) {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val network = cm?.activeNetwork
        val caps = network?.let { cm.getNetworkCapabilities(it) }
        val isConnected = caps != null && (
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ||
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            )
        if (!isConnected) throw SpeedTestException(SpeedTestError.Offline)
    }
}
