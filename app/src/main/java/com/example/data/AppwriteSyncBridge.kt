package com.example.data

import android.content.Context
import android.util.Log
import io.appwrite.Client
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
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Real-time Appwrite Databases REST + WebSocket mirror for BD Enterprises Indore.
 *
 * Uses the user's configured Appwrite Cloud project (public non-secret client config):
 * - Endpoint: `https://sgp.cloud.appwrite.io/v1`
 * - Project ID: `6b2b677f000210a2cde1`
 * - Database ID: `bd_ent_db` (see `appwrite_setup.md` for collection setup)
 *
 * Security:
 * - Zero server API keys are stored or sent from the Android client.
 * - Strictly uses HTTPS/WSS against the fixed `sgp.cloud.appwrite.io` host.
 * - URL-encodes every query/path parameter and sanitizes document IDs for Appwrite limits.
 */
object AppwriteSyncBridge {

    private const val TAG = "AppwriteSyncBridge"
    const val APPWRITE_ENDPOINT = "https://sgp.cloud.appwrite.io/v1"
    private const val APPWRITE_HOST = "sgp.cloud.appwrite.io"
    const val APPWRITE_PROJECT_ID = "6b2b677f000210a2cde1"
    const val APPWRITE_PROJECT_NAME = "BD ENT"
    const val APPWRITE_DATABASE_ID = "bd_ent_db"

    @Volatile
    private var appwriteClient: Client? = null

    fun getClient(context: Context): Client {
        val existing = appwriteClient
        if (existing != null) return existing
        return synchronized(this) {
            appwriteClient ?: Client(context.applicationContext)
                .setEndpoint(APPWRITE_ENDPOINT)
                .setProject(APPWRITE_PROJECT_ID)
                .also { appwriteClient = it }
        }
    }

    /**
     * Calls the official Appwrite SDK `client.ping()` to verify live server connectivity.
     */
    suspend fun ping(context: Context): Result<String> = withContext(Dispatchers.IO) {
        try {
            val response = getClient(context).ping()
            markSuccess()
            Result.success(response.ifBlank { "Pong! Connected to $APPWRITE_PROJECT_NAME." })
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            val msg = ex.message?.take(160) ?: "Appwrite ping failed."
            markError(msg)
            Result.failure(ex)
        } catch (err: LinkageError) {
            val msg = err.message?.take(160) ?: "Appwrite SDK error."
            markError(msg)
            Result.failure(IllegalStateException(msg, err))
        }
    }

    private const val FALLBACK_POLL_INTERVAL_MS = 25_000L
    private const val WS_RECONNECT_DELAY_MS = 6_000L
    private const val MAX_DOC_ID_LEN = 36
    private const val MAX_PAYLOAD_CHARS = 950_000
    private const val PAGE_LIMIT = 100

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private val VALID_DOC_ID_REGEX = Regex("^[a-zA-Z0-9][a-zA-Z0-9._-]{0,35}$")

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _appwriteLive = MutableStateFlow(false)
    val appwriteLive: StateFlow<Boolean> = _appwriteLive.asStateFlow()

    private val _appwriteStatus = MutableStateFlow(CloudSyncStatus.CONNECTING)
    val appwriteStatus: StateFlow<CloudSyncStatus> = _appwriteStatus.asStateFlow()

    private val _lastAppwriteSyncMillis = MutableStateFlow(0L)
    val lastAppwriteSyncMillis: StateFlow<Long> = _lastAppwriteSyncMillis.asStateFlow()

    private val _lastAppwriteError = MutableStateFlow<String?>(null)
    val lastAppwriteError: StateFlow<String?> = _lastAppwriteError.asStateFlow()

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
    private var lastPullMillis: Long = 0L

    @Volatile
    private var isStopped: Boolean = true

    @Volatile
    private var activeWebSocket: WebSocket? = null

    private var pollJob: Job? = null
    private var wsReconnectJob: Job? = null

    private fun notifyStatus() {
        runCatching { onStatusChangeCallback?.invoke() }
    }

    private fun markSuccess() {
        _appwriteLive.value = true
        _appwriteStatus.value = CloudSyncStatus.LIVE_SYNCED
        _lastAppwriteSyncMillis.value = System.currentTimeMillis()
        _lastAppwriteError.value = null
        notifyStatus()
    }

    private fun markError(message: String) {
        _appwriteLive.value = false
        _appwriteStatus.value = CloudSyncStatus.OFFLINE_CACHE
        _lastAppwriteError.value = message.take(160)
        notifyStatus()
    }

    private fun encodeParam(raw: String): String =
        URLEncoder.encode(raw, "UTF-8")

    private fun nowIsoUtc(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date())
    }

    private fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Converts any entity ID (including staff emails containing `@` or long keys)
     * into a deterministic Appwrite-safe `$id` (`^[a-zA-Z0-9][a-zA-Z0-9._-]{0,35}$`).
     */
    internal fun toSafeDocId(collection: String, rawId: String): String {
        val clean = rawId.trim().let {
            if (collection == "staff") it.lowercase(Locale.ROOT) else it
        }
        if (VALID_DOC_ID_REGEX.matches(clean)) return clean
        val prefix = when (collection) {
            "staff" -> "stf_"
            "orders" -> "ord_"
            "parties" -> "pty_"
            "products" -> "prd_"
            "payments" -> "pay_"
            "item_group_photos" -> "grp_"
            "price_list_items" -> "pli_"
            "stock_movements" -> "stk_"
            "chat_messages" -> "cht_"
            else -> "doc_"
        }
        return (prefix + sha256Hex(clean)).take(MAX_DOC_ID_LEN)
    }

    private fun buildRequest(url: String): Request.Builder =
        Request.Builder()
            .url(url)
            .header("X-Appwrite-Project", APPWRITE_PROJECT_ID)
            .header("Accept", "application/json")

    fun startRealtimeSession(
        uid: String,
        email: String,
        role: StaffRole,
        canViewPriceList: Boolean,
        onSnapshot: (FullDatabaseSnapshot) -> Unit,
        onStatusChanged: () -> Unit
    ) {
        onSnapshotCallback = onSnapshot
        onStatusChangeCallback = onStatusChanged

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

        if (sameSession && pollJob?.isActive == true) return

        _appwriteStatus.value = CloudSyncStatus.CONNECTING
        _lastAppwriteError.value = null
        notifyStatus()

        pollJob?.cancel()
        pollJob = scope.launch {
            connectWebSocket()
            pullAllCollectionsSafe()
            while (isActive && !isStopped) {
                delay(FALLBACK_POLL_INTERVAL_MS)
                if (isStopped) break
                pullAllCollectionsSafe()
            }
        }
    }

    fun stopRealtimeSession() {
        isStopped = true
        pollJob?.cancel()
        pollJob = null
        wsReconnectJob?.cancel()
        wsReconnectJob = null
        runCatching { activeWebSocket?.close(1000, "Session ended") }
        activeWebSocket = null
        activeSessionUid = null
        activeSessionEmail = null
        activeSessionRole = null
        _appwriteLive.value = false
        _appwriteStatus.value = CloudSyncStatus.OFFLINE_CACHE
        notifyStatus()
    }

    fun triggerImmediatePull() {
        if (isStopped) return
        val now = System.currentTimeMillis()
        if (now - lastPullMillis < 2_000L) return
        scope.launch { pullAllCollectionsSafe() }
    }

    private fun connectWebSocket() {
        if (isStopped) return
        runCatching { activeWebSocket?.close(1000, "Reconnecting") }
        activeWebSocket = null

        val channel = encodeParam("databases.$APPWRITE_DATABASE_ID.collections.*.documents")
        val wsUrl = "wss://$APPWRITE_HOST/v1/realtime?project=${encodeParam(APPWRITE_PROJECT_ID)}&channels[]=$channel"
        val req = Request.Builder().url(wsUrl).build()

        try {
            activeWebSocket = httpClient.newWebSocket(req, object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (isStopped) return
                    try {
                        val obj = JSONObject(text)
                        val type = obj.optString("type", "")
                        if (type == "connected") {
                            // Server accepted the realtime subscription; actual DB readiness is verified by REST pulls.
                            Log.d(TAG, "Appwrite Realtime socket connected")
                        } else if (type == "event") {
                            triggerImmediatePull()
                        }
                    } catch (_: Exception) {
                        // Ignore non-JSON frames
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    if (isStopped) return
                    Log.d(TAG, "Appwrite Realtime disconnected: ${t.message}")
                    scheduleReconnect()
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (isStopped) return
                    scheduleReconnect()
                }
            })
        } catch (ex: Exception) {
            Log.d(TAG, "Appwrite WebSocket init failed: ${ex.message}")
            scheduleReconnect()
        } catch (err: LinkageError) {
            Log.w(TAG, "Appwrite WebSocket linkage error: ${err.message}")
        }
    }

    private fun scheduleReconnect() {
        if (isStopped || wsReconnectJob?.isActive == true) return
        wsReconnectJob = scope.launch {
            delay(WS_RECONNECT_DELAY_MS)
            if (!isStopped) connectWebSocket()
        }
    }

    private fun queryLimit(limit: Int): String =
        JSONObject().put("method", "limit").put("values", JSONArray().put(limit)).toString()

    private fun queryEqual(attribute: String, value: String): String =
        JSONObject()
            .put("method", "equal")
            .put("attribute", attribute)
            .put("values", JSONArray().put(value))
            .toString()

    private fun queryOrderDesc(attribute: String): String =
        JSONObject()
            .put("method", "orderDesc")
            .put("attribute", attribute)
            .toString()

    private suspend fun pullAllCollectionsSafe() {
        val uid = activeSessionUid ?: return
        val role = activeSessionRole ?: return
        val email = activeSessionEmail.orEmpty()
        lastPullMillis = System.currentTimeMillis()

        try {
            val isAdmin = role == StaffRole.ADMIN
            val isDeliveryBoy = role == StaffRole.DELIVERY_BOY

            val orderQueries = when {
                isDeliveryBoy -> {
                    if (email.isBlank()) return
                    listOf(
                        queryEqual("delivery_boy_id", email),
                        queryOrderDesc("\$updatedAt"),
                        queryLimit(PAGE_LIMIT)
                    )
                }
                isAdmin -> listOf(
                    queryOrderDesc("\$updatedAt"),
                    queryLimit(PAGE_LIMIT)
                )
                else -> listOf(
                    queryEqual("created_by_uid", uid),
                    queryOrderDesc("\$updatedAt"),
                    queryLimit(PAGE_LIMIT)
                )
            }

            val ordersRes = listDocuments("orders", orderQueries)
            if (ordersRes.isFailure) {
                markError(ordersRes.exceptionOrNull()?.message ?: "Appwrite pull failed.")
                return
            }
            val orders = ordersRes.getOrDefault(emptyList()).mapNotNull { doc ->
                extractPayloadJson(doc)?.let(CloudJsonCodec::jsonToOrder)
            }

            if (isDeliveryBoy) {
                if (orders.isNotEmpty()) {
                    onSnapshotCallback?.invoke(FullDatabaseSnapshot(orders = orders))
                }
                markSuccess()
                return
            }

            val parties = listDocuments("parties", listOf(queryLimit(PAGE_LIMIT)))
                .getOrDefault(emptyList())
                .mapNotNull { extractPayloadJson(it)?.let(CloudJsonCodec::jsonToParty) }

            val products = listDocuments("products", listOf(queryLimit(PAGE_LIMIT)))
                .getOrDefault(emptyList())
                .mapNotNull { extractPayloadJson(it)?.let(CloudJsonCodec::jsonToProduct) }

            val priceList = if (isAdmin || activeCanViewPriceList) {
                listDocuments("price_list_items", listOf(queryLimit(PAGE_LIMIT)))
                    .getOrDefault(emptyList())
                    .mapNotNull { extractPayloadJson(it)?.let(CloudJsonCodec::jsonToPriceListItem) }
            } else {
                emptyList()
            }

            val groupPhotos = listDocuments("item_group_photos", listOf(queryLimit(PAGE_LIMIT)))
                .getOrDefault(emptyList())
                .mapNotNull { extractPayloadJson(it)?.let(CloudJsonCodec::jsonToGroupPhoto) }

            val stockMovements = listDocuments("stock_movements", listOf(queryOrderDesc("\$updatedAt"), queryLimit(PAGE_LIMIT)))
                .getOrDefault(emptyList())
                .mapNotNull { extractPayloadJson(it)?.let(CloudJsonCodec::jsonToStockMovement) }

            val paymentQueries = if (isAdmin) {
                listOf(queryOrderDesc("\$updatedAt"), queryLimit(PAGE_LIMIT))
            } else {
                listOf(queryEqual("created_by_uid", uid), queryOrderDesc("\$updatedAt"), queryLimit(PAGE_LIMIT))
            }
            val payments = listDocuments("payments", paymentQueries)
                .getOrDefault(emptyList())
                .mapNotNull { extractPayloadJson(it)?.let(CloudJsonCodec::jsonToPayment) }

            val staff = listDocuments("staff", listOf(queryLimit(PAGE_LIMIT)))
                .getOrDefault(emptyList())
                .mapNotNull { extractPayloadJson(it)?.let(CloudJsonCodec::jsonToStaff) }

            val chat = listDocuments("chat_messages", listOf(queryOrderDesc("\$updatedAt"), queryLimit(PAGE_LIMIT)))
                .getOrDefault(emptyList())
                .mapNotNull { extractPayloadJson(it)?.let(CloudJsonCodec::jsonToChatMessage) }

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
            markError(ex.message ?: "Appwrite connection failed.")
        } catch (err: LinkageError) {
            markError(err.message ?: "Appwrite runtime error.")
        }
    }

    private fun extractPayloadJson(doc: JSONObject): JSONObject? {
        val raw = doc.optString("payload_json", "").trim()
        if (raw.isNotEmpty()) {
            return runCatching { JSONObject(raw) }.getOrNull()
        }
        // Fallback if a document was inserted directly using flat columns
        return doc
    }

    private suspend fun listDocuments(collection: String, queries: List<String>): Result<List<JSONObject>> =
        withContext(Dispatchers.IO) {
            val queryString = if (queries.isEmpty()) {
                ""
            } else {
                "?" + queries.joinToString("&") { "queries[]=${encodeParam(it)}" }
            }
            val url = "$APPWRITE_ENDPOINT/databases/$APPWRITE_DATABASE_ID/collections/$collection/documents$queryString"
            val req = buildRequest(url).get().build()
            try {
                httpClient.newCall(req).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val hint = when (resp.code) {
                            401, 403 -> "Appwrite permission denied on '$collection' (${resp.code}). Check collection permissions."
                            404 -> "Appwrite database '$APPWRITE_DATABASE_ID' or collection '$collection' missing (see appwrite_setup.md)."
                            else -> "Appwrite error ${resp.code} on '$collection'."
                        }
                        return@withContext Result.failure(IllegalStateException(hint))
                    }
                    val root = if (bodyStr.isBlank()) JSONObject() else JSONObject(bodyStr)
                    val arr = root.optJSONArray("documents") ?: JSONArray()
                    val docs = ArrayList<JSONObject>(arr.length())
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let(docs::add)
                    }
                    Result.success(docs)
                }
            } catch (ex: Exception) {
                Result.failure(ex)
            }
        }

    private suspend fun upsertDocument(
        collection: String,
        rawId: String,
        data: JSONObject
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val safeId = toSafeDocId(collection, rawId)
        val colUrl = "$APPWRITE_ENDPOINT/databases/$APPWRITE_DATABASE_ID/collections/$collection/documents"
        val createBody = JSONObject()
            .put("documentId", safeId)
            .put("data", data)
            .toString()
            .toRequestBody(JSON_MEDIA_TYPE)
        val createReq = buildRequest(colUrl).post(createBody).build()
        try {
            httpClient.newCall(createReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    markSuccess()
                    return@withContext Result.success(Unit)
                }
                if (resp.code != 409) {
                    val hint = when (resp.code) {
                        400 -> "Appwrite schema mismatch on '$collection' (400). Check attributes in appwrite_setup.md."
                        401, 403 -> "Appwrite write denied on '$collection' (${resp.code}). Check collection permissions."
                        404 -> "Appwrite '$APPWRITE_DATABASE_ID/$collection' missing (see appwrite_setup.md)."
                        else -> "Appwrite write error ${resp.code} on '$collection'."
                    }
                    markError(hint)
                    return@withContext Result.failure(IllegalStateException(hint))
                }
            }
            // Document already exists -> PATCH update
            val patchUrl = "$colUrl/${encodeParam(safeId)}"
            val patchBody = JSONObject()
                .put("data", data)
                .toString()
                .toRequestBody(JSON_MEDIA_TYPE)
            val patchReq = buildRequest(patchUrl).patch(patchBody).build()
            httpClient.newCall(patchReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val hint = "Appwrite update error ${resp.code} on '$collection'."
                    markError(hint)
                    return@withContext Result.failure(IllegalStateException(hint))
                }
            }
            markSuccess()
            Result.success(Unit)
        } catch (ex: Exception) {
            markError(ex.message ?: "Appwrite write failed.")
            Result.failure(ex)
        }
    }

    suspend fun deleteDocument(collection: String, rawId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val clean = rawId.trim()
        if (clean.isBlank()) return@withContext Result.success(Unit)
        val safeId = toSafeDocId(collection, clean)
        val url = "$APPWRITE_ENDPOINT/databases/$APPWRITE_DATABASE_ID/collections/$collection/documents/${encodeParam(safeId)}"
        val req = buildRequest(url).delete().build()
        try {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 404) {
                    val hint = "Appwrite delete error ${resp.code} on '$collection'."
                    markError(hint)
                    return@withContext Result.failure(IllegalStateException(hint))
                }
            }
            markSuccess()
            Result.success(Unit)
        } catch (ex: Exception) {
            markError(ex.message ?: "Appwrite delete failed.")
            Result.failure(ex)
        }
    }

    private fun safePayloadString(json: JSONObject): String =
        json.toString().take(MAX_PAYLOAD_CHARS)

    // --- TYPED UPSERT HELPERS ---

    suspend fun upsertOrders(items: List<Order>): Result<Unit> {
        var lastErr: Throwable? = null
        items.filter { it.id.isNotBlank() }.forEach { order ->
            val payload = CloudJsonCodec.orderToJson(order)
            val data = JSONObject().apply {
                put("order_number", order.orderNumber.trim().take(64))
                put("document_type", order.resolvedDocumentType().name)
                put("party_name", order.partyName.trim().take(128))
                put("order_location", order.orderLocation.trim().take(160))
                put("status", order.resolvedStatus().name)
                put("grand_total", order.grandTotal.coerceIn(0.0, 1_000_000_000.0))
                put("created_by_uid", order.createdByUid.trim().take(128))
                put("delivery_boy_id", order.deliveryBoyId.trim().lowercase(Locale.ROOT).take(128))
                put("updated_at", payload.optString("updated_at", nowIsoUtc()))
                put("payload_json", safePayloadString(payload))
            }
            val r = upsertDocument("orders", order.id, data)
            if (r.isFailure) lastErr = r.exceptionOrNull()
        }
        return if (lastErr == null) Result.success(Unit) else Result.failure(lastErr)
    }

    suspend fun upsertParties(items: List<Party>): Result<Unit> {
        var lastErr: Throwable? = null
        items.filter { it.id.isNotBlank() }.forEach { party ->
            val payload = CloudJsonCodec.partyToJson(party)
            val data = JSONObject().apply {
                put("name", party.name.trim().take(128))
                put("city", party.city.trim().take(80))
                put("updated_at", payload.optString("updated_at", nowIsoUtc()))
                put("payload_json", safePayloadString(payload))
            }
            val r = upsertDocument("parties", party.id, data)
            if (r.isFailure) lastErr = r.exceptionOrNull()
        }
        return if (lastErr == null) Result.success(Unit) else Result.failure(lastErr)
    }

    suspend fun upsertProducts(items: List<Product>): Result<Unit> {
        var lastErr: Throwable? = null
        items.filter { it.id.isNotBlank() }.forEach { product ->
            val payload = CloudJsonCodec.productToJson(product)
            val data = JSONObject().apply {
                put("name", product.name.trim().take(160))
                put("category", product.category.trim().take(120))
                put("stock_qty", product.stockQty)
                put("updated_at", payload.optString("updated_at", nowIsoUtc()))
                put("payload_json", safePayloadString(payload))
            }
            val r = upsertDocument("products", product.id, data)
            if (r.isFailure) lastErr = r.exceptionOrNull()
        }
        return if (lastErr == null) Result.success(Unit) else Result.failure(lastErr)
    }

    suspend fun upsertPriceListItems(items: List<PriceListItem>): Result<Unit> {
        var lastErr: Throwable? = null
        items.filter { it.id.isNotBlank() }.forEach { item ->
            val payload = CloudJsonCodec.priceListItemToJson(item)
            val data = JSONObject().apply {
                put("name", item.name.trim().take(160))
                put("category", item.category.trim().take(120))
                put("rate", item.rate)
                put("updated_at", payload.optString("updated_at", nowIsoUtc()))
                put("payload_json", safePayloadString(payload))
            }
            val r = upsertDocument("price_list_items", item.id, data)
            if (r.isFailure) lastErr = r.exceptionOrNull()
        }
        return if (lastErr == null) Result.success(Unit) else Result.failure(lastErr)
    }

    suspend fun upsertItemGroupPhoto(photo: ItemGroupPhoto): Result<Unit> {
        val payload = CloudJsonCodec.groupPhotoToJson(photo)
        val data = JSONObject().apply {
            put("group_name", photo.groupName.trim().take(160))
            put("updated_at", payload.optString("updated_at", nowIsoUtc()))
            put("payload_json", safePayloadString(payload))
        }
        return upsertDocument("item_group_photos", photo.effectiveKey(), data)
    }

    suspend fun upsertStockMovement(movement: StockMovement): Result<Unit> {
        val payload = CloudJsonCodec.stockMovementToJson(movement)
        val data = JSONObject().apply {
            put("product_id", movement.productId.trim().take(128))
            put("movement_type", movement.movementType.trim().take(40))
            put("updated_at", payload.optString("updated_at", nowIsoUtc()))
            put("payload_json", safePayloadString(payload))
        }
        return upsertDocument("stock_movements", movement.id, data)
    }

    suspend fun upsertPayments(items: List<Payment>): Result<Unit> {
        var lastErr: Throwable? = null
        items.filter { it.id.isNotBlank() }.forEach { pay ->
            val payload = CloudJsonCodec.paymentToJson(pay)
            val data = JSONObject().apply {
                put("party_name", pay.partyName.trim().take(128))
                put("order_id", pay.orderId.trim().take(128))
                put("amount", pay.amount)
                put("created_by_uid", pay.createdByUid.trim().take(128))
                put("updated_at", payload.optString("updated_at", nowIsoUtc()))
                put("payload_json", safePayloadString(payload))
            }
            val r = upsertDocument("payments", pay.id, data)
            if (r.isFailure) lastErr = r.exceptionOrNull()
        }
        return if (lastErr == null) Result.success(Unit) else Result.failure(lastErr)
    }

    suspend fun upsertStaff(member: StaffMember): Result<Unit> {
        val cleanEmail = member.email.trim().lowercase(Locale.ROOT)
        val payload = CloudJsonCodec.staffToJson(member)
        val data = JSONObject().apply {
            put("email", cleanEmail.take(128))
            put("name", member.name.trim().take(128))
            put("role", member.resolvedRole().name)
            put("active", member.active)
            put("updated_at", payload.optString("updated_at", nowIsoUtc()))
            put("payload_json", safePayloadString(payload))
        }
        return upsertDocument("staff", cleanEmail, data)
    }

    suspend fun upsertChatMessages(messages: List<ChatMessage>): Result<Unit> {
        var lastErr: Throwable? = null
        messages.filter { it.id.isNotBlank() }.forEach { msg ->
            val payload = CloudJsonCodec.chatMessageToJson(msg)
            val data = JSONObject().apply {
                put("sender_uid", msg.senderUid.trim().take(128))
                put("order_id", msg.orderId.trim().take(128))
                put("updated_at", payload.optString("updated_at", nowIsoUtc()))
                put("payload_json", safePayloadString(payload))
            }
            val r = upsertDocument("chat_messages", msg.id, data)
            if (r.isFailure) lastErr = r.exceptionOrNull()
        }
        return if (lastErr == null) Result.success(Unit) else Result.failure(lastErr)
    }
}
