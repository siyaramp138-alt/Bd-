package com.example.data

import android.util.Log
import com.example.viewmodel.BdEntUiState
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

enum class SupabaseConnectionState {
    NOT_CONFIGURED,
    CONNECTED_READY,
    CONNECTED_SCHEMA_MISSING,
    AUTH_ERROR,
    NETWORK_ERROR
}

data class SupabaseHealthResult(
    val state: SupabaseConnectionState,
    val host: String,
    val message: String
)

data class SupabaseSyncSummary(
    val partiesSynced: Int,
    val productsSynced: Int,
    val priceListSynced: Int,
    val ordersSynced: Int,
    val paymentsSynced: Int,
    val staffSynced: Int,
    val groupPhotosSynced: Int,
    val stockMovementsSynced: Int = 0,
    val chatMessagesSynced: Int = 0
) {
    val totalRecords: Int
        get() = partiesSynced + productsSynced + priceListSynced + ordersSynced +
            paymentsSynced + staffSynced + groupPhotosSynced + stockMovementsSynced + chatMessagesSynced
}

data class FullDatabaseSnapshot(
    val parties: List<Party> = emptyList(),
    val products: List<Product> = emptyList(),
    val priceListItems: List<PriceListItem> = emptyList(),
    val itemGroupPhotos: List<ItemGroupPhoto> = emptyList(),
    val stockMovements: List<StockMovement> = emptyList(),
    val orders: List<Order> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val staff: List<StaffMember> = emptyList(),
    val chatMessages: List<ChatMessage> = emptyList()
) {
    fun totalRecordCount(): Int =
        parties.size + products.size + priceListItems.size + itemGroupPhotos.size +
            stockMovements.size + orders.size + payments.size + staff.size + chatMessages.size
}

/**
 * Primary Supabase PostgREST HTTPS client for BD Enterprises Indore.
 *
 * Uses OkHttp with strictly validated HTTPS URLs, URL-parameterized query builders,
 * chunked batch upserts (`Prefer: resolution=merge-duplicates`), and paginated `Range` reads.
 * Credentials are read exclusively from [SupabaseConfig] (`BuildConfig`).
 *
 * Runs completely independent of Firebase Firestore so there are ZERO daily Firestore read/write limits.
 */
object SupabaseClient {
    private const val TAG = "SupabaseClient"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private const val UPSERT_CHUNK_SIZE = 200
    private const val FETCH_PAGE_SIZE = 1000

    private val mirrorScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(45, TimeUnit.SECONDS)
            .build()
    }

    private fun restUrl(table: String): HttpUrl.Builder? {
        val base = SupabaseConfig.parsedBaseUrl() ?: return null
        return base.newBuilder()
            .addPathSegment("rest")
            .addPathSegment("v1")
            .addPathSegment(table)
    }

    private fun Request.Builder.withSupabaseHeaders(prefer: String? = null): Request.Builder {
        val key = SupabaseConfig.anonKey
        header("apikey", key)
        if (SupabaseConfig.isJwtKey(key)) {
            header("Authorization", "Bearer $key")
        }
        header("Accept", "application/json")
        if (!prefer.isNullOrBlank()) {
            header("Prefer", prefer)
        }
        return this
    }

    private fun currentIsoUtc(): String = millisToIsoUtc(System.currentTimeMillis())

    private fun millisToIsoUtc(ms: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(ms))
    }

    private fun timestampToIsoUtc(ts: Timestamp?, fallbackMillis: Long = 0L): String {
        val ms = ts?.toDate()?.time?.takeIf { it > 0L }
            ?: fallbackMillis.takeIf { it > 0L }
            ?: System.currentTimeMillis()
        return millisToIsoUtc(ms)
    }

    private fun parseTimestampMillis(rawIso: String, fallbackMillis: Long): Long {
        val trimmed = rawIso.trim()
        if (trimmed.isNotEmpty()) {
            val cleaned = trimmed
                .replace(Regex("(\\.\\d{3})\\d+"), "$1")
                .replace("+00:00", "Z")
            val patterns = listOf(
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX"
            )
            for (pattern in patterns) {
                try {
                    val fmt = SimpleDateFormat(pattern, Locale.US)
                    fmt.timeZone = TimeZone.getTimeZone("UTC")
                    val parsed = fmt.parse(cleaned)
                    if (parsed != null && parsed.time > 0L) return parsed.time
                } catch (_: Exception) {
                    // Try next format
                }
            }
        }
        return if (fallbackMillis > 0L) fallbackMillis else 0L
    }

    private fun millisToTimestamp(ms: Long): Timestamp? =
        if (ms > 0L) Timestamp(Date(ms)) else null

    suspend fun testConnection(): SupabaseHealthResult = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext SupabaseHealthResult(
                state = SupabaseConnectionState.NOT_CONFIGURED,
                host = "",
                message = "Supabase is not connected yet. Add SUPABASE_URL & SUPABASE_ANON_KEY in AI Studio Secrets or tap Connect Supabase below."
            )
        }
        val host = SupabaseConfig.displayHost()
        val url = restUrl("bd_orders")
            ?.addQueryParameter("select", "id")
            ?.addQueryParameter("limit", "1")
            ?.build()
            ?: return@withContext SupabaseHealthResult(
                state = SupabaseConnectionState.NOT_CONFIGURED,
                host = "",
                message = "Invalid SUPABASE_URL. Must be a valid https:// project URL."
            )

        val request = Request.Builder()
            .url(url)
            .get()
            .withSupabaseHeaders()
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                when {
                    response.isSuccessful -> SupabaseHealthResult(
                        state = SupabaseConnectionState.CONNECTED_READY,
                        host = host,
                        message = "Connected to Supabase ($host). Dual real-time sync is active."
                    )
                    response.code == 401 || response.code == 403 -> SupabaseHealthResult(
                        state = SupabaseConnectionState.AUTH_ERROR,
                        host = host,
                        message = "Supabase rejected the API key or RLS policy (HTTP ${response.code}). Verify your Anon/Publishable key and run the SQL schema."
                    )
                    response.code == 404 || body.contains("PGRST205", ignoreCase = true) || body.contains("does not exist", ignoreCase = true) -> SupabaseHealthResult(
                        state = SupabaseConnectionState.CONNECTED_SCHEMA_MISSING,
                        host = host,
                        message = "Connected to $host, but BD Enterprises tables are not created yet. Copy & run the SQL schema in Supabase SQL Editor."
                    )
                    else -> SupabaseHealthResult(
                        state = SupabaseConnectionState.NETWORK_ERROR,
                        host = host,
                        message = "Supabase returned HTTP ${response.code}${body.take(90).takeIf { it.isNotBlank() }?.let { ": $it" }.orEmpty()}"
                    )
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: IOException) {
            Log.w(TAG, "Supabase connectivity test failed: ${ex.message}")
            SupabaseHealthResult(
                state = SupabaseConnectionState.NETWORK_ERROR,
                host = host,
                message = "Unable to reach Supabase ($host): ${ex.message ?: "Network error"}"
            )
        }
    }

    // --- FULL PRIMARY SNAPSHOT PULL & PUSH ---

    suspend fun fetchFullSnapshot(
        onProgress: (String) -> Unit = {}
    ): Result<FullDatabaseSnapshot> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.failure(
                IllegalStateException("Supabase is not configured.")
            )
        }
        try {
            onProgress("Loading parties from Supabase...")
            val parties = fetchAllRows("bd_parties").mapNotNull { jsonToParty(it) }

            onProgress("Loading items from Supabase...")
            val products = fetchAllRows("bd_products").mapNotNull { jsonToProduct(it) }

            onProgress("Loading price list from Supabase...")
            val priceListItems = fetchAllRows("bd_price_list_items").mapNotNull { jsonToPriceListItem(it) }

            onProgress("Loading orders from Supabase...")
            val orders = fetchAllRows("bd_orders").mapNotNull { jsonToOrder(it) }

            onProgress("Loading payments from Supabase...")
            val payments = fetchAllRows("bd_payments").mapNotNull { jsonToPayment(it) }

            onProgress("Loading team & settings from Supabase...")
            val staff = runCatching { fetchAllRows("bd_staff").mapNotNull { jsonToStaff(it) } }
                .getOrDefault(emptyList())
            val groupPhotos = runCatching { fetchAllRows("bd_item_group_photos").mapNotNull { jsonToGroupPhoto(it) } }
                .getOrDefault(emptyList())
            val stockMovements = runCatching {
                fetchOrderedRows("bd_stock_movements", orderBy = "created_at_millis.desc", limit = 250)
                    .mapNotNull { jsonToStockMovement(it) }
            }.getOrDefault(emptyList())
            val chatMessages = runCatching {
                fetchOrderedRows("bd_chat_messages", orderBy = "created_at_millis.desc", limit = 200)
                    .mapNotNull { jsonToChatMessage(it) }
            }.getOrDefault(emptyList())

            Result.success(
                FullDatabaseSnapshot(
                    parties = parties,
                    products = products,
                    priceListItems = priceListItems,
                    itemGroupPhotos = groupPhotos,
                    stockMovements = stockMovements,
                    orders = orders,
                    payments = payments,
                    staff = staff,
                    chatMessages = chatMessages
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Log.w(TAG, "Full Supabase snapshot fetch failed: ${ex.message}")
            Result.failure(ex)
        }
    }

    suspend fun fetchRecentOrdersAndChat(
        orderLimit: Int = 50,
        chatLimit: Int = 150
    ): Result<Pair<List<Order>, List<ChatMessage>>> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.failure(IllegalStateException("Supabase is not configured."))
        }
        try {
            val recentOrders = fetchOrderedRows(
                table = "bd_orders",
                orderBy = "updated_at.desc",
                limit = orderLimit
            ).mapNotNull { jsonToOrder(it) }
            val recentChat = runCatching {
                fetchOrderedRows(
                    table = "bd_chat_messages",
                    orderBy = "created_at_millis.desc",
                    limit = chatLimit
                ).mapNotNull { jsonToChatMessage(it) }
            }.getOrDefault(emptyList())
            Result.success(recentOrders to recentChat)
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Result.failure(ex)
        }
    }

    suspend fun fetchStaffByEmail(email: String): Result<StaffMember?> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.failure(IllegalStateException("Supabase is not configured."))
        }
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        if (cleanEmail.isEmpty()) return@withContext Result.success(null)
        try {
            val url = restUrl("bd_staff")
                ?.addQueryParameter("select", "*")
                ?.addQueryParameter("email", "eq.$cleanEmail")
                ?.addQueryParameter("limit", "1")
                ?.build()
                ?: return@withContext Result.failure(IllegalStateException("Invalid Supabase URL."))
            val request = Request.Builder()
                .url(url)
                .get()
                .withSupabaseHeaders()
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Supabase staff lookup failed (HTTP ${response.code})")
                }
                val arr = JSONArray(response.body?.string().orEmpty().ifBlank { "[]" })
                val staff = if (arr.length() > 0) arr.optJSONObject(0)?.let(::jsonToStaff) else null
                Result.success(staff)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Result.failure(ex)
        }
    }

    suspend fun pushFullSnapshot(
        state: BdEntUiState.Ready,
        chatMessages: List<ChatMessage> = emptyList(),
        onProgress: (String) -> Unit = {}
    ): Result<SupabaseSyncSummary> = withContext(Dispatchers.IO) {
        pushDatabaseSnapshot(
            snapshot = FullDatabaseSnapshot(
                parties = state.parties,
                products = state.products,
                priceListItems = state.priceListItems,
                itemGroupPhotos = state.itemGroupPhotos.values.filter { it.hasPhoto() },
                stockMovements = state.stockMovements,
                orders = state.orders,
                payments = state.payments,
                staff = state.staff,
                chatMessages = chatMessages
            ),
            onProgress = onProgress
        )
    }

    suspend fun pushDatabaseSnapshot(
        snapshot: FullDatabaseSnapshot,
        onProgress: (String) -> Unit = {}
    ): Result<SupabaseSyncSummary> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.failure(
                IllegalStateException("Supabase is not configured. Add SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets.")
            )
        }
        try {
            val validParties = snapshot.parties.filter { it.id.isNotBlank() }
            if (validParties.isNotEmpty()) {
                onProgress("Syncing ${validParties.size} parties...")
                upsertRows("bd_parties", validParties.map { partyToJson(it) }, "id")
            }

            val validProducts = snapshot.products.filter { it.id.isNotBlank() }
            if (validProducts.isNotEmpty()) {
                onProgress("Syncing ${validProducts.size} items...")
                upsertRows("bd_products", validProducts.map { productToJson(it) }, "id")
            }

            val validPriceList = snapshot.priceListItems.filter { it.id.isNotBlank() }
            if (validPriceList.isNotEmpty()) {
                onProgress("Syncing ${validPriceList.size} price list items...")
                upsertRows("bd_price_list_items", validPriceList.map { priceListItemToJson(it) }, "id")
            }

            val validOrders = snapshot.orders.filter { it.id.isNotBlank() }
            if (validOrders.isNotEmpty()) {
                onProgress("Syncing ${validOrders.size} orders...")
                upsertRows("bd_orders", validOrders.map { orderToJson(it) }, "id")
            }

            val validPayments = snapshot.payments.filter { it.id.isNotBlank() }
            if (validPayments.isNotEmpty()) {
                onProgress("Syncing ${validPayments.size} payments...")
                upsertRows("bd_payments", validPayments.map { paymentToJson(it) }, "id")
            }

            val validStaff = snapshot.staff.filter { it.email.isNotBlank() }
            if (validStaff.isNotEmpty()) {
                onProgress("Syncing ${validStaff.size} staff records...")
                upsertRows("bd_staff", validStaff.map { staffToJson(it) }, "email")
            }

            val groupPhotos = snapshot.itemGroupPhotos.filter { it.hasPhoto() }
            if (groupPhotos.isNotEmpty()) {
                onProgress("Syncing ${groupPhotos.size} group cover photos...")
                upsertRows("bd_item_group_photos", groupPhotos.map { groupPhotoToJson(it) }, "id")
            }

            val validMovements = snapshot.stockMovements.filter { it.id.isNotBlank() }
            if (validMovements.isNotEmpty()) {
                onProgress("Syncing ${validMovements.size} stock movements...")
                runCatching {
                    upsertRows("bd_stock_movements", validMovements.map { stockMovementToJson(it) }, "id")
                }
            }

            val validChat = snapshot.chatMessages.filter { it.id.isNotBlank() }
            if (validChat.isNotEmpty()) {
                onProgress("Syncing ${validChat.size} chat messages...")
                runCatching {
                    upsertRows("bd_chat_messages", validChat.map { chatMessageToJson(it) }, "id")
                }
            }

            Result.success(
                SupabaseSyncSummary(
                    partiesSynced = validParties.size,
                    productsSynced = validProducts.size,
                    priceListSynced = validPriceList.size,
                    ordersSynced = validOrders.size,
                    paymentsSynced = validPayments.size,
                    staffSynced = validStaff.size,
                    groupPhotosSynced = groupPhotos.size,
                    stockMovementsSynced = validMovements.size,
                    chatMessagesSynced = validChat.size
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Log.w(TAG, "Full push to Supabase failed: ${ex.message}")
            Result.failure(ex)
        }
    }

    suspend fun pullFullBackup(
        onProgress: (String) -> Unit = {}
    ): Result<BackupPayload> = fetchFullSnapshot(onProgress).map { snap ->
        BackupPayload(
            exportedAtMillis = System.currentTimeMillis(),
            parties = snap.parties,
            products = snap.products,
            orders = snap.orders,
            payments = snap.payments,
            priceListItems = snap.priceListItems
        )
    }

    // --- SYNCHRONOUS PRIMARY CRUD OPERATIONS ---

    suspend fun upsertParties(parties: List<Party>): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || parties.isEmpty()) return@withContext Result.success(Unit)
        runCatching {
            upsertRows("bd_parties", parties.filter { it.id.isNotBlank() }.map(::partyToJson), "id")
        }
    }

    suspend fun upsertProducts(products: List<Product>): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || products.isEmpty()) return@withContext Result.success(Unit)
        runCatching {
            upsertRows("bd_products", products.filter { it.id.isNotBlank() }.map(::productToJson), "id")
        }
    }

    suspend fun upsertPriceListItems(items: List<PriceListItem>): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || items.isEmpty()) return@withContext Result.success(Unit)
        runCatching {
            upsertRows("bd_price_list_items", items.filter { it.id.isNotBlank() }.map(::priceListItemToJson), "id")
        }
    }

    suspend fun upsertOrders(orders: List<Order>): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || orders.isEmpty()) return@withContext Result.success(Unit)
        runCatching {
            upsertRows("bd_orders", orders.filter { it.id.isNotBlank() }.map(::orderToJson), "id")
        }
    }

    suspend fun upsertPayments(payments: List<Payment>): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || payments.isEmpty()) return@withContext Result.success(Unit)
        runCatching {
            upsertRows("bd_payments", payments.filter { it.id.isNotBlank() }.map(::paymentToJson), "id")
        }
    }

    suspend fun upsertStaffMembers(members: List<StaffMember>): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || members.isEmpty()) return@withContext Result.success(Unit)
        runCatching {
            upsertRows("bd_staff", members.filter { it.email.isNotBlank() }.map(::staffToJson), "email")
        }
    }

    suspend fun upsertItemGroupPhotos(photos: List<ItemGroupPhoto>): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || photos.isEmpty()) return@withContext Result.success(Unit)
        runCatching {
            upsertRows("bd_item_group_photos", photos.filter { it.hasPhoto() }.map(::groupPhotoToJson), "id")
        }
    }

    suspend fun upsertStockMovements(movements: List<StockMovement>): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || movements.isEmpty()) return@withContext Result.success(Unit)
        runCatching {
            upsertRows("bd_stock_movements", movements.filter { it.id.isNotBlank() }.map(::stockMovementToJson), "id")
        }
    }

    suspend fun upsertChatMessages(messages: List<ChatMessage>): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || messages.isEmpty()) return@withContext Result.success(Unit)
        runCatching {
            upsertRows("bd_chat_messages", messages.filter { it.id.isNotBlank() }.map(::chatMessageToJson), "id")
        }
    }

    suspend fun deleteRow(table: String, idColumn: String, idValue: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanId = idValue.trim()
        if (!SupabaseConfig.isConfigured || cleanId.isBlank()) return@withContext Result.success(Unit)
        runCatching {
            val url = restUrl(table)
                ?.addQueryParameter(idColumn, "eq.$cleanId")
                ?.build()
                ?: throw IllegalStateException("Invalid Supabase URL.")
            val request = Request.Builder()
                .url(url)
                .delete()
                .withSupabaseHeaders(prefer = "return=minimal")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful && response.code != 404) {
                    val errText = response.body?.string().orEmpty().take(240)
                    throw IOException("Supabase delete failed on $table (HTTP ${response.code}): $errText")
                }
            }
        }
    }

    suspend fun fetchAllProductIds(): Result<List<String>> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) return@withContext Result.success(emptyList())
        runCatching {
            fetchAllRows("bd_products").mapNotNull { obj ->
                obj.optString("id", "").trim().takeIf { it.isNotBlank() }
            }
        }
    }

    suspend fun deleteRowsIn(table: String, idColumn: String, idValues: List<String>): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) return@withContext Result.success(Unit)
        val cleanIds = idValues.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return@withContext Result.success(Unit)
        var lastError: Throwable? = null
        for (chunk in cleanIds.chunked(80)) {
            val encodedIn = chunk.joinToString(",") { id ->
                "\"${id.replace("\\", "\\\\").replace("\"", "\\\"")}\""
            }
            val batchRes = runCatching {
                val url = restUrl(table)
                    ?.addQueryParameter(idColumn, "in.($encodedIn)")
                    ?.build()
                    ?: throw IllegalStateException("Invalid Supabase URL.")
                val request = Request.Builder()
                    .url(url)
                    .delete()
                    .withSupabaseHeaders(prefer = "return=minimal")
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful && response.code != 404) {
                        val errText = response.body?.string().orEmpty().take(240)
                        throw IOException("Supabase bulk delete failed on $table (HTTP ${response.code}): $errText")
                    }
                }
            }
            if (batchRes.isFailure) {
                for (id in chunk) {
                    val single = deleteRow(table, idColumn, id)
                    if (single.isFailure) lastError = single.exceptionOrNull()
                }
            }
        }
        if (lastError == null) Result.success(Unit) else Result.failure(lastError!!)
    }

    // --- NON-BLOCKING MIRROR HELPERS ---

    fun mirrorPartyAsync(party: Party) {
        if (!SupabaseConfig.isConfigured || party.id.isBlank()) return
        mirrorScope.launch {
            upsertParties(listOf(party)).onFailure { Log.w(TAG, "Mirror party skipped: ${it.message}") }
        }
    }

    fun mirrorProductAsync(product: Product) {
        if (!SupabaseConfig.isConfigured || product.id.isBlank()) return
        mirrorScope.launch {
            upsertProducts(listOf(product)).onFailure { Log.w(TAG, "Mirror product skipped: ${it.message}") }
        }
    }

    fun mirrorPriceListItemAsync(item: PriceListItem) {
        if (!SupabaseConfig.isConfigured || item.id.isBlank()) return
        mirrorScope.launch {
            upsertPriceListItems(listOf(item)).onFailure { Log.w(TAG, "Mirror price list skipped: ${it.message}") }
        }
    }

    fun mirrorOrderAsync(order: Order) {
        if (!SupabaseConfig.isConfigured || order.id.isBlank()) return
        mirrorScope.launch {
            upsertOrders(listOf(order)).onFailure { Log.w(TAG, "Mirror order skipped: ${it.message}") }
        }
    }

    fun mirrorPaymentAsync(payment: Payment) {
        if (!SupabaseConfig.isConfigured || payment.id.isBlank()) return
        mirrorScope.launch {
            upsertPayments(listOf(payment)).onFailure { Log.w(TAG, "Mirror payment skipped: ${it.message}") }
        }
    }

    fun mirrorDeleteAsync(table: String, idColumn: String, idValue: String) {
        if (!SupabaseConfig.isConfigured || idValue.isBlank()) return
        mirrorScope.launch {
            deleteRow(table, idColumn, idValue).onFailure {
                Log.w(TAG, "Mirror delete on $table skipped: ${it.message}")
            }
        }
    }

    // --- LOW-LEVEL POSTGREST HELPERS ---

    private fun upsertRows(table: String, rows: List<JSONObject>, conflictColumn: String) {
        if (rows.isEmpty()) return
        val url = restUrl(table)
            ?.addQueryParameter("on_conflict", conflictColumn)
            ?.build()
            ?: throw IllegalStateException("Invalid Supabase URL.")

        val nowIso = currentIsoUtc()
        rows.chunked(UPSERT_CHUNK_SIZE).forEach { chunk ->
            val arr = JSONArray()
            chunk.forEach { row ->
                if (!row.has("updated_at")) {
                    row.put("updated_at", nowIso)
                }
                arr.put(row)
            }
            val body = arr.toString().toRequestBody(JSON_MEDIA)
            val request = Request.Builder()
                .url(url)
                .post(body)
                .withSupabaseHeaders(prefer = "resolution=merge-duplicates,return=minimal")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errText = response.body?.string().orEmpty().take(240)
                    throw IOException("Supabase upsert failed on $table (HTTP ${response.code}): $errText")
                }
            }
        }
    }

    private fun fetchOrderedRows(table: String, orderBy: String, limit: Int): List<JSONObject> {
        val url = restUrl(table)
            ?.addQueryParameter("select", "*")
            ?.addQueryParameter("order", orderBy)
            ?.addQueryParameter("limit", limit.coerceIn(1, 1000).toString())
            ?.build()
            ?: throw IllegalStateException("Invalid Supabase URL.")
        val request = Request.Builder()
            .url(url)
            .get()
            .withSupabaseHeaders()
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errText = response.body?.string().orEmpty().take(240)
                throw IOException("Supabase read failed on $table (HTTP ${response.code}): $errText")
            }
            val raw = response.body?.string().orEmpty().ifBlank { "[]" }
            val arr = JSONArray(raw)
            return buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(it) }
                }
            }
        }
    }

    private fun fetchAllRows(table: String): List<JSONObject> {
        val result = mutableListOf<JSONObject>()
        var offset = 0
        while (true) {
            val url = restUrl(table)
                ?.addQueryParameter("select", "*")
                ?.build()
                ?: throw IllegalStateException("Invalid Supabase URL.")
            val request = Request.Builder()
                .url(url)
                .get()
                .header("Range-Unit", "items")
                .header("Range", "$offset-${offset + FETCH_PAGE_SIZE - 1}")
                .withSupabaseHeaders()
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (response.code == 416) {
                    return result
                }
                if (!response.isSuccessful) {
                    val errText = response.body?.string().orEmpty().take(240)
                    throw IOException("Supabase read failed on $table (HTTP ${response.code}): $errText")
                }
                val raw = response.body?.string().orEmpty().ifBlank { "[]" }
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { result.add(it) }
                }
                if (arr.length() < FETCH_PAGE_SIZE) {
                    return result
                }
                offset += FETCH_PAGE_SIZE
            }
        }
    }

    // --- DOMAIN JSON MAPPERS (SHARED BY SUPABASE + LOCAL ON-DEVICE CACHE) ---

    internal fun partyToJson(p: Party): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("created_by_uid", p.createdByUid)
        put("created_by_name", p.createdByName)
        put("name", p.name)
        put("mobile", p.mobile)
        put("gst_or_address", p.gstOrAddress)
        put("city", p.city)
        put("transport_name", p.transportName)
        put("party_type", p.partyType)
        put("opening_balance", p.openingBalance)
        val createdMs = p.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        put("created_at_millis", createdMs)
        put("updated_at", timestampToIsoUtc(p.updatedAt, createdMs))
    }

    internal fun jsonToParty(obj: JSONObject): Party? {
        val name = obj.optString("name", "").trim()
        if (name.isEmpty()) return null
        val createdMs = obj.optLong("created_at_millis", 0L)
        val updatedMs = parseTimestampMillis(obj.optString("updated_at", ""), createdMs)
        return Party(
            id = obj.optString("id", ""),
            createdByUid = obj.optString("created_by_uid", ""),
            createdByName = obj.optString("created_by_name", ""),
            name = name,
            mobile = obj.optString("mobile", ""),
            gstOrAddress = obj.optString("gst_or_address", ""),
            city = obj.optString("city", ""),
            transportName = obj.optString("transport_name", ""),
            partyType = obj.optString("party_type", PartyType.CUSTOMER.name),
            openingBalance = obj.optDouble("opening_balance", 0.0),
            createdAt = millisToTimestamp(if (createdMs > 0L) createdMs else updatedMs),
            updatedAt = millisToTimestamp(updatedMs)
        )
    }

    internal fun productToJson(p: Product): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("created_by_uid", p.createdByUid)
        put("name", p.name)
        put("sku", p.sku)
        put("unit", p.unit)
        put("category", p.category)
        put("sub_group", p.subGroup)
        put("location", p.location)
        put("purchase_rate", p.purchaseRate)
        put("selling_rate", p.sellingRate)
        put("gst_percent", p.gstPercent)
        put("stock_qty", p.stockQty)
        put("min_alert_level", p.minAlertLevel)
        put("description", p.description)
        put("photo_base64", p.photoBase64)
        val createdMs = p.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        put("created_at_millis", createdMs)
        put("updated_at", timestampToIsoUtc(p.updatedAt, createdMs))
    }

    internal fun jsonToProduct(obj: JSONObject): Product? {
        val name = obj.optString("name", "").trim()
        if (name.isEmpty()) return null
        val createdMs = obj.optLong("created_at_millis", 0L)
        val updatedMs = parseTimestampMillis(obj.optString("updated_at", ""), createdMs)
        return Product(
            id = obj.optString("id", ""),
            createdByUid = obj.optString("created_by_uid", ""),
            name = name,
            sku = obj.optString("sku", ""),
            unit = obj.optString("unit", "Pcs"),
            category = obj.optString("category", ""),
            subGroup = obj.optString("sub_group", ""),
            location = obj.optString("location", ""),
            purchaseRate = obj.optDouble("purchase_rate", 0.0),
            sellingRate = obj.optDouble("selling_rate", 0.0),
            gstPercent = obj.optDouble("gst_percent", 0.0),
            stockQty = obj.optDouble("stock_qty", 0.0),
            minAlertLevel = obj.optDouble("min_alert_level", 5.0),
            description = obj.optString("description", ""),
            photoBase64 = obj.optString("photo_base64", ""),
            createdAt = millisToTimestamp(if (createdMs > 0L) createdMs else updatedMs),
            updatedAt = millisToTimestamp(updatedMs)
        )
    }

    internal fun priceListItemToJson(item: PriceListItem): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("created_by_uid", item.createdByUid)
        put("name", item.name)
        put("name_key", item.effectiveNameKey())
        put("category", item.category)
        put("sub_group", item.subGroup)
        put("unit", item.unit)
        put("rate", item.rate)
        put("gst_percent", item.gstPercent)
        put("mrp", item.mrp)
        put("min_order_qty", item.minOrderQty)
        put("description", item.description)
        put("photo_base64", item.photoBase64)
        val createdMs = item.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        put("created_at_millis", createdMs)
        put("updated_at", timestampToIsoUtc(item.updatedAt, createdMs))
    }

    internal fun jsonToPriceListItem(obj: JSONObject): PriceListItem? {
        val name = obj.optString("name", "").trim()
        if (name.isEmpty()) return null
        val createdMs = obj.optLong("created_at_millis", 0L)
        val updatedMs = parseTimestampMillis(obj.optString("updated_at", ""), createdMs)
        return PriceListItem(
            id = obj.optString("id", ""),
            createdByUid = obj.optString("created_by_uid", ""),
            name = name,
            nameKey = obj.optString("name_key", normalizePriceListKey(name)),
            category = obj.optString("category", ""),
            subGroup = obj.optString("sub_group", ""),
            unit = obj.optString("unit", "Pcs"),
            rate = obj.optDouble("rate", 0.0),
            gstPercent = obj.optDouble("gst_percent", 0.0),
            mrp = obj.optDouble("mrp", 0.0),
            minOrderQty = obj.optString("min_order_qty", ""),
            description = obj.optString("description", ""),
            photoBase64 = obj.optString("photo_base64", ""),
            createdAt = millisToTimestamp(if (createdMs > 0L) createdMs else updatedMs),
            updatedAt = millisToTimestamp(updatedMs)
        )
    }

    internal fun orderToJson(o: Order): JSONObject = JSONObject().apply {
        put("id", o.id)
        put("created_by_uid", o.createdByUid)
        put("created_by_name", o.createdByName)
        put("order_number", o.orderNumber)
        put("document_type", o.documentType)
        put("party_id", o.partyId)
        put("party_name", o.partyName)
        put("party_mobile", o.partyMobile)
        put("party_gst_or_address", o.partyGstOrAddress)
        put("order_location", o.orderLocation)
        put("transport_name", o.transportName)
        put("order_date_millis", o.orderDateMillis)
        put("status", o.status)
        val itemsArr = JSONArray()
        val hasDeliveryMeta = o.hasDeliveryMetadata()
        val resolvedFirmId = o.resolvedFirmId()
        o.items.forEachIndexed { idx, li ->
            itemsArr.put(
                JSONObject().apply {
                    put("productId", li.productId)
                    put("productName", li.productName)
                    put("sku", li.sku)
                    put("description", li.description)
                    put("unit", li.unit)
                    put("quantity", li.quantity)
                    put("unitPrice", li.unitPrice)
                    put("discountPercent", li.discountPercent)
                    put("discountAmount", li.discountAmount)
                    put("gstPercent", li.gstPercent)
                    put("gstAmount", li.gstAmount)
                    put("lineTotal", li.lineTotal)
                    put("delivered", li.delivered)
                    put("deliveredQty", li.deliveredQty)
                    put("dispatched", li.dispatched)
                    put("notStock", li.notStock)
                    put("dispatchedAtMillis", li.dispatchedAtMillis)
                    put("returned", li.returned)
                    put("returnedQty", li.returnedQty)
                    put("returnReason", li.returnReason)
                    put("trashed", li.trashed)
                    put("trashedQty", li.trashedQty)
                    put("trashedAtMillis", li.trashedAtMillis)
                    put("cancelled", li.cancelled)
                    val itemFirm = if (idx == 0) resolvedFirmId else li.firmId.trim()
                    if (itemFirm.isNotBlank()) {
                        put("firmId", itemFirm)
                    }
                    if (idx == 0 && hasDeliveryMeta) {
                        put(
                            "_dm",
                            JSONObject().apply {
                                put("boyId", o.deliveryBoyId)
                                put("boyName", o.deliveryBoyName)
                                put("boyPhone", o.deliveryBoyPhone)
                                put("status", o.deliveryAssignmentStatus)
                                put("assignedAt", o.deliveryAssignedAtMillis)
                                put("notes", o.deliveryNotes)
                            }
                        )
                    }
                }
            )
        }
        put("items", itemsArr)
        put("subtotal", o.subtotal)
        put("tax_percent", o.taxPercent)
        put("tax_amount", o.taxAmount)
        put("gst_inclusive", o.gstInclusive)
        put("discount_amount", o.discountAmount)
        put("grand_total", o.grandTotal)
        put("advance_paid", o.advancePaid)
        put("notes", o.notes)
        put("photo_base64", o.primaryPhotoBase64())
        val photosArr = JSONArray()
        o.allPhotosBase64().forEach { photosArr.put(it) }
        put("photo_base64_list", photosArr)
        val createdMs = o.createdAt?.toDate()?.time ?: o.orderDateMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        put("created_at_millis", createdMs)
        put("updated_at", timestampToIsoUtc(o.updatedAt, createdMs))
    }

    internal fun jsonToOrder(obj: JSONObject): Order? {
        val orderNum = obj.optString("order_number", "").trim()
        if (orderNum.isEmpty()) return null
        val itemsArr = obj.optJSONArray("items") ?: JSONArray()
        var embeddedDeliveryMeta: JSONObject? = null
        var embeddedFirmId = ""
        val lineItems = buildList {
            for (i in 0 until itemsArr.length()) {
                val li = itemsArr.optJSONObject(i) ?: continue
                if (embeddedDeliveryMeta == null) {
                    embeddedDeliveryMeta = li.optJSONObject("_dm")
                }
                val liFirmId = li.optString("firmId", li.optString("firm_id", "")).trim()
                if (embeddedFirmId.isBlank() && liFirmId.isNotBlank()) {
                    embeddedFirmId = liFirmId
                }
                add(
                    OrderLineItem(
                        productId = li.optString("productId", ""),
                        productName = li.optString("productName", ""),
                        sku = li.optString("sku", ""),
                        description = li.optString("description", ""),
                        unit = li.optString("unit", "Pcs"),
                        quantity = li.optDouble("quantity", 1.0),
                        unitPrice = li.optDouble("unitPrice", 0.0),
                        discountPercent = li.optDouble("discountPercent", 0.0),
                        discountAmount = li.optDouble("discountAmount", 0.0),
                        gstPercent = li.optDouble("gstPercent", 0.0),
                        gstAmount = li.optDouble("gstAmount", 0.0),
                        lineTotal = li.optDouble("lineTotal", 0.0),
                        delivered = li.optBoolean("delivered", false),
                        deliveredQty = li.optDouble("deliveredQty", li.optDouble("delivered_qty", 0.0)),
                        dispatched = li.optBoolean("dispatched", false),
                        notStock = li.optBoolean("notStock", false),
                        dispatchedAtMillis = li.optLong("dispatchedAtMillis", li.optLong("dispatched_at_millis", 0L)),
                        returned = li.optBoolean("returned", false),
                        returnedQty = li.optDouble("returnedQty", li.optDouble("returned_qty", 0.0)),
                        returnReason = li.optString("returnReason", li.optString("return_reason", "")),
                        trashed = li.optBoolean("trashed", false),
                        trashedQty = li.optDouble("trashedQty", li.optDouble("trashed_qty", 0.0)),
                        trashedAtMillis = li.optLong("trashedAtMillis", li.optLong("trashed_at_millis", 0L)),
                        cancelled = li.optBoolean("cancelled", false),
                        firmId = liFirmId
                    )
                )
            }
        }
        val resolvedFirmId = obj.optString("firm_id", obj.optString("firmId", "")).trim()
            .ifBlank { embeddedFirmId }
        val dm = embeddedDeliveryMeta
        val deliveryBoyId = obj.optString("delivery_boy_id", obj.optString("deliveryBoyId", ""))
            .ifBlank { dm?.optString("boyId", "").orEmpty() }
        val deliveryBoyName = obj.optString("delivery_boy_name", obj.optString("deliveryBoyName", ""))
            .ifBlank { dm?.optString("boyName", "").orEmpty() }
        val deliveryBoyPhone = obj.optString("delivery_boy_phone", obj.optString("deliveryBoyPhone", ""))
            .ifBlank { dm?.optString("boyPhone", "").orEmpty() }
        val deliveryAssignmentStatus = obj.optString("delivery_assignment_status", obj.optString("deliveryAssignmentStatus", ""))
            .ifBlank { dm?.optString("status", "").orEmpty() }
        val deliveryAssignedAtMillis = obj.optLong("delivery_assigned_at_millis", obj.optLong("deliveryAssignedAtMillis", 0L))
            .takeIf { it > 0L } ?: (dm?.optLong("assignedAt", 0L) ?: 0L)
        val deliveryNotes = obj.optString("delivery_notes", obj.optString("deliveryNotes", ""))
            .ifBlank { dm?.optString("notes", "").orEmpty() }
        val photosArr = obj.optJSONArray("photo_base64_list") ?: JSONArray()
        val photoList = buildList {
            for (i in 0 until photosArr.length()) {
                val b64 = photosArr.optString(i, "")
                if (b64.isNotBlank()) add(b64)
            }
        }
        val orderDateMs = obj.optLong("order_date_millis", 0L)
        val createdMs = obj.optLong("created_at_millis", 0L).takeIf { it > 0L } ?: orderDateMs
        val updatedMs = parseTimestampMillis(obj.optString("updated_at", ""), createdMs)
        return Order(
            id = obj.optString("id", ""),
            createdByUid = obj.optString("created_by_uid", ""),
            createdByName = obj.optString("created_by_name", ""),
            orderNumber = orderNum,
            documentType = obj.optString("document_type", OrderDocumentType.ORDER.name),
            partyId = obj.optString("party_id", ""),
            partyName = obj.optString("party_name", ""),
            partyMobile = obj.optString("party_mobile", ""),
            partyGstOrAddress = obj.optString("party_gst_or_address", ""),
            orderLocation = obj.optString("order_location", ""),
            transportName = obj.optString("transport_name", ""),
            orderDateMillis = orderDateMs,
            status = obj.optString("status", OrderStatus.PENDING.name),
            items = lineItems,
            subtotal = obj.optDouble("subtotal", 0.0),
            taxPercent = obj.optDouble("tax_percent", 0.0),
            taxAmount = obj.optDouble("tax_amount", 0.0),
            gstInclusive = obj.optBoolean("gst_inclusive", false),
            discountAmount = obj.optDouble("discount_amount", 0.0),
            grandTotal = obj.optDouble("grand_total", 0.0),
            advancePaid = obj.optDouble("advance_paid", 0.0),
            notes = obj.optString("notes", ""),
            photoBase64 = obj.optString("photo_base64", ""),
            photoBase64List = photoList,
            deliveryBoyId = deliveryBoyId,
            deliveryBoyName = deliveryBoyName,
            deliveryBoyPhone = deliveryBoyPhone,
            deliveryAssignmentStatus = deliveryAssignmentStatus,
            deliveryAssignedAtMillis = deliveryAssignedAtMillis,
            deliveryNotes = deliveryNotes,
            firmId = resolvedFirmId,
            createdAt = millisToTimestamp(createdMs),
            updatedAt = millisToTimestamp(updatedMs)
        )
    }

    internal fun paymentToJson(p: Payment): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("created_by_uid", p.createdByUid)
        put("created_by_name", p.createdByName)
        put("party_id", p.partyId)
        put("party_name", p.partyName)
        put("order_id", p.orderId)
        put("order_number", p.orderNumber)
        put("amount", p.amount)
        put("payment_mode", p.paymentMode)
        put("payment_date_millis", p.paymentDateMillis)
        put("reference_note", p.referenceNote)
        val createdMs = p.createdAt?.toDate()?.time ?: p.paymentDateMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        put("created_at_millis", createdMs)
        put("updated_at", timestampToIsoUtc(p.updatedAt, createdMs))
    }

    internal fun jsonToPayment(obj: JSONObject): Payment? {
        val partyName = obj.optString("party_name", "").trim()
        val amount = obj.optDouble("amount", 0.0)
        if (partyName.isEmpty() || amount <= 0.0) return null
        val payDateMs = obj.optLong("payment_date_millis", 0L)
        val createdMs = obj.optLong("created_at_millis", 0L).takeIf { it > 0L } ?: payDateMs
        val updatedMs = parseTimestampMillis(obj.optString("updated_at", ""), createdMs)
        return Payment(
            id = obj.optString("id", ""),
            createdByUid = obj.optString("created_by_uid", ""),
            createdByName = obj.optString("created_by_name", ""),
            partyId = obj.optString("party_id", ""),
            partyName = partyName,
            orderId = obj.optString("order_id", ""),
            orderNumber = obj.optString("order_number", ""),
            amount = amount,
            paymentMode = obj.optString("payment_mode", PaymentMode.UPI.name),
            paymentDateMillis = payDateMs,
            referenceNote = obj.optString("reference_note", ""),
            createdAt = millisToTimestamp(createdMs),
            updatedAt = millisToTimestamp(updatedMs)
        )
    }

    internal fun staffToJson(s: StaffMember): JSONObject = JSONObject().apply {
        val normalizedEmail = s.email.trim().lowercase(Locale.ROOT)
        put("email", normalizedEmail)
        put("name", s.name)
        put("role", s.role)
        put("active", s.active)
        put(
            "permissions",
            JSONObject().apply {
                put("canCreateOrder", s.canCreateOrder)
                put("canCreateEstimate", s.canCreateEstimate)
                put("canCreatePurchaseOrder", s.canCreatePurchaseOrder)
                put("canDeliverOrder", s.canDeliverOrder)
                put("canCreateItem", s.canCreateItem)
                put("canViewPriceList", s.canViewPriceList)
                put("canDelete", s.canDelete)
                put("canAccessLocalIndore", s.canAccessLocalIndore)
                put("canAccessOutOfIndore", s.canAccessOutOfIndore)
                put("canAccessShopOrder", s.canAccessShopOrder)
                put("canAccessCounterOutside", s.canAccessCounterOutside)
                if (s.lastLocationLabel.isNotBlank()) {
                    put("lastLocationLabel", s.lastLocationLabel.take(200))
                }
                if (s.lastLocationAtMillis > 0L) {
                    put("lastLocationAtMillis", s.lastLocationAtMillis)
                }
            }
        )
        put("added_by_email", s.addedByEmail)
        val createdMs = s.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        put("created_at_millis", createdMs)
        put("updated_at", timestampToIsoUtc(s.updatedAt, createdMs))
    }

    internal fun jsonToStaff(obj: JSONObject): StaffMember? {
        val email = obj.optString("email", "").trim().lowercase(Locale.ROOT)
        if (email.isEmpty()) return null
        val roleRaw = obj.optString("role", StaffRole.EMPLOYEE.name)
        val defaultAdmin = StaffRole.fromRaw(roleRaw) == StaffRole.ADMIN
        val perms = obj.optJSONObject("permissions") ?: JSONObject()
        val createdMs = obj.optLong("created_at_millis", 0L)
        val updatedMs = parseTimestampMillis(obj.optString("updated_at", ""), createdMs)
        return StaffMember(
            id = email,
            email = email,
            name = obj.optString("name", email.substringBefore("@")),
            role = roleRaw,
            active = obj.optBoolean("active", true),
            canCreateOrder = perms.optBoolean("canCreateOrder", defaultAdmin),
            canCreateEstimate = perms.optBoolean("canCreateEstimate", defaultAdmin),
            canCreatePurchaseOrder = perms.optBoolean("canCreatePurchaseOrder", defaultAdmin),
            canDeliverOrder = perms.optBoolean("canDeliverOrder", defaultAdmin),
            canCreateItem = perms.optBoolean("canCreateItem", defaultAdmin),
            canViewPriceList = perms.optBoolean("canViewPriceList", defaultAdmin),
            canDelete = perms.optBoolean("canDelete", defaultAdmin),
            canAccessLocalIndore = perms.optBoolean("canAccessLocalIndore", true),
            canAccessOutOfIndore = perms.optBoolean("canAccessOutOfIndore", true),
            canAccessShopOrder = perms.optBoolean("canAccessShopOrder", true),
            canAccessCounterOutside = perms.optBoolean("canAccessCounterOutside", true),
            addedByEmail = obj.optString("added_by_email", ""),
            lastLocationLabel = perms.optString("lastLocationLabel", obj.optString("lastLocationLabel", "")),
            lastLocationAtMillis = perms.optLong("lastLocationAtMillis", obj.optLong("lastLocationAtMillis", 0L)),
            createdAt = millisToTimestamp(if (createdMs > 0L) createdMs else updatedMs),
            updatedAt = millisToTimestamp(updatedMs)
        )
    }

    internal fun groupPhotoToJson(g: ItemGroupPhoto): JSONObject = JSONObject().apply {
        put("id", g.effectiveKey())
        put("group_name", g.groupName)
        put("photo_base64", g.photoBase64)
        put("updated_by_uid", g.updatedByUid)
        put("updated_at", timestampToIsoUtc(g.updatedAt, g.createdAt?.toDate()?.time ?: 0L))
    }

    internal fun jsonToGroupPhoto(obj: JSONObject): ItemGroupPhoto? {
        val groupName = obj.optString("group_name", "").trim()
        val photo = obj.optString("photo_base64", "")
        if (groupName.isEmpty() || photo.isBlank()) return null
        val updatedMs = parseTimestampMillis(obj.optString("updated_at", ""), 0L)
        return ItemGroupPhoto(
            id = obj.optString("id", normalizeItemGroupPhotoKey(groupName)),
            groupName = groupName,
            photoBase64 = photo,
            updatedByUid = obj.optString("updated_by_uid", ""),
            updatedAt = millisToTimestamp(updatedMs)
        )
    }

    internal fun stockMovementToJson(m: StockMovement): JSONObject = JSONObject().apply {
        put("id", m.id)
        put("product_id", m.productId)
        put("product_name", m.productName)
        put("sku", m.sku)
        put("unit", m.unit)
        put("change_qty", m.changeQty)
        put("movement_type", m.movementType)
        put("reason", m.reason)
        put("performed_by_uid", m.performedByUid)
        put("performed_by_name", m.performedByName)
        val createdMs = m.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        put("created_at_millis", createdMs)
        put("updated_at", millisToIsoUtc(createdMs))
    }

    internal fun jsonToStockMovement(obj: JSONObject): StockMovement? {
        val id = obj.optString("id", "").trim()
        if (id.isEmpty()) return null
        val createdMs = obj.optLong("created_at_millis", 0L)
        return StockMovement(
            id = id,
            productId = obj.optString("product_id", ""),
            productName = obj.optString("product_name", ""),
            sku = obj.optString("sku", ""),
            unit = obj.optString("unit", "Pcs"),
            changeQty = obj.optDouble("change_qty", 0.0),
            movementType = obj.optString("movement_type", StockMovementType.AUDIT_ADJUST.name),
            reason = obj.optString("reason", ""),
            performedByUid = obj.optString("performed_by_uid", ""),
            performedByName = obj.optString("performed_by_name", ""),
            createdAt = millisToTimestamp(createdMs)
        )
    }

    internal fun chatMessageToJson(m: ChatMessage): JSONObject = JSONObject().apply {
        put("id", m.id)
        put("sender_uid", m.senderUid)
        put("sender_email", m.senderEmail)
        put("sender_name", m.senderName)
        put("sender_role", m.senderRole)
        put("text", m.text)
        put("photo_base64", m.photoBase64)
        put("audio_base64", m.audioBase64)
        put("audio_duration_sec", m.audioDurationSec)
        put("reply_to_id", m.replyToId)
        put("reply_to_sender_name", m.replyToSenderName)
        put("reply_to_text", m.replyToText)
        put("order_id", m.orderId)
        put("order_number", m.orderNumber)
        put("order_party_name", m.orderPartyName)
        val uidsArr = JSONArray()
        m.seenByUids.forEach { uidsArr.put(it) }
        put("seen_by_uids", uidsArr)
        val namesArr = JSONArray()
        m.seenByNames.forEach { namesArr.put(it) }
        put("seen_by_names", namesArr)
        val createdMs = m.createdMillis().takeIf { it > 0L } ?: System.currentTimeMillis()
        put("created_at_millis", createdMs)
        put("updated_at", millisToIsoUtc(createdMs))
    }

    internal fun jsonToChatMessage(obj: JSONObject): ChatMessage? {
        val id = obj.optString("id", "").trim()
        if (id.isEmpty()) return null
        val uidsArr = obj.optJSONArray("seen_by_uids") ?: JSONArray()
        val seenUids = buildList {
            for (i in 0 until uidsArr.length()) {
                val u = uidsArr.optString(i, "").trim()
                if (u.isNotEmpty()) add(u)
            }
        }
        val namesArr = obj.optJSONArray("seen_by_names") ?: JSONArray()
        val seenNames = buildList {
            for (i in 0 until namesArr.length()) {
                val n = namesArr.optString(i, "").trim()
                if (n.isNotEmpty()) add(n)
            }
        }
        val createdMs = obj.optLong("created_at_millis", 0L)
            .takeIf { it > 0L }
            ?: parseTimestampMillis(obj.optString("updated_at", ""), 0L)
        return ChatMessage(
            id = id,
            senderUid = obj.optString("sender_uid", ""),
            senderEmail = obj.optString("sender_email", ""),
            senderName = obj.optString("sender_name", ""),
            senderRole = obj.optString("sender_role", StaffRole.EMPLOYEE.name),
            text = obj.optString("text", ""),
            photoBase64 = obj.optString("photo_base64", ""),
            audioBase64 = obj.optString("audio_base64", ""),
            audioDurationSec = obj.optInt("audio_duration_sec", 0),
            replyToId = obj.optString("reply_to_id", ""),
            replyToSenderName = obj.optString("reply_to_sender_name", ""),
            replyToText = obj.optString("reply_to_text", ""),
            orderId = obj.optString("order_id", ""),
            orderNumber = obj.optString("order_number", ""),
            orderPartyName = obj.optString("order_party_name", ""),
            seenByUids = seenUids,
            seenByNames = seenNames,
            createdAt = millisToTimestamp(createdMs)
        )
    }

    const val SCHEMA_SQL: String = """-- BD Enterprises Indore — Supabase PostgreSQL Schema (Lifetime Free, Zero Firebase Limits)
CREATE TABLE IF NOT EXISTS public.bd_parties (
  id TEXT PRIMARY KEY,
  created_by_uid TEXT NOT NULL DEFAULT '',
  created_by_name TEXT NOT NULL DEFAULT '',
  name TEXT NOT NULL,
  mobile TEXT NOT NULL DEFAULT '',
  gst_or_address TEXT NOT NULL DEFAULT '',
  city TEXT NOT NULL DEFAULT '',
  transport_name TEXT NOT NULL DEFAULT '',
  party_type TEXT NOT NULL DEFAULT 'CUSTOMER',
  opening_balance DOUBLE PRECISION NOT NULL DEFAULT 0,
  created_at_millis BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.bd_products (
  id TEXT PRIMARY KEY,
  created_by_uid TEXT NOT NULL DEFAULT '',
  name TEXT NOT NULL,
  sku TEXT NOT NULL DEFAULT '',
  unit TEXT NOT NULL DEFAULT 'Pcs',
  category TEXT NOT NULL DEFAULT '',
  sub_group TEXT NOT NULL DEFAULT '',
  location TEXT NOT NULL DEFAULT '',
  purchase_rate DOUBLE PRECISION NOT NULL DEFAULT 0,
  selling_rate DOUBLE PRECISION NOT NULL DEFAULT 0,
  gst_percent DOUBLE PRECISION NOT NULL DEFAULT 0,
  stock_qty DOUBLE PRECISION NOT NULL DEFAULT 0,
  min_alert_level DOUBLE PRECISION NOT NULL DEFAULT 5,
  description TEXT NOT NULL DEFAULT '',
  photo_base64 TEXT NOT NULL DEFAULT '',
  created_at_millis BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.bd_price_list_items (
  id TEXT PRIMARY KEY,
  created_by_uid TEXT NOT NULL DEFAULT '',
  name TEXT NOT NULL,
  name_key TEXT NOT NULL DEFAULT '',
  category TEXT NOT NULL DEFAULT '',
  sub_group TEXT NOT NULL DEFAULT '',
  unit TEXT NOT NULL DEFAULT 'Pcs',
  rate DOUBLE PRECISION NOT NULL DEFAULT 0,
  gst_percent DOUBLE PRECISION NOT NULL DEFAULT 0,
  mrp DOUBLE PRECISION NOT NULL DEFAULT 0,
  min_order_qty TEXT NOT NULL DEFAULT '',
  description TEXT NOT NULL DEFAULT '',
  photo_base64 TEXT NOT NULL DEFAULT '',
  created_at_millis BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.bd_orders (
  id TEXT PRIMARY KEY,
  created_by_uid TEXT NOT NULL DEFAULT '',
  created_by_name TEXT NOT NULL DEFAULT '',
  order_number TEXT NOT NULL,
  document_type TEXT NOT NULL DEFAULT 'ORDER',
  party_id TEXT NOT NULL DEFAULT '',
  party_name TEXT NOT NULL DEFAULT '',
  party_mobile TEXT NOT NULL DEFAULT '',
  party_gst_or_address TEXT NOT NULL DEFAULT '',
  order_location TEXT NOT NULL DEFAULT '',
  transport_name TEXT NOT NULL DEFAULT '',
  order_date_millis BIGINT NOT NULL DEFAULT 0,
  status TEXT NOT NULL DEFAULT 'PENDING',
  items JSONB NOT NULL DEFAULT '[]'::jsonb,
  subtotal DOUBLE PRECISION NOT NULL DEFAULT 0,
  tax_percent DOUBLE PRECISION NOT NULL DEFAULT 0,
  tax_amount DOUBLE PRECISION NOT NULL DEFAULT 0,
  gst_inclusive BOOLEAN NOT NULL DEFAULT FALSE,
  discount_amount DOUBLE PRECISION NOT NULL DEFAULT 0,
  grand_total DOUBLE PRECISION NOT NULL DEFAULT 0,
  advance_paid DOUBLE PRECISION NOT NULL DEFAULT 0,
  notes TEXT NOT NULL DEFAULT '',
  photo_base64 TEXT NOT NULL DEFAULT '',
  photo_base64_list JSONB NOT NULL DEFAULT '[]'::jsonb,
  created_at_millis BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.bd_payments (
  id TEXT PRIMARY KEY,
  created_by_uid TEXT NOT NULL DEFAULT '',
  created_by_name TEXT NOT NULL DEFAULT '',
  party_id TEXT NOT NULL DEFAULT '',
  party_name TEXT NOT NULL DEFAULT '',
  order_id TEXT NOT NULL DEFAULT '',
  order_number TEXT NOT NULL DEFAULT '',
  amount DOUBLE PRECISION NOT NULL DEFAULT 0,
  payment_mode TEXT NOT NULL DEFAULT 'UPI',
  payment_date_millis BIGINT NOT NULL DEFAULT 0,
  reference_note TEXT NOT NULL DEFAULT '',
  created_at_millis BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.bd_staff (
  email TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  role TEXT NOT NULL DEFAULT 'EMPLOYEE',
  active BOOLEAN NOT NULL DEFAULT TRUE,
  permissions JSONB NOT NULL DEFAULT '{}'::jsonb,
  added_by_email TEXT NOT NULL DEFAULT '',
  created_at_millis BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.bd_item_group_photos (
  id TEXT PRIMARY KEY,
  group_name TEXT NOT NULL,
  photo_base64 TEXT NOT NULL DEFAULT '',
  updated_by_uid TEXT NOT NULL DEFAULT '',
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.bd_stock_movements (
  id TEXT PRIMARY KEY,
  product_id TEXT NOT NULL DEFAULT '',
  product_name TEXT NOT NULL DEFAULT '',
  sku TEXT NOT NULL DEFAULT '',
  unit TEXT NOT NULL DEFAULT 'Pcs',
  change_qty DOUBLE PRECISION NOT NULL DEFAULT 0,
  movement_type TEXT NOT NULL DEFAULT 'AUDIT_ADJUST',
  reason TEXT NOT NULL DEFAULT '',
  performed_by_uid TEXT NOT NULL DEFAULT '',
  performed_by_name TEXT NOT NULL DEFAULT '',
  created_at_millis BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.bd_chat_messages (
  id TEXT PRIMARY KEY,
  sender_uid TEXT NOT NULL DEFAULT '',
  sender_email TEXT NOT NULL DEFAULT '',
  sender_name TEXT NOT NULL DEFAULT '',
  sender_role TEXT NOT NULL DEFAULT 'EMPLOYEE',
  text TEXT NOT NULL DEFAULT '',
  photo_base64 TEXT NOT NULL DEFAULT '',
  audio_base64 TEXT NOT NULL DEFAULT '',
  audio_duration_sec INTEGER NOT NULL DEFAULT 0,
  reply_to_id TEXT NOT NULL DEFAULT '',
  reply_to_sender_name TEXT NOT NULL DEFAULT '',
  reply_to_text TEXT NOT NULL DEFAULT '',
  order_id TEXT NOT NULL DEFAULT '',
  order_number TEXT NOT NULL DEFAULT '',
  order_party_name TEXT NOT NULL DEFAULT '',
  seen_by_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
  seen_by_names JSONB NOT NULL DEFAULT '[]'::jsonb,
  created_at_millis BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE public.bd_parties ADD COLUMN IF NOT EXISTS created_at_millis BIGINT NOT NULL DEFAULT 0;
ALTER TABLE public.bd_products ADD COLUMN IF NOT EXISTS created_at_millis BIGINT NOT NULL DEFAULT 0;
ALTER TABLE public.bd_price_list_items ADD COLUMN IF NOT EXISTS created_at_millis BIGINT NOT NULL DEFAULT 0;
ALTER TABLE public.bd_orders ADD COLUMN IF NOT EXISTS created_at_millis BIGINT NOT NULL DEFAULT 0;
ALTER TABLE public.bd_payments ADD COLUMN IF NOT EXISTS created_at_millis BIGINT NOT NULL DEFAULT 0;
ALTER TABLE public.bd_staff ADD COLUMN IF NOT EXISTS created_at_millis BIGINT NOT NULL DEFAULT 0;

ALTER TABLE public.bd_parties ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.bd_products ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.bd_price_list_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.bd_orders ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.bd_payments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.bd_staff ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.bd_item_group_photos ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.bd_stock_movements ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.bd_chat_messages ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "bd_parties_app_access" ON public.bd_parties;
CREATE POLICY "bd_parties_app_access" ON public.bd_parties FOR ALL USING (true) WITH CHECK (true);
DROP POLICY IF EXISTS "bd_products_app_access" ON public.bd_products;
CREATE POLICY "bd_products_app_access" ON public.bd_products FOR ALL USING (true) WITH CHECK (true);
DROP POLICY IF EXISTS "bd_price_list_app_access" ON public.bd_price_list_items;
CREATE POLICY "bd_price_list_app_access" ON public.bd_price_list_items FOR ALL USING (true) WITH CHECK (true);
DROP POLICY IF EXISTS "bd_orders_app_access" ON public.bd_orders;
CREATE POLICY "bd_orders_app_access" ON public.bd_orders FOR ALL USING (true) WITH CHECK (true);
DROP POLICY IF EXISTS "bd_payments_app_access" ON public.bd_payments;
CREATE POLICY "bd_payments_app_access" ON public.bd_payments FOR ALL USING (true) WITH CHECK (true);
DROP POLICY IF EXISTS "bd_staff_app_access" ON public.bd_staff;
CREATE POLICY "bd_staff_app_access" ON public.bd_staff FOR ALL USING (true) WITH CHECK (true);
DROP POLICY IF EXISTS "bd_group_photos_app_access" ON public.bd_item_group_photos;
CREATE POLICY "bd_group_photos_app_access" ON public.bd_item_group_photos FOR ALL USING (true) WITH CHECK (true);
DROP POLICY IF EXISTS "bd_stock_movements_app_access" ON public.bd_stock_movements;
CREATE POLICY "bd_stock_movements_app_access" ON public.bd_stock_movements FOR ALL USING (true) WITH CHECK (true);
DROP POLICY IF EXISTS "bd_chat_messages_app_access" ON public.bd_chat_messages;
CREATE POLICY "bd_chat_messages_app_access" ON public.bd_chat_messages FOR ALL USING (true) WITH CHECK (true);

DO $$
DECLARE
  tbl TEXT;
BEGIN
  FOREACH tbl IN ARRAY ARRAY[
    'bd_parties',
    'bd_products',
    'bd_price_list_items',
    'bd_orders',
    'bd_payments',
    'bd_staff',
    'bd_item_group_photos',
    'bd_stock_movements',
    'bd_chat_messages'
  ]
  LOOP
    BEGIN
      EXECUTE format('ALTER TABLE public.%I REPLICA IDENTITY FULL', tbl);
    EXCEPTION
      WHEN undefined_table THEN NULL;
    END;
    BEGIN
      EXECUTE format('ALTER PUBLICATION supabase_realtime ADD TABLE public.%I', tbl);
    EXCEPTION
      WHEN duplicate_object THEN NULL;
      WHEN undefined_object THEN NULL;
    END;
  END LOOP;
END $$;"""
}
