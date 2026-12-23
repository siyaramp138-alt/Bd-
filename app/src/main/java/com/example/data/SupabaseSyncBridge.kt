package com.example.data

import android.util.Log
import com.example.BuildConfig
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
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Real-time Supabase PostgREST + WebSocket Postgres Changes mirror for BD Enterprises Indore.
 *
 * Uses the exact snake_case table schema from [CloudJsonCodec]:
 * `parties`, `products`, `price_list_items`, `item_group_photos`, `stock_movements`,
 * `orders`, `payments`, `staff`, `chat_messages`.
 *
 * Security:
 * - Reads `BuildConfig.SUPABASE_ANON_KEY` (configured via AI Studio Secrets panel -> `.env`).
 * - Never hardcodes secrets or logs API keys.
 * - Gracefully stays disabled if `SUPABASE_ANON_KEY` is blank or still set to the placeholder.
 */
object SupabaseSyncBridge {

    private const val TAG = "SupabaseSyncBridge"
    const val SUPABASE_URL = "https://ibtkubwetquekpxhzsgb.supabase.co"
    private const val SUPABASE_HOST = "ibtkubwetquekpxhzsgb.supabase.co"
    private const val FALLBACK_POLL_INTERVAL_MS = 25_000L
    private const val WS_HEARTBEAT_INTERVAL_MS = 25_000L
    private const val WS_RECONNECT_DELAY_MS = 6_000L

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _supabaseConfigured = MutableStateFlow(isConfigured())
    val supabaseConfigured: StateFlow<Boolean> = _supabaseConfigured.asStateFlow()

    private val _supabaseLive = MutableStateFlow(false)
    val supabaseLive: StateFlow<Boolean> = _supabaseLive.asStateFlow()

    private val _supabaseStatus = MutableStateFlow(
        if (isConfigured()) CloudSyncStatus.CONNECTING else CloudSyncStatus.OFFLINE_CACHE
    )
    val supabaseStatus: StateFlow<CloudSyncStatus> = _supabaseStatus.asStateFlow()

    private val _lastSupabaseSyncMillis = MutableStateFlow(0L)
    val lastSupabaseSyncMillis: StateFlow<Long> = _lastSupabaseSyncMillis.asStateFlow()

    private val _lastSupabaseError = MutableStateFlow<String?>(null)
    val lastSupabaseError: StateFlow<String?> = _lastSupabaseError.asStateFlow()

    @Volatile
    private var activeSessionUid: String? = null

    @Volatile
    private var activeSessionEmail: String? = null

    @Volatile
    private var activeSessionRole: StaffRole? = null

    @Volatile
    private var activeCanViewPriceList: Boolean = false

    @Volatile
    private var onSnapshotCallback: ((FullDatabaseSnapshot) -> Unit)? = null

    @Volatile
    private var onStatusChangeCallback: (() -> Unit)? = null

    @Volatile
    private var lastOrdersPullIso: String? = null

    @Volatile
    private var lastPullMillis: Long = 0L

    private var pollJob: Job? = null
    private var wsHeartbeatJob: Job? = null
    private var wsReconnectJob: Job? = null
    private var activeWebSocket: WebSocket? = null
    private val wsRefCounter = AtomicInteger(1)

    @Volatile
    private var isStopped: Boolean = true

    private fun readAnonKey(): String = try {
        BuildConfig.SUPABASE_ANON_KEY.trim()
    } catch (_: Throwable) {
        ""
    }

    fun isConfigured(): Boolean {
        val key = readAnonKey()
        return key.length >= 20 &&
            !key.equals("YOUR_SUPABASE_ANON_KEY", ignoreCase = true) &&
            !key.startsWith("YOUR_", ignoreCase = true) &&
            SUPABASE_URL.startsWith("https://") &&
            SUPABASE_URL.contains(SUPABASE_HOST)
    }

    private fun notifyStatus() {
        runCatching { onStatusChangeCallback?.invoke() }
    }

    private fun markSuccess() {
        _supabaseLive.value = true
        _supabaseStatus.value = CloudSyncStatus.LIVE_SYNCED
        _lastSupabaseSyncMillis.value = System.currentTimeMillis()
        _lastSupabaseError.value = null
        notifyStatus()
    }

    private fun markError(message: String) {
        _supabaseLive.value = false
        _supabaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
        _lastSupabaseError.value = message.take(140)
        notifyStatus()
    }

    private fun encodeParam(raw: String): String =
        URLEncoder.encode(raw, "UTF-8")

    private fun millisToIsoUtc(ms: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(ms))
    }

    private fun buildRestRequest(url: String, key: String): Request.Builder =
        Request.Builder()
            .url(url)
            .header("apikey", key)
            .header("Authorization", "Bearer $key")
            .header("Accept", "application/json")

    fun startRealtimeSession(
        uid: String,
        email: String,
        role: StaffRole,
        canViewPriceList: Boolean,
        onSnapshot: (FullDatabaseSnapshot) -> Unit,
        onStatusChanged: () -> Unit
    ) {
        val configured = isConfigured()
        _supabaseConfigured.value = configured
        onSnapshotCallback = onSnapshot
        onStatusChangeCallback = onStatusChanged

        if (!configured) {
            _supabaseLive.value = false
            _supabaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
            _lastSupabaseError.value = "Add SUPABASE_ANON_KEY in Secrets to enable Supabase sync."
            notifyStatus()
            return
        }

        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        val sameSession = !isStopped &&
            activeSessionUid == uid &&
            activeSessionRole == role &&
            activeSessionEmail == cleanEmail
        activeSessionUid = uid
        activeSessionEmail = cleanEmail
        activeSessionRole = role
        activeCanViewPriceList = canViewPriceList
        isStopped = false

        if (sameSession && pollJob?.isActive == true) {
            return
        }

        _supabaseStatus.value = CloudSyncStatus.CONNECTING
        _lastSupabaseError.value = null
        notifyStatus()

        lastOrdersPullIso = null

        pollJob?.cancel()
        pollJob = scope.launch {
            connectWebSocket()
            // Immediate initial full pull
            pullAllTablesSafe(fullPull = true)
            while (isActive && !isStopped) {
                delay(FALLBACK_POLL_INTERVAL_MS)
                if (isStopped) break
                pullAllTablesSafe(fullPull = false)
            }
        }
    }

    fun stopRealtimeSession() {
        isStopped = true
        pollJob?.cancel()
        pollJob = null
        wsHeartbeatJob?.cancel()
        wsHeartbeatJob = null
        wsReconnectJob?.cancel()
        wsReconnectJob = null
        runCatching { activeWebSocket?.close(1000, "Session ended") }
        activeWebSocket = null
        activeSessionUid = null
        activeSessionEmail = null
        activeSessionRole = null
        lastOrdersPullIso = null
        _supabaseLive.value = false
        _supabaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
        notifyStatus()
    }

    fun triggerImmediatePull(fullPull: Boolean = false) {
        if (isStopped || !isConfigured()) return
        val now = System.currentTimeMillis()
        if (!fullPull && now - lastPullMillis < 2_000L) return
        scope.launch {
            pullAllTablesSafe(fullPull = fullPull)
        }
    }

    private fun connectWebSocket() {
        if (isStopped || !isConfigured()) return
        val key = readAnonKey()
        if (key.isBlank()) return

        runCatching { activeWebSocket?.close(1000, "Reconnecting") }
        activeWebSocket = null
        wsHeartbeatJob?.cancel()

        val wsUrl = "wss://$SUPABASE_HOST/realtime/v1/websocket?apikey=${encodeParam(key)}&vsn=1.0.0"
        val request = Request.Builder().url(wsUrl).build()

        try {
            activeWebSocket = httpClient.newWebSocket(request, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    if (isStopped) {
                        webSocket.close(1000, "Stopped")
                        return
                    }
                    val joinMsg = JSONObject().apply {
                        put("topic", "realtime:public")
                        put("event", "phx_join")
                        put(
                            "payload",
                            JSONObject().apply {
                                put(
                                    "config",
                                    JSONObject().apply {
                                        put(
                                            "postgres_changes",
                                            JSONArray().apply {
                                                listOf(
                                                    "orders",
                                                    "parties",
                                                    "products",
                                                    "payments",
                                                    "staff",
                                                    "price_list_items",
                                                    "item_group_photos",
                                                    "stock_movements",
                                                    "chat_messages"
                                                ).forEach { table ->
                                                    put(
                                                        JSONObject().apply {
                                                            put("event", "*")
                                                            put("schema", "public")
                                                            put("table", table)
                                                        }
                                                    )
                                                }
                                            }
                                        )
                                    }
                                )
                            }
                        )
                        put("ref", wsRefCounter.getAndIncrement().toString())
                    }
                    webSocket.send(joinMsg.toString())
                    startHeartbeat(webSocket)
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (isStopped) return
                    try {
                        val obj = JSONObject(text)
                        val event = obj.optString("event", "")
                        if (event == "postgres_changes") {
                            triggerImmediatePull(fullPull = false)
                        } else if (event == "phx_reply") {
                            val status = obj.optJSONObject("payload")?.optString("status", "")
                            if (status == "ok") {
                                markSuccess()
                            }
                        }
                    } catch (_: Exception) {
                        // Ignore malformed heartbeat/frame
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    if (isStopped) return
                    Log.d(TAG, "Realtime WebSocket disconnected: ${t.message}")
                    scheduleReconnect()
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (isStopped) return
                    scheduleReconnect()
                }
            })
        } catch (ex: Exception) {
            Log.d(TAG, "Supabase WebSocket init failed: ${ex.message}")
            scheduleReconnect()
        } catch (err: LinkageError) {
            Log.w(TAG, "Supabase WebSocket linkage error: ${err.message}")
        }
    }

    private fun startHeartbeat(webSocket: WebSocket) {
        wsHeartbeatJob?.cancel()
        wsHeartbeatJob = scope.launch {
            while (isActive && !isStopped && activeWebSocket === webSocket) {
                delay(WS_HEARTBEAT_INTERVAL_MS)
                if (isStopped || activeWebSocket !== webSocket) break
                val hb = JSONObject().apply {
                    put("topic", "phoenix")
                    put("event", "heartbeat")
                    put("payload", JSONObject())
                    put("ref", wsRefCounter.getAndIncrement().toString())
                }
                if (!webSocket.send(hb.toString())) break
            }
        }
    }

    private fun scheduleReconnect() {
        wsHeartbeatJob?.cancel()
        if (isStopped || wsReconnectJob?.isActive == true) return
        wsReconnectJob = scope.launch {
            delay(WS_RECONNECT_DELAY_MS)
            if (!isStopped) {
                connectWebSocket()
            }
        }
    }

    private suspend fun pullAllTablesSafe(fullPull: Boolean) {
        if (!isConfigured()) return
        val uid = activeSessionUid ?: return
        val role = activeSessionRole ?: return
        val email = activeSessionEmail.orEmpty()
        lastPullMillis = System.currentTimeMillis()

        try {
            val isAdmin = role == StaffRole.ADMIN
            val isDeliveryBoy = role == StaffRole.DELIVERY_BOY

            val ordersQuery = when {
                isDeliveryBoy -> {
                    if (email.isBlank()) return
                    "select=*&delivery_boy_id=eq.${encodeParam(email)}&order=updated_at.desc&limit=300"
                }
                isAdmin -> {
                    val since = if (!fullPull) lastOrdersPullIso else null
                    if (!since.isNullOrBlank()) {
                        "select=*&updated_at=gt.${encodeParam(since)}&order=updated_at.desc&limit=500"
                    } else {
                        "select=*&order=updated_at.desc&limit=1000"
                    }
                }
                else -> "select=*&created_by_uid=eq.${encodeParam(uid)}&order=updated_at.desc&limit=500"
            }

            val ordersRes = fetchTableRows("orders", ordersQuery)
            if (ordersRes.isFailure) {
                val errMsg = ordersRes.exceptionOrNull()?.message ?: "Supabase pull failed"
                markError(errMsg)
                return
            }
            val orderRows = ordersRes.getOrDefault(emptyList())
            val orders = orderRows.mapNotNull { CloudJsonCodec.jsonToOrder(it) }
            if (orders.isNotEmpty() || fullPull) {
                val newestMs = orders.maxOfOrNull {
                    maxOf(it.updatedAt?.toDate()?.time ?: 0L, it.createdAt?.toDate()?.time ?: 0L)
                } ?: 0L
                if (newestMs > 0L) {
                    // 2-hour overlap prevents missing orders across device clock skew.
                    val overlapMs = (minOf(newestMs, System.currentTimeMillis()) - 7_200_000L).coerceAtLeast(0L)
                    lastOrdersPullIso = millisToIsoUtc(overlapMs)
                }
            }

            if (isDeliveryBoy) {
                if (orders.isNotEmpty()) {
                    onSnapshotCallback?.invoke(FullDatabaseSnapshot(orders = orders))
                }
                markSuccess()
                return
            }

            val parties = fetchTableRows("parties", "select=*&limit=2000")
                .getOrDefault(emptyList())
                .mapNotNull { CloudJsonCodec.jsonToParty(it) }

            val products = fetchTableRows("products", "select=*&limit=3000")
                .getOrDefault(emptyList())
                .mapNotNull { CloudJsonCodec.jsonToProduct(it) }

            val priceList = if (isAdmin || activeCanViewPriceList) {
                fetchTableRows("price_list_items", "select=*&limit=2000")
                    .getOrDefault(emptyList())
                    .mapNotNull { CloudJsonCodec.jsonToPriceListItem(it) }
            } else {
                emptyList()
            }

            val groupPhotos = fetchTableRows("item_group_photos", "select=*&limit=500")
                .getOrDefault(emptyList())
                .mapNotNull { CloudJsonCodec.jsonToGroupPhoto(it) }

            val stockMovements = fetchTableRows("stock_movements", "select=*&order=created_at_millis.desc&limit=300")
                .getOrDefault(emptyList())
                .mapNotNull { CloudJsonCodec.jsonToStockMovement(it) }

            val paymentsQuery = if (isAdmin) {
                "select=*&order=payment_date_millis.desc&limit=1000"
            } else {
                "select=*&created_by_uid=eq.${encodeParam(uid)}&order=payment_date_millis.desc&limit=500"
            }
            val payments = fetchTableRows("payments", paymentsQuery)
                .getOrDefault(emptyList())
                .mapNotNull { CloudJsonCodec.jsonToPayment(it) }

            val staff = fetchTableRows("staff", "select=*&limit=200")
                .getOrDefault(emptyList())
                .mapNotNull { CloudJsonCodec.jsonToStaff(it) }

            val chat = fetchTableRows("chat_messages", "select=*&order=created_at_millis.desc&limit=200")
                .getOrDefault(emptyList())
                .mapNotNull { CloudJsonCodec.jsonToChatMessage(it) }

            val snap = FullDatabaseSnapshot(
                parties = parties,
                products = products,
                priceListItems = priceList,
                itemGroupPhotos = groupPhotos,
                stockMovements = stockMovements,
                orders = orders,
                payments = payments,
                staff = staff,
                chatMessages = chat
            )
            if (snap.totalRecordCount() > 0) {
                onSnapshotCallback?.invoke(snap)
            }
            markSuccess()
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            markError(ex.message ?: "Supabase connection failed.")
        }
    }

    private suspend fun fetchTableRows(table: String, query: String): Result<List<JSONObject>> =
        withContext(Dispatchers.IO) {
            val key = readAnonKey()
            if (!isConfigured() || key.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Supabase key not configured."))
            }
            val url = "$SUPABASE_URL/rest/v1/$table?$query"
            val req = buildRestRequest(url, key).get().build()
            try {
                httpClient.newCall(req).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val hint = when (resp.code) {
                            401, 403 -> "Supabase auth/RLS denied on $table (${resp.code})."
                            404 -> "Supabase table '$table' missing (run supabase_schema.sql)."
                            else -> "Supabase error ${resp.code} on $table."
                        }
                        return@withContext Result.failure(IllegalStateException(hint))
                    }
                    val arr = if (bodyStr.isBlank()) JSONArray() else JSONArray(bodyStr)
                    val rows = ArrayList<JSONObject>(arr.length())
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let(rows::add)
                    }
                    Result.success(rows)
                }
            } catch (ex: Exception) {
                Result.failure(ex)
            }
        }

    private suspend fun upsertRows(
        table: String,
        rows: List<JSONObject>,
        conflictColumn: String = "id"
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (rows.isEmpty()) return@withContext Result.success(Unit)
        val key = readAnonKey()
        if (!isConfigured() || key.isBlank()) {
            return@withContext Result.success(Unit)
        }
        try {
            val chunks = rows.chunked(50)
            for (chunk in chunks) {
                val arr = JSONArray()
                chunk.forEach { arr.put(it) }
                val url = "$SUPABASE_URL/rest/v1/$table?on_conflict=${encodeParam(conflictColumn)}"
                val req = buildRestRequest(url, key)
                    .header("Prefer", "resolution=merge-duplicates,return=minimal")
                    .post(arr.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        val hint = when (resp.code) {
                            401, 403 -> "Supabase write denied on $table (${resp.code}). Check RLS policies."
                            404 -> "Supabase table '$table' missing (run supabase_schema.sql)."
                            else -> "Supabase write error ${resp.code} on $table."
                        }
                        markError(hint)
                        return@withContext Result.failure(IllegalStateException(hint))
                    }
                }
            }
            markSuccess()
            Result.success(Unit)
        } catch (ex: Exception) {
            markError(ex.message ?: "Supabase write failed.")
            Result.failure(ex)
        }
    }

    suspend fun deleteRow(table: String, id: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanId = id.trim()
        if (cleanId.isBlank()) return@withContext Result.success(Unit)
        val key = readAnonKey()
        if (!isConfigured() || key.isBlank()) {
            return@withContext Result.success(Unit)
        }
        val pkCol = if (table == "staff") "email" else "id"
        val normalized = if (table == "staff") cleanId.lowercase(Locale.ROOT) else cleanId
        val url = "$SUPABASE_URL/rest/v1/$table?$pkCol=eq.${encodeParam(normalized)}"
        val req = buildRestRequest(url, key)
            .header("Prefer", "return=minimal")
            .delete()
            .build()
        try {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 404) {
                    val hint = "Supabase delete error ${resp.code} on $table."
                    markError(hint)
                    return@withContext Result.failure(IllegalStateException(hint))
                }
            }
            markSuccess()
            Result.success(Unit)
        } catch (ex: Exception) {
            markError(ex.message ?: "Supabase delete failed.")
            Result.failure(ex)
        }
    }

    // --- TYPED UPSERT HELPERS ---

    suspend fun upsertParties(items: List<Party>): Result<Unit> =
        upsertRows("parties", items.filter { it.id.isNotBlank() }.map { CloudJsonCodec.partyToJson(it) })

    suspend fun upsertProducts(items: List<Product>): Result<Unit> =
        upsertRows("products", items.filter { it.id.isNotBlank() }.map { CloudJsonCodec.productToJson(it) })

    suspend fun upsertPriceListItems(items: List<PriceListItem>): Result<Unit> =
        upsertRows("price_list_items", items.filter { it.id.isNotBlank() }.map { CloudJsonCodec.priceListItemToJson(it) })

    suspend fun upsertItemGroupPhoto(photo: ItemGroupPhoto): Result<Unit> =
        upsertRows("item_group_photos", listOf(CloudJsonCodec.groupPhotoToJson(photo)))

    suspend fun upsertStockMovement(movement: StockMovement): Result<Unit> =
        upsertRows("stock_movements", listOf(CloudJsonCodec.stockMovementToJson(movement)))

    suspend fun upsertOrders(items: List<Order>): Result<Unit> =
        upsertRows("orders", items.filter { it.id.isNotBlank() }.map { CloudJsonCodec.orderToJson(it) })

    suspend fun upsertPayments(items: List<Payment>): Result<Unit> =
        upsertRows("payments", items.filter { it.id.isNotBlank() }.map { CloudJsonCodec.paymentToJson(it) })

    suspend fun upsertStaff(member: StaffMember): Result<Unit> =
        upsertRows("staff", listOf(CloudJsonCodec.staffToJson(member)), conflictColumn = "email")

    suspend fun upsertChatMessages(messages: List<ChatMessage>): Result<Unit> =
        upsertRows("chat_messages", messages.filter { it.id.isNotBlank() }.map { CloudJsonCodec.chatMessageToJson(it) })
}
