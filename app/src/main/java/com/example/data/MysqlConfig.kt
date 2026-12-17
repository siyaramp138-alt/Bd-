package com.example.data

import com.example.BuildConfig
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Reads and validates MySQL REST API bridge credentials injected at build time via the
 * Secrets Gradle Plugin (`.env` / AI Studio Secrets panel -> `BuildConfig.MYSQL_API_URL` and
 * `BuildConfig.MYSQL_API_KEY`).
 *
 * Security invariants:
 * - Never hardcodes credentials or logs `MYSQL_API_KEY`.
 * - Enforces HTTPS and blocks localhost, loopback, link-local metadata, and private RFC-1918 hosts.
 */
object MysqlConfig {
    private const val PLACEHOLDER_URL = "YOUR_MYSQL_API_URL"
    private const val PLACEHOLDER_KEY = "YOUR_MYSQL_API_KEY"

    val rawUrl: String
        get() = BuildConfig.MYSQL_API_URL.trim().trimEnd('/')

    val apiKey: String
        get() = BuildConfig.MYSQL_API_KEY.trim()

    fun parsedEndpointUrl(): HttpUrl? {
        val candidate = rawUrl
        if (candidate.isBlank() || candidate.equals(PLACEHOLDER_URL, ignoreCase = true)) {
            return null
        }
        val parsed = candidate.toHttpUrlOrNull() ?: return null
        if (!parsed.scheme.equals("https", ignoreCase = true)) return null
        val host = parsed.host.lowercase()
        if (host.isBlank() || isBlockedHost(host)) return null
        return parsed
    }

    val isConfigured: Boolean
        get() = parsedEndpointUrl() != null &&
            apiKey.isNotBlank() &&
            !apiKey.equals(PLACEHOLDER_KEY, ignoreCase = true) &&
            apiKey.length >= 12

    fun displayHost(): String = parsedEndpointUrl()?.host.orEmpty()

    private fun isBlockedHost(host: String): Boolean {
        if (host == "localhost" || host.endsWith(".local") || host == "::1") return true
        val parts = host.split(".")
        if (parts.size == 4 && parts.all { it.toIntOrNull() in 0..255 }) {
            val a = parts[0].toInt()
            val b = parts[1].toInt()
            if (a == 127 || a == 10 || a == 0) return true
            if (a == 169 && b == 254) return true
            if (a == 192 && b == 168) return true
            if (a == 172 && b in 16..31) return true
        }
        return false
    }
}
