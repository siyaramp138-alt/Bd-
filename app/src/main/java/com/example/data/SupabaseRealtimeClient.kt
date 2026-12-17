package com.example.data

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class SupabaseTableChange(
    val table: String,
    val eventType: String, // INSERT, UPDATE, DELETE
    val record: JSONObject?,
    val oldRecord: JSONObject?
)

/**
 * Real-time Supabase Postgres Changes WebSocket client (Phoenix v1 protocol over WSS).
 *
 * - Strictly derives the WSS endpoint from [SupabaseConfig.parsedBaseUrl] (HTTPS-only, SSRF-checked).
 * - Never logs the `apikey` query parameter or raw authorization secrets.
 * - Automatically sends Phoenix heartbeats every 25s and reconnects with backoff if dropped.
 */
object SupabaseRealtimeClient {
    private const val TAG = "SupabaseRealtime"
    private const val CHANNEL_TOPIC = "realtime:bd_ent_public"
    private const val HEARTBEAT_INTERVAL_MS = 25_000L

    private val wsHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.SECONDS) // Required for persistent WebSocket
            .pingInterval(25, TimeUnit.SECONDS)
            .build()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refCounter = AtomicInteger(1)

    @Volatile
    private var activeSocket: WebSocket? = null

    @Volatile
    private var heartbeatJob: Job? = null

    @Volatile
    private var reconnectJob: Job? = null

    @Volatile
    private var running: Boolean = false

    @Volatile
    private var retryAttempt: Int = 0

    @Volatile
    private var changeListener: ((SupabaseTableChange) -> Unit)? = null

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    fun start(onChange: (SupabaseTableChange) -> Unit) {
        if (!SupabaseConfig.isConfigured) {
            stop()
            return
        }
        changeListener = onChange
        if (running && activeSocket != null) return
        running = true
        retryAttempt = 0
        connectInternal()
    }

    fun restart(onChange: (SupabaseTableChange) -> Unit) {
        stop()
        start(onChange)
    }

    fun stop() {
        running = false
        reconnectJob?.cancel()
        reconnectJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        try {
            activeSocket?.close(1000, "Session stopped")
        } catch (_: Exception) {
        }
        activeSocket = null
        _isConnected.value = false
    }

    private fun connectInternal() {
        if (!running || !SupabaseConfig.isConfigured) return
        val baseUrl = SupabaseConfig.parsedBaseUrl() ?: return
        val apiKey = SupabaseConfig.anonKey
        if (apiKey.isBlank()) return

        // Close any stale socket before opening a new one
        try {
            activeSocket?.cancel()
        } catch (_: Exception) {
        }
        activeSocket = null

        val wssHttpUrl = baseUrl.newBuilder()
            .encodedPath("/realtime/v1/websocket")
            .addQueryParameter("apikey", apiKey)
            .addQueryParameter("vsn", "1.0.0")
            .build()
        val wssUrl = wssHttpUrl.toString().replaceFirst("https://", "wss://")

        val request = Request.Builder()
            .url(wssUrl)
            .build()

        val socket = wsHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (!running) {
                    webSocket.close(1000, "Stopped")
                    return
                }
                retryAttempt = 0
                sendJoinFrame(webSocket, apiKey)
                startHeartbeat(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncomingFrame(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (activeSocket === webSocket) {
                    activeSocket = null
                }
                _isConnected.value = false
                heartbeatJob?.cancel()
                if (running) scheduleReconnect()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (activeSocket === webSocket) {
                    activeSocket = null
                }
                _isConnected.value = false
                heartbeatJob?.cancel()
                Log.d(TAG, "Realtime socket disconnected (${response?.code ?: 0}): ${t.message}")
                if (running) scheduleReconnect()
            }
        })
        activeSocket = socket
    }

    private fun sendJoinFrame(webSocket: WebSocket, apiKey: String) {
        val pgChanges = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("event", "*")
                    put("schema", "public")
                }
            )
        }
        val payload = JSONObject().apply {
            put(
                "config",
                JSONObject().apply {
                    put("broadcast", JSONObject().apply { put("self", false) })
                    put("presence", JSONObject().apply { put("key", "") })
                    put("postgres_changes", pgChanges)
                }
            )
            if (SupabaseConfig.isJwtKey(apiKey)) {
                put("access_token", apiKey)
            }
        }
        val frame = JSONObject().apply {
            put("topic", CHANNEL_TOPIC)
            put("event", "phx_join")
            put("payload", payload)
            put("ref", refCounter.getAndIncrement().toString())
        }
        webSocket.send(frame.toString())
    }

    private fun startHeartbeat(webSocket: WebSocket) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && running && activeSocket === webSocket) {
                delay(HEARTBEAT_INTERVAL_MS)
                val hb = JSONObject().apply {
                    put("topic", "phoenix")
                    put("event", "heartbeat")
                    put("payload", JSONObject())
                    put("ref", refCounter.getAndIncrement().toString())
                }
                if (!webSocket.send(hb.toString())) {
                    break
                }
            }
        }
    }

    private fun scheduleReconnect() {
        if (!running || !SupabaseConfig.isConfigured) return
        if (reconnectJob?.isActive == true) return
        val attempt = retryAttempt++
        val delayMs = when {
            attempt <= 1 -> 3_000L
            attempt == 2 -> 6_000L
            attempt == 3 -> 12_000L
            else -> 25_000L
        }
        reconnectJob = scope.launch {
            try {
                delay(delayMs)
                if (running && activeSocket == null) {
                    connectInternal()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: Exception) {
                Log.d(TAG, "Realtime reconnect attempt failed: ${ex.message}")
            }
        }
    }

    private fun handleIncomingFrame(rawText: String) {
        try {
            val frame = JSONObject(rawText)
            val event = frame.optString("event", "")
            val payload = frame.optJSONObject("payload") ?: return

            when (event) {
                "phx_reply" -> {
                    val status = payload.optString("status", "")
                    if (status.equals("ok", ignoreCase = true) &&
                        frame.optString("topic", "") == CHANNEL_TOPIC
                    ) {
                        _isConnected.value = true
                    }
                }

                "system" -> {
                    val status = payload.optString("status", "")
                    if (status.equals("ok", ignoreCase = true)) {
                        _isConnected.value = true
                    }
                }

                "postgres_changes" -> {
                    val data = payload.optJSONObject("data") ?: payload
                    val table = data.optString("table", "").trim()
                    val type = data.optString("type", data.optString("eventType", "")).uppercase()
                    if (table.startsWith("bd_") && type.isNotBlank()) {
                        val record = data.optJSONObject("record")
                        val oldRecord = data.optJSONObject("old_record")
                        changeListener?.invoke(
                            SupabaseTableChange(
                                table = table,
                                eventType = type,
                                record = record,
                                oldRecord = oldRecord
                            )
                        )
                    }
                }
            }
        } catch (ex: Exception) {
            Log.d(TAG, "Ignored non-JSON realtime frame: ${ex.message}")
        }
    }
}
