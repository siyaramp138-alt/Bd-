package com.example.data

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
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

enum class MysqlConnectionState {
    NOT_CONFIGURED,
    CONNECTED_READY,
    CONNECTED_SCHEMA_MISSING,
    AUTH_ERROR,
    NETWORK_ERROR
}

data class MysqlHealthResult(
    val state: MysqlConnectionState,
    val message: String,
    val httpCode: Int = 0
)

data class MysqlSyncSummary(
    val partiesSynced: Int = 0,
    val productsSynced: Int = 0,
    val priceListSynced: Int = 0,
    val ordersSynced: Int = 0,
    val paymentsSynced: Int = 0,
    val staffSynced: Int = 0,
    val groupPhotosSynced: Int = 0,
    val stockMovementsSynced: Int = 0,
    val chatMessagesSynced: Int = 0
) {
    val totalRecords: Int
        get() = partiesSynced + productsSynced + priceListSynced + ordersSynced +
            paymentsSynced + staffSynced + groupPhotosSynced + stockMovementsSynced + chatMessagesSynced
}

/**
 * OkHttp client for syncing BD Enterprises Indore with a MySQL 8.0 / MariaDB database
 * via the hosted HTTPS REST API bridge (`/mysql/api.php` or `/mysql/server.js`).
 *
 * Security:
 * - Authenticates over HTTPS using `X-API-Key` from `MysqlConfig` (`BuildConfig.MYSQL_API_KEY`).
 * - Never logs the API key and never connects directly to MySQL port 3306 from Android.
 */
object MysqlClient {
    private const val TAG = "MysqlClient"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private const val UPSERT_CHUNK_SIZE = 40

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private fun actionUrl(action: String, params: Map<String, String> = emptyMap()): HttpUrl? {
        val base = MysqlConfig.parsedEndpointUrl() ?: return null
        val builder = base.newBuilder().addQueryParameter("action", action)
        params.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        return builder.build()
    }

    private fun Request.Builder.withMysqlHeaders(): Request.Builder = this
        .header("X-API-Key", MysqlConfig.apiKey)
        .header("Accept", "application/json")

    suspend fun testConnection(): MysqlHealthResult = withContext(Dispatchers.IO) {
        if (!MysqlConfig.isConfigured) {
            return@withContext MysqlHealthResult(
                state = MysqlConnectionState.NOT_CONFIGURED,
                message = "Add MYSQL_API_URL and MYSQL_API_KEY in AI Studio Secrets panel."
            )
        }
        val url = actionUrl("health")
            ?: return@withContext MysqlHealthResult(
                state = MysqlConnectionState.NOT_CONFIGURED,
                message = "Invalid MYSQL_API_URL (must be a public HTTPS URL)."
            )
        try {
            val req = Request.Builder()
                .url(url)
                .get()
                .withMysqlHeaders()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                when {
                    resp.isSuccessful -> {
                        val json = runCatching { JSONObject(bodyStr) }.getOrNull()
                        val schemaReady = json?.optBoolean("schema_ready", true) ?: true
                        val missingArr = json?.optJSONArray("missing_tables")
                        val missingCount = missingArr?.length() ?: 0
                        if (schemaReady && missingCount == 0) {
                            MysqlHealthResult(
                                state = MysqlConnectionState.CONNECTED_READY,
                                message = "Connected to MySQL (${MysqlConfig.displayHost()}) — All 9 tables ready!",
                                httpCode = resp.code
                            )
                        } else {
                            MysqlHealthResult(
                                state = MysqlConnectionState.CONNECTED_SCHEMA_MISSING,
                                message = "MySQL connected, but $missingCount table(s) missing. Import mysql/schema.sql first.",
                                httpCode = resp.code
                            )
                        }
                    }
                    resp.code == 401 || resp.code == 403 -> MysqlHealthResult(
                        state = MysqlConnectionState.AUTH_ERROR,
                        message = "MySQL API key mismatch (HTTP ${resp.code}). Check MYSQL_API_KEY in Secrets.",
                        httpCode = resp.code
                    )
                    resp.code == 404 -> MysqlHealthResult(
                        state = MysqlConnectionState.CONNECTED_SCHEMA_MISSING,
                        message = "Endpoint or tables not found (HTTP 404). Check MYSQL_API_URL & import schema.sql.",
                        httpCode = resp.code
                    )
                    else -> {
                        val errMsg = runCatching { JSONObject(bodyStr).optString("error") }.getOrNull().orEmpty()
                        MysqlHealthResult(
                            state = MysqlConnectionState.NETWORK_ERROR,
                            message = errMsg.ifBlank { "MySQL server returned HTTP ${resp.code}." },
                            httpCode = resp.code
                        )
                    }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Log.w(TAG, "MySQL health check failed: ${ex.message}")
            MysqlHealthResult(
                state = MysqlConnectionState.NETWORK_ERROR,
                message = "Could not reach MySQL server: ${ex.message ?: "Network error"}"
            )
        }
    }

    suspend fun fetchFullSnapshot(
        onProgress: (String) -> Unit = {}
    ): Result<FullDatabaseSnapshot> = withContext(Dispatchers.IO) {
        if (!MysqlConfig.isConfigured) {
            return@withContext Result.failure(IllegalStateException("MySQL is not configured."))
        }
        val url = actionUrl("snapshot")
            ?: return@withContext Result.failure(IllegalStateException("Invalid MySQL URL."))
        try {
            onProgress("Loading data from MySQL...")
            val req = Request.Builder()
                .url(url)
                .get()
                .withMysqlHeaders()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IOException("MySQL snapshot failed (HTTP ${resp.code}): ${extractError(bodyStr)}")
                }
                val root = JSONObject(bodyStr.ifBlank { "{}" })
                val parties = parseArray(root, "parties") { SupabaseClient.jsonToParty(normalizeRow(it)) }
                val products = parseArray(root, "products") { SupabaseClient.jsonToProduct(normalizeRow(it)) }
                val priceList = parseArray(root, "price_list_items") { SupabaseClient.jsonToPriceListItem(normalizeRow(it)) }
                val groupPhotos = parseArray(root, "item_group_photos") { SupabaseClient.jsonToGroupPhoto(normalizeRow(it)) }
                val stockMovements = parseArray(root, "stock_movements") { SupabaseClient.jsonToStockMovement(normalizeRow(it)) }
                val orders = parseArray(root, "orders") { SupabaseClient.jsonToOrder(normalizeRow(it)) }
                val payments = parseArray(root, "payments") { SupabaseClient.jsonToPayment(normalizeRow(it)) }
                val staff = parseArray(root, "staff") { SupabaseClient.jsonToStaff(normalizeRow(it)) }
                val chatMessages = parseArray(root, "chat_messages") { SupabaseClient.jsonToChatMessage(normalizeRow(it)) }

                Result.success(
                    FullDatabaseSnapshot(
                        parties = parties,
                        products = products,
                        priceListItems = priceList,
                        itemGroupPhotos = groupPhotos,
                        stockMovements = stockMovements,
                        orders = orders,
                        payments = payments,
                        staff = staff,
                        chatMessages = chatMessages
                    )
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Log.w(TAG, "Full MySQL snapshot fetch failed: ${ex.message}")
            Result.failure(ex)
        }
    }

    suspend fun fetchRecentOrdersAndChat(
        orderLimit: Int = 80,
        chatLimit: Int = 160
    ): Result<Pair<List<Order>, List<ChatMessage>>> = withContext(Dispatchers.IO) {
        if (!MysqlConfig.isConfigured) {
            return@withContext Result.failure(IllegalStateException("MySQL is not configured."))
        }
        val url = actionUrl(
            "recent",
            mapOf("order_limit" to orderLimit.toString(), "chat_limit" to chatLimit.toString())
        ) ?: return@withContext Result.failure(IllegalStateException("Invalid MySQL URL."))
        try {
            val req = Request.Builder()
                .url(url)
                .get()
                .withMysqlHeaders()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IOException("MySQL recent fetch failed (HTTP ${resp.code}): ${extractError(bodyStr)}")
                }
                val root = JSONObject(bodyStr.ifBlank { "{}" })
                val orders = parseArray(root, "orders") { SupabaseClient.jsonToOrder(normalizeRow(it)) }
                val chat = parseArray(root, "chat_messages") { SupabaseClient.jsonToChatMessage(normalizeRow(it)) }
                Result.success(orders to chat)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Result.failure(ex)
        }
    }

    suspend fun fetchStaffByEmail(email: String): Result<StaffMember?> = withContext(Dispatchers.IO) {
        if (!MysqlConfig.isConfigured) {
            return@withContext Result.failure(IllegalStateException("MySQL is not configured."))
        }
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        if (cleanEmail.isBlank()) return@withContext Result.success(null)
        val url = actionUrl("staff", mapOf("email" to cleanEmail))
            ?: return@withContext Result.failure(IllegalStateException("Invalid MySQL URL."))
        try {
            val req = Request.Builder()
                .url(url)
                .get()
                .withMysqlHeaders()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IOException("MySQL staff lookup failed (HTTP ${resp.code})")
                }
                val root = JSONObject(bodyStr.ifBlank { "{}" })
                val staffObj = root.optJSONObject("staff")
                val staff = staffObj?.let { SupabaseClient.jsonToStaff(normalizeRow(it)) }
                Result.success(staff)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Result.failure(ex)
        }
    }

    suspend fun pushDatabaseSnapshot(
        snapshot: FullDatabaseSnapshot,
        onProgress: (String) -> Unit = {}
    ): Result<MysqlSyncSummary> = withContext(Dispatchers.IO) {
        if (!MysqlConfig.isConfigured) {
            return@withContext Result.failure(IllegalStateException("MySQL is not configured."))
        }
        try {
            val validParties = snapshot.parties.filter { it.id.isNotBlank() }
            if (validParties.isNotEmpty()) {
                onProgress("Syncing ${validParties.size} parties to MySQL...")
                upsertRows("bd_parties", validParties.map { SupabaseClient.partyToJson(it) })
            }

            val validProducts = snapshot.products.filter { it.id.isNotBlank() }
            if (validProducts.isNotEmpty()) {
                onProgress("Syncing ${validProducts.size} items to MySQL...")
                upsertRows("bd_products", validProducts.map { SupabaseClient.productToJson(it) })
            }

            val validPriceList = snapshot.priceListItems.filter { it.id.isNotBlank() }
            if (validPriceList.isNotEmpty()) {
                onProgress("Syncing ${validPriceList.size} price list items to MySQL...")
                upsertRows("bd_price_list_items", validPriceList.map { SupabaseClient.priceListItemToJson(it) })
            }

            val validOrders = snapshot.orders.filter { it.id.isNotBlank() }
            if (validOrders.isNotEmpty()) {
                onProgress("Syncing ${validOrders.size} orders to MySQL...")
                upsertRows("bd_orders", validOrders.map { SupabaseClient.orderToJson(it) })
            }

            val validPayments = snapshot.payments.filter { it.id.isNotBlank() }
            if (validPayments.isNotEmpty()) {
                onProgress("Syncing ${validPayments.size} payments to MySQL...")
                upsertRows("bd_payments", validPayments.map { SupabaseClient.paymentToJson(it) })
            }

            val validStaff = snapshot.staff.filter { it.email.isNotBlank() }
            if (validStaff.isNotEmpty()) {
                onProgress("Syncing ${validStaff.size} team members to MySQL...")
                upsertRows("bd_staff", validStaff.map { SupabaseClient.staffToJson(it) })
            }

            val validGroupPhotos = snapshot.itemGroupPhotos.filter { it.hasPhoto() }
            if (validGroupPhotos.isNotEmpty()) {
                onProgress("Syncing ${validGroupPhotos.size} group photos to MySQL...")
                upsertRows("bd_item_group_photos", validGroupPhotos.map { SupabaseClient.groupPhotoToJson(it) })
            }

            val validMovements = snapshot.stockMovements.filter { it.id.isNotBlank() }
            if (validMovements.isNotEmpty()) {
                onProgress("Syncing ${validMovements.size} stock movements to MySQL...")
                runCatching {
                    upsertRows("bd_stock_movements", validMovements.map { SupabaseClient.stockMovementToJson(it) })
                }
            }

            val validChat = snapshot.chatMessages.filter { it.id.isNotBlank() }
            if (validChat.isNotEmpty()) {
                onProgress("Syncing ${validChat.size} chat messages to MySQL...")
                runCatching {
                    upsertRows("bd_chat_messages", validChat.map { SupabaseClient.chatMessageToJson(it) })
                }
            }

            Result.success(
                MysqlSyncSummary(
                    partiesSynced = validParties.size,
                    productsSynced = validProducts.size,
                    priceListSynced = validPriceList.size,
                    ordersSynced = validOrders.size,
                    paymentsSynced = validPayments.size,
                    staffSynced = validStaff.size,
                    groupPhotosSynced = validGroupPhotos.size,
                    stockMovementsSynced = validMovements.size,
                    chatMessagesSynced = validChat.size
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Log.w(TAG, "Full push to MySQL failed: ${ex.message}")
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

    // --- PER-ENTITY LIVE UPSERTS & PERMANENT DELETE ---

    suspend fun upsertParties(parties: List<Party>): Result<Unit> = withContext(Dispatchers.IO) {
        if (!MysqlConfig.isConfigured || parties.isEmpty()) return@withContext Result.success(Unit)
        runCatching {
            upsertRows("bd_parties", parties.filter { it.id.isNotBlank() }.map { SupabaseClient.partyToJson(it) })
        }
    }

    suspend fun upsertProducts(products: List<Product>): Result<Unit> = withContext(Dispatchers.IO) {
        if (!MysqlConfig.isConfigured || products.isEmpty()) return@withContext Result.success(Unit)
        runCatching {
            upsertRows("bd_products", products.filter { it.id.isNotBlank() }.map { SupabaseClient.productToJson(it) })
        }
    }

    suspend fun upsertPriceListItems(items: List<PriceListItem>): Result<Unit> = withContext(Dispatchers.IO) {
        if (!MysqlConfig.isConfigured || items.isEmpty()) return@withContext Result.success(Unit)
        runCatching {
            upsertRows("bd_price_list_items", items.filter { it.id.isNotBlank() }.map { SupabaseClient.priceListItemToJson(it) })
        }
    }

    suspend fun upsertOrders(orders: List<Order>): Result<Unit> = withContext(Dispatchers.IO) {
        if (!MysqlConfig.isConfigured || orders.isEmpty()) return@withContext Result.success(Unit)
        runCatching {
            upsertRows("bd_orders", orders.filter { it.id.isNotBlank() }.map { SupabaseClient.orderToJson(it) })
        }
    }

    suspend fun upsertPayments(payments: List<Payment>): Result<Unit> = withContext(Dispatchers.IO) {
        if (!MysqlConfig.isConfigured || payments.isEmpty()) return@withContext Result.success(Unit)
        runCatching {
            upsertRows("bd_payments", payments.filter { it.id.isNotBlank() }.map { SupabaseClient.paymentToJson(it) })
        }
    }

    suspend fun upsertStaffMembers(members: List<StaffMember>): Result<Unit> = withContext(Dispatchers.IO) {
        if (!MysqlConfig.isConfigured || members.isEmpty()) return@withContext Result.success(Unit)
        runCatching {
            upsertRows("bd_staff", members.filter { it.email.isNotBlank() }.map { SupabaseClient.staffToJson(it) })
        }
    }

    suspend fun upsertItemGroupPhotos(photos: List<ItemGroupPhoto>): Result<Unit> = withContext(Dispatchers.IO) {
        if (!MysqlConfig.isConfigured || photos.isEmpty()) return@withContext Result.success(Unit)
        runCatching {
            upsertRows("bd_item_group_photos", photos.filter { it.hasPhoto() }.map { SupabaseClient.groupPhotoToJson(it) })
        }
    }

    suspend fun upsertStockMovements(movements: List<StockMovement>): Result<Unit> = withContext(Dispatchers.IO) {
        if (!MysqlConfig.isConfigured || movements.isEmpty()) return@withContext Result.success(Unit)
        runCatching {
            upsertRows("bd_stock_movements", movements.filter { it.id.isNotBlank() }.map { SupabaseClient.stockMovementToJson(it) })
        }
    }

    suspend fun upsertChatMessages(messages: List<ChatMessage>): Result<Unit> = withContext(Dispatchers.IO) {
        if (!MysqlConfig.isConfigured || messages.isEmpty()) return@withContext Result.success(Unit)
        runCatching {
            upsertRows("bd_chat_messages", messages.filter { it.id.isNotBlank() }.map { SupabaseClient.chatMessageToJson(it) })
        }
    }

    suspend fun deleteRow(table: String, idValue: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanId = idValue.trim()
        if (!MysqlConfig.isConfigured || cleanId.isBlank() || table == "bd_item_group_photos") {
            return@withContext Result.success(Unit)
        }
        runCatching {
            val url = actionUrl("delete", mapOf("table" to table, "id" to cleanId))
                ?: throw IllegalStateException("Invalid MySQL URL.")
            val body = JSONObject().put("id", cleanId).toString().toRequestBody(JSON_MEDIA)
            val req = Request.Builder()
                .url(url)
                .post(body)
                .withMysqlHeaders()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 404) {
                    val errText = extractError(resp.body?.string().orEmpty())
                    throw IOException("MySQL delete failed on $table (HTTP ${resp.code}): $errText")
                }
            }
        }
    }

    // --- LOW-LEVEL HELPERS ---

    private fun upsertRows(table: String, rows: List<JSONObject>) {
        if (rows.isEmpty()) return
        val url = actionUrl("upsert", mapOf("table" to table))
            ?: throw IllegalStateException("Invalid MySQL URL.")
        val nowIso = currentIsoUtc()
        rows.chunked(UPSERT_CHUNK_SIZE).forEach { chunk ->
            val arr = JSONArray()
            chunk.forEach { row ->
                if (!row.has("updated_at") || row.optString("updated_at").isBlank()) {
                    row.put("updated_at", nowIso)
                }
                arr.put(row)
            }
            val body = arr.toString().toRequestBody(JSON_MEDIA)
            val req = Request.Builder()
                .url(url)
                .post(body)
                .withMysqlHeaders()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val errText = extractError(resp.body?.string().orEmpty())
                    throw IOException("MySQL upsert failed on $table (HTTP ${resp.code}): $errText")
                }
            }
        }
    }

    /**
     * Defensively converts JSON-stringified columns and 0/1 TINYINT booleans returned by MySQL
     * into native JSONArray / JSONObject / Boolean values before handing to `SupabaseClient.jsonTo*`.
     */
    private fun normalizeRow(raw: JSONObject): JSONObject {
        val obj = JSONObject(raw.toString())
        val arrayKeys = listOf("items", "photo_base64_list", "seen_by_uids", "seen_by_names")
        for (key in arrayKeys) {
            if (obj.has(key) && obj.opt(key) is String) {
                val str = obj.optString(key, "").trim()
                val parsed = if (str.startsWith("[")) runCatching { JSONArray(str) }.getOrNull() else null
                obj.put(key, parsed ?: JSONArray())
            }
        }
        if (obj.has("permissions") && obj.opt("permissions") is String) {
            val str = obj.optString("permissions", "").trim()
            val parsed = if (str.startsWith("{")) runCatching { JSONObject(str) }.getOrNull() else null
            obj.put("permissions", parsed ?: JSONObject())
        }
        val boolKeys = listOf("gst_inclusive", "active")
        for (key in boolKeys) {
            if (obj.has(key)) {
                val v = obj.opt(key)
                when (v) {
                    is Number -> obj.put(key, v.toInt() != 0)
                    is String -> obj.put(key, v == "1" || v.equals("true", ignoreCase = true))
                }
            }
        }
        return obj
    }

    private fun <T> parseArray(root: JSONObject, key: String, mapper: (JSONObject) -> T?): List<T> {
        val arr = root.optJSONArray(key) ?: return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let(mapper)?.let { add(it) }
            }
        }
    }

    private fun extractError(body: String): String =
        runCatching { JSONObject(body).optString("error") }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: body.take(200)

    private fun currentIsoUtc(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    val MYSQL_SCHEMA_SQL: String = """
CREATE TABLE IF NOT EXISTS `bd_parties` (
  `id` VARCHAR(128) NOT NULL,
  `created_by_uid` VARCHAR(128) NOT NULL DEFAULT '',
  `created_by_name` VARCHAR(255) NOT NULL DEFAULT '',
  `name` VARCHAR(255) NOT NULL DEFAULT '',
  `mobile` VARCHAR(64) NOT NULL DEFAULT '',
  `gst_or_address` TEXT NOT NULL,
  `city` VARCHAR(128) NOT NULL DEFAULT '',
  `transport_name` VARCHAR(255) NOT NULL DEFAULT '',
  `party_type` VARCHAR(64) NOT NULL DEFAULT 'CUSTOMER',
  `opening_balance` DOUBLE NOT NULL DEFAULT 0,
  `created_at_millis` BIGINT NOT NULL DEFAULT 0,
  `updated_at` VARCHAR(64) NOT NULL DEFAULT '',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `bd_products` (
  `id` VARCHAR(128) NOT NULL,
  `created_by_uid` VARCHAR(128) NOT NULL DEFAULT '',
  `name` VARCHAR(255) NOT NULL DEFAULT '',
  `sku` VARCHAR(128) NOT NULL DEFAULT '',
  `unit` VARCHAR(64) NOT NULL DEFAULT 'Pcs',
  `category` VARCHAR(128) NOT NULL DEFAULT 'General',
  `sub_group` VARCHAR(128) NOT NULL DEFAULT '',
  `location` VARCHAR(128) NOT NULL DEFAULT '',
  `purchase_rate` DOUBLE NOT NULL DEFAULT 0,
  `selling_rate` DOUBLE NOT NULL DEFAULT 0,
  `gst_percent` DOUBLE NOT NULL DEFAULT 0,
  `stock_qty` DOUBLE NOT NULL DEFAULT 0,
  `min_alert_level` DOUBLE NOT NULL DEFAULT 5,
  `description` TEXT NOT NULL,
  `photo_base64` LONGTEXT NOT NULL,
  `created_at_millis` BIGINT NOT NULL DEFAULT 0,
  `updated_at` VARCHAR(64) NOT NULL DEFAULT '',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `bd_price_list_items` (
  `id` VARCHAR(128) NOT NULL,
  `created_by_uid` VARCHAR(128) NOT NULL DEFAULT '',
  `name` VARCHAR(255) NOT NULL DEFAULT '',
  `name_key` VARCHAR(255) NOT NULL DEFAULT '',
  `category` VARCHAR(128) NOT NULL DEFAULT 'General',
  `sub_group` VARCHAR(128) NOT NULL DEFAULT '',
  `unit` VARCHAR(64) NOT NULL DEFAULT 'Pcs',
  `rate` DOUBLE NOT NULL DEFAULT 0,
  `gst_percent` DOUBLE NOT NULL DEFAULT 0,
  `mrp` DOUBLE NOT NULL DEFAULT 0,
  `min_order_qty` DOUBLE NOT NULL DEFAULT 1,
  `description` TEXT NOT NULL,
  `photo_base64` LONGTEXT NOT NULL,
  `created_at_millis` BIGINT NOT NULL DEFAULT 0,
  `updated_at` VARCHAR(64) NOT NULL DEFAULT '',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `bd_item_group_photos` (
  `id` VARCHAR(191) NOT NULL,
  `group_name` VARCHAR(255) NOT NULL DEFAULT '',
  `photo_base64` LONGTEXT NOT NULL,
  `updated_by_uid` VARCHAR(128) NOT NULL DEFAULT '',
  `updated_at` VARCHAR(64) NOT NULL DEFAULT '',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `bd_stock_movements` (
  `id` VARCHAR(128) NOT NULL,
  `product_id` VARCHAR(128) NOT NULL DEFAULT '',
  `product_name` VARCHAR(255) NOT NULL DEFAULT '',
  `sku` VARCHAR(128) NOT NULL DEFAULT '',
  `unit` VARCHAR(64) NOT NULL DEFAULT 'Pcs',
  `change_qty` DOUBLE NOT NULL DEFAULT 0,
  `movement_type` VARCHAR(64) NOT NULL DEFAULT 'ADJUSTMENT',
  `reason` TEXT NOT NULL,
  `performed_by_uid` VARCHAR(128) NOT NULL DEFAULT '',
  `performed_by_name` VARCHAR(255) NOT NULL DEFAULT '',
  `created_at_millis` BIGINT NOT NULL DEFAULT 0,
  `updated_at` VARCHAR(64) NOT NULL DEFAULT '',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `bd_orders` (
  `id` VARCHAR(128) NOT NULL,
  `created_by_uid` VARCHAR(128) NOT NULL DEFAULT '',
  `created_by_name` VARCHAR(255) NOT NULL DEFAULT '',
  `order_number` VARCHAR(128) NOT NULL DEFAULT '',
  `document_type` VARCHAR(64) NOT NULL DEFAULT 'ORDER',
  `party_id` VARCHAR(128) NOT NULL DEFAULT '',
  `party_name` VARCHAR(255) NOT NULL DEFAULT '',
  `party_mobile` VARCHAR(64) NOT NULL DEFAULT '',
  `party_gst_or_address` TEXT NOT NULL,
  `order_location` VARCHAR(255) NOT NULL DEFAULT '',
  `transport_name` VARCHAR(255) NOT NULL DEFAULT '',
  `order_date_millis` BIGINT NOT NULL DEFAULT 0,
  `status` VARCHAR(64) NOT NULL DEFAULT 'PENDING',
  `items` LONGTEXT NOT NULL,
  `subtotal` DOUBLE NOT NULL DEFAULT 0,
  `tax_percent` DOUBLE NOT NULL DEFAULT 0,
  `tax_amount` DOUBLE NOT NULL DEFAULT 0,
  `gst_inclusive` TINYINT(1) NOT NULL DEFAULT 0,
  `discount_amount` DOUBLE NOT NULL DEFAULT 0,
  `grand_total` DOUBLE NOT NULL DEFAULT 0,
  `advance_paid` DOUBLE NOT NULL DEFAULT 0,
  `notes` TEXT NOT NULL,
  `photo_base64` LONGTEXT NOT NULL,
  `photo_base64_list` LONGTEXT NOT NULL,
  `created_at_millis` BIGINT NOT NULL DEFAULT 0,
  `updated_at` VARCHAR(64) NOT NULL DEFAULT '',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `bd_payments` (
  `id` VARCHAR(128) NOT NULL,
  `created_by_uid` VARCHAR(128) NOT NULL DEFAULT '',
  `created_by_name` VARCHAR(255) NOT NULL DEFAULT '',
  `party_id` VARCHAR(128) NOT NULL DEFAULT '',
  `party_name` VARCHAR(255) NOT NULL DEFAULT '',
  `order_id` VARCHAR(128) NOT NULL DEFAULT '',
  `order_number` VARCHAR(128) NOT NULL DEFAULT '',
  `amount` DOUBLE NOT NULL DEFAULT 0,
  `payment_mode` VARCHAR(64) NOT NULL DEFAULT 'CASH',
  `payment_date_millis` BIGINT NOT NULL DEFAULT 0,
  `reference_note` TEXT NOT NULL,
  `created_at_millis` BIGINT NOT NULL DEFAULT 0,
  `updated_at` VARCHAR(64) NOT NULL DEFAULT '',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `bd_staff` (
  `email` VARCHAR(191) NOT NULL,
  `name` VARCHAR(255) NOT NULL DEFAULT '',
  `role` VARCHAR(64) NOT NULL DEFAULT 'EMPLOYEE',
  `active` TINYINT(1) NOT NULL DEFAULT 1,
  `permissions` LONGTEXT NOT NULL,
  `added_by_email` VARCHAR(191) NOT NULL DEFAULT '',
  `created_at_millis` BIGINT NOT NULL DEFAULT 0,
  `updated_at` VARCHAR(64) NOT NULL DEFAULT '',
  PRIMARY KEY (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `bd_chat_messages` (
  `id` VARCHAR(128) NOT NULL,
  `sender_uid` VARCHAR(128) NOT NULL DEFAULT '',
  `sender_email` VARCHAR(191) NOT NULL DEFAULT '',
  `sender_name` VARCHAR(255) NOT NULL DEFAULT '',
  `sender_role` VARCHAR(64) NOT NULL DEFAULT 'EMPLOYEE',
  `text` TEXT NOT NULL,
  `photo_base64` LONGTEXT NOT NULL,
  `audio_base64` LONGTEXT NOT NULL,
  `audio_duration_sec` INT NOT NULL DEFAULT 0,
  `reply_to_id` VARCHAR(128) NOT NULL DEFAULT '',
  `reply_to_sender_name` VARCHAR(255) NOT NULL DEFAULT '',
  `reply_to_text` TEXT NOT NULL,
  `order_id` VARCHAR(128) NOT NULL DEFAULT '',
  `order_number` VARCHAR(128) NOT NULL DEFAULT '',
  `order_party_name` VARCHAR(255) NOT NULL DEFAULT '',
  `seen_by_uids` LONGTEXT NOT NULL,
  `seen_by_names` LONGTEXT NOT NULL,
  `created_at_millis` BIGINT NOT NULL DEFAULT 0,
  `updated_at` VARCHAR(64) NOT NULL DEFAULT '',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
    """.trimIndent()
}
