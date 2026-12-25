package com.aroet.netspeed.util

import com.aroet.netspeed.data.PublicIpInfo
import java.net.HttpURLConnection
import java.net.URL

/**
 * Finds the public IP address and the organisation that owns it (the internet provider).
 * Several free providers are tried in turn so one outage or rate limit does not break the feature.
 */
object PublicIpLookup {

    private val ENDPOINTS = listOf(
        "https://ipinfo.io/json",
        "https://speed.cloudflare.com/meta",
        "https://ipapi.co/json/",
        "https://api.ipify.org?format=json",
    )

    /** Blocking network call. Returns null when no provider answered. */
    fun fetch(): PublicIpInfo? {
        var ip = ""
        var org = ""
        var city = ""
        var country = ""
        for (url in ENDPOINTS) {
            val body = httpGet(url) ?: continue
            val parsed = parse(body) ?: continue
            if (ip.isEmpty()) ip = parsed.ip
            if (org.isEmpty()) org = parsed.org
            if (city.isEmpty()) city = parsed.city
            if (country.isEmpty()) country = parsed.country
            if (ip.isNotEmpty() && org.isNotEmpty()) break
        }
        return if (ip.isEmpty()) null else PublicIpInfo(ip, org, city, country)
    }

    /** Understands the JSON of all providers above. Returns null when no valid IP is present. */
    fun parse(json: String): PublicIpInfo? {
        val ip = jsonString(json, "ip", "clientIp", "query") ?: return null
        if (!looksLikeIp(ip)) return null
        val org = cleanOrg(jsonString(json, "org", "asOrganization", "isp").orEmpty())
        return PublicIpInfo(
            ip = ip,
            org = org,
            city = jsonString(json, "city").orEmpty(),
            country = jsonString(json, "country", "country_name").orEmpty(),
        )
    }

    /** "AS24389 Grameenphone Ltd." becomes "Grameenphone Ltd.". */
    fun cleanOrg(raw: String): String = raw.trim().replace(Regex("^AS\\d+\\s+"), "")

    fun looksLikeIp(s: String): Boolean =
        s.length in 3..45 && (s.contains('.') || s.contains(':')) &&
            s.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' || it == '.' || it == ':' }

    private fun jsonString(json: String, vararg keys: String): String? {
        for (key in keys) {
            val m = Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(json) ?: continue
            val value = unescape(m.groupValues[1]).trim()
            if (value.isNotEmpty()) return value
        }
        return null
    }

    private fun unescape(s: String): String {
        if (!s.contains('\\')) return s
        val out = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                val n = s[i + 1]
                when (n) {
                    'n', 't', 'r' -> {
                        out.append(' ')
                        i += 2
                    }
                    'u' -> {
                        val hex = if (i + 6 <= s.length) s.substring(i + 2, i + 6) else ""
                        val code = hex.toIntOrNull(16)
                        if (code != null) {
                            out.append(code.toChar())
                            i += 6
                        } else {
                            out.append(n)
                            i += 2
                        }
                    }
                    else -> {
                        out.append(n)
                        i += 2
                    }
                }
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString()
    }

    private fun httpGet(url: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 4_000
                readTimeout = 4_000
                useCaches = false
                setRequestProperty("User-Agent", "NetSpeed/1.1")
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode != 200) return null
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            if (text.length > 64 * 1024) null else text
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
