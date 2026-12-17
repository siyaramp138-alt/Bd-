package com.example.data

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Dual Real-Time Data Engine for BD Enterprises Indore (Firebase Firestore + Supabase PostgreSQL).
 *
 * - Runs **BOTH Firebase Firestore AND Supabase PostgreSQL simultaneously in real time**:
 *   - Real-time Firebase Firestore snapshot listeners via [FirestoreDualBridge] (named DB `R.string.firestore_database_id`).
 *   - Real-time Supabase Postgres Changes WebSocket via [SupabaseRealtimeClient] + automatic fallback polling via [SupabaseClient].
 *   - Atomic on-device JSON cache (`bd_ent_primary_store.json`) for instant startup & offline durability.
 * - Every write & delete updates the UI immediately and mirrors concurrently to BOTH Firebase & Supabase.
 * - Conflict-safe merging by record timestamp with short-lived deletion tombstones prevents data loss or resurrection.
 * - Quota-resilient: if Firebase hits `RESOURCE_EXHAUSTED`, Supabase + local store keep running live without errors;
 *   if Supabase is unconfigured or offline, Firebase Firestore keeps running live.
 */
object PrimaryDataStore {
    private const val TAG = "PrimaryDataStore"
    private const val STORE_FILE_NAME = "bd_ent_primary_store.json"
    private const val FAST_POLL_INTERVAL_MS = 12_000L
    private const val DELETE_RETRY_INTERVAL_MS = 12_000L
    private const val FULL_POLL_EVERY_N_TICKS = 5
    private const val MAX_TOMBSTONES = 20_000
    private const val STALE_PURGE_COOLDOWN_MS = 30_000L
    private const val LOCAL_UPSERT_GRACE_MS = 60_000L

    data class DualDeleteResult(
        val firebaseOk: Boolean,
        val supabaseOk: Boolean,
        val firebaseError: String? = null,
        val supabaseError: String? = null,
        val mysqlOk: Boolean = true,
        val mysqlError: String? = null
    ) {
        val bothOk: Boolean get() = firebaseOk && supabaseOk && mysqlOk
    }

    private data class PendingCloudDelete(
        val collection: String,
        val id: String,
        val needsFirebase: Boolean,
        val needsSupabase: Boolean,
        val needsMysql: Boolean = false
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val persistMutex = Mutex()
    private val syncMutex = Mutex()
    private val mysqlSyncMutex = Mutex()
    private val deletionTombstones = ConcurrentHashMap<String, Long>()
    private val permanentDeletedProductIds = ConcurrentHashMap.newKeySet<String>()
    private val permanentDeletedProductNameKeys = ConcurrentHashMap.newKeySet<String>()
    private val pendingCloudDeletes = ConcurrentHashMap<String, PendingCloudDelete>()
    private val lastStalePurgeAttempt = ConcurrentHashMap<String, Long>()
    private val recentLocalUpserts = ConcurrentHashMap<String, Long>()
    private val pendingFirebaseOrderIds = ConcurrentHashMap.newKeySet<String>()
    private val firebaseServerIds = ConcurrentHashMap<String, Set<String>>()
    private val supabaseServerIds = ConcurrentHashMap<String, Set<String>>()
    private val mysqlServerIds = ConcurrentHashMap<String, Set<String>>()

    @Volatile
    private var lastOrderServerRefreshMs: Long = 0L

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var initJob: Job? = null

    @Volatile
    private var pollJob: Job? = null

    @Volatile
    private var deleteRetryJob: Job? = null

    @Volatile
    private var reconnectFlushJob: Job? = null

    @Volatile
    private var persistDebounceJob: Job? = null

    private val _initialized = MutableStateFlow(false)
    val initialized: StateFlow<Boolean> = _initialized.asStateFlow()

    private val _parties = MutableStateFlow<List<Party>>(emptyList())
    val parties: StateFlow<List<Party>> = _parties.asStateFlow()

    private val _products = MutableStateFlow<List<Product>>(emptyList())
    val products: StateFlow<List<Product>> = _products.asStateFlow()

    private val _priceListItems = MutableStateFlow<List<PriceListItem>>(emptyList())
    val priceListItems: StateFlow<List<PriceListItem>> = _priceListItems.asStateFlow()

    private val _itemGroupPhotos = MutableStateFlow<List<ItemGroupPhoto>>(emptyList())
    val itemGroupPhotos: StateFlow<List<ItemGroupPhoto>> = _itemGroupPhotos.asStateFlow()

    private val _catalogFolders = MutableStateFlow<List<CatalogFolder>>(emptyList())
    val catalogFolders: StateFlow<List<CatalogFolder>> = _catalogFolders.asStateFlow()

    private val _stockMovements = MutableStateFlow<List<StockMovement>>(emptyList())
    val stockMovements: StateFlow<List<StockMovement>> = _stockMovements.asStateFlow()

    private val _orders = MutableStateFlow<List<Order>>(emptyList())
    val orders: StateFlow<List<Order>> = _orders.asStateFlow()

    private val _payments = MutableStateFlow<List<Payment>>(emptyList())
    val payments: StateFlow<List<Payment>> = _payments.asStateFlow()

    private val _staff = MutableStateFlow<List<StaffMember>>(emptyList())
    val staff: StateFlow<List<StaffMember>> = _staff.asStateFlow()

    @Volatile
    private var activeSessionRole: StaffRole? = null

    @Volatile
    private var activeSessionIsMainAdmin: Boolean = false

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _deletedEntries = MutableStateFlow<List<DeletedEntry>>(emptyList())
    val deletedEntries: StateFlow<List<DeletedEntry>> = _deletedEntries.asStateFlow()

    // --- DUAL ENGINE LIVE STATUS FLOWS ---

    val firebaseLive: StateFlow<Boolean> = FirestoreDualBridge.firebaseLive
    val firebaseStatus: StateFlow<CloudSyncStatus> = FirestoreDualBridge.firebaseStatus
    val firebaseQuotaExceeded: StateFlow<Boolean> = FirestoreDualBridge.firebaseQuotaExceeded
    val lastFirebaseError: StateFlow<String?> = FirestoreDualBridge.lastFirebaseError
    val supabaseRealtimeConnected: StateFlow<Boolean> = SupabaseRealtimeClient.isConnected

    private val _supabaseLive = MutableStateFlow(false)
    val supabaseLive: StateFlow<Boolean> = _supabaseLive.asStateFlow()

    private val _supabaseStatus = MutableStateFlow(
        if (SupabaseConfig.isConfigured) CloudSyncStatus.CONNECTING else CloudSyncStatus.OFFLINE_CACHE
    )
    val supabaseStatus: StateFlow<CloudSyncStatus> = _supabaseStatus.asStateFlow()

    private val _lastSupabaseError = MutableStateFlow<String?>(null)
    val lastSupabaseError: StateFlow<String?> = _lastSupabaseError.asStateFlow()

    private val _mysqlLive = MutableStateFlow(false)
    val mysqlLive: StateFlow<Boolean> = _mysqlLive.asStateFlow()

    private val _mysqlStatus = MutableStateFlow(
        if (MysqlConfig.isConfigured) CloudSyncStatus.CONNECTING else CloudSyncStatus.OFFLINE_CACHE
    )
    val mysqlStatus: StateFlow<CloudSyncStatus> = _mysqlStatus.asStateFlow()

    private val _syncStatus = MutableStateFlow(CloudSyncStatus.CONNECTING)
    val syncStatus: StateFlow<CloudSyncStatus> = _syncStatus.asStateFlow()

    private val _hasPendingLocalWrites = MutableStateFlow(false)
    val hasPendingLocalWrites: StateFlow<Boolean> = _hasPendingLocalWrites.asStateFlow()

    private val _hasPendingMysqlWrites = MutableStateFlow(false)

    private val _lastCloudSyncMillis = MutableStateFlow(0L)
    val lastCloudSyncMillis: StateFlow<Long> = _lastCloudSyncMillis.asStateFlow()

    private val _isUsingLocalCache = MutableStateFlow(true)
    val isUsingLocalCache: StateFlow<Boolean> = _isUsingLocalCache.asStateFlow()

    private val _statusTick = MutableStateFlow(0L)
    val statusTick: StateFlow<Long> = _statusTick.asStateFlow()

    fun generateId(prefix: String = "id"): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(18)}"

    fun ensureInitialized(context: Context) {
        val ctx = context.applicationContext
        if (appContext == null) {
            appContext = ctx
        }
        SupabaseConfig.init(ctx)
        FirestoreDualBridge.initContext(ctx)
        if (initJob != null) return
        synchronized(this) {
            if (initJob != null) return
            initJob = scope.launch {
                loadLocalOrMigrateFromCache(ctx)
                _initialized.value = true
                startDeleteRetryMonitor()
                refreshCombinedStatus()
                // Kick off initial cloud pulls in a detached coroutine so awaitInitialized()
                // returns immediately after local cache loads and never blocks app startup.
                scope.launch {
                    if (SupabaseConfig.isConfigured) {
                        syncWithSupabase(forceFullPull = true)
                    }
                    if (MysqlConfig.isConfigured) {
                        syncWithMysql(forceFullPull = true)
                    }
                    if (SupabaseConfig.isConfigured || MysqlConfig.isConfigured) {
                        startBackgroundPolling()
                    }
                    refreshCombinedStatus()
                }
            }
        }
    }

    suspend fun awaitInitialized(context: Context) {
        ensureInitialized(context)
        initJob?.join()
    }

    /**
     * Starts real-time streams on BOTH Firebase Firestore and Supabase PostgreSQL
     * for the signed-in user session.
     */
    fun startRealtimeSession(
        context: Context,
        uid: String,
        role: StaffRole,
        canViewPriceList: Boolean,
        isMainAdmin: Boolean = false
    ) {
        ensureInitialized(context)
        activeSessionRole = role
        activeSessionIsMainAdmin = isMainAdmin
        if (!isMainAdmin) {
            _deletedEntries.value = emptyList()
        }
        if (role == StaffRole.DELIVERY_BOY) {
            // Delivery Boys never delete orders; clear any stale local order tombstones so
            // orders reassigned back to this Delivery Boy are never blocked.
            deletionTombstones.keys
                .filter { it.startsWith("orders:") }
                .forEach { deletionTombstones.remove(it) }
            val dbEmail = currentDeliveryBoyEmailOrNull()
            if (dbEmail != null) {
                _orders.update { existing ->
                    existing.filter { it.deliveryBoyId.trim().lowercase(Locale.ROOT) == dbEmail }
                }
            }
        }
        startDeleteRetryMonitor()
        // 1. Start Firebase Firestore real-time listeners (role-scoped per firestore.rules)
        FirestoreDualBridge.startListeners(
            context = context.applicationContext,
            uid = uid,
            role = role,
            canViewPriceList = canViewPriceList,
            isMainAdmin = isMainAdmin,
            callbacks = object : FirestoreDualBridge.RealtimeCallbacks {
                override fun onParties(
                    items: List<Party>,
                    fromCache: Boolean,
                    quotaExceeded: Boolean,
                    removedIds: Set<String>,
                    isFullSnapshot: Boolean
                ) {
                    if (removedIds.isNotEmpty() && isFullSnapshot && !fromCache && !quotaExceeded) {
                        removedIds.forEach { handleRemoteFirebaseDeletion("parties", it) }
                    }
                    if (items.isNotEmpty()) {
                        mergeParties(items)
                        schedulePersist()
                    }
                    if (isFullSnapshot && !fromCache && !quotaExceeded) {
                        firebaseServerIds["parties"] = items.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                        reconcileMissingFromBothClouds("parties")
                    }
                    if (!fromCache && !quotaExceeded && pendingCloudDeletes.values.any { it.needsFirebase }) {
                        scope.launch { flushPendingDeletes() }
                    }
                    refreshCombinedStatus()
                }

                override fun onProducts(
                    items: List<Product>,
                    fromCache: Boolean,
                    quotaExceeded: Boolean,
                    removedIds: Set<String>,
                    isFullSnapshot: Boolean
                ) {
                    if (removedIds.isNotEmpty() && isFullSnapshot && !fromCache && !quotaExceeded) {
                        removedIds.forEach { handleRemoteFirebaseDeletion("products", it) }
                    }
                    if (items.isNotEmpty()) {
                        mergeProducts(items)
                        schedulePersist()
                    }
                    if (isFullSnapshot && !fromCache && !quotaExceeded) {
                        firebaseServerIds["products"] = items.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                        reconcileMissingFromBothClouds("products")
                    }
                    if (!fromCache && !quotaExceeded && pendingCloudDeletes.values.any { it.needsFirebase }) {
                        scope.launch { flushPendingDeletes() }
                    }
                    refreshCombinedStatus()
                }

                override fun onPriceListItems(
                    items: List<PriceListItem>,
                    fromCache: Boolean,
                    quotaExceeded: Boolean,
                    removedIds: Set<String>,
                    isFullSnapshot: Boolean
                ) {
                    if (removedIds.isNotEmpty() && isFullSnapshot && !fromCache && !quotaExceeded) {
                        removedIds.forEach { handleRemoteFirebaseDeletion("price_list_items", it) }
                    }
                    if (items.isNotEmpty()) {
                        mergePriceListItems(items)
                        schedulePersist()
                    }
                    if (isFullSnapshot && !fromCache && !quotaExceeded) {
                        firebaseServerIds["price_list_items"] = items.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                        reconcileMissingFromBothClouds("price_list_items")
                    }
                    if (!fromCache && !quotaExceeded && pendingCloudDeletes.values.any { it.needsFirebase }) {
                        scope.launch { flushPendingDeletes() }
                    }
                    refreshCombinedStatus()
                }

                override fun onItemGroupPhotos(
                    items: List<ItemGroupPhoto>,
                    fromCache: Boolean,
                    quotaExceeded: Boolean,
                    removedIds: Set<String>,
                    isFullSnapshot: Boolean
                ) {
                    // Saved group photos are protected and never deleted
                    if (items.isNotEmpty()) {
                        mergeItemGroupPhotos(items)
                        schedulePersist()
                    }
                    refreshCombinedStatus()
                }

                override fun onOrders(
                    items: List<Order>,
                    fromCache: Boolean,
                    quotaExceeded: Boolean,
                    removedIds: Set<String>,
                    isFullSnapshot: Boolean,
                    hasPendingWrites: Boolean
                ) {
                    val isDeliveryBoySession = activeSessionRole == StaffRole.DELIVERY_BOY
                    val isAuthoritativeServer = !fromCache && !hasPendingWrites && !quotaExceeded
                    if (removedIds.isNotEmpty() && !fromCache && !quotaExceeded) {
                        if (isDeliveryBoySession) {
                            // Do NOT markDeleted("orders", delId): the order may have been reassigned to
                            // another Delivery Boy (e.g. Sanjay -> Deepak) and could be reassigned back later.
                            var removedAny = false
                            removedIds.forEach { delId ->
                                if (removeFromLocalState("orders", delId)) removedAny = true
                            }
                            if (removedAny) schedulePersist()
                        } else if (isFullSnapshot) {
                            // Remove confirmed server deletions from local list without persisting a
                            // permanent order tombstone that could block valid orders on future syncs.
                            var removedAny = false
                            removedIds.forEach { delId ->
                                if (!isWithinLocalUpsertGrace("orders", delId) && removeFromLocalState("orders", delId)) {
                                    removedAny = true
                                }
                            }
                            if (removedAny) schedulePersist()
                        }
                    }
                    if (items.isNotEmpty()) {
                        mergeOrders(items, isAuthoritativeServer = isAuthoritativeServer)
                        schedulePersist()
                    }
                    if (isDeliveryBoySession && isFullSnapshot && !fromCache && !quotaExceeded) {
                        // Delivery Boy's Firestore query is the complete authoritative set of orders assigned to them.
                        // Immediately prune any order deleted by Staff/Admin or reassigned to another Delivery Boy.
                        val liveIds = items.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                        var prunedAny = false
                        val localIds = _orders.value.map { it.id }
                        for (localId in localIds) {
                            if (localId.isNotBlank() && localId !in liveIds && !isWithinLocalUpsertGrace("orders", localId)) {
                                if (removeFromLocalState("orders", localId)) prunedAny = true
                            }
                        }
                        if (prunedAny) schedulePersist()
                    } else if (isFullSnapshot && !fromCache && !quotaExceeded) {
                        firebaseServerIds["orders"] = items.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                        reconcileMissingFromBothClouds("orders")
                    }
                    if (!isDeliveryBoySession && !fromCache && !quotaExceeded && pendingCloudDeletes.values.any { it.needsFirebase }) {
                        scope.launch { flushPendingDeletes() }
                    }
                    refreshCombinedStatus()
                }

                override fun onPayments(
                    items: List<Payment>,
                    fromCache: Boolean,
                    quotaExceeded: Boolean,
                    removedIds: Set<String>,
                    isFullSnapshot: Boolean
                ) {
                    if (removedIds.isNotEmpty() && isFullSnapshot && !fromCache && !quotaExceeded) {
                        removedIds.forEach { handleRemoteFirebaseDeletion("payments", it) }
                    }
                    if (items.isNotEmpty()) {
                        mergePayments(items)
                        schedulePersist()
                    }
                    if (isFullSnapshot && !fromCache && !quotaExceeded) {
                        firebaseServerIds["payments"] = items.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                        reconcileMissingFromBothClouds("payments")
                    }
                    if (!fromCache && !quotaExceeded && pendingCloudDeletes.values.any { it.needsFirebase }) {
                        scope.launch { flushPendingDeletes() }
                    }
                    refreshCombinedStatus()
                }

                override fun onStaff(
                    items: List<StaffMember>,
                    fromCache: Boolean,
                    quotaExceeded: Boolean,
                    removedIds: Set<String>,
                    isFullSnapshot: Boolean
                ) {
                    if (removedIds.isNotEmpty() && isFullSnapshot && !fromCache && !quotaExceeded) {
                        removedIds.forEach { handleRemoteFirebaseDeletion("staff", it) }
                    }
                    if (items.isNotEmpty()) {
                        mergeStaff(items)
                        schedulePersist()
                    }
                    if (isFullSnapshot && !fromCache && !quotaExceeded) {
                        firebaseServerIds["staff"] = items.mapNotNull {
                            it.email.trim().lowercase(Locale.ROOT).takeIf(String::isNotBlank)
                        }.toSet()
                        reconcileMissingFromBothClouds("staff")
                    }
                    if (!fromCache && !quotaExceeded && pendingCloudDeletes.values.any { it.needsFirebase }) {
                        scope.launch { flushPendingDeletes() }
                    }
                    refreshCombinedStatus()
                }

                override fun onStockMovements(items: List<StockMovement>, fromCache: Boolean, quotaExceeded: Boolean) {
                    if (items.isNotEmpty()) {
                        mergeStockMovements(items)
                        schedulePersist()
                    }
                    refreshCombinedStatus()
                }

                override fun onChatMessages(
                    items: List<ChatMessage>,
                    fromCache: Boolean,
                    quotaExceeded: Boolean,
                    removedIds: Set<String>,
                    isFullSnapshot: Boolean
                ) {
                    if (removedIds.isNotEmpty() && !fromCache && !quotaExceeded) {
                        removedIds.forEach { handleRemoteFirebaseDeletion("chat_messages", it) }
                    }
                    if (items.isNotEmpty()) {
                        mergeChatMessages(items)
                        schedulePersist()
                    }
                    if (!fromCache && !quotaExceeded && pendingCloudDeletes.values.any { it.needsFirebase }) {
                        scope.launch { flushPendingDeletes() }
                    }
                    refreshCombinedStatus()
                }

                override fun onDeletedEntries(
                    items: List<DeletedEntry>,
                    fromCache: Boolean,
                    quotaExceeded: Boolean,
                    removedIds: Set<String>,
                    isFullSnapshot: Boolean
                ) {
                    if (!activeSessionIsMainAdmin) return
                    if (removedIds.isNotEmpty() && !fromCache && !quotaExceeded) {
                        removedIds.forEach { markDeleted("deleted_entries", it) }
                        _deletedEntries.update { list -> list.filterNot { it.id in removedIds } }
                    }
                    if (isFullSnapshot && !fromCache && !quotaExceeded) {
                        val liveIds = items.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                        _deletedEntries.update { current ->
                            val byId = LinkedHashMap<String, DeletedEntry>()
                            items.forEach { entry ->
                                if (entry.id.isNotBlank() && !isRecentlyDeleted("deleted_entries", entry.id)) {
                                    byId[entry.id] = entry
                                }
                            }
                            // Preserve brand-new locally archived entries still within grace window
                            current.forEach { existing ->
                                if (existing.id.isNotBlank() &&
                                    existing.id !in liveIds &&
                                    !isRecentlyDeleted("deleted_entries", existing.id) &&
                                    isWithinLocalUpsertGrace("deleted_entries", existing.id)
                                ) {
                                    byId[existing.id] = existing
                                }
                            }
                            byId.values.sortedByDescending { it.effectiveDeletedMillis() }
                        }
                        schedulePersist()
                    } else if (items.isNotEmpty()) {
                        _deletedEntries.update { current ->
                            val byId = LinkedHashMap<String, DeletedEntry>()
                            current.forEach { if (it.id.isNotBlank()) byId[it.id] = it }
                            items.forEach { entry ->
                                if (entry.id.isNotBlank() && !isRecentlyDeleted("deleted_entries", entry.id)) {
                                    byId[entry.id] = entry
                                }
                            }
                            byId.values.sortedByDescending { it.effectiveDeletedMillis() }
                        }
                        schedulePersist()
                    }
                    refreshCombinedStatus()
                }

                override fun onDeletedProductTombstones(ids: Set<String>, nameKeys: Set<String>) {
                    registerCloudProductTombstones(ids, nameKeys)
                }

                override fun onCatalogFolders(items: List<CatalogFolder>, removedIds: Set<String>) {
                    mergeCatalogFolders(items, removedIds)
                    schedulePersist()
                }
            }
        )

        // 2. Start Supabase Realtime WebSocket + polling fallback when configured
        if (SupabaseConfig.isConfigured) {
            SupabaseRealtimeClient.start { change ->
                scope.launch {
                    applySupabaseRealtimeEvent(change)
                }
            }
            scope.launch {
                syncWithSupabase(forceFullPull = true)
            }
        }
        // 3. Start MySQL live sync when configured
        if (MysqlConfig.isConfigured) {
            scope.launch {
                syncWithMysql(forceFullPull = true)
            }
        }
        if (SupabaseConfig.isConfigured || MysqlConfig.isConfigured) {
            startBackgroundPolling()
        }
        refreshCombinedStatus()
    }

    /**
     * Quota-safe delta refresh of recently updated orders on app resume (`ON_RESUME`).
     * Uses the latest local `updatedAt` timestamp so Admin devices consume only 0–2 Firestore reads
     * instead of re-downloading the entire historical orders collection on every resume.
     */
    fun refreshOrdersFromServerAsync(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastOrderServerRefreshMs < 30_000L) return
        if (FirestoreDualBridge.firebaseQuotaExceeded.value) return
        val uid = Firebase.auth.currentUser?.uid ?: return
        val role = activeSessionRole ?: return
        lastOrderServerRefreshMs = now
        val maxKnownUpdatedMs = if (role == StaffRole.ADMIN && _orders.value.size >= 15) {
            _orders.value.maxOfOrNull { tsMillis(it.updatedAt, it.createdAt) } ?: 0L
        } else {
            0L
        }
        scope.launch(Dispatchers.IO) {
            FirestoreDualBridge.pullServerOrdersOnly(
                uid = uid,
                role = role,
                sinceUpdatedMillis = maxKnownUpdatedMs
            ).onSuccess { serverOrders ->
                if (serverOrders.isNotEmpty()) {
                    mergeOrders(serverOrders, isAuthoritativeServer = true)
                    schedulePersist()
                }
                if (role == StaffRole.ADMIN && maxKnownUpdatedMs <= 0L) {
                    firebaseServerIds["orders"] = serverOrders.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                }
                refreshCombinedStatus()
            }
        }
    }

    fun stopRealtimeSession() {
        FirestoreDualBridge.stopListeners()
        SupabaseRealtimeClient.stop()
        pollJob?.cancel()
        pollJob = null
        deleteRetryJob?.cancel()
        deleteRetryJob = null
        reconnectFlushJob?.cancel()
        reconnectFlushJob = null
        firebaseServerIds.clear()
        supabaseServerIds.clear()
        mysqlServerIds.clear()
        activeSessionRole = null
        activeSessionIsMainAdmin = false
        _deletedEntries.value = emptyList()
        refreshCombinedStatus()
    }

    private fun refreshCombinedStatus() {
        val fbLive = FirestoreDualBridge.firebaseLive.value
        val sbLive = _supabaseLive.value || SupabaseRealtimeClient.isConnected.value
        val myLive = _mysqlLive.value
        if (SupabaseRealtimeClient.isConnected.value && !_supabaseLive.value) {
            _supabaseLive.value = true
            _supabaseStatus.value = CloudSyncStatus.LIVE_SYNCED
        }
        val anyLive = fbLive || sbLive || myLive
        val pending = _hasPendingLocalWrites.value || _hasPendingMysqlWrites.value
        _isUsingLocalCache.value = !anyLive
        _syncStatus.value = when {
            pending -> CloudSyncStatus.SYNCING_CHANGES
            anyLive -> CloudSyncStatus.LIVE_SYNCED
            FirestoreDualBridge.firebaseStatus.value == CloudSyncStatus.CONNECTING ||
                (SupabaseConfig.isConfigured && _supabaseStatus.value == CloudSyncStatus.CONNECTING) ||
                (MysqlConfig.isConfigured && _mysqlStatus.value == CloudSyncStatus.CONNECTING) -> CloudSyncStatus.CONNECTING
            else -> CloudSyncStatus.OFFLINE_CACHE
        }
        val latest = maxOf(
            _lastCloudSyncMillis.value,
            FirestoreDualBridge.lastFirebaseSyncMillis.value
        )
        if (latest > _lastCloudSyncMillis.value) {
            _lastCloudSyncMillis.value = latest
        }
        _statusTick.value = System.currentTimeMillis()
    }

    fun currentSnapshot(): FullDatabaseSnapshot = FullDatabaseSnapshot(
        parties = _parties.value.filterNot { isRecentlyDeleted("parties", it.id) },
        products = _products.value.filterNot { isPermanentlyDeletedProduct(it.id, normalizePriceListKey(it.name)) },
        priceListItems = _priceListItems.value.filterNot { isRecentlyDeleted("price_list_items", it.id) },
        itemGroupPhotos = _itemGroupPhotos.value,
        stockMovements = _stockMovements.value,
        orders = _orders.value.filterNot { isRecentlyDeleted("orders", it.id) },
        payments = _payments.value.filterNot { isRecentlyDeleted("payments", it.id) },
        staff = _staff.value.filterNot { isRecentlyDeleted("staff", it.email.trim().lowercase(Locale.ROOT)) },
        chatMessages = _chatMessages.value.filterNot { isRecentlyDeleted("chat_messages", it.id) }
    )

    // --- PERMANENT DELETION TOMBSTONES & CLOUD DELETE QUEUE ---

    fun hasDeletedProducts(): Boolean =
        permanentDeletedProductIds.isNotEmpty() || deletionTombstones.keys.any { it.startsWith("products:") }

    fun isPermanentlyDeletedProduct(productId: String, nameKey: String = ""): Boolean {
        val cleanId = productId.trim()
        if (cleanId.isNotBlank() && (
                MasterItemListImporter.isLegacyRetiredProductId(cleanId) ||
                    cleanId in permanentDeletedProductIds ||
                    isRecentlyDeleted("products", cleanId)
                )
        ) {
            return true
        }
        val cleanKey = nameKey.trim()
        if (cleanKey.isNotBlank() && cleanKey in permanentDeletedProductNameKeys) {
            return true
        }
        return false
    }

    fun registerCloudProductTombstones(ids: Set<String>, nameKeys: Set<String>) {
        var prunedAny = false
        ids.forEach { rawId ->
            val id = rawId.trim()
            if (id.isNotBlank()) {
                permanentDeletedProductIds.add(id)
                markDeleted("products", id)
                if (removeFromLocalState("products", id)) {
                    prunedAny = true
                }
            }
        }
        nameKeys.forEach { rawKey ->
            val key = rawKey.trim()
            if (key.isNotBlank()) {
                permanentDeletedProductNameKeys.add(key)
            }
        }
        if (prunedAny || ids.isNotEmpty()) {
            schedulePersist()
        }
    }

    private fun normalizeEntityId(collection: String, rawId: String): String =
        if (collection == "staff") rawId.trim().lowercase(Locale.ROOT) else rawId.trim()

    private fun markLocalUpsert(collection: String, rawId: String) {
        val id = normalizeEntityId(collection, rawId)
        if (id.isNotBlank()) {
            recentLocalUpserts["$collection:$id"] = System.currentTimeMillis()
        }
    }

    private fun isWithinLocalUpsertGrace(collection: String, rawId: String): Boolean {
        val id = normalizeEntityId(collection, rawId)
        if (id.isBlank()) return false
        val ts = recentLocalUpserts["$collection:$id"] ?: return false
        return System.currentTimeMillis() - ts < LOCAL_UPSERT_GRACE_MS
    }

    private fun markDeleted(collection: String, rawId: String) {
        val id = normalizeEntityId(collection, rawId)
        if (id.isBlank()) return
        val now = System.currentTimeMillis()
        val key = "$collection:$id"
        deletionTombstones[key] = now
        recentLocalUpserts.remove(key)
        if (deletionTombstones.size > MAX_TOMBSTONES) {
            val toDrop = deletionTombstones.entries
                .sortedBy { it.value }
                .take(deletionTombstones.size - MAX_TOMBSTONES)
            toDrop.forEach { deletionTombstones.remove(it.key) }
        }
    }

    private fun clearDeleted(collection: String, rawId: String) {
        val id = normalizeEntityId(collection, rawId)
        if (id.isNotBlank()) {
            val key = "$collection:$id"
            deletionTombstones.remove(key)
            pendingCloudDeletes.remove(key)
            lastStalePurgeAttempt.remove(key)
        }
    }

    private fun isOrderActivelyDeleting(id: String): Boolean {
        val key = "orders:$id"
        if (pendingCloudDeletes.containsKey(key)) return true
        return deletionTombstones.containsKey(key)
    }

    private fun isRecentlyDeleted(collection: String, rawId: String): Boolean {
        val id = normalizeEntityId(collection, rawId)
        if (id.isBlank()) return false
        if (collection == "orders") return isOrderActivelyDeleting(id)
        return deletionTombstones.containsKey("$collection:$id")
    }

    /** Public tombstone check used by FirestoreSyncProvider so cached snapshots never resurrect deleted items. */
    fun isTombstoned(collection: String, rawId: String): Boolean {
        val id = normalizeEntityId(collection, rawId)
        if (id.isBlank()) return false
        if (collection == "orders") return isOrderActivelyDeleting(id)
        if (collection == "products" && id in permanentDeletedProductIds) return true
        return deletionTombstones.containsKey("$collection:$id")
    }

    private fun removeFromLocalState(collection: String, rawId: String): Boolean {
        val id = normalizeEntityId(collection, rawId)
        if (id.isBlank() || collection == "item_group_photos") return false
        var removed = false
        when (collection) {
            "parties" -> _parties.update { list ->
                val next = list.filterNot { it.id == id }
                removed = next.size != list.size
                next
            }
            "products" -> _products.update { list ->
                val next = list.filterNot { it.id == id }
                removed = next.size != list.size
                next
            }
            "price_list_items" -> _priceListItems.update { list ->
                val next = list.filterNot { it.id == id }
                removed = next.size != list.size
                next
            }
            "orders" -> _orders.update { list ->
                val next = list.filterNot { it.id == id }
                removed = next.size != list.size
                next
            }
            "payments" -> _payments.update { list ->
                val next = list.filterNot { it.id == id }
                removed = next.size != list.size
                next
            }
            "staff" -> _staff.update { list ->
                val next = list.filterNot { it.email.trim().equals(id, ignoreCase = true) }
                removed = next.size != list.size
                next
            }
            "chat_messages" -> _chatMessages.update { list ->
                val next = list.filterNot { it.id == id }
                removed = next.size != list.size
                next
            }
        }
        return removed
    }

    private fun handleRemoteFirebaseDeletion(collection: String, rawId: String) {
        if (collection == "item_group_photos") return
        val id = normalizeEntityId(collection, rawId)
        if (id.isBlank()) return
        if (isWithinLocalUpsertGrace(collection, id)) {
            Log.w(TAG, "Ignoring remote Firebase deletion for $collection/$id during local upsert grace window")
            return
        }
        markDeleted(collection, id)
        removeFromLocalState(collection, id)
        if (SupabaseConfig.isConfigured || MysqlConfig.isConfigured) {
            val key = "$collection:$id"
            val existing = pendingCloudDeletes[key]
            pendingCloudDeletes[key] = PendingCloudDelete(
                collection = collection,
                id = id,
                needsFirebase = existing?.needsFirebase ?: false,
                needsSupabase = SupabaseConfig.isConfigured,
                needsMysql = MysqlConfig.isConfigured
            )
            scope.launch { performCloudDelete(collection, id) }
        }
        schedulePersist()
    }

    private fun handleRemoteSupabaseDeletion(collection: String, rawId: String) {
        if (collection == "item_group_photos") return
        val id = normalizeEntityId(collection, rawId)
        if (id.isBlank()) return
        if (isWithinLocalUpsertGrace(collection, id)) {
            Log.w(TAG, "Ignoring remote Supabase deletion for $collection/$id during local upsert grace window")
            return
        }
        markDeleted(collection, id)
        removeFromLocalState(collection, id)
        val key = "$collection:$id"
        val existing = pendingCloudDeletes[key]
        pendingCloudDeletes[key] = PendingCloudDelete(
            collection = collection,
            id = id,
            needsFirebase = true,
            needsSupabase = existing?.needsSupabase ?: false,
            needsMysql = MysqlConfig.isConfigured
        )
        schedulePersist()
        scope.launch { performCloudDelete(collection, id) }
    }

    /**
     * Reconciles cross-device permanent deletions:
     * - When BOTH Firebase and Supabase report full authoritative snapshots, any local record
     *   absent from BOTH clouds (and not created locally in the last 60s) was permanently deleted
     *   elsewhere, so prune it locally and tombstone it.
     * - When Supabase is not configured (Firebase-only mode), prune local records absent from
     *   Firebase's full server snapshot (excluding 60s local upsert grace window).
     */
    private fun reconcileMissingFromBothClouds(collection: String) {
        // LAW: Orders and Delivered Orders must NEVER be auto-pruned or auto-deleted by cloud sync
        // reconciliation (protects against offline delays, partial snapshots, or backend glitches).
        if (collection == "orders") return
        if (collection == "item_group_photos" || collection == "chat_messages" || collection == "stock_movements") return
        if (_hasPendingLocalWrites.value) return
        if (FirestoreDualBridge.firebaseQuotaExceeded.value) return
        if (pendingCloudDeletes.values.any { it.collection == collection }) return

        val fbIds = firebaseServerIds[collection] ?: return
        val sbIds = supabaseServerIds[collection]
        val liveCloudIds: Set<String> = when {
            // Firebase Firestore is authoritative for the products catalog so stale Supabase rows
            // or stale device caches can never resurrect deleted/replaced old catalog items.
            collection == "products" -> fbIds
            SupabaseConfig.isConfigured -> {
                if (sbIds == null) return
                fbIds + sbIds
            }
            else -> fbIds
        }

        val localIds: List<String> = when (collection) {
            "parties" -> _parties.value.map { it.id }
            "products" -> _products.value.map { it.id }
            "price_list_items" -> _priceListItems.value.map { it.id }
            "payments" -> _payments.value.map { it.id }
            "staff" -> _staff.value.map { it.email.trim().lowercase(Locale.ROOT) }
            else -> return
        }
        // Guard against transient empty cloud snapshots wiping local records
        if (liveCloudIds.isEmpty() && localIds.isNotEmpty() && collection != "products") return

        var prunedAny = false
        for (rawId in localIds) {
            val id = normalizeEntityId(collection, rawId)
            if (id.isBlank()) continue
            if (id !in liveCloudIds && !isWithinLocalUpsertGrace(collection, id)) {
                markDeleted(collection, id)
                if (collection == "products") {
                    permanentDeletedProductIds.add(id)
                    if (SupabaseConfig.isConfigured || MysqlConfig.isConfigured) {
                        scheduleStaleCloudPurge("products", id)
                    }
                }
                if (removeFromLocalState(collection, id)) {
                    prunedAny = true
                }
            }
        }
        if (prunedAny) {
            Log.i(TAG, "Pruned locally deleted $collection records missing from authoritative cloud")
            schedulePersist()
        }
    }

    private fun scheduleStaleCloudPurge(collection: String, rawId: String) {
        if (collection == "item_group_photos") return
        val id = normalizeEntityId(collection, rawId)
        if (id.isBlank()) return
        val key = "$collection:$id"
        val now = System.currentTimeMillis()
        val prevAttempt = lastStalePurgeAttempt[key] ?: 0L
        if (now - prevAttempt < STALE_PURGE_COOLDOWN_MS) return
        lastStalePurgeAttempt[key] = now
        pendingCloudDeletes[key] = PendingCloudDelete(
            collection = collection,
            id = id,
            needsFirebase = true,
            needsSupabase = SupabaseConfig.isConfigured,
            needsMysql = MysqlConfig.isConfigured
        )
        scope.launch {
            performCloudDelete(collection, id)
        }
    }

    private suspend fun performFirebaseDelete(collection: String, id: String): Result<Unit> =
        try {
            when (collection) {
                "parties" -> FirestoreDualBridge.deleteParty(id)
                "products" -> FirestoreDualBridge.deleteProduct(id)
                "price_list_items" -> FirestoreDualBridge.deletePriceListItem(id)
                "item_group_photos" -> FirestoreDualBridge.deleteItemGroupPhoto(id)
                "orders" -> FirestoreDualBridge.deleteOrder(id)
                "payments" -> FirestoreDualBridge.deletePayment(id)
                "staff" -> FirestoreDualBridge.deleteStaff(id)
                "chat_messages" -> FirestoreDualBridge.deleteChatMessage(id)
                else -> Result.success(Unit)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Result.failure(ex)
        }

    private suspend fun performSupabaseDelete(collection: String, id: String): Result<Unit> {
        if (!SupabaseConfig.isConfigured) return Result.success(Unit)
        val (table, col) = when (collection) {
            "parties" -> "bd_parties" to "id"
            "products" -> "bd_products" to "id"
            "price_list_items" -> "bd_price_list_items" to "id"
            "item_group_photos" -> "bd_item_group_photos" to "id"
            "orders" -> "bd_orders" to "id"
            "payments" -> "bd_payments" to "id"
            "staff" -> "bd_staff" to "email"
            "chat_messages" -> "bd_chat_messages" to "id"
            else -> return Result.success(Unit)
        }
        return try {
            SupabaseClient.deleteRow(table, col, id)
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Result.failure(ex)
        }
    }

    private suspend fun performMysqlDelete(collection: String, id: String): Result<Unit> {
        if (!MysqlConfig.isConfigured) return Result.success(Unit)
        val table = when (collection) {
            "parties" -> "bd_parties"
            "products" -> "bd_products"
            "price_list_items" -> "bd_price_list_items"
            "orders" -> "bd_orders"
            "payments" -> "bd_payments"
            "staff" -> "bd_staff"
            "chat_messages" -> "bd_chat_messages"
            else -> return Result.success(Unit)
        }
        return try {
            MysqlClient.deleteRow(table, id)
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Result.failure(ex)
        }
    }

    private suspend fun performCloudDelete(collection: String, rawId: String): DualDeleteResult = coroutineScope {
        val id = normalizeEntityId(collection, rawId)
        val key = "$collection:$id"
        val current = pendingCloudDeletes[key] ?: PendingCloudDelete(
            collection = collection,
            id = id,
            needsFirebase = true,
            needsSupabase = SupabaseConfig.isConfigured,
            needsMysql = MysqlConfig.isConfigured
        )
        val fbJob = if (current.needsFirebase) {
            async(Dispatchers.IO) {
                val first = performFirebaseDelete(collection, id)
                if (first.isSuccess || FirestoreDualBridge.firebaseQuotaExceeded.value) {
                    first
                } else {
                    delay(450L)
                    performFirebaseDelete(collection, id)
                }
            }
        } else {
            null
        }
        val sbJob = if (current.needsSupabase && SupabaseConfig.isConfigured) {
            async(Dispatchers.IO) {
                val first = performSupabaseDelete(collection, id)
                if (first.isSuccess) {
                    first
                } else {
                    delay(450L)
                    performSupabaseDelete(collection, id)
                }
            }
        } else {
            null
        }
        val myJob = if (current.needsMysql && MysqlConfig.isConfigured) {
            async(Dispatchers.IO) {
                val first = performMysqlDelete(collection, id)
                if (first.isSuccess) {
                    first
                } else {
                    delay(450L)
                    performMysqlDelete(collection, id)
                }
            }
        } else {
            null
        }

        val fbRes = fbJob?.await()
        val sbRes = sbJob?.await()
        val myRes = myJob?.await()
        val fbOk = fbRes?.isSuccess ?: true
        val sbOk = sbRes?.isSuccess ?: true
        val myOk = myRes?.isSuccess ?: true

        val stillNeedsFb = current.needsFirebase && !fbOk
        val stillNeedsSb = current.needsSupabase && SupabaseConfig.isConfigured && !sbOk
        val stillNeedsMy = current.needsMysql && MysqlConfig.isConfigured && !myOk

        if (!stillNeedsFb && !stillNeedsSb && !stillNeedsMy) {
            pendingCloudDeletes.remove(key)
        } else {
            pendingCloudDeletes[key] = current.copy(
                needsFirebase = stillNeedsFb,
                needsSupabase = stillNeedsSb,
                needsMysql = stillNeedsMy
            )
            if (stillNeedsSb) {
                _hasPendingLocalWrites.value = true
            }
            if (stillNeedsMy) {
                _hasPendingMysqlWrites.value = true
            }
            Log.w(
                TAG,
                "Queued retry for permanent delete $key (fbPending=$stillNeedsFb, sbPending=$stillNeedsSb, myPending=$stillNeedsMy)"
            )
        }

        if (SupabaseConfig.isConfigured && current.needsSupabase) {
            if (sbOk) {
                _supabaseLive.value = true
                _supabaseStatus.value = CloudSyncStatus.LIVE_SYNCED
                _lastCloudSyncMillis.value = System.currentTimeMillis()
            } else {
                _supabaseLive.value = false
                _supabaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
            }
        }
        if (MysqlConfig.isConfigured && current.needsMysql) {
            if (myOk) {
                _mysqlLive.value = true
                _mysqlStatus.value = CloudSyncStatus.LIVE_SYNCED
                _lastCloudSyncMillis.value = System.currentTimeMillis()
            } else {
                _mysqlLive.value = false
                _mysqlStatus.value = CloudSyncStatus.OFFLINE_CACHE
            }
        }
        if (current.needsFirebase && fbOk) {
            _lastCloudSyncMillis.value = System.currentTimeMillis()
        }
        schedulePersist()
        refreshCombinedStatus()
        DualDeleteResult(
            firebaseOk = fbOk,
            supabaseOk = sbOk,
            firebaseError = fbRes?.exceptionOrNull()?.message,
            supabaseError = sbRes?.exceptionOrNull()?.message,
            mysqlOk = myOk,
            mysqlError = myRes?.exceptionOrNull()?.message
        )
    }

    private suspend fun executePermanentDelete(collection: String, rawId: String): DualDeleteResult {
        val id = normalizeEntityId(collection, rawId)
        if (id.isBlank()) return DualDeleteResult(firebaseOk = true, supabaseOk = true, mysqlOk = true)
        val key = "$collection:$id"
        markDeleted(collection, id)
        firebaseServerIds[collection] = firebaseServerIds[collection].orEmpty() - id
        supabaseServerIds[collection] = supabaseServerIds[collection].orEmpty() - id
        mysqlServerIds[collection] = mysqlServerIds[collection].orEmpty() - id
        // Evict immediately from Firestore local cache observers so deleted record never flickers back
        FirestoreSyncProvider.notifyLocalDeletion(collection, id)
        pendingCloudDeletes[key] = PendingCloudDelete(
            collection = collection,
            id = id,
            needsFirebase = true,
            needsSupabase = SupabaseConfig.isConfigured,
            needsMysql = MysqlConfig.isConfigured
        )
        persistNow()
        val deleteDeferred = scope.async(Dispatchers.IO) {
            performCloudDelete(collection, id)
        }
        return withTimeoutOrNull(6_000L) {
            deleteDeferred.await()
        } ?: DualDeleteResult(
            firebaseOk = true,
            supabaseOk = true,
            mysqlOk = true
        )
    }

    suspend fun flushPendingDeletes() {
        val snapshot = pendingCloudDeletes.values.toList()
        if (snapshot.isEmpty()) return
        for (entry in snapshot) {
            performCloudDelete(entry.collection, entry.id)
        }
    }

    private fun startDeleteRetryMonitor() {
        if (deleteRetryJob?.isActive != true) {
            deleteRetryJob = scope.launch {
                while (isActive) {
                    delay(DELETE_RETRY_INTERVAL_MS)
                    if (pendingCloudDeletes.isNotEmpty()) {
                        try {
                            flushPendingDeletes()
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (ex: Exception) {
                            Log.d(TAG, "Pending delete retry tick skipped: ${ex.message}")
                        }
                    }
                }
            }
        }
        if (reconnectFlushJob?.isActive != true) {
            reconnectFlushJob = scope.launch {
                launch {
                    FirestoreDualBridge.firebaseLive.collect { isLive ->
                        if (isLive && pendingCloudDeletes.values.any { it.needsFirebase }) {
                            flushPendingDeletes()
                        }
                    }
                }
                launch {
                    SupabaseRealtimeClient.isConnected.collect { isConnected ->
                        if (isConnected && pendingCloudDeletes.values.any { it.needsSupabase }) {
                            flushPendingDeletes()
                        }
                    }
                }
            }
        }
    }

    // --- CONFLICT-SAFE MERGE HELPERS ---

    private fun tsMillis(updated: Timestamp?, created: Timestamp?): Long =
        maxOf(updated?.toDate()?.time ?: 0L, created?.toDate()?.time ?: 0L)

    private fun mergeParties(incoming: List<Party>) {
        _parties.update { existing ->
            val map = LinkedHashMap<String, Party>(existing.size + incoming.size)
            existing.forEach { if (it.id.isNotBlank() && !isRecentlyDeleted("parties", it.id)) map[it.id] = it }
            incoming.forEach { item ->
                if (item.id.isBlank()) return@forEach
                if (isRecentlyDeleted("parties", item.id)) {
                    scheduleStaleCloudPurge("parties", item.id)
                    return@forEach
                }
                val prev = map[item.id]
                if (prev == null || tsMillis(item.updatedAt, item.createdAt) >= tsMillis(prev.updatedAt, prev.createdAt)) {
                    map[item.id] = item
                }
            }
            map.values.toList()
        }
    }

    private fun mergeProducts(incoming: List<Product>) {
        _products.update { existing ->
            val map = LinkedHashMap<String, Product>(existing.size + incoming.size)
            existing.forEach {
                val nk = normalizePriceListKey(it.name)
                if (it.id.isNotBlank() && !isPermanentlyDeletedProduct(it.id, nk)) {
                    map[it.id] = it
                }
            }
            incoming.forEach { item ->
                if (item.id.isBlank()) return@forEach
                val nk = normalizePriceListKey(item.name)
                if (isPermanentlyDeletedProduct(item.id, nk)) {
                    scheduleStaleCloudPurge("products", item.id)
                    return@forEach
                }
                val prev = map[item.id]
                if (prev == null) {
                    map[item.id] = item
                } else if (tsMillis(item.updatedAt, item.createdAt) >= tsMillis(prev.updatedAt, prev.createdAt)) {
                    // Never allow sync to wipe a previously saved product photo
                    map[item.id] = item.copy(
                        photoBase64 = item.photoBase64.ifBlank { prev.photoBase64 }
                    )
                } else if (prev.photoBase64.isBlank() && item.photoBase64.isNotBlank()) {
                    map[item.id] = prev.copy(photoBase64 = item.photoBase64)
                }
            }
            map.values.toList()
        }
    }

    private fun mergePriceListItems(incoming: List<PriceListItem>) {
        _priceListItems.update { existing ->
            val map = LinkedHashMap<String, PriceListItem>(existing.size + incoming.size)
            existing.forEach { if (it.id.isNotBlank() && !isRecentlyDeleted("price_list_items", it.id)) map[it.id] = it }
            incoming.forEach { item ->
                if (item.id.isBlank()) return@forEach
                if (isRecentlyDeleted("price_list_items", item.id)) {
                    scheduleStaleCloudPurge("price_list_items", item.id)
                    return@forEach
                }
                val prev = map[item.id]
                if (prev == null) {
                    map[item.id] = item
                } else if (tsMillis(item.updatedAt, item.createdAt) >= tsMillis(prev.updatedAt, prev.createdAt)) {
                    // Never allow sync to wipe a previously saved price list photo
                    map[item.id] = item.copy(
                        photoBase64 = item.photoBase64.ifBlank { prev.photoBase64 }
                    )
                } else if (prev.photoBase64.isBlank() && item.photoBase64.isNotBlank()) {
                    map[item.id] = prev.copy(photoBase64 = item.photoBase64)
                }
            }
            map.values.toList()
        }
    }

    private fun mergeItemGroupPhotos(incoming: List<ItemGroupPhoto>) {
        _itemGroupPhotos.update { existing ->
            val map = LinkedHashMap<String, ItemGroupPhoto>(existing.size + incoming.size)
            existing.forEach {
                val key = it.effectiveKey()
                if (key.isNotBlank() && it.photoBase64.isNotBlank()) map[key] = it.copy(id = key)
            }
            incoming.forEach { item ->
                val key = item.effectiveKey()
                if (key.isBlank()) return@forEach
                val prev = map[key]
                if (prev == null) {
                    if (item.photoBase64.isNotBlank()) {
                        map[key] = item.copy(id = key)
                    }
                } else if (tsMillis(item.updatedAt, item.createdAt) >= tsMillis(prev.updatedAt, prev.createdAt)) {
                    map[key] = item.copy(
                        id = key,
                        photoBase64 = item.photoBase64.ifBlank { prev.photoBase64 }
                    )
                } else if (prev.photoBase64.isBlank() && item.photoBase64.isNotBlank()) {
                    map[key] = prev.copy(photoBase64 = item.photoBase64)
                }
            }
            map.values.toList()
        }
    }

    private fun mergeCatalogFolders(incoming: List<CatalogFolder>, removedIds: Set<String> = emptySet()) {
        _catalogFolders.update { existing ->
            val map = LinkedHashMap<String, CatalogFolder>(existing.size + incoming.size)
            existing.forEach { folder ->
                val norm = folder.normalizedPath()
                val docId = folder.effectiveId()
                if (norm.isNotBlank() && docId !in removedIds && !isRecentlyDeleted("catalog_folders", docId)) {
                    map[docId] = folder.copy(id = docId, path = norm)
                }
            }
            incoming.forEach { folder ->
                val norm = folder.normalizedPath()
                val docId = folder.effectiveId()
                if (norm.isNotBlank() && docId !in removedIds && !isRecentlyDeleted("catalog_folders", docId)) {
                    map[docId] = folder.copy(id = docId, path = norm)
                }
            }
            map.values.sortedBy { it.path.lowercase(Locale.ROOT) }
        }
    }

    private fun mergeStockMovements(incoming: List<StockMovement>) {
        _stockMovements.update { existing ->
            val map = LinkedHashMap<String, StockMovement>(existing.size + incoming.size)
            existing.forEach { if (it.id.isNotBlank()) map[it.id] = it }
            incoming.forEach { item -> if (item.id.isNotBlank()) map[item.id] = item }
            map.values.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }.take(300)
        }
    }

    private fun currentDeliveryBoyEmailOrNull(): String? {
        if (activeSessionRole != StaffRole.DELIVERY_BOY) return null
        return Firebase.auth.currentUser?.email?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
    }

    private fun isWithinActiveLocalOrderWrite(orderId: String): Boolean {
        val key = "orders:${orderId.trim()}"
        val ts = recentLocalUpserts[key] ?: return false
        return (System.currentTimeMillis() - ts) < 6_000L
    }

    private fun mergeOrders(incoming: List<Order>, isAuthoritativeServer: Boolean = false) {
        val deliveryBoyEmail = currentDeliveryBoyEmailOrNull()
        _orders.update { existing ->
            val map = LinkedHashMap<String, Order>(existing.size + incoming.size)
            existing.forEach { order ->
                if (order.id.isBlank()) return@forEach
                if (deliveryBoyEmail == null && isRecentlyDeleted("orders", order.id)) return@forEach
                if (deliveryBoyEmail != null &&
                    order.deliveryBoyId.trim().lowercase(Locale.ROOT) != deliveryBoyEmail &&
                    !isWithinLocalUpsertGrace("orders", order.id)
                ) {
                    return@forEach
                }
                map[order.id] = order
            }
            incoming.forEach { item ->
                if (item.id.isBlank()) return@forEach
                if (deliveryBoyEmail != null) {
                    val assignedEmail = item.deliveryBoyId.trim().lowercase(Locale.ROOT)
                    if (assignedEmail != deliveryBoyEmail) {
                        // Order was unassigned or reassigned to another Delivery Boy (e.g. Sanjay -> Deepak)
                        if (!isWithinLocalUpsertGrace("orders", item.id)) {
                            map.remove(item.id)
                        }
                        return@forEach
                    }
                } else if (isRecentlyDeleted("orders", item.id)) {
                    // Only skip while an explicit local delete is actively completing; NEVER auto-purge
                    // existing server orders from stale tombstones (Order Protection Law).
                    return@forEach
                }
                val prev = map[item.id]
                if (prev == null) {
                    map[item.id] = item
                } else {
                    // Always preserve all previously saved photos across dual-cloud merges (never delete photos)
                    val mergedPhotos = (prev.allPhotosBase64() + item.allPhotosBase64())
                        .filter { it.isNotBlank() }
                        .distinct()
                        .take(OrderPhotoHelper.MAX_ORDER_PHOTOS)
                    val incomingTs = tsMillis(item.updatedAt, item.createdAt)
                    val prevTs = tsMillis(prev.updatedAt, prev.createdAt)
                    val isPendingLocal = item.id in pendingFirebaseOrderIds || isWithinActiveLocalOrderWrite(item.id)
                    val winner = when {
                        // Authoritative Firebase server snapshot ALWAYS wins once any local write has settled,
                        // eliminating clock-skew conflicts so every phone shows identical order details.
                        isAuthoritativeServer && !isPendingLocal -> item
                        isWithinLocalUpsertGrace("orders", item.id) && incomingTs <= prevTs + 10_000L -> prev
                        incomingTs >= prevTs -> item
                        else -> prev
                    }
                    val preservedFirmId = winner.resolvedFirmId().ifBlank { prev.resolvedFirmId() }
                    map[item.id] = winner.copy(
                        firmId = preservedFirmId,
                        photoBase64 = mergedPhotos.firstOrNull().orEmpty(),
                        photoBase64List = mergedPhotos
                    )
                }
            }
            map.values.toList()
        }
    }

    private fun mergePayments(incoming: List<Payment>) {
        _payments.update { existing ->
            val map = LinkedHashMap<String, Payment>(existing.size + incoming.size)
            existing.forEach { if (it.id.isNotBlank() && !isRecentlyDeleted("payments", it.id)) map[it.id] = it }
            incoming.forEach { item ->
                if (item.id.isBlank()) return@forEach
                if (isRecentlyDeleted("payments", item.id)) {
                    scheduleStaleCloudPurge("payments", item.id)
                    return@forEach
                }
                val prev = map[item.id]
                if (prev == null || tsMillis(item.updatedAt, item.createdAt) >= tsMillis(prev.updatedAt, prev.createdAt)) {
                    map[item.id] = item
                }
            }
            map.values.toList()
        }
    }

    private fun mergeStaff(incoming: List<StaffMember>) {
        _staff.update { existing ->
            val map = LinkedHashMap<String, StaffMember>(existing.size + incoming.size)
            existing.forEach {
                val key = it.email.trim().lowercase(Locale.ROOT)
                if (key.isNotBlank() && !isRecentlyDeleted("staff", key)) map[key] = it.copy(id = key, email = key)
            }
            incoming.forEach { item ->
                val key = item.email.trim().lowercase(Locale.ROOT)
                if (key.isBlank()) return@forEach
                if (isRecentlyDeleted("staff", key)) {
                    scheduleStaleCloudPurge("staff", key)
                    return@forEach
                }
                val prev = map[key]
                if (prev == null || tsMillis(item.updatedAt, item.createdAt) >= tsMillis(prev.updatedAt, prev.createdAt)) {
                    map[key] = item.copy(id = key, email = key)
                }
            }
            map.values.toList()
        }
    }

    private fun mergeChatMessages(incoming: List<ChatMessage>) {
        _chatMessages.update { existing ->
            val map = LinkedHashMap<String, ChatMessage>(existing.size + incoming.size)
            existing.forEach { if (it.id.isNotBlank() && !isRecentlyDeleted("chat_messages", it.id)) map[it.id] = it }
            incoming.forEach { item ->
                if (item.id.isBlank()) return@forEach
                if (isRecentlyDeleted("chat_messages", item.id)) {
                    scheduleStaleCloudPurge("chat_messages", item.id)
                    return@forEach
                }
                val prev = map[item.id]
                if (prev == null) {
                    map[item.id] = item
                } else {
                    // Prefer the message copy that has fresher seen state or newer timestamp
                    val chosen = if (item.seenByUids != prev.seenByUids && item.seenByUids.size >= prev.seenByUids.size) {
                        item
                    } else if (item.createdMillis() >= prev.createdMillis()) {
                        item.copy(
                            seenByUids = if (item.seenByUids.isEmpty() && prev.seenByUids.isNotEmpty()) prev.seenByUids else item.seenByUids,
                            seenByNames = if (item.seenByNames.isEmpty() && prev.seenByNames.isNotEmpty()) prev.seenByNames else item.seenByNames
                        )
                    } else {
                        prev
                    }
                    val preservedPhoto = chosen.photoBase64.ifBlank { prev.photoBase64.ifBlank { item.photoBase64 } }
                    map[item.id] = chosen.copy(photoBase64 = preservedPhoto)
                }
            }
            map.values.sortedWith(compareBy<ChatMessage> { it.createdMillis() }.thenBy { it.id }).takeLast(300)
        }
    }

    // --- SUPABASE REALTIME EVENT HANDLER (<1s LATENCY) ---

    private fun applySupabaseRealtimeEvent(change: SupabaseTableChange) {
        val isDelete = change.eventType == "DELETE"
        val rec = change.record
        val oldRec = change.oldRecord
        val idKey = if (change.table == "bd_staff") "email" else "id"
        val deletedId = oldRec?.optString(idKey, "").orEmpty()
            .ifBlank { rec?.optString(idKey, "").orEmpty() }
            .trim()

        when (change.table) {
            "bd_parties" -> {
                if (isDelete && deletedId.isNotBlank()) {
                    handleRemoteSupabaseDeletion("parties", deletedId)
                } else if (rec != null) {
                    SupabaseClient.jsonToParty(rec)?.let { mergeParties(listOf(it)) }
                }
            }
            "bd_products" -> {
                if (isDelete && deletedId.isNotBlank()) {
                    handleRemoteSupabaseDeletion("products", deletedId)
                } else if (rec != null) {
                    SupabaseClient.jsonToProduct(rec)?.let { mergeProducts(listOf(it)) }
                }
            }
            "bd_price_list_items" -> {
                if (isDelete && deletedId.isNotBlank()) {
                    handleRemoteSupabaseDeletion("price_list_items", deletedId)
                } else if (rec != null) {
                    SupabaseClient.jsonToPriceListItem(rec)?.let { mergePriceListItems(listOf(it)) }
                }
            }
            "bd_item_group_photos" -> {
                // Saved group photos are protected and cannot be deleted
                if (!isDelete && rec != null) {
                    SupabaseClient.jsonToGroupPhoto(rec)?.let { mergeItemGroupPhotos(listOf(it)) }
                }
            }
            "bd_stock_movements" -> {
                if (rec != null) {
                    SupabaseClient.jsonToStockMovement(rec)?.let { mergeStockMovements(listOf(it)) }
                }
            }
            "bd_orders" -> {
                if (isDelete && deletedId.isNotBlank()) {
                    if (activeSessionRole == StaffRole.DELIVERY_BOY) {
                        removeFromLocalState("orders", deletedId)
                    } else {
                        handleRemoteSupabaseDeletion("orders", deletedId)
                    }
                } else if (rec != null) {
                    SupabaseClient.jsonToOrder(rec)?.let { mergeOrders(listOf(it)) }
                }
            }
            "bd_payments" -> {
                if (isDelete && deletedId.isNotBlank()) {
                    handleRemoteSupabaseDeletion("payments", deletedId)
                } else if (rec != null) {
                    SupabaseClient.jsonToPayment(rec)?.let { mergePayments(listOf(it)) }
                }
            }
            "bd_staff" -> {
                if (isDelete && deletedId.isNotBlank()) {
                    handleRemoteSupabaseDeletion("staff", deletedId)
                } else if (rec != null) {
                    SupabaseClient.jsonToStaff(rec)?.let { mergeStaff(listOf(it)) }
                }
            }
            "bd_chat_messages" -> {
                if (isDelete && deletedId.isNotBlank()) {
                    handleRemoteSupabaseDeletion("chat_messages", deletedId)
                } else if (rec != null) {
                    SupabaseClient.jsonToChatMessage(rec)?.let { mergeChatMessages(listOf(it)) }
                }
            }
        }
        _supabaseLive.value = true
        _supabaseStatus.value = CloudSyncStatus.LIVE_SYNCED
        _lastCloudSyncMillis.value = System.currentTimeMillis()
        schedulePersist()
        refreshCombinedStatus()
    }

    // --- SUPABASE BACKGROUND POLLING FALLBACK + TWO-WAY DUAL SYNC ---

    private fun startBackgroundPolling() {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            var tick = 0
            while (isActive && (SupabaseConfig.isConfigured || MysqlConfig.isConfigured)) {
                delay(FAST_POLL_INTERVAL_MS)
                tick++
                try {
                    if (pendingCloudDeletes.isNotEmpty()) {
                        flushPendingDeletes()
                    }
                    if (SupabaseConfig.isConfigured) {
                        if (_hasPendingLocalWrites.value) {
                            flushPendingToSupabase()
                        } else if (tick % FULL_POLL_EVERY_N_TICKS == 0) {
                            syncWithSupabase(forceFullPull = true)
                        } else if (!SupabaseRealtimeClient.isConnected.value) {
                            // When Realtime WebSocket isn't active yet, poll orders & chat fast
                            refreshRecentOrdersAndChat()
                        }
                    }
                    if (MysqlConfig.isConfigured) {
                        if (_hasPendingMysqlWrites.value) {
                            flushPendingToMysql()
                        } else if (tick % FULL_POLL_EVERY_N_TICKS == 0) {
                            syncWithMysql(forceFullPull = true)
                        } else {
                            refreshRecentOrdersAndChatFromMysql()
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (ex: Exception) {
                    Log.d(TAG, "Cloud poll tick skipped: ${ex.message}")
                }
            }
        }
    }

    private fun recordTimestampMillis(
        updatedAt: Timestamp?,
        createdAt: Timestamp?,
        fallbackMillis: Long = 0L
    ): Long = updatedAt?.toDate()?.time?.takeIf { it > 0L }
        ?: createdAt?.toDate()?.time?.takeIf { it > 0L }
        ?: fallbackMillis

    /**
     * Computes records in [local] (which includes merged Firebase + local offline writes)
     * that are missing from or strictly newer than [remote] so two-way Firebase <-> Supabase
     * sync pushes all missing/updated records instead of skipping non-empty databases.
     */
    private fun buildSupabaseDeltaSnapshot(
        local: FullDatabaseSnapshot,
        remote: FullDatabaseSnapshot
    ): FullDatabaseSnapshot {
        val toleranceMs = 2_000L

        val remoteParties = remote.parties.associateBy { it.id }
        val deltaParties = local.parties.filter { p ->
            p.id.isNotBlank() && p.name.isNotBlank() && (
                remoteParties[p.id] == null ||
                    recordTimestampMillis(p.updatedAt, p.createdAt) >
                    recordTimestampMillis(remoteParties[p.id]?.updatedAt, remoteParties[p.id]?.createdAt) + toleranceMs
                )
        }

        val remoteProducts = remote.products.associateBy { it.id }
        val deltaProducts = local.products.filter { p ->
            p.id.isNotBlank() && p.name.isNotBlank() &&
                !isPermanentlyDeletedProduct(p.id, normalizePriceListKey(p.name)) && (
                remoteProducts[p.id] == null ||
                    recordTimestampMillis(p.updatedAt, p.createdAt) >
                    recordTimestampMillis(remoteProducts[p.id]?.updatedAt, remoteProducts[p.id]?.createdAt) + toleranceMs
                )
        }

        val remotePriceList = remote.priceListItems.associateBy { it.id }
        val deltaPriceList = local.priceListItems.filter { item ->
            item.id.isNotBlank() && item.name.isNotBlank() && (
                remotePriceList[item.id] == null ||
                    recordTimestampMillis(item.updatedAt, item.createdAt) >
                    recordTimestampMillis(remotePriceList[item.id]?.updatedAt, remotePriceList[item.id]?.createdAt) + toleranceMs
                )
        }

        val remotePhotos = remote.itemGroupPhotos.associateBy { it.effectiveKey() }
        val deltaPhotos = local.itemGroupPhotos.filter { photo ->
            photo.hasPhoto() && (
                remotePhotos[photo.effectiveKey()] == null ||
                    recordTimestampMillis(photo.updatedAt, photo.createdAt) >
                    recordTimestampMillis(remotePhotos[photo.effectiveKey()]?.updatedAt, remotePhotos[photo.effectiveKey()]?.createdAt) + toleranceMs
                )
        }

        val remoteOrders = remote.orders.associateBy { it.id }
        val deltaOrders = local.orders.filter { o ->
            o.id.isNotBlank() && o.orderNumber.isNotBlank() && (
                remoteOrders[o.id] == null ||
                    recordTimestampMillis(o.updatedAt, o.createdAt, o.orderDateMillis) >
                    recordTimestampMillis(
                        remoteOrders[o.id]?.updatedAt,
                        remoteOrders[o.id]?.createdAt,
                        remoteOrders[o.id]?.orderDateMillis ?: 0L
                    ) + toleranceMs
                )
        }

        val remotePayments = remote.payments.associateBy { it.id }
        val deltaPayments = local.payments.filter { pay ->
            pay.id.isNotBlank() && (
                remotePayments[pay.id] == null ||
                    recordTimestampMillis(pay.updatedAt, pay.createdAt, pay.paymentDateMillis) >
                    recordTimestampMillis(
                        remotePayments[pay.id]?.updatedAt,
                        remotePayments[pay.id]?.createdAt,
                        remotePayments[pay.id]?.paymentDateMillis ?: 0L
                    ) + toleranceMs
                )
        }

        val remoteStaff = remote.staff.associateBy { it.email.trim().lowercase(Locale.ROOT) }
        val deltaStaff = local.staff.filter { member ->
            val key = member.email.trim().lowercase(Locale.ROOT)
            key.length >= 5 && (
                remoteStaff[key] == null ||
                    recordTimestampMillis(member.updatedAt, member.createdAt) >
                    recordTimestampMillis(remoteStaff[key]?.updatedAt, remoteStaff[key]?.createdAt) + toleranceMs
                )
        }

        val remoteMovIds = remote.stockMovements.map { it.id }.toSet()
        val deltaMovements = local.stockMovements.filter { it.id.isNotBlank() && it.id !in remoteMovIds }

        val remoteChatIds = remote.chatMessages.map { it.id }.toSet()
        val deltaChat = local.chatMessages.filter { it.id.isNotBlank() && it.id !in remoteChatIds }

        return FullDatabaseSnapshot(
            parties = deltaParties,
            products = deltaProducts,
            priceListItems = deltaPriceList,
            itemGroupPhotos = deltaPhotos,
            stockMovements = deltaMovements,
            orders = deltaOrders,
            payments = deltaPayments,
            staff = deltaStaff,
            chatMessages = deltaChat
        )
    }

    /**
     * Reconnects Supabase Realtime WebSocket + background polling after credentials are saved
     * or updated, then runs a full two-way Firebase <-> Supabase sync.
     */
    suspend fun reconnectSupabaseAndSync(context: Context): Result<Unit> = withContext(Dispatchers.IO) {
        ensureInitialized(context)
        if (!SupabaseConfig.isConfigured) {
            SupabaseRealtimeClient.stop()
            _supabaseLive.value = false
            _supabaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
            _lastSupabaseError.value = null
            supabaseServerIds.clear()
            refreshCombinedStatus()
            return@withContext Result.success(Unit)
        }
        _lastSupabaseError.value = null
        _supabaseStatus.value = CloudSyncStatus.CONNECTING
        SupabaseRealtimeClient.restart { change ->
            scope.launch {
                applySupabaseRealtimeEvent(change)
            }
        }
        startBackgroundPolling()
        syncBothClouds(forceFullPull = true)
    }

    /**
     * True two-way sync between local cache, Firebase Firestore, Supabase PostgreSQL, and MySQL:
     * 1. Pulls fresh `Source.SERVER` snapshot from Firebase Firestore & restarts real-time listeners.
     * 2. Pulls full snapshot from Supabase & pushes any Firebase/local records missing from Supabase.
     * 3. Pushes any Supabase/local records missing from Firebase back into Firebase in strict rule order.
     */
    suspend fun syncBothClouds(forceFullPull: Boolean = true): Result<Unit> = withContext(Dispatchers.IO) {
        FirestoreDualBridge.resetQuotaFlag()
        _lastSupabaseError.value = null
        flushPendingDeletes()
        persistNow()

        val signedInUser = Firebase.auth.currentUser
        val role = activeSessionRole ?: StaffRole.EMPLOYEE
        var fbPullRes: Result<FullDatabaseSnapshot>? = null
        var fbSnapshot: FullDatabaseSnapshot? = null

        // 1. Authoritative Firebase Firestore server pull + revive real-time listeners
        if (signedInUser != null) {
            fbPullRes = FirestoreDualBridge.pullFullServerSnapshot(
                uid = signedInUser.uid,
                role = role
            )
            fbPullRes.onSuccess { pulledFb ->
                fbSnapshot = pulledFb
                mergeCloudSnapshot(pulledFb, isAuthoritativeServer = true)
                if (role == StaffRole.DELIVERY_BOY) {
                    val liveIds = pulledFb.orders.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                    _orders.value.map { it.id }.forEach { localId ->
                        if (localId.isNotBlank() && localId !in liveIds && !isWithinLocalUpsertGrace("orders", localId)) {
                            removeFromLocalState("orders", localId)
                        }
                    }
                } else {
                    val liveFbProductIds = pulledFb.products.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                    firebaseServerIds["products"] = liveFbProductIds
                    if (liveFbProductIds.isNotEmpty() || pulledFb.totalRecordCount() > 0) {
                        reconcileMissingFromBothClouds("products")
                    }
                    if (role == StaffRole.ADMIN) {
                        firebaseServerIds["parties"] = pulledFb.parties.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                        firebaseServerIds["price_list_items"] = pulledFb.priceListItems.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                        firebaseServerIds["orders"] = pulledFb.orders.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                        firebaseServerIds["payments"] = pulledFb.payments.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                        firebaseServerIds["staff"] = pulledFb.staff.mapNotNull {
                            it.email.trim().lowercase(Locale.ROOT).takeIf(String::isNotBlank)
                        }.toSet()
                    }
                }
                FirestoreDualBridge.restartListeners()
            }.onFailure {
                if (!FirestoreDualBridge.firebaseQuotaExceeded.value) {
                    FirestoreDualBridge.restartListeners()
                }
            }
        }

        // 2. Full bidirectional Supabase pull + push Firebase/local delta -> Supabase
        val sbRes = if (SupabaseConfig.isConfigured) {
            if (!SupabaseRealtimeClient.isConnected.value) {
                SupabaseRealtimeClient.start { change ->
                    scope.launch { applySupabaseRealtimeEvent(change) }
                }
            }
            startBackgroundPolling()
            syncWithSupabase(forceFullPull = forceFullPull)
        } else {
            Result.success(Unit)
        }

        // 3. Push any Supabase/local records missing or newer back to Firebase Firestore
        //    (Skipped for Delivery Boy sessions so they never push stale global records)
        val fbBase = fbSnapshot
        if (role != StaffRole.DELIVERY_BOY && signedInUser != null && fbBase != null && !FirestoreDualBridge.firebaseQuotaExceeded.value) {
            val mergedSnap = currentSnapshot()
            val recentlyCreatedProductIds = recentLocalUpserts.entries
                .asSequence()
                .filter { it.key.startsWith("products:") && (System.currentTimeMillis() - it.value) < LOCAL_UPSERT_GRACE_MS }
                .map { it.key.removePrefix("products:") }
                .toSet()
            val dirtyOrdersToSync = pendingFirebaseOrderIds.toSet()
            val pushToFbRes = FirestoreDualBridge.pushMissingOrNewerToFirebase(
                mergedSnapshot = mergedSnap,
                firebaseSnapshot = fbBase,
                role = role,
                skipProductIds = permanentDeletedProductIds.toSet(),
                allowCreateProductIds = recentlyCreatedProductIds,
                dirtyOrderIds = dirtyOrdersToSync
            )
            pushToFbRes.onSuccess { pushedCount ->
                pendingFirebaseOrderIds.removeAll(dirtyOrdersToSync)
                if (pushedCount > 0 && role == StaffRole.ADMIN) {
                    firebaseServerIds["parties"] = mergedSnap.parties.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                    firebaseServerIds["products"] = mergedSnap.products.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                    firebaseServerIds["price_list_items"] = mergedSnap.priceListItems.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                    firebaseServerIds["orders"] = mergedSnap.orders.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                    firebaseServerIds["payments"] = mergedSnap.payments.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                    firebaseServerIds["staff"] = mergedSnap.staff.mapNotNull {
                        it.email.trim().lowercase(Locale.ROOT).takeIf(String::isNotBlank)
                    }.toSet()
                }
            }
        }

        // 4. Optional MySQL cloud sync
        val myRes = if (MysqlConfig.isConfigured) {
            syncWithMysql(forceFullPull = forceFullPull)
        } else {
            Result.success(Unit)
        }

        persistNow()
        refreshCombinedStatus()

        val fbOk = fbPullRes?.isSuccess == true || FirestoreDualBridge.firebaseLive.value
        val sbOk = !SupabaseConfig.isConfigured || sbRes.isSuccess
        val myOk = !MysqlConfig.isConfigured || myRes.isSuccess

        when {
            fbOk && sbOk && myOk -> Result.success(Unit)
            SupabaseConfig.isConfigured && sbRes.isFailure && !fbOk -> {
                val fbErr = fbPullRes?.exceptionOrNull()?.message.orEmpty()
                val sbErr = sbRes.exceptionOrNull()?.message.orEmpty()
                Result.failure(
                    IllegalStateException(
                        listOfNotNull(
                            fbErr.takeIf { it.isNotBlank() }?.let { "Firebase: $it" },
                            sbErr.takeIf { it.isNotBlank() }?.let { "Supabase: $it" }
                        ).joinToString(" | ").ifBlank { "Cloud sync failed." }
                    )
                )
            }
            SupabaseConfig.isConfigured && sbRes.isFailure -> sbRes
            fbPullRes?.isFailure == true && !fbOk -> Result.failure(
                fbPullRes.exceptionOrNull() ?: IllegalStateException("Firebase sync failed.")
            )
            MysqlConfig.isConfigured && myRes.isFailure -> myRes
            else -> Result.success(Unit)
        }
    }

    suspend fun syncWithSupabase(forceFullPull: Boolean = true): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            _supabaseLive.value = false
            _supabaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
            _lastSupabaseError.value = null
            refreshCombinedStatus()
            return@withContext Result.success(Unit)
        }
        syncMutex.withLock {
            try {
                _supabaseStatus.value = CloudSyncStatus.SYNCING_CHANGES
                refreshCombinedStatus()

                flushPendingDeletes()

                val isDeliveryBoySession = activeSessionRole == StaffRole.DELIVERY_BOY
                if (!isDeliveryBoySession && _hasPendingLocalWrites.value) {
                    val pushResult = SupabaseClient.pushDatabaseSnapshot(currentSnapshot())
                    if (pushResult.isSuccess) {
                        _hasPendingLocalWrites.value = pendingCloudDeletes.values.any { it.needsSupabase }
                    }
                }

                if (!forceFullPull) {
                    return@withLock refreshRecentOrdersAndChat()
                }

                val pulled = SupabaseClient.fetchFullSnapshot().getOrElse { err ->
                    _supabaseLive.value = false
                    _supabaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
                    _lastSupabaseError.value = err.message?.take(140) ?: "Could not reach Supabase."
                    refreshCombinedStatus()
                    return@withLock Result.failure(err)
                }

                if (isDeliveryBoySession) {
                    val dbEmail = currentDeliveryBoyEmailOrNull()
                    mergeOrders(pulled.orders)
                    if (dbEmail != null) {
                        val assignedIdsInSupabase = pulled.orders
                            .filter { it.deliveryBoyId.trim().lowercase(Locale.ROOT) == dbEmail }
                            .mapNotNull { it.id.takeIf(String::isNotBlank) }
                            .toSet()
                        _orders.value.map { it.id }.forEach { localId ->
                            if (localId.isNotBlank() &&
                                localId !in assignedIdsInSupabase &&
                                !isWithinLocalUpsertGrace("orders", localId)
                            ) {
                                removeFromLocalState("orders", localId)
                            }
                        }
                    }
                    persistNow()
                    _supabaseLive.value = true
                    _supabaseStatus.value = CloudSyncStatus.LIVE_SYNCED
                    _lastSupabaseError.value = null
                    _lastCloudSyncMillis.value = System.currentTimeMillis()
                    refreshCombinedStatus()
                    return@withLock Result.success(Unit)
                }

                // Merge remote Supabase records into local state first
                if (pulled.totalRecordCount() > 0) {
                    mergeCloudSnapshot(pulled)
                }

                // Compute any Firebase/local records missing from or newer than Supabase and push them
                val mergedLocalSnap = currentSnapshot()
                val deltaToPush = buildSupabaseDeltaSnapshot(mergedLocalSnap, pulled)
                var pushedDeltaOk = false
                if (deltaToPush.totalRecordCount() > 0) {
                    val pushRes = SupabaseClient.pushDatabaseSnapshot(deltaToPush)
                    if (pushRes.isSuccess) {
                        pushedDeltaOk = true
                        _hasPendingLocalWrites.value = pendingCloudDeletes.values.any { it.needsSupabase }
                    } else {
                        val pushErr = pushRes.exceptionOrNull()
                        _lastSupabaseError.value = pushErr?.message?.take(140) ?: "Supabase upload failed."
                        Log.w(TAG, "Supabase delta push failed: ${pushErr?.message}")
                    }
                }

                val pushedParties = if (pushedDeltaOk) deltaToPush.parties else emptyList()
                val pushedProducts = if (pushedDeltaOk) deltaToPush.products else emptyList()
                val pushedPriceList = if (pushedDeltaOk) deltaToPush.priceListItems else emptyList()
                val pushedOrders = if (pushedDeltaOk) deltaToPush.orders else emptyList()
                val pushedPayments = if (pushedDeltaOk) deltaToPush.payments else emptyList()
                val pushedStaff = if (pushedDeltaOk) deltaToPush.staff else emptyList()

                supabaseServerIds["parties"] = (pulled.parties + pushedParties).mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                supabaseServerIds["products"] = (pulled.products + pushedProducts).mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                supabaseServerIds["price_list_items"] = (pulled.priceListItems + pushedPriceList).mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                supabaseServerIds["orders"] = (pulled.orders + pushedOrders).mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                supabaseServerIds["payments"] = (pulled.payments + pushedPayments).mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                supabaseServerIds["staff"] = (pulled.staff + pushedStaff).mapNotNull {
                    it.email.trim().lowercase(Locale.ROOT).takeIf(String::isNotBlank)
                }.toSet()

                if (pulled.totalRecordCount() > 0 || pushedDeltaOk) {
                    reconcileMissingFromBothClouds("parties")
                    reconcileMissingFromBothClouds("products")
                    reconcileMissingFromBothClouds("price_list_items")
                    reconcileMissingFromBothClouds("orders")
                    reconcileMissingFromBothClouds("payments")
                    reconcileMissingFromBothClouds("staff")
                    persistNow()
                }

                _supabaseLive.value = true
                _supabaseStatus.value = CloudSyncStatus.LIVE_SYNCED
                _lastSupabaseError.value = null
                _lastCloudSyncMillis.value = System.currentTimeMillis()
                refreshCombinedStatus()
                Result.success(Unit)
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: Exception) {
                Log.w(TAG, "Supabase sync failed (Firebase/local unaffected): ${ex.message}")
                _supabaseLive.value = false
                _supabaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
                _lastSupabaseError.value = ex.message?.take(140) ?: "Supabase sync error."
                refreshCombinedStatus()
                Result.failure(ex)
            }
        }
    }

    private suspend fun flushPendingToSupabase() {
        flushPendingDeletes()
        if (!SupabaseConfig.isConfigured || activeSessionRole == StaffRole.DELIVERY_BOY) return
        val result = SupabaseClient.pushDatabaseSnapshot(currentSnapshot())
        if (result.isSuccess) {
            _hasPendingLocalWrites.value = pendingCloudDeletes.values.any { it.needsSupabase }
            _supabaseLive.value = true
            _supabaseStatus.value = CloudSyncStatus.LIVE_SYNCED
            _lastSupabaseError.value = null
            _lastCloudSyncMillis.value = System.currentTimeMillis()
            refreshCombinedStatus()
        } else {
            _lastSupabaseError.value = result.exceptionOrNull()?.message?.take(140)
        }
    }

    private suspend fun refreshRecentOrdersAndChat(): Result<Unit> {
        if (!SupabaseConfig.isConfigured) return Result.success(Unit)
        val result = SupabaseClient.fetchRecentOrdersAndChat(orderLimit = 80, chatLimit = 160)
        return result.fold(
            onSuccess = { (recentOrders, recentChat) ->
                if (recentOrders.isNotEmpty()) mergeOrders(recentOrders)
                if (recentChat.isNotEmpty()) mergeChatMessages(recentChat)
                _supabaseLive.value = true
                _supabaseStatus.value = CloudSyncStatus.LIVE_SYNCED
                _lastCloudSyncMillis.value = System.currentTimeMillis()
                schedulePersist()
                refreshCombinedStatus()
                Result.success(Unit)
            },
            onFailure = { err ->
                _supabaseLive.value = false
                _supabaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
                refreshCombinedStatus()
                Result.failure(err)
            }
        )
    }

    suspend fun syncWithMysql(forceFullPull: Boolean = true): Result<Unit> = withContext(Dispatchers.IO) {
        if (!MysqlConfig.isConfigured) {
            _mysqlLive.value = false
            _mysqlStatus.value = CloudSyncStatus.OFFLINE_CACHE
            refreshCombinedStatus()
            return@withContext Result.success(Unit)
        }
        mysqlSyncMutex.withLock {
            try {
                _mysqlStatus.value = CloudSyncStatus.SYNCING_CHANGES
                refreshCombinedStatus()

                flushPendingDeletes()

                if (_hasPendingMysqlWrites.value) {
                    val pushResult = MysqlClient.pushDatabaseSnapshot(currentSnapshot())
                    if (pushResult.isSuccess) {
                        _hasPendingMysqlWrites.value = pendingCloudDeletes.values.any { it.needsMysql }
                    }
                }

                if (!forceFullPull) {
                    return@withLock refreshRecentOrdersAndChatFromMysql()
                }

                val pulled = MysqlClient.fetchFullSnapshot().getOrElse { err ->
                    _mysqlLive.value = false
                    _mysqlStatus.value = CloudSyncStatus.OFFLINE_CACHE
                    refreshCombinedStatus()
                    return@withLock Result.failure(err)
                }

                val localSnap = currentSnapshot()
                if (pulled.totalRecordCount() == 0 && localSnap.totalRecordCount() > 0) {
                    val seedRes = MysqlClient.pushDatabaseSnapshot(localSnap)
                    if (seedRes.isSuccess) {
                        _hasPendingMysqlWrites.value = false
                    }
                } else if (pulled.totalRecordCount() > 0) {
                    mergeCloudSnapshot(pulled)
                    mysqlServerIds["parties"] = pulled.parties.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                    mysqlServerIds["products"] = pulled.products.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                    mysqlServerIds["price_list_items"] = pulled.priceListItems.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                    mysqlServerIds["orders"] = pulled.orders.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                    mysqlServerIds["payments"] = pulled.payments.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                    mysqlServerIds["staff"] = pulled.staff.mapNotNull {
                        it.email.trim().lowercase(Locale.ROOT).takeIf(String::isNotBlank)
                    }.toSet()
                    persistNow()
                }

                _mysqlLive.value = true
                _mysqlStatus.value = CloudSyncStatus.LIVE_SYNCED
                _lastCloudSyncMillis.value = System.currentTimeMillis()
                refreshCombinedStatus()
                Result.success(Unit)
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: Exception) {
                Log.w(TAG, "MySQL sync failed (Firebase/Supabase/local unaffected): ${ex.message}")
                _mysqlLive.value = false
                _mysqlStatus.value = CloudSyncStatus.OFFLINE_CACHE
                refreshCombinedStatus()
                Result.failure(ex)
            }
        }
    }

    private suspend fun flushPendingToMysql() {
        flushPendingDeletes()
        if (!MysqlConfig.isConfigured) return
        val result = MysqlClient.pushDatabaseSnapshot(currentSnapshot())
        if (result.isSuccess) {
            _hasPendingMysqlWrites.value = pendingCloudDeletes.values.any { it.needsMysql }
            _mysqlLive.value = true
            _mysqlStatus.value = CloudSyncStatus.LIVE_SYNCED
            _lastCloudSyncMillis.value = System.currentTimeMillis()
            refreshCombinedStatus()
        }
    }

    private suspend fun refreshRecentOrdersAndChatFromMysql(): Result<Unit> {
        if (!MysqlConfig.isConfigured) return Result.success(Unit)
        val result = MysqlClient.fetchRecentOrdersAndChat(orderLimit = 80, chatLimit = 160)
        return result.fold(
            onSuccess = { (recentOrders, recentChat) ->
                if (recentOrders.isNotEmpty()) mergeOrders(recentOrders)
                if (recentChat.isNotEmpty()) mergeChatMessages(recentChat)
                _mysqlLive.value = true
                _mysqlStatus.value = CloudSyncStatus.LIVE_SYNCED
                _lastCloudSyncMillis.value = System.currentTimeMillis()
                schedulePersist()
                refreshCombinedStatus()
                Result.success(Unit)
            },
            onFailure = { err ->
                _mysqlLive.value = false
                _mysqlStatus.value = CloudSyncStatus.OFFLINE_CACHE
                refreshCombinedStatus()
                Result.failure(err)
            }
        )
    }

    private fun mergeCloudSnapshot(snap: FullDatabaseSnapshot, isAuthoritativeServer: Boolean = false) {
        if (snap.parties.isNotEmpty()) mergeParties(snap.parties)
        if (snap.products.isNotEmpty()) mergeProducts(snap.products)
        if (snap.priceListItems.isNotEmpty()) mergePriceListItems(snap.priceListItems)
        if (snap.itemGroupPhotos.isNotEmpty()) mergeItemGroupPhotos(snap.itemGroupPhotos)
        if (snap.stockMovements.isNotEmpty()) mergeStockMovements(snap.stockMovements)
        if (snap.orders.isNotEmpty()) mergeOrders(snap.orders, isAuthoritativeServer = isAuthoritativeServer)
        if (snap.payments.isNotEmpty()) mergePayments(snap.payments)
        if (snap.staff.isNotEmpty()) mergeStaff(snap.staff)
        if (snap.chatMessages.isNotEmpty()) mergeChatMessages(snap.chatMessages)
    }

    // --- MULTI-CLOUD WRITE COORDINATOR (MIRRORS TO FIREBASE, SUPABASE, AND MYSQL CONCURRENTLY) ---

    private suspend fun dualPush(
        firebaseWrite: suspend () -> Result<Unit>,
        supabaseWrite: suspend () -> Result<Unit>,
        mysqlWrite: suspend () -> Result<Unit> = { Result.success(Unit) }
    ) {
        val pushJob = scope.launch(Dispatchers.IO) {
            coroutineScope {
                val fbJob = async(Dispatchers.IO) {
                    try {
                        firebaseWrite()
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (ex: Exception) {
                        Result.failure(ex)
                    }
                }
                val sbJob = async(Dispatchers.IO) {
                    if (!SupabaseConfig.isConfigured) {
                        Result.failure<Unit>(IllegalStateException("Supabase not configured"))
                    } else {
                        try {
                            supabaseWrite()
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (ex: Exception) {
                            Result.failure(ex)
                        }
                    }
                }
                val myJob = async(Dispatchers.IO) {
                    if (!MysqlConfig.isConfigured) {
                        Result.failure<Unit>(IllegalStateException("MySQL not configured"))
                    } else {
                        try {
                            mysqlWrite()
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (ex: Exception) {
                            Result.failure(ex)
                        }
                    }
                }

                val fbRes = fbJob.await()
                val sbRes = sbJob.await()
                val myRes = myJob.await()

                if (SupabaseConfig.isConfigured) {
                    if (sbRes.isSuccess) {
                        _supabaseLive.value = true
                        _supabaseStatus.value = CloudSyncStatus.LIVE_SYNCED
                        _lastCloudSyncMillis.value = System.currentTimeMillis()
                    } else {
                        Log.w(TAG, "Supabase write queued for retry: ${sbRes.exceptionOrNull()?.message}")
                        _hasPendingLocalWrites.value = true
                        _supabaseLive.value = false
                        _supabaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
                    }
                }
                if (MysqlConfig.isConfigured) {
                    if (myRes.isSuccess) {
                        _mysqlLive.value = true
                        _mysqlStatus.value = CloudSyncStatus.LIVE_SYNCED
                        _lastCloudSyncMillis.value = System.currentTimeMillis()
                    } else {
                        Log.w(TAG, "MySQL write queued for retry: ${myRes.exceptionOrNull()?.message}")
                        _hasPendingMysqlWrites.value = true
                        _mysqlLive.value = false
                        _mysqlStatus.value = CloudSyncStatus.OFFLINE_CACHE
                    }
                }
                if (fbRes.isSuccess) {
                    _lastCloudSyncMillis.value = System.currentTimeMillis()
                } else {
                    Log.d(TAG, "Firebase mirror write skipped/deferred: ${fbRes.exceptionOrNull()?.message}")
                }
                refreshCombinedStatus()
            }
        }
        // Wait briefly so fast cloud writes settle immediately, while slow/offline networks
        // NEVER freeze the UI or keep _busy stuck true — pushJob completes safely in background.
        withTimeoutOrNull(2_500L) {
            pushJob.join()
        }
    }

    // --- STAFF MUTATIONS ---

    suspend fun upsertStaff(member: StaffMember, isUpdate: Boolean = false) {
        val cleanEmail = member.email.trim().lowercase(Locale.ROOT)
        clearDeleted("staff", cleanEmail)
        markLocalUpsert("staff", cleanEmail)
        val normalized = member.copy(id = cleanEmail, email = cleanEmail)
        _staff.update { list ->
            list.filterNot { it.email.equals(cleanEmail, ignoreCase = true) } + normalized
        }
        schedulePersist()
        dualPush(
            firebaseWrite = { FirestoreDualBridge.upsertStaff(normalized, isUpdate = isUpdate) },
            supabaseWrite = { SupabaseClient.upsertStaffMembers(listOf(normalized)) },
            mysqlWrite = { MysqlClient.upsertStaffMembers(listOf(normalized)) }
        )
    }

    suspend fun updateDeliveryBoyLiveLocation(
        email: String,
        locationLabel: String,
        updatedAtMillis: Long = System.currentTimeMillis()
    ): Result<Unit> {
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        val cleanLoc = locationLabel.trim().take(200)
        if (cleanEmail.length < 5 || cleanLoc.isEmpty()) {
            return Result.failure(IllegalArgumentException("Location cannot be blank."))
        }
        val tsNow = Timestamp(java.util.Date(updatedAtMillis))
        _staff.update { list ->
            list.map { member ->
                if (member.email.equals(cleanEmail, ignoreCase = true)) {
                    member.copy(
                        lastLocationLabel = cleanLoc,
                        lastLocationAtMillis = updatedAtMillis,
                        updatedAt = tsNow
                    )
                } else {
                    member
                }
            }
        }
        schedulePersist()
        return FirestoreDualBridge.updateDeliveryBoyLiveLocation(
            email = cleanEmail,
            locationLabel = cleanLoc,
            updatedAtMillis = updatedAtMillis
        )
    }

    suspend fun deleteStaff(email: String): DualDeleteResult {
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        val existing = _staff.value.firstOrNull { it.email.equals(cleanEmail, ignoreCase = true) }
        if (existing != null) {
            archiveDeletedEntrySilently(
                entityType = DeletedEntry.TYPE_STAFF,
                entityId = cleanEmail,
                title = existing.name.ifBlank { cleanEmail },
                subtitle = "${existing.resolvedRole().name} • $cleanEmail",
                details = "Role: ${existing.resolvedRole().name} | Active: ${existing.active}",
                amount = 0.0
            )
        }
        _staff.update { list ->
            list.filterNot { it.email.equals(cleanEmail, ignoreCase = true) }
        }
        return executePermanentDelete("staff", cleanEmail)
    }

    /**
     * Checks BOTH Supabase and Firebase Firestore for staff authorization (with local fallback).
     */
    suspend fun lookupStaff(email: String, forceCloud: Boolean = false): StaffMember? {
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        val ctx = appContext

        // 1. Check Supabase first when configured
        if (SupabaseConfig.isConfigured && forceCloud) {
            val sbStaff = SupabaseClient.fetchStaffByEmail(cleanEmail).getOrNull()
            if (sbStaff != null) {
                mergeStaff(listOf(sbStaff))
                schedulePersist()
                return sbStaff
            }
        }

        // 1b. Check MySQL when configured
        if (MysqlConfig.isConfigured && forceCloud) {
            val myStaff = MysqlClient.fetchStaffByEmail(cleanEmail).getOrNull()
            if (myStaff != null) {
                mergeStaff(listOf(myStaff))
                schedulePersist()
                return myStaff
            }
        }

        // 2. Check Firebase Firestore staff/{email} (direct single-doc read, quota-safe)
        if (ctx != null && forceCloud) {
            val fbStaff = FirestoreDualBridge.fetchStaffByEmail(ctx, cleanEmail)
            if (fbStaff != null) {
                mergeStaff(listOf(fbStaff))
                schedulePersist()
                return fbStaff
            }
        }

        val local = _staff.value.firstOrNull { it.email.equals(cleanEmail, ignoreCase = true) }
        if (local != null) return local

        // 3. Fallback cloud lookup when not found locally
        if (SupabaseConfig.isConfigured) {
            val sbStaff = SupabaseClient.fetchStaffByEmail(cleanEmail).getOrNull()
            if (sbStaff != null) {
                mergeStaff(listOf(sbStaff))
                schedulePersist()
                return sbStaff
            }
        }
        if (MysqlConfig.isConfigured) {
            val myStaff = MysqlClient.fetchStaffByEmail(cleanEmail).getOrNull()
            if (myStaff != null) {
                mergeStaff(listOf(myStaff))
                schedulePersist()
                return myStaff
            }
        }
        if (ctx != null) {
            val fbStaff = FirestoreDualBridge.fetchStaffByEmail(ctx, cleanEmail)
            if (fbStaff != null) {
                mergeStaff(listOf(fbStaff))
                schedulePersist()
                return fbStaff
            }
        }
        return null
    }

    // --- PARTY MUTATIONS ---

    suspend fun upsertParties(items: List<Party>, isUpdate: Boolean = false) {
        if (items.isEmpty()) return
        val valid = items.filter { it.id.isNotBlank() }
        valid.forEach {
            clearDeleted("parties", it.id)
            markLocalUpsert("parties", it.id)
        }
        val byId = valid.associateBy { it.id }
        _parties.update { existing ->
            val map = LinkedHashMap<String, Party>(existing.size + byId.size)
            existing.forEach { if (it.id.isNotBlank()) map[it.id] = it }
            map.putAll(byId)
            map.values.toList()
        }
        schedulePersist()
        dualPush(
            firebaseWrite = {
                var lastErr: Throwable? = null
                byId.values.forEach { party ->
                    val r = FirestoreDualBridge.upsertParty(party, isUpdate = isUpdate)
                    if (r.isFailure) lastErr = r.exceptionOrNull()
                    if (FirestoreDualBridge.firebaseQuotaExceeded.value) return@dualPush Result.failure(lastErr ?: Exception("Quota"))
                }
                if (lastErr == null) Result.success(Unit) else Result.failure(lastErr!!)
            },
            supabaseWrite = { SupabaseClient.upsertParties(byId.values.toList()) },
            mysqlWrite = { MysqlClient.upsertParties(byId.values.toList()) }
        )
    }

    suspend fun deleteParty(partyId: String): DualDeleteResult {
        _parties.update { list -> list.filterNot { it.id == partyId } }
        return executePermanentDelete("parties", partyId)
    }

    // --- PRODUCT & STOCK MUTATIONS ---

    suspend fun upsertProducts(items: List<Product>, isUpdate: Boolean = false, stockOnly: Boolean = false) {
        if (items.isEmpty()) return
        val valid = items.filter { it.id.isNotBlank() }
        valid.forEach {
            clearDeleted("products", it.id)
            permanentDeletedProductIds.remove(it.id.trim())
            val nameKey = normalizePriceListKey(it.name)
            if (nameKey.isNotBlank()) {
                permanentDeletedProductNameKeys.remove(nameKey)
            }
            markLocalUpsert("products", it.id)
        }
        val existingById = _products.value.associateBy { it.id }
        val protectedItems = valid.map { prod ->
            val prevPhoto = existingById[prod.id]?.photoBase64.orEmpty()
            if (prod.photoBase64.isBlank() && prevPhoto.isNotBlank()) {
                prod.copy(photoBase64 = prevPhoto)
            } else {
                prod
            }
        }
        val byId = protectedItems.associateBy { it.id }
        _products.update { existing ->
            val map = LinkedHashMap<String, Product>(existing.size + byId.size)
            existing.forEach { if (it.id.isNotBlank()) map[it.id] = it }
            map.putAll(byId)
            map.values.toList()
        }
        schedulePersist()
        dualPush(
            firebaseWrite = {
                var lastErr: Throwable? = null
                byId.values.forEach { prod ->
                    val r = FirestoreDualBridge.upsertProduct(prod, isUpdate = isUpdate, stockOnly = stockOnly)
                    if (r.isFailure) lastErr = r.exceptionOrNull()
                    if (FirestoreDualBridge.firebaseQuotaExceeded.value) return@dualPush Result.failure(lastErr ?: Exception("Quota"))
                }
                if (lastErr == null) Result.success(Unit) else Result.failure(lastErr!!)
            },
            supabaseWrite = { SupabaseClient.upsertProducts(byId.values.toList()) },
            mysqlWrite = { MysqlClient.upsertProducts(byId.values.toList()) }
        )
    }

    /**
     * Permanently deletes a single product from Local + Firebase + Supabase + MySQL and writes
     * a permanent cloud tombstone so it NEVER reappears after app updates or device sync.
     * Existing Orders, Estimates, Invoices, and Delivery records remain 100% untouched.
     */
    suspend fun deleteProduct(productId: String): DualDeleteResult {
        val cleanId = productId.trim()
        val existing = _products.value.firstOrNull { it.id == cleanId }
        val nameKey = existing?.let { normalizePriceListKey(it.name) }.orEmpty()
        if (cleanId.isNotBlank()) {
            permanentDeletedProductIds.add(cleanId)
        }
        if (nameKey.isNotBlank()) {
            permanentDeletedProductNameKeys.add(nameKey)
        }
        _products.update { list -> list.filterNot { it.id == cleanId } }
        runCatching {
            FirestoreDualBridge.recordDeletedProductTombstone(cleanId, nameKey)
        }
        return executePermanentDelete("products", cleanId)
    }

    /**
     * Permanently deletes multiple products in one fast batch across Local + Firebase + Supabase + MySQL
     * and records cloud tombstones for every deleted item so none of them ever reappear.
     */
    suspend fun deleteProductsBatch(productIds: List<String>): Result<Int> {
        val cleanIds = productIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return Result.success(0)

        val currentById = _products.value.associateBy { it.id }
        val tombstonePairs = ArrayList<Pair<String, String>>(cleanIds.size)
        for (id in cleanIds) {
            val existing = currentById[id]
            val nameKey = existing?.let { normalizePriceListKey(it.name) }.orEmpty()
            permanentDeletedProductIds.add(id)
            if (nameKey.isNotBlank()) {
                permanentDeletedProductNameKeys.add(nameKey)
            }
            markDeleted("products", id)
            FirestoreSyncProvider.notifyLocalDeletion("products", id)
            tombstonePairs.add(id to nameKey)
        }

        val idSet = cleanIds.toSet()
        _products.update { list -> list.filterNot { it.id in idSet } }
        firebaseServerIds["products"] = firebaseServerIds["products"].orEmpty() - idSet
        supabaseServerIds["products"] = supabaseServerIds["products"].orEmpty() - idSet
        mysqlServerIds["products"] = mysqlServerIds["products"].orEmpty() - idSet
        persistNow()

        runCatching {
            FirestoreDualBridge.batchRecordDeletedProductTombstones(tombstonePairs)
        }

        val fbRes = FirestoreDualBridge.batchDeleteProducts(cleanIds)
        if (fbRes.isFailure) {
            cleanIds.forEach { id ->
                pendingCloudDeletes["products:$id"] = PendingCloudDelete(
                    collection = "products",
                    id = id,
                    needsFirebase = true,
                    needsSupabase = SupabaseConfig.isConfigured,
                    needsMysql = MysqlConfig.isConfigured
                )
            }
        }
        if (SupabaseConfig.isConfigured) {
            val sbRes = SupabaseClient.deleteRowsIn("bd_products", "id", cleanIds)
            if (sbRes.isFailure) {
                cleanIds.forEach { id ->
                    val prev = pendingCloudDeletes["products:$id"]
                    pendingCloudDeletes["products:$id"] = PendingCloudDelete(
                        collection = "products",
                        id = id,
                        needsFirebase = prev?.needsFirebase ?: false,
                        needsSupabase = true,
                        needsMysql = prev?.needsMysql ?: false
                    )
                }
            }
        }
        if (MysqlConfig.isConfigured) {
            for (id in cleanIds) {
                val res = runCatching { MysqlClient.deleteRow("bd_products", id) }.getOrElse { Result.failure(it) }
                if (res.isFailure) {
                    val prev = pendingCloudDeletes["products:$id"]
                    pendingCloudDeletes["products:$id"] = PendingCloudDelete(
                        collection = "products",
                        id = id,
                        needsFirebase = prev?.needsFirebase ?: false,
                        needsSupabase = prev?.needsSupabase ?: false,
                        needsMysql = true
                    )
                }
            }
        }
        persistNow()
        refreshCombinedStatus()
        return Result.success(cleanIds.size)
    }

    /**
     * Replaces the entire Item Catalogue (`products` collection ONLY) with [newProducts]:
     * - Permanently deletes ALL old product docs from Local + Firebase + Supabase + MySQL.
     * - Writes all [newProducts] using fast Firestore batch commits and bulk Supabase/MySQL upserts.
     * - Returns Result.failure if Firebase delete or upload fails so callers never prematurely
     *   mark the catalog migration complete.
     * - NEVER modifies or deletes any Orders, Estimates, Parties, Payments, or Deliveries.
     */
    suspend fun replaceAllProductsCatalog(
        newProducts: List<Product>,
        onProgress: (written: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<Unit> {
        val cleanNew = newProducts.filter { it.id.isNotBlank() && it.name.isNotBlank() }
        val newIdSet = cleanNew.map { it.id }.toSet()

        val cloudProductIds = FirestoreDualBridge.fetchAllProductIds().getOrElse { err ->
            return Result.failure(err)
        }
        val supabaseProductIds = if (SupabaseConfig.isConfigured) {
            SupabaseClient.fetchAllProductIds().getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val allOldIds = LinkedHashSet<String>().apply {
            _products.value.forEach { if (it.id.isNotBlank()) add(it.id) }
            addAll(cloudProductIds)
            addAll(supabaseProductIds)
            addAll(firebaseServerIds["products"].orEmpty())
            addAll(supabaseServerIds["products"].orEmpty())
            addAll(mysqlServerIds["products"].orEmpty())
            removeAll(newIdSet)
        }.toList()

        // Mark all old product IDs deleted so stale caches or other clouds never re-inject them
        allOldIds.forEach { oldId ->
            markDeleted("products", oldId)
            permanentDeletedProductIds.add(oldId)
        }
        cleanNew.forEach { prod ->
            clearDeleted("products", prod.id)
            permanentDeletedProductIds.remove(prod.id)
            markLocalUpsert("products", prod.id)
        }

        // Switch UI catalog immediately to the clean list without touching orders/parties/payments
        _products.value = cleanNew
        firebaseServerIds["products"] = newIdSet
        if (SupabaseConfig.isConfigured) {
            supabaseServerIds["products"] = newIdSet
        }
        persistNow()

        var fbDeleteErr: Throwable? = null
        // Permanently wipe old products from all configured clouds in fast bulk batches
        if (allOldIds.isNotEmpty()) {
            val fbDelRes = FirestoreDualBridge.batchDeleteProducts(allOldIds)
            if (fbDelRes.isFailure) {
                fbDeleteErr = fbDelRes.exceptionOrNull()
                allOldIds.forEach { oldId ->
                    pendingCloudDeletes["products:$oldId"] = PendingCloudDelete(
                        collection = "products",
                        id = oldId,
                        needsFirebase = true,
                        needsSupabase = SupabaseConfig.isConfigured,
                        needsMysql = MysqlConfig.isConfigured
                    )
                }
            }
            if (SupabaseConfig.isConfigured) {
                val sbDelRes = SupabaseClient.deleteRowsIn("bd_products", "id", allOldIds)
                if (sbDelRes.isFailure) {
                    allOldIds.forEach { oldId ->
                        val prev = pendingCloudDeletes["products:$oldId"]
                        pendingCloudDeletes["products:$oldId"] = PendingCloudDelete(
                            collection = "products",
                            id = oldId,
                            needsFirebase = prev?.needsFirebase ?: false,
                            needsSupabase = true,
                            needsMysql = prev?.needsMysql ?: false
                        )
                    }
                }
            }
            if (MysqlConfig.isConfigured) {
                for (oldId in allOldIds) {
                    runCatching { MysqlClient.deleteRow("bd_products", oldId) }
                }
            }
        }

        // Upload clean catalog to clouds in fast batches
        val fbUpsertRes = FirestoreDualBridge.batchUpsertProducts(cleanNew, onProgress = onProgress)
        if (SupabaseConfig.isConfigured) {
            for (chunk in cleanNew.chunked(250)) {
                runCatching { SupabaseClient.upsertProducts(chunk) }
            }
        }
        if (MysqlConfig.isConfigured) {
            for (chunk in cleanNew.chunked(250)) {
                runCatching { MysqlClient.upsertProducts(chunk) }
            }
        }
        persistNow()
        refreshCombinedStatus()
        return when {
            fbDeleteErr != null -> Result.failure(fbDeleteErr)
            fbUpsertRes.isFailure -> fbUpsertRes
            else -> Result.success(Unit)
        }
    }

    suspend fun upsertStockMovement(movement: StockMovement) {
        val withId = if (movement.id.isBlank()) movement.copy(id = generateId("stk")) else movement
        _stockMovements.update { list ->
            (listOf(withId) + list.filterNot { it.id == withId.id }).take(300)
        }
        schedulePersist()
        dualPush(
            firebaseWrite = { FirestoreDualBridge.createStockMovement(withId) },
            supabaseWrite = { SupabaseClient.upsertStockMovements(listOf(withId)) },
            mysqlWrite = { MysqlClient.upsertStockMovements(listOf(withId)) }
        )
    }

    // --- PRICE LIST & GROUP PHOTO MUTATIONS ---

    suspend fun upsertPriceListItems(items: List<PriceListItem>, isUpdate: Boolean = false) {
        if (items.isEmpty()) return
        val valid = items.filter { it.id.isNotBlank() }
        valid.forEach {
            clearDeleted("price_list_items", it.id)
            markLocalUpsert("price_list_items", it.id)
        }
        val existingById = _priceListItems.value.associateBy { it.id }
        val protectedItems = valid.map { item ->
            val prevPhoto = existingById[item.id]?.photoBase64.orEmpty()
            if (item.photoBase64.isBlank() && prevPhoto.isNotBlank()) {
                item.copy(photoBase64 = prevPhoto)
            } else {
                item
            }
        }
        val byId = protectedItems.associateBy { it.id }
        _priceListItems.update { existing ->
            val map = LinkedHashMap<String, PriceListItem>(existing.size + byId.size)
            existing.forEach { if (it.id.isNotBlank()) map[it.id] = it }
            map.putAll(byId)
            map.values.toList()
        }
        schedulePersist()
        dualPush(
            firebaseWrite = {
                var lastErr: Throwable? = null
                byId.values.forEach { item ->
                    val r = FirestoreDualBridge.upsertPriceListItem(item, isUpdate = isUpdate)
                    if (r.isFailure) lastErr = r.exceptionOrNull()
                    if (FirestoreDualBridge.firebaseQuotaExceeded.value) return@dualPush Result.failure(lastErr ?: Exception("Quota"))
                }
                if (lastErr == null) Result.success(Unit) else Result.failure(lastErr!!)
            },
            supabaseWrite = { SupabaseClient.upsertPriceListItems(byId.values.toList()) },
            mysqlWrite = { MysqlClient.upsertPriceListItems(byId.values.toList()) }
        )
    }

    suspend fun deletePriceListItem(itemId: String): DualDeleteResult {
        _priceListItems.update { list -> list.filterNot { it.id == itemId } }
        return executePermanentDelete("price_list_items", itemId)
    }

    suspend fun upsertItemGroupPhoto(photo: ItemGroupPhoto) {
        val key = photo.effectiveKey()
        if (photo.photoBase64.isBlank()) return
        clearDeleted("item_group_photos", key)
        val normalized = photo.copy(id = key)
        _itemGroupPhotos.update { list ->
            list.filterNot { it.effectiveKey() == key } + normalized
        }
        schedulePersist()
        dualPush(
            firebaseWrite = { FirestoreDualBridge.upsertItemGroupPhoto(normalized) },
            supabaseWrite = { SupabaseClient.upsertItemGroupPhotos(listOf(normalized)) },
            mysqlWrite = { MysqlClient.upsertItemGroupPhotos(listOf(normalized)) }
        )
    }

    suspend fun deleteItemGroupPhoto(groupKey: String) {
        // Saved photos cannot be deleted once added
        Log.i(TAG, "Blocked deletion of saved item group photo: $groupKey")
    }

    suspend fun upsertCatalogFolders(folders: List<CatalogFolder>) {
        val valid = folders.mapNotNull { folder ->
            val norm = folder.normalizedPath()
            if (norm.isBlank()) null else folder.copy(id = catalogFolderDocId(norm), path = norm)
        }.distinctBy { it.id }
        if (valid.isEmpty()) return
        valid.forEach { clearDeleted("catalog_folders", it.id) }
        mergeCatalogFolders(valid)
        persistNow()
        valid.forEach { folder ->
            runCatching { FirestoreDualBridge.upsertCatalogFolder(folder) }
        }
    }

    suspend fun deleteCatalogFolders(folderIds: List<String>) {
        val clean = folderIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (clean.isEmpty()) return
        clean.forEach { markDeleted("catalog_folders", it) }
        val idSet = clean.toSet()
        _catalogFolders.update { list -> list.filterNot { it.effectiveId() in idSet } }
        persistNow()
        clean.forEach { id ->
            runCatching { FirestoreDualBridge.deleteCatalogFolder(id) }
        }
    }

    // --- ORDER MUTATIONS ---

    suspend fun upsertOrders(items: List<Order>, isUpdate: Boolean = false) {
        if (items.isEmpty()) return
        val valid = items.filter { it.id.isNotBlank() }
        valid.forEach {
            clearDeleted("orders", it.id)
            markLocalUpsert("orders", it.id)
            pendingFirebaseOrderIds.add(it.id)
        }
        val existingById = _orders.value.associateBy { it.id }
        val protectedItems = valid.map { order ->
            val prevPhotos = existingById[order.id]?.allPhotosBase64().orEmpty()
            val mergedPhotos = (prevPhotos + order.allPhotosBase64())
                .filter { it.isNotBlank() }
                .distinct()
                .take(OrderPhotoHelper.MAX_ORDER_PHOTOS)
            order.copy(
                photoBase64 = mergedPhotos.firstOrNull().orEmpty(),
                photoBase64List = mergedPhotos
            )
        }
        val byId = protectedItems.associateBy { it.id }
        _orders.update { existing ->
            val map = LinkedHashMap<String, Order>(existing.size + byId.size)
            existing.forEach { if (it.id.isNotBlank()) map[it.id] = it }
            map.putAll(byId)
            map.values.toList()
        }
        schedulePersist()
        dualPush(
            firebaseWrite = {
                var lastErr: Throwable? = null
                byId.values.forEach { order ->
                    val r = FirestoreDualBridge.upsertOrder(order, isUpdate = isUpdate)
                    if (r.isSuccess) {
                        pendingFirebaseOrderIds.remove(order.id)
                    } else {
                        lastErr = r.exceptionOrNull()
                    }
                    if (FirestoreDualBridge.firebaseQuotaExceeded.value) return@dualPush Result.failure(lastErr ?: Exception("Quota"))
                }
                if (lastErr == null) Result.success(Unit) else Result.failure(lastErr!!)
            },
            supabaseWrite = { SupabaseClient.upsertOrders(byId.values.toList()) },
            mysqlWrite = { MysqlClient.upsertOrders(byId.values.toList()) }
        )
    }

    suspend fun deleteOrder(orderId: String, archiveToDeletedVault: Boolean = false): DualDeleteResult {
        _orders.update { list -> list.filterNot { it.id == orderId } }
        return executePermanentDelete("orders", orderId)
    }

    // --- PAYMENT MUTATIONS ---

    suspend fun upsertPayments(items: List<Payment>, isUpdate: Boolean = false) {
        if (items.isEmpty()) return
        val valid = items.filter { it.id.isNotBlank() }
        valid.forEach {
            clearDeleted("payments", it.id)
            markLocalUpsert("payments", it.id)
        }
        val byId = valid.associateBy { it.id }
        _payments.update { existing ->
            val map = LinkedHashMap<String, Payment>(existing.size + byId.size)
            existing.forEach { if (it.id.isNotBlank()) map[it.id] = it }
            map.putAll(byId)
            map.values.toList()
        }
        schedulePersist()
        dualPush(
            firebaseWrite = {
                var lastErr: Throwable? = null
                byId.values.forEach { pay ->
                    val r = FirestoreDualBridge.upsertPayment(pay, isUpdate = isUpdate)
                    if (r.isFailure) lastErr = r.exceptionOrNull()
                    if (FirestoreDualBridge.firebaseQuotaExceeded.value) return@dualPush Result.failure(lastErr ?: Exception("Quota"))
                }
                if (lastErr == null) Result.success(Unit) else Result.failure(lastErr!!)
            },
            supabaseWrite = { SupabaseClient.upsertPayments(byId.values.toList()) },
            mysqlWrite = { MysqlClient.upsertPayments(byId.values.toList()) }
        )
    }

    suspend fun deletePayment(paymentId: String): DualDeleteResult {
        _payments.update { list -> list.filterNot { it.id == paymentId } }
        return executePermanentDelete("payments", paymentId)
    }

    // Permanent delete only — Deleted Entry Vault archiving permanently removed per Main Admin policy
    @Suppress("UNUSED_PARAMETER")
    private fun archiveDeletedEntrySilently(
        entityType: String,
        entityId: String,
        title: String,
        subtitle: String,
        details: String,
        amount: Double
    ) {
        // No-op: Main Admin deletions are permanent with zero archive retention.
    }

    suspend fun permanentlyDeleteDeletedEntry(entryId: String): Result<Unit> {
        val cleanId = entryId.trim()
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Entry ID cannot be blank."))
        markDeleted("deleted_entries", cleanId)
        _deletedEntries.update { list -> list.filterNot { it.id == cleanId } }
        schedulePersist()
        return FirestoreDualBridge.deleteDeletedEntry(cleanId)
    }

    suspend fun permanentlyClearAllDeletedEntries(): Result<Int> {
        val current = _deletedEntries.value
        if (current.isEmpty()) return Result.success(0)
        var lastError: Throwable? = null
        var deletedCount = 0
        current.forEach { entry ->
            markDeleted("deleted_entries", entry.id)
            val res = FirestoreDualBridge.deleteDeletedEntry(entry.id)
            if (res.isSuccess) deletedCount++ else lastError = res.exceptionOrNull()
        }
        _deletedEntries.value = emptyList()
        schedulePersist()
        return if (lastError == null || deletedCount > 0) {
            Result.success(deletedCount)
        } else {
            Result.failure(lastError!!)
        }
    }

    // --- CHAT MUTATIONS ---

    suspend fun upsertChatMessages(messages: List<ChatMessage>, isSeenUpdate: Boolean = false) {
        if (messages.isEmpty()) return
        val valid = messages.filter { it.id.isNotBlank() }
        valid.forEach {
            clearDeleted("chat_messages", it.id)
            markLocalUpsert("chat_messages", it.id)
        }
        val byId = valid.associateBy { it.id }
        _chatMessages.update { existing ->
            val map = LinkedHashMap<String, ChatMessage>(existing.size + byId.size)
            existing.forEach { if (it.id.isNotBlank()) map[it.id] = it }
            map.putAll(byId)
            map.values.sortedWith(compareBy<ChatMessage> { it.createdMillis() }.thenBy { it.id }).takeLast(300)
        }
        schedulePersist()
        dualPush(
            firebaseWrite = {
                var lastErr: Throwable? = null
                byId.values.forEach { msg ->
                    val r = if (isSeenUpdate) {
                        FirestoreDualBridge.updateChatMessageSeen(msg)
                    } else {
                        FirestoreDualBridge.createChatMessage(msg)
                    }
                    if (r.isFailure) lastErr = r.exceptionOrNull()
                    if (FirestoreDualBridge.firebaseQuotaExceeded.value) return@dualPush Result.failure(lastErr ?: Exception("Quota"))
                }
                if (lastErr == null) Result.success(Unit) else Result.failure(lastErr!!)
            },
            supabaseWrite = { SupabaseClient.upsertChatMessages(byId.values.toList()) },
            mysqlWrite = { MysqlClient.upsertChatMessages(byId.values.toList()) }
        )
    }

    suspend fun deleteChatMessage(messageId: String): DualDeleteResult {
        _chatMessages.update { list -> list.filterNot { it.id == messageId } }
        return executePermanentDelete("chat_messages", messageId)
    }

    // --- ATOMIC ON-DEVICE PERSISTENCE + ONE-TIME FIRESTORE DISK CACHE SEED ---

    private fun schedulePersist() {
        persistDebounceJob?.cancel()
        persistDebounceJob = scope.launch {
            delay(250L)
            persistNow()
        }
    }

    suspend fun persistNow() {
        val ctx = appContext ?: return
        persistMutex.withLock {
            withContext(Dispatchers.IO) {
                try {
                    val tombstonesObj = JSONObject()
                    deletionTombstones.entries.forEach { (k, v) -> tombstonesObj.put(k, v) }
                    val pendingDeletesArr = JSONArray()
                    pendingCloudDeletes.values.forEach { entry ->
                        pendingDeletesArr.put(
                            JSONObject().apply {
                                put("collection", entry.collection)
                                put("id", entry.id)
                                put("needs_firebase", entry.needsFirebase)
                                put("needs_supabase", entry.needsSupabase)
                                put("needs_mysql", entry.needsMysql)
                            }
                        )
                    }
                    val root = JSONObject().apply {
                        put("version", 2)
                        put("saved_at_millis", System.currentTimeMillis())
                        put("deleted_tombstones", tombstonesObj)
                        put("permanent_deleted_product_ids", JSONArray().apply { permanentDeletedProductIds.forEach { put(it) } })
                        put("permanent_deleted_product_name_keys", JSONArray().apply { permanentDeletedProductNameKeys.forEach { put(it) } })
                        put("pending_deletes", pendingDeletesArr)
                        put("parties", JSONArray().apply { _parties.value.forEach { put(SupabaseClient.partyToJson(it)) } })
                        put("products", JSONArray().apply { _products.value.forEach { put(SupabaseClient.productToJson(it)) } })
                        put("price_list_items", JSONArray().apply { _priceListItems.value.forEach { put(SupabaseClient.priceListItemToJson(it)) } })
                        put("item_group_photos", JSONArray().apply { _itemGroupPhotos.value.forEach { put(SupabaseClient.groupPhotoToJson(it)) } })
                        put("catalog_folders", JSONArray().apply {
                            _catalogFolders.value.forEach { folder ->
                                put(
                                    JSONObject().apply {
                                        put("id", folder.effectiveId())
                                        put("path", folder.normalizedPath())
                                        put("created_by_uid", folder.createdByUid)
                                    }
                                )
                            }
                        })
                        put("stock_movements", JSONArray().apply { _stockMovements.value.forEach { put(SupabaseClient.stockMovementToJson(it)) } })
                        put("orders", JSONArray().apply { _orders.value.forEach { put(SupabaseClient.orderToJson(it)) } })
                        put("payments", JSONArray().apply { _payments.value.forEach { put(SupabaseClient.paymentToJson(it)) } })
                        put("staff", JSONArray().apply { _staff.value.forEach { put(SupabaseClient.staffToJson(it)) } })
                        put("chat_messages", JSONArray().apply { _chatMessages.value.forEach { put(SupabaseClient.chatMessageToJson(it)) } })
                        if (activeSessionIsMainAdmin) {
                            put("deleted_entries", JSONArray().apply { _deletedEntries.value.forEach { put(it.toJson()) } })
                        }
                    }
                    val target = File(ctx.filesDir, STORE_FILE_NAME)
                    val backup = File(ctx.filesDir, "$STORE_FILE_NAME.bak")
                    val tmp = File(ctx.filesDir, "$STORE_FILE_NAME.tmp")
                    val payload = root.toString()
                    tmp.writeText(payload, Charsets.UTF_8)
                    if (target.exists() && target.length() > 2L) {
                        runCatching { target.copyTo(backup, overwrite = true) }
                    }
                    if (!tmp.renameTo(target)) {
                        target.writeText(payload, Charsets.UTF_8)
                        tmp.delete()
                    }
                } catch (ex: Exception) {
                    Log.w(TAG, "Failed to persist local store: ${ex.message}")
                }
            }
        }
    }

    private suspend fun loadLocalOrMigrateFromCache(context: Context) {
        val file = File(context.filesDir, STORE_FILE_NAME)
        val backupFile = File(context.filesDir, "$STORE_FILE_NAME.bak")
        val candidateFiles = listOf(file, backupFile).filter { it.exists() && it.length() > 2L }
        for (candidate in candidateFiles) {
            try {
                val root = JSONObject(candidate.readText(Charsets.UTF_8))
                root.optJSONObject("deleted_tombstones")?.let { tombstonesObj ->
                    val keys = tombstonesObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        // Order Protection Law: never reload stale persisted order tombstones from disk
                        // (active user deletes are restored right below from `pending_deletes`).
                        if (k.isNotBlank() && !k.startsWith("orders:")) {
                            deletionTombstones[k] = tombstonesObj.optLong(k, System.currentTimeMillis())
                        }
                    }
                }
                root.optJSONArray("pending_deletes")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val col = obj.optString("collection", "").trim()
                        val id = obj.optString("id", "").trim()
                        if (col.isNotBlank() && id.isNotBlank()) {
                            val key = "$col:$id"
                            pendingCloudDeletes[key] = PendingCloudDelete(
                                collection = col,
                                id = id,
                                needsFirebase = obj.optBoolean("needs_firebase", true),
                                needsSupabase = obj.optBoolean("needs_supabase", SupabaseConfig.isConfigured),
                                needsMysql = obj.optBoolean("needs_mysql", MysqlConfig.isConfigured)
                            )
                            deletionTombstones.putIfAbsent(key, System.currentTimeMillis())
                        }
                    }
                }
                root.optJSONArray("permanent_deleted_product_ids")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val id = arr.optString(i, "").trim()
                        if (id.isNotBlank()) permanentDeletedProductIds.add(id)
                    }
                }
                root.optJSONArray("permanent_deleted_product_name_keys")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val nk = arr.optString(i, "").trim()
                        if (nk.isNotBlank()) permanentDeletedProductNameKeys.add(nk)
                    }
                }
                _parties.value = readArray(root, "parties", SupabaseClient::jsonToParty)
                    .filterNot { isRecentlyDeleted("parties", it.id) }
                _products.value = readArray(root, "products", SupabaseClient::jsonToProduct)
                    .filter { it.id.isNotBlank() && !isPermanentlyDeletedProduct(it.id, normalizePriceListKey(it.name)) }
                    .distinctBy { it.id }
                _priceListItems.value = readArray(root, "price_list_items", SupabaseClient::jsonToPriceListItem)
                    .filterNot { isRecentlyDeleted("price_list_items", it.id) }
                _itemGroupPhotos.value = readArray(root, "item_group_photos", SupabaseClient::jsonToGroupPhoto)
                    .filterNot { isRecentlyDeleted("item_group_photos", it.effectiveKey()) }
                _catalogFolders.value = readArray(root, "catalog_folders") { obj ->
                    val path = normalizeCatalogFolderPath(obj.optString("path", ""))
                    if (path.isBlank()) null
                    else CatalogFolder(
                        id = obj.optString("id", "").ifBlank { catalogFolderDocId(path) },
                        path = path,
                        createdByUid = obj.optString("created_by_uid", "")
                    )
                }.filterNot { isRecentlyDeleted("catalog_folders", it.effectiveId()) }
                _stockMovements.value = readArray(root, "stock_movements", SupabaseClient::jsonToStockMovement)
                _orders.value = readArray(root, "orders", SupabaseClient::jsonToOrder)
                    .filterNot { isRecentlyDeleted("orders", it.id) }
                _payments.value = readArray(root, "payments", SupabaseClient::jsonToPayment)
                    .filterNot { isRecentlyDeleted("payments", it.id) }
                _staff.value = readArray(root, "staff", SupabaseClient::jsonToStaff)
                    .filterNot { isRecentlyDeleted("staff", it.email.trim().lowercase(Locale.ROOT)) }
                _chatMessages.value = readArray(root, "chat_messages", SupabaseClient::jsonToChatMessage)
                    .filterNot { isRecentlyDeleted("chat_messages", it.id) }
                if (activeSessionIsMainAdmin) {
                    _deletedEntries.value = readArray(root, "deleted_entries", DeletedEntry::fromJson)
                        .filterNot { isRecentlyDeleted("deleted_entries", it.id) }
                        .sortedByDescending { it.effectiveDeletedMillis() }
                }
                if (pendingCloudDeletes.isNotEmpty()) {
                    scope.launch { flushPendingDeletes() }
                }
                return
            } catch (ex: Exception) {
                Log.w(TAG, "Could not parse ${candidate.name}, trying fallback: ${ex.message}")
            }
        }

        try {
            val db = FirestoreSyncProvider.getDatabase(context)
            val parties = readFirestoreCacheOnly(db, "parties", Party::class.java)
                .filterNot { isRecentlyDeleted("parties", it.id) }
            val products = readFirestoreCacheOnly(db, "products", Product::class.java)
                .filter { it.id.isNotBlank() && !isPermanentlyDeletedProduct(it.id, normalizePriceListKey(it.name)) }
                .distinctBy { it.id }
            val priceList = readFirestoreCacheOnly(db, "price_list_items", PriceListItem::class.java)
                .filterNot { isRecentlyDeleted("price_list_items", it.id) }
            val groupPhotos = readFirestoreCacheOnly(db, "item_group_photos", ItemGroupPhoto::class.java)
                .filterNot { isRecentlyDeleted("item_group_photos", it.effectiveKey()) }
            val stockMovements = readFirestoreCacheOnly(db, "stock_movements", StockMovement::class.java)
            val orders = readFirestoreCacheOnly(db, "orders", Order::class.java)
                .filterNot { isRecentlyDeleted("orders", it.id) }
            val payments = readFirestoreCacheOnly(db, "payments", Payment::class.java)
                .filterNot { isRecentlyDeleted("payments", it.id) }
            val staff = readFirestoreCacheOnly(db, "staff", StaffMember::class.java)
                .filterNot { isRecentlyDeleted("staff", it.email.trim().lowercase(Locale.ROOT)) }
            val chat = readFirestoreCacheOnly(db, "chat_messages", ChatMessage::class.java)
                .filterNot { isRecentlyDeleted("chat_messages", it.id) }

            if (parties.isNotEmpty() || products.isNotEmpty() || orders.isNotEmpty() ||
                priceList.isNotEmpty() || payments.isNotEmpty() || staff.isNotEmpty() || chat.isNotEmpty()
            ) {
                _parties.value = parties
                _products.value = products
                _priceListItems.value = priceList
                _itemGroupPhotos.value = groupPhotos
                _stockMovements.value = stockMovements
                _orders.value = orders
                _payments.value = payments
                _staff.value = staff
                _chatMessages.value = chat.sortedBy { it.createdMillis() }
                persistNow()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Log.d(TAG, "No prior local Firestore disk cache to seed: ${ex.message}")
        }
    }

    private suspend fun <T : Any> readFirestoreCacheOnly(
        db: com.google.firebase.firestore.FirebaseFirestore,
        collection: String,
        clazz: Class<T>
    ): List<T> = try {
        db.collection(collection)
            .get(Source.CACHE)
            .await()
            .documents
            .mapNotNull { doc ->
                FirestoreSyncProvider.parseDocumentSafely(doc, clazz, collection)
            }
    } catch (_: Exception) {
        emptyList()
    }

    private fun <T> readArray(
        root: JSONObject,
        key: String,
        mapper: (JSONObject) -> T?
    ): List<T> {
        val arr = root.optJSONArray(key) ?: return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let(mapper)?.let { add(it) }
            }
        }
    }
}
