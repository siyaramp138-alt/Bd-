package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Reads and validates Supabase credentials from either:
 * 1. Optional runtime Admin connection settings saved in app-private SharedPreferences
 *    (entered in Backup & Sync -> Dual Real-Time Cloud -> Connect Supabase), OR
 * 2. Build-time credentials injected via the Secrets Gradle Plugin
 *    (`.env` / AI Studio Secrets panel -> `BuildConfig.SUPABASE_URL` and `BuildConfig.SUPABASE_ANON_KEY`).
 *
 * Security invariants:
 * - Never hardcodes credentials or logs `SUPABASE_ANON_KEY` / publishable keys.
 * - Enforces HTTPS and blocks localhost, loopback, link-local metadata, and private RFC-1918 hosts.
 */
object SupabaseConfig {
    private const val PLACEHOLDER_URL = "YOUR_SUPABASE_URL"
    private const val PLACEHOLDER_KEY = "YOUR_SUPABASE_ANON_KEY"
    private const val PREFS_NAME = "bd_ent_supabase_prefs"
    private const val KEY_RUNTIME_URL = "runtime_supabase_url"
    private const val KEY_RUNTIME_ANON_KEY = "runtime_supabase_anon_key"

    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    private var runtimeUrl: String = ""

    @Volatile
    private var runtimeKey: String = ""

    private val _configVersion = MutableStateFlow(0)
    val configVersion: StateFlow<Int> = _configVersion.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        synchronized(this) {
            if (prefs != null) return
            val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs = sp
            runtimeUrl = sp.getString(KEY_RUNTIME_URL, "").orEmpty().trim().trimEnd('/')
            runtimeKey = sp.getString(KEY_RUNTIME_ANON_KEY, "").orEmpty().trim()
            if (runtimeUrl.isNotBlank() || runtimeKey.isNotBlank()) {
                _configVersion.value = _configVersion.value + 1
            }
        }
    }

    val hasRuntimeOverride: Boolean
        get() = runtimeUrl.isNotBlank() && runtimeKey.isNotBlank()

    val hasBuildConfigCredentials: Boolean
        get() = validateCredentials(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY).isSuccess

    val rawUrl: String
        get() = runtimeUrl.ifBlank { BuildConfig.SUPABASE_URL.trim().trimEnd('/') }

    val anonKey: String
        get() = runtimeKey.ifBlank { BuildConfig.SUPABASE_ANON_KEY.trim() }

    /**
     * Supabase supports both legacy 3-part JWT `anon` keys (`eyJ...`) and newer opaque
     * publishable keys (`sb_publishable_...`). PostgREST only accepts `Authorization: Bearer`
     * when the key is a 3-part JWT; otherwise send `apikey` header only.
     */
    fun isJwtKey(key: String = anonKey): Boolean {
        val clean = key.trim()
        return clean.count { it == '.' } == 2 && clean.length >= 40
    }

    fun validateCredentials(url: String, key: String): Result<Pair<String, String>> {
        val cleanUrl = url.trim().trimEnd('/')
        val cleanKey = key.trim()
        if (cleanUrl.isBlank() || cleanUrl.equals(PLACEHOLDER_URL, ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Enter your Supabase Project URL (https://xxxx.supabase.co)."))
        }
        val parsed = cleanUrl.toHttpUrlOrNull()
            ?: return Result.failure(IllegalArgumentException("Invalid Supabase URL format. Example: https://xxxx.supabase.co"))
        if (!parsed.scheme.equals("https", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Supabase URL must start with https://"))
        }
        val host = parsed.host.lowercase()
        if (host.isBlank() || isBlockedHost(host)) {
            return Result.failure(IllegalArgumentException("Private or local Supabase hosts are not allowed."))
        }
        if (cleanKey.isBlank() || cleanKey.equals(PLACEHOLDER_KEY, ignoreCase = true) || cleanKey.length < 20) {
            return Result.failure(IllegalArgumentException("Enter a valid Supabase Anon / Publishable API Key."))
        }
        return Result.success(cleanUrl to cleanKey)
    }

    fun saveRuntimeConfig(context: Context, url: String, key: String): Result<Unit> {
        init(context)
        val validated = validateCredentials(url, key).getOrElse { return Result.failure(it) }
        val (cleanUrl, cleanKey) = validated
        runtimeUrl = cleanUrl
        runtimeKey = cleanKey
        prefs?.edit()
            ?.putString(KEY_RUNTIME_URL, cleanUrl)
            ?.putString(KEY_RUNTIME_ANON_KEY, cleanKey)
            ?.apply()
        _configVersion.value = _configVersion.value + 1
        return Result.success(Unit)
    }

    fun clearRuntimeConfig(context: Context) {
        init(context)
        runtimeUrl = ""
        runtimeKey = ""
        prefs?.edit()
            ?.remove(KEY_RUNTIME_URL)
            ?.remove(KEY_RUNTIME_ANON_KEY)
            ?.apply()
        _configVersion.value = _configVersion.value + 1
    }

    fun parsedBaseUrl(): HttpUrl? {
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
        get() = parsedBaseUrl() != null &&
            anonKey.isNotBlank() &&
            !anonKey.equals(PLACEHOLDER_KEY, ignoreCase = true) &&
            anonKey.length >= 20

    fun displayHost(): String = parsedBaseUrl()?.host.orEmpty()

    private fun isBlockedHost(host: String): Boolean {
        if (host == "localhost" || host.endsWith(".local") || host == "::1") return true
        val parts = host.split(".")
        if (parts.size == 4 && parts.all { it.toIntOrNull() in 0..255 }) {
            val a = parts[0].toInt()
            val b = parts[1].toInt()
            if (a == 127 || a == 0 || a == 10) return true
            if (a == 169 && b == 254) return true
            if (a == 192 && b == 168) return true
            if (a == 172 && b in 16..31) return true
        }
        return false
    }
}
