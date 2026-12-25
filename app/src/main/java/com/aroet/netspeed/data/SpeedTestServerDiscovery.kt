package com.aroet.netspeed.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.json.JSONArray
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.random.Random

internal data class SpeedTestServer(val name: String, val downloadUrl: String, val uploadUrl: String?)

internal object SpeedTestServerDiscovery {
    internal const val SERVER_PROBE_TIMEOUT_MS = 3_500
    internal const val MAX_DOWNLOAD_CANDIDATES = 16
    internal const val MAX_UPLOAD_CANDIDATES = 12
    internal const val MAX_UPLOAD_PROBES = 4

    private const val SERVER_DIRECTORY_URL =
        "https://raw.githubusercontent.com/librespeed/speedtest/master/server-list.json"
    private const val SERVER_DIRECTORY_TIMEOUT_MS = 2_000
    private const val SERVER_DIRECTORY_CACHE_MS = 7L * 24L * 60L * 60L * 1_000L
    private const val MAX_SERVER_LIST_BYTES = 128 * 1024
    private const val MAX_DIRECTORY_SERVERS = 60
    private const val MAX_PROBE_CANDIDATES = 12
    private const val UPLOAD_PROBE_BYTES = SpeedTestTransferEngine.UPLOAD_CHUNK_BYTES

    private val SERVERS = listOf(
        SpeedTestServer("Cloudflare CDN", "https://speed.cloudflare.com/__down?bytes=100000000", "https://speed.cloudflare.com/__up"),
        SpeedTestServer("Hetzner HighSpeed", "https://speed.hetzner.de/100MB.bin", "https://speed.cloudflare.com/__up"),
        SpeedTestServer("OVH Telecom", "https://proof.ovh.net/files/100Mb.dat", "https://speed.cloudflare.com/__up"),
        // Public community test points from LibreSpeed's published server directory:
        // https://github.com/librespeed/speedtest/blob/master/server-list.json
        // They are best-effort nodes; probe results only prioritize them, never remove fallbacks.
        SpeedTestServer(
            "Amsterdam · Clouvider",
            "https://ams.speedtest.clouvider.net/backend/garbage.php?ckSize=100",
            "https://ams.speedtest.clouvider.net/backend/empty.php",
        ),
        SpeedTestServer(
            "Bangalore · DigitalOcean",
            "https://in1.backend.librespeed.org/garbage.php?ckSize=100",
            "https://in1.backend.librespeed.org/empty.php",
        ),
        SpeedTestServer(
            "London · Clouvider",
            "https://lon.speedtest.clouvider.net/backend/garbage.php?ckSize=100",
            "https://lon.speedtest.clouvider.net/backend/empty.php",
        ),
        SpeedTestServer(
            "Johannesburg · Host Africa",
            "https://za1.backend.librespeed.org/garbage.php?ckSize=100",
            "https://za1.backend.librespeed.org/empty.php",
        ),
        SpeedTestServer(
            "Singapore · Salvatore Cahyo",
            "https://speedtest.dsgroupmedia.com/backend/garbage.php?ckSize=100",
            "https://speedtest.dsgroupmedia.com/backend/empty.php",
        ),
        SpeedTestServer(
            "Ghom, Iran · Amin IDC",
            "https://fastme.ir/backend/garbage.php?ckSize=100",
            "https://fastme.ir/backend/empty.php",
        ),
        SpeedTestServer(
            "Tokyo · A573",
            "https://librespeed.a573.net/backend/garbage.php?ckSize=100",
            "https://librespeed.a573.net/backend/empty.php",
        ),
        SpeedTestServer(
            "Virginia · Riverside Rocks",
            "https://speed.riverside.rocks/garbage.php?ckSize=100",
            "https://speed.riverside.rocks/empty.php",
        ),
    )

    internal val UPLOAD_MIRRORS = listOf(
        "https://speed.cloudflare.com/__up",
    )


// ---- servers -----------------------------------------------------------------------------

/**
 * Refreshes the public LibreSpeed server directory occasionally, while always keeping the
 * bundled list as an offline and directory-outage fallback.
 */
internal fun loadServerPool(context: Context): List<SpeedTestServer> {
    val cacheFile = File(context.cacheDir, "speedtest_server_directory.json")
    val cachedJson = runCatching { cacheFile.takeIf { it.isFile }?.readText(Charsets.UTF_8) }.getOrNull()
    val cachedServers = cachedJson?.let(::parseServerDirectory).orEmpty()
    val cacheIsFresh = cachedServers.isNotEmpty() &&
        System.currentTimeMillis() - cacheFile.lastModified() in 0..SERVER_DIRECTORY_CACHE_MS
    if (cacheIsFresh) return mergeServerPool(cachedServers)

    val downloaded = fetchServerDirectory() ?: return mergeServerPool(cachedServers)
    val downloadedServers = parseServerDirectory(downloaded)
    if (downloadedServers.isNotEmpty()) {
        runCatching {
            val tempFile = File(context.cacheDir, "speedtest_server_directory.json.tmp")
            tempFile.writeText(downloaded, Charsets.UTF_8)
            if (!tempFile.renameTo(cacheFile)) {
                cacheFile.writeText(downloaded, Charsets.UTF_8)
                tempFile.delete()
            }
        }
        return mergeServerPool(downloadedServers)
    }

    return mergeServerPool(cachedServers)
}

private fun mergeServerPool(directoryServers: List<SpeedTestServer>): List<SpeedTestServer> =
    (SERVERS.take(4) + directoryServers + SERVERS.drop(4))
        .distinctBy { it.downloadUrl }
        .take(MAX_DIRECTORY_SERVERS + SERVERS.size)

private fun fetchServerDirectory(): String? {
    var conn: HttpURLConnection? = null
    return try {
        conn = SpeedTestTransferEngine.openSpeedTestConnection(
            SERVER_DIRECTORY_URL,
            connectTimeoutMs = SERVER_DIRECTORY_TIMEOUT_MS,
            readTimeoutMs = SERVER_DIRECTORY_TIMEOUT_MS,
        )
        if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
        conn.inputStream.use { readBounded(it, MAX_SERVER_LIST_BYTES) }
    } catch (_: Exception) {
        null
    } finally {
        try {
            conn?.disconnect()
        } catch (_: Exception) {
        }
    }
}

private fun readBounded(input: java.io.InputStream, maxBytes: Int): String? {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(4_096)
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        if (output.size() + count > maxBytes) return null
        output.write(buffer, 0, count)
    }
    return output.toString(Charsets.UTF_8.name())
}

private fun parseServerDirectory(json: String): List<SpeedTestServer> = try {
    val directory = JSONArray(json)
    buildList {
        for (index in 0 until minOf(directory.length(), MAX_DIRECTORY_SERVERS)) {
            val item = directory.optJSONObject(index) ?: continue
            val rawBase = item.optString("server", "").trim()
            val secureBase = when {
                rawBase.startsWith("https://", ignoreCase = true) -> rawBase
                rawBase.startsWith("//") -> "https:$rawBase"
                else -> "" // Never send test traffic over clear-text HTTP.
            }
            if (secureBase.isEmpty()) continue
            val base = if (secureBase.endsWith('/')) secureBase else "$secureBase/"
            if (!isSafeHttpsUrl(base)) continue

            val downloadUrl = resolveDirectoryEndpoint(base, item.optString("dlURL", "")) ?: continue
            val uploadUrl = resolveDirectoryEndpoint(base, item.optString("ulURL", ""))
            val name = item.optString("name", "").trim().take(80).ifEmpty { URL(base).host }
            add(SpeedTestServer(name, downloadUrl, uploadUrl))
        }
    }.distinctBy { it.downloadUrl }
} catch (_: Exception) {
    emptyList()
}

private fun resolveDirectoryEndpoint(base: String, path: String): String? {
    val relativePath = path.trim()
    if (relativePath.isEmpty() || relativePath.startsWith("//") ||
        relativePath.contains("://") || relativePath.startsWith("javascript:", ignoreCase = true)
    ) return null
    return runCatching {
        URL(URL(base), relativePath).toString().takeIf(::isSafeHttpsUrl)
    }.getOrNull()
}

private fun isSafeHttpsUrl(value: String): Boolean = runCatching {
    URL(value).let {
        it.protocol.equals("https", ignoreCase = true) && it.host.isNotBlank() && it.userInfo == null
    }
}.getOrDefault(false)

private fun selectProbeCandidates(servers: List<SpeedTestServer>): List<SpeedTestServer> {
    if (servers.size <= MAX_PROBE_CANDIDATES) return servers
    val preferred = servers.take(4)
    val remaining = servers.drop(preferred.size)
    val sampleCount = MAX_PROBE_CANDIDATES - preferred.size
    val sample = if (sampleCount == 1) {
        listOf(remaining[remaining.size / 2])
    } else {
        (0 until sampleCount).map { index ->
            remaining[index * (remaining.size - 1) / (sampleCount - 1)]
        }
    }
    return (preferred + sample).distinctBy { it.downloadUrl }
}

internal suspend fun probeDownloadServers(servers: List<SpeedTestServer>): Pair<List<SpeedTestServer>, List<SpeedTestServer>> = coroutineScope {
    val candidates = selectProbeCandidates(servers)
    val probes = candidates.map { server ->
        async(Dispatchers.IO) {
            server to measureServerLatency(server.downloadUrl, SERVER_PROBE_TIMEOUT_MS)
        }
    }.awaitAll()

    val reachable = probes.filter { it.second >= 0L }.sortedBy { it.second }.map { it.first }
    val unavailable = probes.filter { it.second < 0L }.map { it.first }
    val probedUrls = candidates.mapTo(HashSet()) { it.downloadUrl }
    val untested = servers.filterNot { it.downloadUrl in probedUrls }
    reachable to (untested + unavailable)
}

internal fun measureServerLatency(url: String, timeoutMs: Int): Long {
    val start = System.nanoTime()
    var conn: HttpURLConnection? = null
    return try {
        conn = SpeedTestTransferEngine.openSpeedTestConnection(url, connectTimeoutMs = timeoutMs, readTimeoutMs = timeoutMs).apply {
            setRequestProperty("Range", "bytes=0-1024")
        }
        val code = conn.responseCode
        if (code in 200..299 && conn.inputStream.use { it.read() >= 0 }) {
            ((System.nanoTime() - start + 500_000L) / 1_000_000L).coerceAtLeast(1L)
        } else {
            -1L
        }
    } catch (_: Exception) {
        -1L
    } finally {
        try {
            conn?.disconnect()
        } catch (_: Exception) {
        }
    }
}

internal suspend fun probeUploadUrls(urls: List<String>): List<String> = coroutineScope {
    if (urls.isEmpty()) return@coroutineScope emptyList()
    val candidates = urls.map { url ->
        async(Dispatchers.IO) {
            val latency = measureUploadLatency(url)
            if (latency >= 0L) url to latency else null
        }
    }.awaitAll().filterNotNull()

    candidates.sortedBy { it.second }.map { it.first } +
        urls.filterNot { url -> candidates.any { it.first == url } }
}

private fun measureUploadLatency(url: String): Long {
    val start = System.nanoTime()
    var conn: HttpURLConnection? = null
    return try {
        conn = SpeedTestTransferEngine.openSpeedTestConnection(url, connectTimeoutMs = SERVER_PROBE_TIMEOUT_MS, readTimeoutMs = SERVER_PROBE_TIMEOUT_MS).apply {
            doOutput = true
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/octet-stream")
            setFixedLengthStreamingMode(UPLOAD_PROBE_BYTES)
        }
        conn.outputStream.use { output ->
            output.write(ByteArray(UPLOAD_PROBE_BYTES).also { Random.nextBytes(it) })
        }
        if (conn.responseCode in 200..299) {
            ((System.nanoTime() - start + 500_000L) / 1_000_000L).coerceAtLeast(1L)
        } else {
            -1L
        }
    } catch (_: Exception) {
        -1L
    } finally {
        try {
            conn?.disconnect()
        } catch (_: Exception) {
        }
    }
}

internal fun downloadServerLabel(servers: List<SpeedTestServer>, usedUrls: Set<String>): String {
    val names = servers.filter { it.downloadUrl in usedUrls }.map { it.name }.distinct()
    val label = names.joinToString(" + ").ifEmpty { servers.firstOrNull()?.name ?: "Auto-selected" }
    return if (names.size == 1 && names.first() == "Cloudflare CDN") {
        fetchCloudflareColo()?.let { "Cloudflare · $it" } ?: "Cloudflare"
    } else {
        label
    }
}

/** Which Cloudflare data centre answers us, e.g. "DAC". Best effort. */
private fun fetchCloudflareColo(): String? {
    var conn: HttpURLConnection? = null
    return try {
        conn = SpeedTestTransferEngine.openSpeedTestConnection("https://speed.cloudflare.com/cdn-cgi/trace", connectTimeoutMs = 3_000, readTimeoutMs = 3_000)
        if (conn.responseCode != 200) return null
        conn.inputStream.bufferedReader().use { r ->
            r.readLines().firstOrNull { it.startsWith("colo=") }?.substringAfter('=')?.trim()?.takeIf { it.isNotEmpty() }
        }
    } catch (_: Exception) {
        null
    } finally {
        try {
            conn?.disconnect()
        } catch (_: Exception) {
        }
    }
}


}
