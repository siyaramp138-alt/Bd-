package com.example.data

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.coroutineContext
import java.util.Locale

/**
 * Dual-engine Firebase Firestore bridge for BD Enterprises Indore.
 *
 * - ALWAYS uses the configured named database (`R.string.firestore_database_id`) via
 *   [FirestoreSyncProvider.getDatabase] — NEVER parameterless `Firebase.firestore`.
 * - Runs quota-optimized real-time snapshot listeners (`observeCollectionOptimized` /
 *   `observeQueryWithCacheFallback`) scoped strictly by role (`ADMIN` vs `EMPLOYEE`) to
 *   match `firestore.rules`.
 * - Mirrors every write & delete using exact `firestore.rules`-compliant payloads
 *   (`FieldValue.serverTimestamp()`, immutable `createdAt`, whitelisted `affectedKeys()`).
 * - If Firestore hits `RESOURCE_EXHAUSTED` (free daily quota limit), marks
 *   [firebaseQuotaExceeded] = `true` and degrades cleanly without crashing the UI so
 *   local cache (+ optional Google Drive backup) continue running without interruption.
 */
object FirestoreDualBridge {
    private const val TAG = "FirestoreDualBridge"

    interface RealtimeCallbacks {
        fun onParties(items: List<Party>, fromCache: Boolean, quotaExceeded: Boolean, removedIds: Set<String> = emptySet(), isFullSnapshot: Boolean = false)
        fun onProducts(items: List<Product>, fromCache: Boolean, quotaExceeded: Boolean, removedIds: Set<String> = emptySet(), isFullSnapshot: Boolean = false)
        fun onPriceListItems(items: List<PriceListItem>, fromCache: Boolean, quotaExceeded: Boolean, removedIds: Set<String> = emptySet(), isFullSnapshot: Boolean = false)
        fun onItemGroupPhotos(items: List<ItemGroupPhoto>, fromCache: Boolean, quotaExceeded: Boolean, removedIds: Set<String> = emptySet(), isFullSnapshot: Boolean = false)
        fun onOrders(items: List<Order>, fromCache: Boolean, quotaExceeded: Boolean, removedIds: Set<String> = emptySet(), isFullSnapshot: Boolean = false, hasPendingWrites: Boolean = false)
        fun onPayments(items: List<Payment>, fromCache: Boolean, quotaExceeded: Boolean, removedIds: Set<String> = emptySet(), isFullSnapshot: Boolean = false)
        fun onStaff(items: List<StaffMember>, fromCache: Boolean, quotaExceeded: Boolean, removedIds: Set<String> = emptySet(), isFullSnapshot: Boolean = false)
        fun onStockMovements(items: List<StockMovement>, fromCache: Boolean, quotaExceeded: Boolean)
        fun onChatMessages(items: List<ChatMessage>, fromCache: Boolean, quotaExceeded: Boolean, removedIds: Set<String> = emptySet(), isFullSnapshot: Boolean = false)
        fun onDeletedEntries(items: List<DeletedEntry>, fromCache: Boolean, quotaExceeded: Boolean, removedIds: Set<String> = emptySet(), isFullSnapshot: Boolean = false) {}
        fun onDeletedProductTombstones(ids: Set<String>, nameKeys: Set<String>) {}
        fun onCatalogFolders(items: List<CatalogFolder>, removedIds: Set<String> = emptySet()) {}
    }

    private val _firebaseStatus = MutableStateFlow(CloudSyncStatus.CONNECTING)
    val firebaseStatus: StateFlow<CloudSyncStatus> = _firebaseStatus.asStateFlow()

    private val _firebaseLive = MutableStateFlow(false)
    val firebaseLive: StateFlow<Boolean> = _firebaseLive.asStateFlow()

    private val _firebaseQuotaExceeded = MutableStateFlow(false)
    val firebaseQuotaExceeded: StateFlow<Boolean> = _firebaseQuotaExceeded.asStateFlow()

    private val _lastFirebaseSyncMillis = MutableStateFlow(0L)
    val lastFirebaseSyncMillis: StateFlow<Long> = _lastFirebaseSyncMillis.asStateFlow()

    private val _lastFirebaseError = MutableStateFlow<String?>(null)
    val lastFirebaseError: StateFlow<String?> = _lastFirebaseError.asStateFlow()

    private val _firmProfilesVersion = MutableStateFlow(0)
    val firmProfilesVersion: StateFlow<Int> = _firmProfilesVersion.asStateFlow()

    @Volatile
    private var firmProfilesRegistration: com.google.firebase.firestore.ListenerRegistration? = null

    @Volatile
    private var deletedProductTombstonesRegistration: com.google.firebase.firestore.ListenerRegistration? = null

    @Volatile
    private var catalogFoldersRegistration: com.google.firebase.firestore.ListenerRegistration? = null

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var listenerScope: CoroutineScope? = null

    @Volatile
    private var activeSessionKey: String? = null

    @Volatile
    private var activeRole: StaffRole? = null

    @Volatile
    private var lastUid: String? = null

    @Volatile
    private var lastRole: StaffRole? = null

    @Volatile
    private var lastCanViewPriceList: Boolean = false

    @Volatile
    private var lastIsMainAdmin: Boolean = false

    @Volatile
    private var lastCallbacks: RealtimeCallbacks? = null

    private fun getDb(): FirebaseFirestore? {
        val ctx = appContext ?: return null
        return try {
            FirestoreSyncProvider.getDatabase(ctx)
        } catch (ex: Exception) {
            Log.w(TAG, "Firestore instance unavailable: ${ex.message}")
            null
        }
    }

    private const val SYNC_PREFS_NAME = "bd_ent_firestore_sync_meta"
    private const val ORDERS_BACKFILL_KEY_PREFIX = "orders_full_backfill_v4_"

    private fun isOrdersBackfillDone(context: Context?, uid: String): Boolean {
        val ctx = context ?: appContext ?: return false
        if (uid.isBlank()) return false
        return ctx.getSharedPreferences(SYNC_PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean("$ORDERS_BACKFILL_KEY_PREFIX$uid", false)
    }

    private fun markOrdersBackfillDone(context: Context?, uid: String) {
        val ctx = context ?: appContext ?: return
        if (uid.isBlank()) return
        ctx.getSharedPreferences(SYNC_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("$ORDERS_BACKFILL_KEY_PREFIX$uid", true)
            .apply()
    }

    fun initContext(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
    }

    fun resetQuotaFlag() {
        _firebaseQuotaExceeded.value = false
        _lastFirebaseError.value = null
    }

    fun restartListeners(): Boolean {
        val ctx = appContext ?: return false
        val uid = lastUid ?: Firebase.auth.currentUser?.uid ?: return false
        val role = lastRole ?: activeRole ?: return false
        val cb = lastCallbacks ?: return false
        startListeners(
            context = ctx,
            uid = uid,
            role = role,
            canViewPriceList = lastCanViewPriceList,
            isMainAdmin = lastIsMainAdmin,
            callbacks = cb,
            forceRestart = true
        )
        return true
    }

    fun startListeners(
        context: Context,
        uid: String,
        role: StaffRole,
        canViewPriceList: Boolean,
        isMainAdmin: Boolean = false,
        callbacks: RealtimeCallbacks,
        forceRestart: Boolean = false
    ) {
        initContext(context)
        lastUid = uid
        lastRole = role
        lastCanViewPriceList = canViewPriceList
        lastIsMainAdmin = isMainAdmin
        lastCallbacks = callbacks

        val sessionKey = "${uid}_${role.name}_${canViewPriceList}_$isMainAdmin"
        if (!forceRestart && activeSessionKey == sessionKey && listenerScope != null) return

        stopListeners(clearRememberedSession = false)
        activeSessionKey = sessionKey
        activeRole = role

        val db = getDb() ?: run {
            _firebaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
            _firebaseLive.value = false
            _lastFirebaseError.value = "Firestore database unavailable on this device."
            return
        }
        val auth = Firebase.auth
        if (auth.currentUser?.uid != uid) {
            _lastFirebaseError.value = "Sign in with Google to sync Firebase cloud data."
            return
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        listenerScope = scope
        _firebaseStatus.value = CloudSyncStatus.CONNECTING
        _firebaseQuotaExceeded.value = false
        _lastFirebaseError.value = null

        val isAdmin = role == StaffRole.ADMIN
        val isDeliveryBoy = role == StaffRole.DELIVERY_BOY
        val authEmail = auth.currentUser?.email?.trim()?.lowercase(Locale.ROOT).orEmpty()

        // Delivery Boy ONLY listens to orders assigned to their Gmail — zero access to other collections
        if (isDeliveryBoy) {
            if (authEmail.isNotBlank()) {
                scope.launch {
                    runCatching { auth.currentUser?.getIdToken(false)?.await() }
                    collectSafely("orders", uid, retryOnceOnPermissionDenied = true) {
                        FirestoreSyncProvider.observeQueryWithCacheFallback(
                            query = db.collection("orders").whereEqualTo("deliveryBoyId", authEmail),
                            collectionPath = "orders",
                            clazz = Order::class.java,
                            auth = auth,
                            uid = uid
                        ).collect { synced ->
                            recordFirebaseSignal(synced.isFromCache, synced.isQuotaExceeded)
                            callbacks.onOrders(synced.items, synced.isFromCache, synced.isQuotaExceeded, synced.removedIds, synced.isFullSnapshot, synced.hasPendingWrites)
                        }
                    }
                }
            } else {
                _lastFirebaseError.value = "Google account email missing. Please sign in again."
            }
            return
        }

        // 1. Parties (All active staff see full party directory)
        scope.launch {
            collectSafely("parties", uid) {
                FirestoreSyncProvider.observeCollectionOptimized(
                    collection = db.collection("parties"),
                    collectionPath = "parties",
                    clazz = Party::class.java,
                    auth = auth,
                    uid = uid
                ).collect { synced ->
                    recordFirebaseSignal(synced.isFromCache, synced.isQuotaExceeded)
                    callbacks.onParties(synced.items, synced.isFromCache, synced.isQuotaExceeded, synced.removedIds, synced.isFullSnapshot)
                }
            }
        }

        // 2. Products (All staff)
        scope.launch {
            collectSafely("products", uid) {
                FirestoreSyncProvider.observeCollectionOptimized(
                    collection = db.collection("products"),
                    collectionPath = "products",
                    clazz = Product::class.java,
                    auth = auth,
                    uid = uid
                ).collect { synced ->
                    recordFirebaseSignal(synced.isFromCache, synced.isQuotaExceeded)
                    callbacks.onProducts(synced.items, synced.isFromCache, synced.isQuotaExceeded, synced.removedIds, synced.isFullSnapshot)
                }
            }
        }

        // 3. Price List Items (Admin or staff with canViewPriceList)
        if (isAdmin || canViewPriceList) {
            scope.launch {
                collectSafely("price_list_items", uid) {
                    FirestoreSyncProvider.observeCollectionOptimized(
                        collection = db.collection("price_list_items"),
                        collectionPath = "price_list_items",
                        clazz = PriceListItem::class.java,
                        auth = auth,
                        uid = uid
                    ).collect { synced ->
                        recordFirebaseSignal(synced.isFromCache, synced.isQuotaExceeded)
                        callbacks.onPriceListItems(synced.items, synced.isFromCache, synced.isQuotaExceeded, synced.removedIds, synced.isFullSnapshot)
                    }
                }
            }
        }

        // 3b. Firm Profiles & Custom Logos (All staff read, Main Admin writes)
        val ctxForFirms = appContext
        if (ctxForFirms != null) {
            firmProfilesRegistration?.remove()
            firmProfilesRegistration = db.collection("firm_profiles")
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        Log.w(TAG, "firm_profiles listener error: ${err.message}")
                        return@addSnapshotListener
                    }
                    if (snap != null && !snap.isEmpty) {
                        var changed = false
                        snap.documents.forEach { doc ->
                            val data = doc.data ?: return@forEach
                            val details = CompanyDetailsStore.fromFirestoreMap(doc.id, data)
                            CompanyDetailsStore.saveFirmDetails(ctxForFirms, details, setAsActive = false)
                            changed = true
                        }
                        if (changed) {
                            _firmProfilesVersion.value = _firmProfilesVersion.value + 1
                        }
                    }
                }
        }

        // 3c. Permanent Deleted Product Tombstones (Cache-first + updatedAt delta so deleted items
        // NEVER resurrect while consuming ~0 cloud reads on subsequent launches)
        deletedProductTombstonesRegistration?.remove()
        deletedProductTombstonesRegistration = null
        scope.launch {
            try {
                val tombCol = db.collection("deleted_product_tombstones")
                var maxTombTs: com.google.firebase.Timestamp? = null
                var cachedTombCount = 0
                val cachedSnap = runCatching { tombCol.get(Source.CACHE).await() }.getOrNull()
                if (cachedSnap != null && !cachedSnap.isEmpty) {
                    cachedTombCount = cachedSnap.size()
                    val ids = HashSet<String>(cachedSnap.size())
                    val nameKeys = HashSet<String>(cachedSnap.size())
                    cachedSnap.documents.forEach { doc ->
                        val pid = (doc.getString("productId") ?: doc.id).trim()
                        if (pid.isNotBlank()) ids.add(pid)
                        val nk = doc.getString("nameKey").orEmpty().trim()
                        if (nk.isNotBlank()) nameKeys.add(nk)
                        val ts = runCatching { doc.getTimestamp("updatedAt") }.getOrNull()
                        if (ts != null && (maxTombTs == null || ts > maxTombTs!!)) {
                            maxTombTs = ts
                        }
                    }
                    if (ids.isNotEmpty() || nameKeys.isNotEmpty()) {
                        callbacks.onDeletedProductTombstones(ids, nameKeys)
                    }
                }
                val tombQuery: Query = if (cachedTombCount >= 20 && maxTombTs != null) {
                    val sinceSec = (maxTombTs!!.seconds - 120L).coerceAtLeast(0L)
                    tombCol.whereGreaterThan("updatedAt", com.google.firebase.Timestamp(sinceSec, 0))
                } else {
                    tombCol
                }
                deletedProductTombstonesRegistration = tombQuery.addSnapshotListener { snap, err ->
                    if (err != null) {
                        Log.w(TAG, "deleted_product_tombstones listener error: ${err.message}")
                        return@addSnapshotListener
                    }
                    if (snap != null && !snap.isEmpty) {
                        val ids = HashSet<String>(snap.size())
                        val nameKeys = HashSet<String>(snap.size())
                        snap.documents.forEach { doc ->
                            val pid = (doc.getString("productId") ?: doc.id).trim()
                            if (pid.isNotBlank()) ids.add(pid)
                            val nk = doc.getString("nameKey").orEmpty().trim()
                            if (nk.isNotBlank()) nameKeys.add(nk)
                        }
                        if (ids.isNotEmpty() || nameKeys.isNotEmpty()) {
                            callbacks.onDeletedProductTombstones(ids, nameKeys)
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: Exception) {
                Log.w(TAG, "deleted_product_tombstones init failed: ${ex.message}")
            }
        }

        // 3d. Manual Nested Catalog Folders (All staff read/sync folder hierarchy)
        catalogFoldersRegistration?.remove()
        catalogFoldersRegistration = db.collection("catalog_folders")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "catalog_folders listener error: ${err.message}")
                    return@addSnapshotListener
                }
                if (snap != null) {
                    val removedIds = snap.documentChanges
                        .filter { it.type == com.google.firebase.firestore.DocumentChange.Type.REMOVED }
                        .map { it.document.id }
                        .toSet()
                    val folders = snap.documents.mapNotNull { doc ->
                        try {
                            val rawPath = doc.getString("path").orEmpty()
                            val norm = normalizeCatalogFolderPath(rawPath)
                            if (norm.isBlank()) null
                            else CatalogFolder(
                                id = doc.id.ifBlank { catalogFolderDocId(norm) },
                                path = norm,
                                createdByUid = doc.getString("createdByUid").orEmpty(),
                                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            )
                        } catch (_: Exception) {
                            null
                        }
                    }
                    callbacks.onCatalogFolders(folders, removedIds)
                }
            }

        // 4. Item Group Photos (All staff)
        scope.launch {
            collectSafely("item_group_photos", uid) {
                FirestoreSyncProvider.observeCollectionOptimized(
                    collection = db.collection("item_group_photos"),
                    collectionPath = "item_group_photos",
                    clazz = ItemGroupPhoto::class.java,
                    auth = auth,
                    uid = uid
                ).collect { synced ->
                    recordFirebaseSignal(synced.isFromCache, synced.isQuotaExceeded)
                    callbacks.onItemGroupPhotos(synced.items, synced.isFromCache, synced.isQuotaExceeded, synced.removedIds, synced.isFullSnapshot)
                }
            }
        }

        // 5. Orders (Admin: cache-first + ONE-TIME full historical backfill + ultra-low-read delta
        // listener so all old & live orders appear immediately without exhausting Firebase quota!
        // Employee: scoped strictly to createdByUid per firestore.rules.)
        scope.launch {
            val needAdminBackfill = isAdmin && (!isOrdersBackfillDone(context, uid) || PrimaryDataStore.orders.value.size < 10)
            val flow = if (isAdmin) {
                FirestoreSyncProvider.observeCollectionOptimized(
                    collection = db.collection("orders"),
                    collectionPath = "orders",
                    clazz = Order::class.java,
                    auth = auth,
                    uid = uid,
                    deltaThreshold = 15,
                    requireFullBackfill = needAdminBackfill,
                    onFullBackfillComplete = { markOrdersBackfillDone(context, uid) }
                )
            } else {
                FirestoreSyncProvider.observeQueryWithCacheFallback(
                    query = db.collection("orders").whereEqualTo("createdByUid", uid),
                    collectionPath = "orders",
                    clazz = Order::class.java,
                    auth = auth,
                    uid = uid
                )
            }
            collectSafely("orders", uid) {
                flow.collect { synced ->
                    recordFirebaseSignal(synced.isFromCache, synced.isQuotaExceeded)
                    callbacks.onOrders(synced.items, synced.isFromCache, synced.isQuotaExceeded, synced.removedIds, isAdmin && synced.isFullSnapshot, synced.hasPendingWrites)
                }
            }
        }

        // 6. Payments (Admin all / Employee createdByUid)
        scope.launch {
            val flow = if (isAdmin) {
                FirestoreSyncProvider.observeCollectionOptimized(
                    collection = db.collection("payments"),
                    collectionPath = "payments",
                    clazz = Payment::class.java,
                    auth = auth,
                    uid = uid
                )
            } else {
                FirestoreSyncProvider.observeQueryWithCacheFallback(
                    query = db.collection("payments").whereEqualTo("createdByUid", uid),
                    collectionPath = "payments",
                    clazz = Payment::class.java,
                    auth = auth,
                    uid = uid
                )
            }
            collectSafely("payments", uid) {
                flow.collect { synced ->
                    recordFirebaseSignal(synced.isFromCache, synced.isQuotaExceeded)
                    callbacks.onPayments(synced.items, synced.isFromCache, synced.isQuotaExceeded, synced.removedIds, isAdmin && synced.isFullSnapshot)
                }
            }
        }

        // 7. Staff directory (Admin ONLY per firestore.rules)
        if (isAdmin) {
            scope.launch {
                collectSafely("staff", uid) {
                    FirestoreSyncProvider.observeQueryWithCacheFallback(
                        query = db.collection("staff"),
                        collectionPath = "staff",
                        clazz = StaffMember::class.java,
                        auth = auth,
                        uid = uid
                    ).collect { synced ->
                        recordFirebaseSignal(synced.isFromCache, synced.isQuotaExceeded)
                        callbacks.onStaff(synced.items, synced.isFromCache, synced.isQuotaExceeded, synced.removedIds, synced.isFullSnapshot)
                    }
                }
            }
        }

        // 8. Stock Movements (Admin all recent / Employee own recent)
        scope.launch {
            val query = if (isAdmin) {
                db.collection("stock_movements")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(150)
            } else {
                db.collection("stock_movements")
                    .whereEqualTo("performedByUid", uid)
                    .limit(80)
            }
            collectSafely("stock_movements", uid) {
                FirestoreSyncProvider.observeQueryWithCacheFallback(
                    query = query,
                    collectionPath = "stock_movements",
                    clazz = StockMovement::class.java,
                    auth = auth,
                    uid = uid
                ).collect { synced ->
                    recordFirebaseSignal(synced.isFromCache, synced.isQuotaExceeded)
                    callbacks.onStockMovements(synced.items, synced.isFromCache, synced.isQuotaExceeded)
                }
            }
        }

        // 9. Chat Messages (All staff — latest 120)
        scope.launch {
            collectSafely("chat_messages", uid) {
                FirestoreSyncProvider.observeQueryWithCacheFallback(
                    query = db.collection("chat_messages")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(120),
                    collectionPath = "chat_messages",
                    clazz = ChatMessage::class.java,
                    auth = auth,
                    uid = uid
                ).collect { synced ->
                    recordFirebaseSignal(synced.isFromCache, synced.isQuotaExceeded)
                    callbacks.onChatMessages(
                        synced.items.sortedWith(compareBy<ChatMessage> { it.createdMillis() }.thenBy { it.id }),
                        synced.isFromCache,
                        synced.isQuotaExceeded,
                        synced.removedIds,
                        false
                    )
                }
            }
        }

        // 10. Main Admin ONLY: Silent Deleted Entries Vault
        if (isMainAdmin) {
            scope.launch {
                collectSafely("deleted_entries", uid) {
                    FirestoreSyncProvider.observeQueryWithCacheFallback(
                        query = db.collection("deleted_entries")
                            .orderBy("deletedAtMillis", Query.Direction.DESCENDING)
                            .limit(300),
                        collectionPath = "deleted_entries",
                        clazz = DeletedEntry::class.java,
                        auth = auth,
                        uid = uid
                    ).collect { synced ->
                        recordFirebaseSignal(synced.isFromCache, synced.isQuotaExceeded)
                        callbacks.onDeletedEntries(
                            synced.items.sortedByDescending { it.effectiveDeletedMillis() },
                            synced.isFromCache,
                            synced.isQuotaExceeded,
                            synced.removedIds,
                            synced.isFullSnapshot
                        )
                    }
                }
            }
        }
    }

    fun stopListeners(clearRememberedSession: Boolean = true) {
        firmProfilesRegistration?.remove()
        firmProfilesRegistration = null
        deletedProductTombstonesRegistration?.remove()
        deletedProductTombstonesRegistration = null
        catalogFoldersRegistration?.remove()
        catalogFoldersRegistration = null
        listenerScope?.let { sc ->
            (sc.coroutineContext[Job])?.cancel()
        }
        listenerScope = null
        activeSessionKey = null
        activeRole = null
        if (clearRememberedSession) {
            lastUid = null
            lastRole = null
            lastCallbacks = null
        }
        _firebaseLive.value = false
    }

    private suspend fun collectSafely(
        collectionPath: String,
        uid: String,
        retryOnceOnPermissionDenied: Boolean = false,
        block: suspend () -> Unit
    ) {
        var transientAttempt = 0
        var unexpectedAttempt = 0
        var permissionRetried = false
        val transientDelaysMs = longArrayOf(4_000L, 8_000L, 15_000L, 30_000L, 45_000L)
        while (coroutineContext.isActive && Firebase.auth.currentUser?.uid == uid) {
            try {
                block()
                return
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: Exception) {
                if (Firebase.auth.currentUser?.uid == uid) {
                    handleFirestoreError(ex, OperationType.LIST, collectionPath)
                }
                val fsEx = FirestoreSyncProvider.extractFirestoreException(ex)
                if (FirestoreSyncProvider.isQuotaExceededError(ex)) {
                    _firebaseQuotaExceeded.value = true
                    _firebaseLive.value = false
                    _firebaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
                    _lastFirebaseError.value = "Firebase daily quota reached. Local cache stays active."
                    return
                }
                if (fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    if (retryOnceOnPermissionDenied && !permissionRetried && coroutineContext.isActive) {
                        permissionRetried = true
                        runCatching { Firebase.auth.currentUser?.getIdToken(true)?.await() }
                        delay(5_000L)
                        continue
                    }
                    _firebaseLive.value = false
                    _firebaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
                    _lastFirebaseError.value = "Permission denied on $collectionPath. Verify staff role & Firestore rules."
                    Log.w(TAG, "Firebase listener for $collectionPath denied: ${ex.message}")
                    return
                }
                if (FirestoreSyncProvider.isTransientOrQuotaError(ex)) {
                    _firebaseLive.value = false
                    _firebaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
                    _lastFirebaseError.value = "Firebase network interrupted (${fsEx?.code?.name ?: "offline"}). Retrying..."
                    val waitMs = transientDelaysMs[minOf(transientAttempt, transientDelaysMs.lastIndex)]
                    transientAttempt++
                    if (coroutineContext.isActive) {
                        delay(waitMs)
                        continue
                    }
                    return
                } else {
                    Log.w(TAG, "Firebase listener error on $collectionPath (attempt ${unexpectedAttempt + 1}): ${ex.message}")
                    if (unexpectedAttempt < 2 && coroutineContext.isActive) {
                        unexpectedAttempt++
                        delay(12_000L)
                        continue
                    }
                    _lastFirebaseError.value = "Firebase sync paused on $collectionPath: ${ex.message?.take(90).orEmpty()}"
                    return
                }
            }
        }
    }

    private fun recordFirebaseSignal(isFromCache: Boolean, isQuotaExceeded: Boolean) {
        when {
            isQuotaExceeded -> {
                _firebaseQuotaExceeded.value = true
                _firebaseLive.value = false
                _firebaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
                _lastFirebaseError.value = "Firebase daily quota reached."
            }
            !isFromCache -> {
                _firebaseQuotaExceeded.value = false
                _firebaseLive.value = true
                _firebaseStatus.value = CloudSyncStatus.LIVE_SYNCED
                _lastFirebaseError.value = null
                _lastFirebaseSyncMillis.value = System.currentTimeMillis()
            }
            else -> {
                if (!_firebaseLive.value) {
                    _firebaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
                }
            }
        }
    }

    // --- STAFF LOOKUP ---

    suspend fun fetchStaffByEmail(context: Context, email: String): StaffMember? {
        initContext(context)
        val db = getDb() ?: return null
        val clean = email.trim().lowercase(Locale.ROOT)
        if (clean.length < 5) return null
        return try {
            val doc = withTimeout(5_000L) {
                db.collection("staff").document(clean).get().await()
            }
            if (doc.exists()) {
                doc.toObject(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
        } catch (te: TimeoutCancellationException) {
            Log.w(TAG, "fetchStaffByEmail timed out for $clean, falling back to cache")
            try {
                db.collection("staff").document(clean).get(Source.CACHE).await()
                    .toObject(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } catch (_: Exception) {
                null
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            handleFirestoreError(ex, OperationType.GET, "staff/$clean")
            if (FirestoreSyncProvider.isQuotaExceededError(ex)) {
                _firebaseQuotaExceeded.value = true
                _firebaseLive.value = false
            }
            try {
                db.collection("staff").document(clean).get(Source.CACHE).await()
                    .toObject(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } catch (_: Exception) {
                null
            }
        }
    }

    // --- EXACT FIRESTORE.RULES-COMPLIANT DUAL WRITES ---

    private suspend fun executeWrite(
        opType: OperationType,
        path: String,
        timeoutMs: Long = 8_000L,
        block: suspend (FirebaseFirestore) -> Unit
    ): Result<Unit> {
        if (Firebase.auth.currentUser == null) {
            return Result.failure(IllegalStateException("Not signed in"))
        }
        val db = getDb() ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        return try {
            withTimeout(timeoutMs) {
                block(db)
            }
            _firebaseQuotaExceeded.value = false
            _firebaseLive.value = true
            _firebaseStatus.value = CloudSyncStatus.LIVE_SYNCED
            _lastFirebaseError.value = null
            _lastFirebaseSyncMillis.value = System.currentTimeMillis()
            Result.success(Unit)
        } catch (te: TimeoutCancellationException) {
            _firebaseLive.value = false
            _firebaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
            _lastFirebaseError.value = "Firebase sync timed out on $path (queued offline)."
            Log.w(TAG, "Firebase write timed out on $path after ${timeoutMs}ms")
            Result.failure(te)
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            val fsEx = FirestoreSyncProvider.extractFirestoreException(ex)
            if (opType == OperationType.DELETE && fsEx?.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                return Result.success(Unit)
            }
            handleFirestoreError(ex, opType, path)
            if (FirestoreSyncProvider.isQuotaExceededError(ex)) {
                _firebaseQuotaExceeded.value = true
                _firebaseLive.value = false
                _firebaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
                _lastFirebaseError.value = "Firebase daily quota reached."
            } else if (FirestoreSyncProvider.isTransientOrQuotaError(ex)) {
                _firebaseLive.value = false
                _firebaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
                _lastFirebaseError.value = "Firebase offline (${fsEx?.code?.name ?: "network"})."
            } else {
                _lastFirebaseError.value = "Firebase write error on $path: ${ex.message?.take(90).orEmpty()}"
            }
            Result.failure(ex)
        }
    }

    private suspend fun upsertDocSmart(
        db: FirebaseFirestore,
        collection: String,
        docId: String,
        preferUpdate: Boolean,
        createMap: Map<String, Any>,
        updateMap: Map<String, Any>
    ) {
        val ref = db.collection(collection).document(docId)
        if (preferUpdate) {
            try {
                ref.update(updateMap).await()
                return
            } catch (ex: FirebaseFirestoreException) {
                if (ex.code != FirebaseFirestoreException.Code.NOT_FOUND) throw ex
            }
            ref.set(createMap).await()
        } else {
            try {
                ref.set(createMap).await()
            } catch (ex: FirebaseFirestoreException) {
                if (ex.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    // Doc may already exist in Firestore (where rules forbid overwriting createdAt/immutable fields)
                    ref.update(updateMap).await()
                } else {
                    throw ex
                }
            }
        }
    }

    suspend fun upsertStaff(member: StaffMember, isUpdate: Boolean = false): Result<Unit> {
        val email = member.email.trim().lowercase(Locale.ROOT)
        if (email.length < 5) return Result.failure(IllegalArgumentException("Invalid staff email"))
        val authEmail = Firebase.auth.currentUser?.email?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val addedBy = member.addedByEmail.trim().lowercase(Locale.ROOT).ifBlank { authEmail }
        val updateMap = mapOf<String, Any>(
            "name" to member.name.trim().take(120),
            "role" to member.resolvedRole().name,
            "active" to member.active,
            "canCreateOrder" to member.canCreateOrder,
            "canCreateEstimate" to member.canCreateEstimate,
            "canCreatePurchaseOrder" to member.canCreatePurchaseOrder,
            "canDeliverOrder" to member.canDeliverOrder,
            "canCreateItem" to member.canCreateItem,
            "canViewPriceList" to member.canViewPriceList,
            "canDelete" to member.canDelete,
            "canAccessLocalIndore" to member.canAccessLocalIndore,
            "canAccessOutOfIndore" to member.canAccessOutOfIndore,
            "canAccessShopOrder" to member.canAccessShopOrder,
            "canAccessCounterOutside" to member.canAccessCounterOutside,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val createMap = updateMap + mapOf(
            "email" to email,
            "addedByEmail" to addedBy,
            "createdAt" to FieldValue.serverTimestamp()
        )
        return executeWrite(OperationType.WRITE, "staff/$email") { db ->
            upsertDocSmart(db, "staff", email, isUpdate, createMap, updateMap)
        }
    }

    suspend fun updateDeliveryBoyLiveLocation(
        email: String,
        locationLabel: String,
        updatedAtMillis: Long = System.currentTimeMillis()
    ): Result<Unit> {
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        val cleanLoc = locationLabel.trim().take(200)
        if (cleanEmail.length < 5 || cleanLoc.isEmpty()) {
            return Result.failure(IllegalArgumentException("Valid email and location required"))
        }
        val payload = mapOf<String, Any>(
            "lastLocationLabel" to cleanLoc,
            "lastLocationAtMillis" to updatedAtMillis.coerceAtLeast(1L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return executeWrite(OperationType.UPDATE, "staff/$cleanEmail") { db ->
            db.collection("staff").document(cleanEmail).update(payload).await()
        }
    }

    suspend fun deleteStaff(email: String): Result<Unit> {
        val clean = email.trim().lowercase(Locale.ROOT)
        return executeWrite(OperationType.DELETE, "staff/$clean") { db ->
            db.collection("staff").document(clean).delete().await()
            FirestoreSyncProvider.notifyLocalDeletion("staff", clean)
        }
    }

    suspend fun upsertParty(party: Party, isUpdate: Boolean = false): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val userName = Firebase.auth.currentUser?.displayName?.trim()?.take(120).orEmpty()
        val updateMap = mapOf<String, Any>(
            "name" to party.name.trim().take(120),
            "mobile" to party.mobile.trim().take(20),
            "gstOrAddress" to party.gstOrAddress.trim().take(300),
            "city" to party.city.trim().take(60),
            "transportName" to party.transportName.trim().take(120),
            "partyType" to party.resolvedType().name,
            "openingBalance" to party.openingBalance.coerceIn(-100_000_000.0, 100_000_000.0),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val createMap = updateMap + mapOf(
            "createdByUid" to uid,
            "createdByName" to party.createdByName.ifBlank { userName }.take(120),
            "createdAt" to FieldValue.serverTimestamp()
        )
        return executeWrite(OperationType.WRITE, "parties/${party.id}") { db ->
            upsertDocSmart(db, "parties", party.id, isUpdate, createMap, updateMap)
        }
    }

    suspend fun deleteParty(partyId: String): Result<Unit> =
        executeWrite(OperationType.DELETE, "parties/$partyId") { db ->
            db.collection("parties").document(partyId).delete().await()
            FirestoreSyncProvider.notifyLocalDeletion("parties", partyId)
        }

    suspend fun upsertProduct(product: Product, isUpdate: Boolean = false, stockOnly: Boolean = false): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val updateMap: Map<String, Any> = if (stockOnly) {
            mapOf(
                "stockQty" to product.stockQty.coerceIn(-100_000_000.0, 100_000_000.0),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        } else {
            mapOf(
                "name" to product.name.trim().take(120),
                "sku" to product.sku.trim().take(60),
                "unit" to product.unit.trim().ifBlank { "Pcs" }.take(20),
                "category" to product.category.trim().take(240),
                "subGroup" to product.subGroup.trim().take(60),
                "location" to product.location.trim().take(80),
                "purchaseRate" to product.purchaseRate.coerceIn(0.0, 100_000_000.0),
                "sellingRate" to product.sellingRate.coerceIn(0.0, 100_000_000.0),
                "gstPercent" to product.gstPercent.coerceIn(0.0, 100.0),
                "stockQty" to product.stockQty.coerceIn(-100_000_000.0, 100_000_000.0),
                "minAlertLevel" to product.minAlertLevel.coerceIn(0.0, 100_000_000.0),
                "description" to product.description.trim().take(500),
                "photoBase64" to product.photoBase64.trim().take(400_000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }
        val createMap = mapOf<String, Any>(
            "createdByUid" to uid,
            "name" to product.name.trim().take(120),
            "sku" to product.sku.trim().take(60),
            "unit" to product.unit.trim().ifBlank { "Pcs" }.take(20),
            "category" to product.category.trim().take(240),
            "subGroup" to product.subGroup.trim().take(60),
            "location" to product.location.trim().take(80),
            "purchaseRate" to product.purchaseRate.coerceIn(0.0, 100_000_000.0),
            "sellingRate" to product.sellingRate.coerceIn(0.0, 100_000_000.0),
            "gstPercent" to product.gstPercent.coerceIn(0.0, 100.0),
            "stockQty" to product.stockQty.coerceIn(-100_000_000.0, 100_000_000.0),
            "minAlertLevel" to product.minAlertLevel.coerceIn(0.0, 100_000_000.0),
            "description" to product.description.trim().take(500),
            "photoBase64" to product.photoBase64.trim().take(400_000),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return executeWrite(OperationType.WRITE, "products/${product.id}") { db ->
            upsertDocSmart(db, "products", product.id, isUpdate || stockOnly, createMap, updateMap)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> =
        executeWrite(OperationType.DELETE, "products/$productId") { db ->
            db.collection("products").document(productId).delete().await()
            FirestoreSyncProvider.notifyLocalDeletion("products", productId)
        }

    suspend fun createStockMovement(movement: StockMovement): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val userName = Firebase.auth.currentUser?.displayName?.trim()?.take(120).orEmpty()
        if (movement.changeQty == 0.0 || movement.productId.isBlank()) {
            return Result.success(Unit)
        }
        val createMap = mapOf<String, Any>(
            "productId" to movement.productId,
            "productName" to movement.productName.trim().ifBlank { "Item" }.take(120),
            "sku" to movement.sku.trim().take(60),
            "unit" to movement.unit.trim().ifBlank { "Pcs" }.take(20),
            "changeQty" to movement.changeQty.coerceIn(-100_000_000.0, 100_000_000.0),
            "movementType" to movement.resolvedType().name,
            "reason" to movement.reason.trim().take(240),
            "performedByUid" to uid,
            "performedByName" to movement.performedByName.ifBlank { userName }.take(120),
            "createdAt" to FieldValue.serverTimestamp()
        )
        return executeWrite(OperationType.CREATE, "stock_movements/${movement.id}") { db ->
            db.collection("stock_movements").document(movement.id).set(createMap).await()
        }
    }

    suspend fun upsertPriceListItem(item: PriceListItem, isUpdate: Boolean = false): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val updateMap = mapOf<String, Any>(
            "name" to item.name.trim().take(120),
            "nameKey" to item.effectiveNameKey().take(120),
            "category" to item.category.trim().take(60),
            "subGroup" to item.subGroup.trim().take(60),
            "unit" to item.unit.trim().ifBlank { "Pcs" }.take(20),
            "rate" to item.rate.coerceIn(0.0, 100_000_000.0),
            "gstPercent" to item.gstPercent.coerceIn(0.0, 100.0),
            "mrp" to item.mrp.coerceIn(0.0, 100_000_000.0),
            "minOrderQty" to item.minOrderQty.trim().take(40),
            "description" to item.description.trim().take(500),
            "photoBase64" to item.photoBase64.trim().take(400_000),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val createMap = updateMap + mapOf(
            "createdByUid" to uid,
            "createdAt" to FieldValue.serverTimestamp()
        )
        return executeWrite(OperationType.WRITE, "price_list_items/${item.id}") { db ->
            upsertDocSmart(db, "price_list_items", item.id, isUpdate, createMap, updateMap)
        }
    }

    suspend fun deletePriceListItem(itemId: String): Result<Unit> =
        executeWrite(OperationType.DELETE, "price_list_items/$itemId") { db ->
            db.collection("price_list_items").document(itemId).delete().await()
            FirestoreSyncProvider.notifyLocalDeletion("price_list_items", itemId)
        }

    suspend fun upsertItemGroupPhoto(photo: ItemGroupPhoto): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val key = photo.effectiveKey()
        val updateMap = mapOf<String, Any>(
            "groupName" to photo.groupName.trim().ifBlank { "General" }.take(60),
            "photoBase64" to photo.photoBase64.trim().take(400_000),
            "updatedByUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val createMap = updateMap + mapOf("createdAt" to FieldValue.serverTimestamp())
        return executeWrite(OperationType.WRITE, "item_group_photos/$key") { db ->
            upsertDocSmart(db, "item_group_photos", key, preferUpdate = true, createMap, updateMap)
        }
    }

    suspend fun deleteItemGroupPhoto(groupKey: String): Result<Unit> =
        executeWrite(OperationType.DELETE, "item_group_photos/$groupKey") { db ->
            db.collection("item_group_photos").document(groupKey).delete().await()
            FirestoreSyncProvider.notifyLocalDeletion("item_group_photos", groupKey)
        }

    suspend fun upsertOrder(order: Order, isUpdate: Boolean = false): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val authEmail = Firebase.auth.currentUser?.email?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val userName = Firebase.auth.currentUser?.displayName?.trim()?.take(120).orEmpty()

        // Restricted update payload when signed in as Delivery Boy (matches firestore.rules)
        if (activeRole == StaffRole.DELIVERY_BOY &&
            authEmail.isNotBlank() &&
            order.deliveryBoyId.trim().equals(authEmail, ignoreCase = true)
        ) {
            val deliveryUpdateMap = mapOf<String, Any>(
                "status" to order.resolvedStatus().name,
                "items" to order.items.take(50).map { it.toFirestoreMap() },
                "deliveryAssignmentStatus" to order.deliveryAssignmentStatus.trim().uppercase(Locale.ROOT).take(30),
                "deliveryNotes" to order.deliveryNotes.trim().take(1500),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            return executeWrite(OperationType.UPDATE, "orders/${order.id}") { db ->
                db.collection("orders").document(order.id).update(deliveryUpdateMap).await()
            }
        }

        val effectiveFirmId = order.resolvedFirmId().ifBlank { order.resolvedFirm().id }.take(64)
        val updateMap = buildMap<String, Any> {
            put("orderNumber", order.orderNumber.trim().take(40))
            put("documentType", order.resolvedDocumentType().name)
            put("partyId", order.partyId)
            put("partyName", order.partyName.trim().take(120))
            put("partyMobile", order.partyMobile.trim().take(20))
            put("partyGstOrAddress", order.partyGstOrAddress.trim().take(300))
            put("orderLocation", order.orderLocation.trim().take(160))
            put("transportName", order.transportName.trim().take(120))
            put("orderDateMillis", maxOf(1L, order.orderDateMillis))
            put("status", order.resolvedStatus().name)
            put(
                "items",
                order.items.take(50).mapIndexed { idx, li ->
                    li.toFirestoreMap(if (idx == 0) effectiveFirmId else "")
                }
            )
            put("subtotal", maxOf(0.0, order.subtotal))
            put("taxPercent", order.taxPercent.coerceIn(0.0, 100.0))
            put("taxAmount", maxOf(0.0, order.taxAmount))
            put("gstInclusive", false)
            put("discountAmount", maxOf(0.0, order.discountAmount))
            put("grandTotal", maxOf(0.0, order.grandTotal))
            put("advancePaid", maxOf(0.0, order.advancePaid))
            put("notes", order.notes.trim().take(500))
            val (safePrimaryPhoto, safePhotoList) = OrderPhotoHelper.fitPhotosForFirestore(order.allPhotosBase64())
            put("photoBase64", safePrimaryPhoto)
            put("photoBase64List", safePhotoList)
            put("deliveryBoyId", order.deliveryBoyId.trim().lowercase(Locale.ROOT).take(128))
            put("deliveryBoyName", order.deliveryBoyName.trim().take(120))
            put("deliveryBoyPhone", order.deliveryBoyPhone.trim().take(20))
            put("deliveryAssignmentStatus", order.deliveryAssignmentStatus.trim().uppercase(Locale.ROOT).take(30))
            put("deliveryAssignedAtMillis", maxOf(0L, order.deliveryAssignedAtMillis))
            put("deliveryNotes", order.deliveryNotes.trim().take(1500))
            if (effectiveFirmId.isNotBlank()) {
                put("firmId", effectiveFirmId)
            }
            put("updatedAt", FieldValue.serverTimestamp())
        }
        val resolvedCreatorUid = if (activeRole == StaffRole.ADMIN) {
            order.createdByUid.ifBlank { uid }
        } else {
            uid
        }
        val createMap = order.toFirestoreCreateMap(
            uid = resolvedCreatorUid,
            creatorName = order.createdByName.ifBlank { userName },
            resolvedOrderNumber = order.orderNumber.trim().take(40),
            normalizedItems = order.items.take(50)
        )
        return executeWrite(OperationType.WRITE, "orders/${order.id}", timeoutMs = 15_000L) { db ->
            upsertDocSmart(db, "orders", order.id, isUpdate, createMap, updateMap)
        }
    }

    /**
     * Minimal field-only Firestore update for assigning or unassigning a Delivery Boy.
     * Matches `adminAssigningDeliveryBoy` in `firestore.rules` by modifying ONLY the
     * delivery assignment fields (never rewriting `items`, `gstInclusive`, photos, or totals).
     * Falls back to creating the order doc only if it does not yet exist in Firestore (`NOT_FOUND`).
     */
    suspend fun assignDeliveryBoyOnly(
        order: Order,
        clearDeliveryNotes: Boolean = false
    ): Result<Unit> {
        if (Firebase.auth.currentUser == null) {
            return Result.failure(IllegalStateException("Not signed in"))
        }
        val cleanEmail = order.deliveryBoyId.trim().lowercase(Locale.ROOT).take(128)
        val cleanName = order.deliveryBoyName.trim().take(120)
        val cleanPhone = order.deliveryBoyPhone.trim().take(20)
        val cleanStatus = order.deliveryAssignmentStatus.trim().uppercase(Locale.ROOT).take(30)
        val assignMap = buildMap<String, Any> {
            put("deliveryBoyId", cleanEmail)
            put("deliveryBoyName", cleanName)
            put("deliveryBoyPhone", cleanPhone)
            put("deliveryAssignmentStatus", cleanStatus)
            put("deliveryAssignedAtMillis", maxOf(0L, order.deliveryAssignedAtMillis))
            if (clearDeliveryNotes) {
                put("deliveryNotes", "")
            }
            put("updatedAt", FieldValue.serverTimestamp())
        }
        val updateRes = executeWrite(OperationType.UPDATE, "orders/${order.id}") { db ->
            db.collection("orders").document(order.id).update(assignMap).await()
        }
        val ex = updateRes.exceptionOrNull()
        val fsEx = ex?.let { FirestoreSyncProvider.extractFirestoreException(it) }
        val finalRes = if (updateRes.isFailure && fsEx?.code == FirebaseFirestoreException.Code.NOT_FOUND) {
            upsertOrder(order, isUpdate = false)
        } else {
            updateRes
        }
        if (finalRes.isSuccess) {
            // Best-effort real-time mirror to `delivery_assignments/{orderId}` for the companion Delivery App.
            // Never blocks built-in Delivery Boy assignment if caller is an unrelated Employee.
            runCatching { mirrorDeliveryAssignment(order) }
        }
        return finalRes
    }

    /**
     * Best-effort 1:1 mirror of order delivery assignment to `delivery_assignments/{orderId}`
     * strictly following `isValidDeliveryAssignment` in `firestore.rules`.
     */
    private suspend fun mirrorDeliveryAssignment(order: Order) {
        val currentUser = Firebase.auth.currentUser ?: return
        val db = getDb() ?: return
        val orderId = order.id.trim()
        if (orderId.isBlank()) return
        val cleanEmail = order.deliveryBoyId.trim().lowercase(Locale.ROOT).take(128)
        val cleanStatus = when (order.deliveryAssignmentStatus.trim().uppercase(Locale.ROOT)) {
            "ASSIGNED", "OUT_FOR_DELIVERY", "DELIVERED", "FAILED" -> order.deliveryAssignmentStatus.trim().uppercase(Locale.ROOT)
            else -> if (cleanEmail.isNotBlank()) "ASSIGNED" else "UNASSIGNED"
        }
        val itemsSummary = order.items.take(8).joinToString(", ") { li ->
            "${li.productName.trim()} x${BdEntFormatter.formatQty(li.quantity)}"
        }.take(600)
        val balanceDue = maxOf(0.0, order.grandTotal - order.advancePaid).coerceAtMost(1_000_000_000.0)
        val assignerName = currentUser.displayName?.trim().orEmpty()
            .ifBlank { currentUser.email?.substringBefore("@").orEmpty() }
            .ifBlank { "Staff" }
            .take(120)
        val updateMap = mapOf<String, Any>(
            "orderNumber" to order.orderNumber.trim().ifBlank { orderId }.take(40),
            "partyName" to order.partyName.trim().ifBlank { "Party" }.take(120),
            "partyMobile" to order.partyMobile.trim().take(20),
            "partyAddress" to order.partyGstOrAddress.trim().take(300),
            "orderLocation" to order.orderLocation.trim().take(160),
            "transportName" to order.transportName.trim().take(120),
            "itemsSummary" to itemsSummary,
            "itemCount" to order.items.size.coerceIn(0, 50),
            "grandTotal" to order.grandTotal.coerceIn(0.0, 1_000_000_000.0),
            "balanceDue" to balanceDue,
            "deliveryBoyId" to cleanEmail,
            "deliveryBoyName" to order.deliveryBoyName.trim().take(120),
            "deliveryBoyPhone" to order.deliveryBoyPhone.trim().take(20),
            "deliveryBoyEmail" to cleanEmail,
            "deliveryStatus" to cleanStatus,
            "deliveryNotes" to order.deliveryNotes.trim().take(300),
            "assignedByUid" to currentUser.uid,
            "assignedByName" to assignerName,
            "assignedAtMillis" to maxOf(0L, order.deliveryAssignedAtMillis),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val createMap = updateMap + mapOf(
            "orderId" to orderId,
            "createdAt" to FieldValue.serverTimestamp()
        )
        withTimeout(5_000L) {
            upsertDocSmart(
                db = db,
                collection = "delivery_assignments",
                docId = orderId,
                preferUpdate = true,
                createMap = createMap,
                updateMap = updateMap
            )
        }
    }

    suspend fun deleteOrder(orderId: String): Result<Unit> =
        executeWrite(OperationType.DELETE, "orders/$orderId") { db ->
            db.collection("orders").document(orderId).delete().await()
            FirestoreSyncProvider.notifyLocalDeletion("orders", orderId)
            // Also permanently clean up any linked delivery_assignments doc if present
            runCatching {
                db.collection("delivery_assignments").document(orderId).delete().await()
            }
        }

    suspend fun upsertPayment(payment: Payment, isUpdate: Boolean = false): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val userName = Firebase.auth.currentUser?.displayName?.trim()?.take(120).orEmpty()
        val updateMap = mapOf<String, Any>(
            "paymentMode" to payment.resolvedMode().name,
            "referenceNote" to payment.referenceNote.trim().take(240),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val createMap = mapOf<String, Any>(
            "createdByUid" to uid,
            "createdByName" to payment.createdByName.ifBlank { userName }.take(120),
            "partyId" to payment.partyId,
            "partyName" to payment.partyName.trim().ifBlank { "Party" }.take(120),
            "orderId" to payment.orderId.trim().take(128),
            "orderNumber" to payment.orderNumber.trim().take(40),
            "amount" to payment.amount.coerceIn(0.01, 1_000_000_000.0),
            "paymentMode" to payment.resolvedMode().name,
            "paymentDateMillis" to maxOf(1L, payment.paymentDateMillis),
            "referenceNote" to payment.referenceNote.trim().take(240),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return executeWrite(OperationType.WRITE, "payments/${payment.id}") { db ->
            upsertDocSmart(db, "payments", payment.id, isUpdate, createMap, updateMap)
        }
    }

    suspend fun deletePayment(paymentId: String): Result<Unit> =
        executeWrite(OperationType.DELETE, "payments/$paymentId") { db ->
            db.collection("payments").document(paymentId).delete().await()
            FirestoreSyncProvider.notifyLocalDeletion("payments", paymentId)
        }

    suspend fun createChatMessage(message: ChatMessage): Result<Unit> {
        val user = Firebase.auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val email = user.email?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val normalized = message.copy(
            senderUid = user.uid,
            senderEmail = email.ifBlank { message.senderEmail }
        )
        return executeWrite(OperationType.CREATE, "chat_messages/${message.id}") { db ->
            db.collection("chat_messages").document(message.id)
                .set(normalized.toFirestoreCreateMap())
                .await()
        }
    }

    suspend fun updateChatMessageSeen(message: ChatMessage): Result<Unit> =
        executeWrite(OperationType.UPDATE, "chat_messages/${message.id}") { db ->
            db.collection("chat_messages").document(message.id)
                .update(
                    mapOf(
                        "seenByUids" to message.seenByUids.take(50),
                        "seenByNames" to message.seenByNames.take(50)
                    )
                )
                .await()
        }

    suspend fun deleteChatMessage(messageId: String): Result<Unit> =
        executeWrite(OperationType.DELETE, "chat_messages/$messageId") { db ->
            db.collection("chat_messages").document(messageId).delete().await()
            FirestoreSyncProvider.notifyLocalDeletion("chat_messages", messageId)
        }

    suspend fun createDeletedEntry(entry: DeletedEntry): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanEntry = entry.copy(deletedByUid = uid)
        return executeWrite(OperationType.CREATE, "deleted_entries/${cleanEntry.id}") { db ->
            db.collection("deleted_entries").document(cleanEntry.id)
                .set(cleanEntry.toFirestoreCreateMap())
                .await()
        }
    }

    suspend fun deleteDeletedEntry(entryId: String): Result<Unit> =
        executeWrite(OperationType.DELETE, "deleted_entries/$entryId") { db ->
            db.collection("deleted_entries").document(entryId).delete().await()
            FirestoreSyncProvider.notifyLocalDeletion("deleted_entries", entryId)
        }

    suspend fun upsertFirmProfile(details: CompanyDetails): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val firmId = details.resolvedFirm().id
        return executeWrite(OperationType.WRITE, "firm_profiles/$firmId") { db ->
            db.collection("firm_profiles").document(firmId)
                .set(details.toFirestoreMap(uid))
                .await()
        }
    }

    // --- CATALOG VERSION, PERMANENT PRODUCT TOMBSTONES & FAST BATCH REPLACEMENT ---

    private const val CATALOG_META_DOC_ID = "item_catalog_state"

    suspend fun getCatalogVersion(): Result<String> {
        val db = getDb() ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        return try {
            val doc = try {
                db.collection("catalog_meta").document(CATALOG_META_DOC_ID).get(Source.SERVER).await()
            } catch (_: Exception) {
                db.collection("catalog_meta").document(CATALOG_META_DOC_ID).get().await()
            }
            Result.success(doc.getString("catalogVersion").orEmpty().trim())
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            if (FirestoreSyncProvider.isQuotaExceededError(ex)) {
                _firebaseQuotaExceeded.value = true
            }
            Result.failure(ex)
        }
    }

    suspend fun setCatalogVersion(version: String, itemCount: Int): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val payload = mapOf<String, Any>(
            "catalogVersion" to version.trim().take(60),
            "itemCount" to itemCount.coerceIn(0, 100_000),
            "updatedByUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return executeWrite(OperationType.WRITE, "catalog_meta/$CATALOG_META_DOC_ID") { db ->
            db.collection("catalog_meta").document(CATALOG_META_DOC_ID)
                .set(payload)
                .await()
        }
    }

    suspend fun recordDeletedProductTombstone(productId: String, nameKey: String): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanId = productId.trim().take(128)
        if (cleanId.isBlank()) return Result.success(Unit)
        val payload = mapOf<String, Any>(
            "productId" to cleanId,
            "nameKey" to nameKey.trim().take(160),
            "deletedByUid" to uid,
            "deletedAtMillis" to System.currentTimeMillis(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return executeWrite(OperationType.WRITE, "deleted_product_tombstones/$cleanId") { db ->
            db.collection("deleted_product_tombstones").document(cleanId)
                .set(payload)
                .await()
        }
    }

    suspend fun batchRecordDeletedProductTombstones(items: List<Pair<String, String>>): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val clean = items
            .map { (id, nk) -> id.trim().take(128) to nk.trim().take(160) }
            .filter { it.first.isNotBlank() }
            .distinctBy { it.first }
        if (clean.isEmpty()) return Result.success(Unit)
        val db = getDb() ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        return try {
            val col = db.collection("deleted_product_tombstones")
            val nowMs = System.currentTimeMillis()
            for (chunk in clean.chunked(300)) {
                val batch = db.batch()
                chunk.forEach { (pid, nk) ->
                    val payload = mapOf<String, Any>(
                        "productId" to pid,
                        "nameKey" to nk,
                        "deletedByUid" to uid,
                        "deletedAtMillis" to nowMs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    batch.set(col.document(pid), payload)
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            if (FirestoreSyncProvider.isQuotaExceededError(ex)) {
                _firebaseQuotaExceeded.value = true
            }
            Log.w(TAG, "batchRecordDeletedProductTombstones failed: ${ex.message}")
            Result.failure(ex)
        }
    }

    suspend fun upsertCatalogFolder(folder: CatalogFolder): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val normPath = normalizeCatalogFolderPath(folder.path)
        if (normPath.isBlank()) return Result.success(Unit)
        val docId = folder.effectiveId().take(80)
        val payload = mapOf<String, Any>(
            "path" to normPath,
            "createdByUid" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return executeWrite(OperationType.WRITE, "catalog_folders/$docId") { db ->
            db.collection("catalog_folders").document(docId)
                .set(payload)
                .await()
        }
    }

    suspend fun deleteCatalogFolder(folderId: String): Result<Unit> {
        val cleanId = folderId.trim()
        if (cleanId.isBlank()) return Result.success(Unit)
        return executeWrite(OperationType.DELETE, "catalog_folders/$cleanId") { db ->
            db.collection("catalog_folders").document(cleanId).delete().await()
            FirestoreSyncProvider.notifyLocalDeletion("catalog_folders", cleanId)
        }
    }

    suspend fun fetchAllProductIds(): Result<List<String>> {
        val db = getDb() ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        return try {
            val snap = try {
                db.collection("products").get(Source.SERVER).await()
            } catch (_: Exception) {
                db.collection("products").get().await()
            }
            Result.success(snap.documents.map { it.id })
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            if (FirestoreSyncProvider.isQuotaExceededError(ex)) {
                _firebaseQuotaExceeded.value = true
            }
            Result.failure(ex)
        }
    }

    suspend fun fetchAllDeletedProductTombstones(): Result<Pair<Set<String>, Set<String>>> {
        val db = getDb() ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        return try {
            val snap = try {
                db.collection("deleted_product_tombstones").get(Source.SERVER).await()
            } catch (_: Exception) {
                db.collection("deleted_product_tombstones").get().await()
            }
            val ids = HashSet<String>(snap.documents.size)
            val nameKeys = HashSet<String>(snap.documents.size)
            snap.documents.forEach { doc ->
                val pid = doc.getString("productId")?.trim().orEmpty().ifBlank { doc.id.trim() }
                if (pid.isNotBlank()) ids.add(pid)
                val nk = doc.getString("nameKey")?.trim().orEmpty()
                if (nk.isNotBlank()) nameKeys.add(nk)
            }
            Result.success(ids to nameKeys)
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            if (FirestoreSyncProvider.isQuotaExceededError(ex)) {
                _firebaseQuotaExceeded.value = true
            }
            Result.failure(ex)
        }
    }

    suspend fun batchDeleteProducts(
        productIds: List<String>,
        onProgress: (deleted: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<Unit> {
        val cleanIds = productIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return Result.success(Unit)
        val db = getDb() ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        var processed = 0
        var lastError: Throwable? = null
        return try {
            val col = db.collection("products")
            for (chunk in cleanIds.chunked(300)) {
                val batchRes = runCatching {
                    val batch = db.batch()
                    chunk.forEach { id ->
                        batch.delete(col.document(id))
                    }
                    batch.commit().await()
                }
                if (batchRes.isSuccess) {
                    chunk.forEach { id ->
                        FirestoreSyncProvider.notifyLocalDeletion("products", id)
                    }
                    processed += chunk.size
                    onProgress(processed, cleanIds.size)
                } else {
                    val batchErr = batchRes.exceptionOrNull()
                    if (batchErr is CancellationException) throw batchErr
                    if (batchErr != null && FirestoreSyncProvider.isQuotaExceededError(batchErr)) {
                        throw batchErr
                    }
                    Log.w(TAG, "batchDeleteProducts chunk failed (${batchErr?.message}), retrying individually for ${chunk.size} docs")
                    for (id in chunk) {
                        try {
                            col.document(id).delete().await()
                            FirestoreSyncProvider.notifyLocalDeletion("products", id)
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (singleEx: Exception) {
                            if (FirestoreSyncProvider.isQuotaExceededError(singleEx)) throw singleEx
                            Log.w(TAG, "Single delete failed for products/$id: ${singleEx.message}")
                            lastError = singleEx
                        }
                        processed += 1
                    }
                    onProgress(processed, cleanIds.size)
                }
            }
            _firebaseLive.value = true
            _firebaseStatus.value = CloudSyncStatus.LIVE_SYNCED
            _lastFirebaseSyncMillis.value = System.currentTimeMillis()
            if (lastError == null) Result.success(Unit) else Result.failure(lastError!!)
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            if (FirestoreSyncProvider.isQuotaExceededError(ex)) {
                _firebaseQuotaExceeded.value = true
                _firebaseLive.value = false
                _firebaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
            }
            Log.w(TAG, "batchDeleteProducts failed after $processed/${cleanIds.size}: ${ex.message}")
            Result.failure(ex)
        }
    }

    suspend fun batchUpsertProducts(
        products: List<Product>,
        onProgress: (written: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanProducts = products.filter { it.id.isNotBlank() && it.name.isNotBlank() }
        if (cleanProducts.isEmpty()) return Result.success(Unit)
        val db = getDb() ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        var processed = 0
        return try {
            for (chunk in cleanProducts.chunked(400)) {
                val batch = db.batch()
                val col = db.collection("products")
                chunk.forEach { product ->
                    val createMap = mapOf<String, Any>(
                        "createdByUid" to uid,
                        "name" to product.name.trim().take(120),
                        "sku" to product.sku.trim().take(60),
                        "unit" to product.unit.trim().ifBlank { "Pcs" }.take(20),
                        "category" to product.category.trim().take(240),
                        "subGroup" to product.subGroup.trim().take(60),
                        "location" to product.location.trim().take(80),
                        "purchaseRate" to product.purchaseRate.coerceIn(0.0, 100_000_000.0),
                        "sellingRate" to product.sellingRate.coerceIn(0.0, 100_000_000.0),
                        "gstPercent" to product.gstPercent.coerceIn(0.0, 100.0),
                        "stockQty" to product.stockQty.coerceIn(-100_000_000.0, 100_000_000.0),
                        "minAlertLevel" to product.minAlertLevel.coerceIn(0.0, 100_000_000.0),
                        "description" to product.description.trim().take(500),
                        "photoBase64" to product.photoBase64.trim().take(400_000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    batch.set(col.document(product.id), createMap)
                }
                batch.commit().await()
                processed += chunk.size
                onProgress(processed, cleanProducts.size)
            }
            _firebaseLive.value = true
            _firebaseStatus.value = CloudSyncStatus.LIVE_SYNCED
            _lastFirebaseSyncMillis.value = System.currentTimeMillis()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            if (FirestoreSyncProvider.isQuotaExceededError(ex)) {
                _firebaseQuotaExceeded.value = true
                _firebaseLive.value = false
                _firebaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
            }
            Log.w(TAG, "batchUpsertProducts failed after $processed/${cleanProducts.size}: ${ex.message}")
            Result.failure(ex)
        }
    }

    // --- FULL SERVER SNAPSHOT PULL & BIDIRECTIONAL RECONCILIATION ---

    private suspend fun <T : Any> fetchServerList(
        query: Query,
        clazz: Class<T>,
        collectionName: String
    ): List<T> {
        val snap = query.get(Source.SERVER).await()
        return snap.documents.mapNotNull { doc ->
            FirestoreSyncProvider.parseDocumentSafely(doc, clazz, collectionName)
        }
    }

    /**
     * Quota-safe `Source.SERVER` delta pull for app resume (`ON_RESUME`):
     * - For Admin when [sinceUpdatedMillis] > 0 and local orders are already loaded, queries ONLY
     *   orders modified after `sinceUpdatedMillis - 120s` (typically 0–2 Firestore reads!).
     * - Only performs a full collection pull if local cache has no orders yet (cold/empty state).
     */
    suspend fun pullServerOrdersOnly(
        uid: String = Firebase.auth.currentUser?.uid.orEmpty(),
        role: StaffRole = lastRole ?: activeRole ?: StaffRole.EMPLOYEE,
        sinceUpdatedMillis: Long = 0L
    ): Result<List<Order>> {
        val currentUser = Firebase.auth.currentUser
        if (currentUser == null || uid.isBlank() || currentUser.uid != uid) {
            return Result.failure(IllegalStateException("Not signed in"))
        }
        val db = getDb() ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        return try {
            val isFullAdminPull = role == StaffRole.ADMIN && sinceUpdatedMillis <= 0L
            withTimeout(if (isFullAdminPull) 45_000L else 15_000L) {
                runCatching { currentUser.getIdToken(false).await() }
                val authEmail = currentUser.email?.trim()?.lowercase(Locale.ROOT).orEmpty()
                val ordersQuery = when (role) {
                    StaffRole.ADMIN -> {
                        if (sinceUpdatedMillis > 0L) {
                            val safeMs = minOf(sinceUpdatedMillis, System.currentTimeMillis())
                            // 2-hour overlap prevents missing employee orders placed during offline/clock-skew windows.
                            val overlapSec = ((safeMs / 1000L) - 7_200L).coerceAtLeast(0L)
                            db.collection("orders").whereGreaterThan(
                                "updatedAt",
                                com.google.firebase.Timestamp(overlapSec, 0)
                            )
                        } else {
                            db.collection("orders")
                        }
                    }
                    StaffRole.DELIVERY_BOY -> {
                        if (authEmail.isBlank()) return@withTimeout Result.success(emptyList())
                        db.collection("orders").whereEqualTo("deliveryBoyId", authEmail)
                    }
                    StaffRole.EMPLOYEE -> db.collection("orders").whereEqualTo("createdByUid", uid)
                }
                val orders = fetchServerList(ordersQuery, Order::class.java, "orders")
                if (isFullAdminPull && orders.isNotEmpty()) {
                    markOrdersBackfillDone(appContext, uid)
                }
                _firebaseQuotaExceeded.value = false
                _firebaseLive.value = true
                _firebaseStatus.value = CloudSyncStatus.LIVE_SYNCED
                _lastFirebaseError.value = null
                _lastFirebaseSyncMillis.value = System.currentTimeMillis()
                Result.success(orders)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            if (FirestoreSyncProvider.isQuotaExceededError(ex)) {
                _firebaseQuotaExceeded.value = true
                _firebaseLive.value = false
                _firebaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
            }
            Log.w(TAG, "pullServerOrdersOnly failed: ${ex.message}")
            Result.failure(ex)
        }
    }

    /**
     * Pulls an authoritative `Source.SERVER` snapshot of all role-permitted collections from
     * Firebase Firestore (bypassing any stale local cache / delta-query cutoffs).
     */
    suspend fun pullFullServerSnapshot(
        uid: String = Firebase.auth.currentUser?.uid.orEmpty(),
        role: StaffRole = lastRole ?: activeRole ?: StaffRole.EMPLOYEE,
        canViewPriceList: Boolean = lastCanViewPriceList
    ): Result<FullDatabaseSnapshot> {
        val currentUser = Firebase.auth.currentUser
        if (currentUser == null || uid.isBlank() || currentUser.uid != uid) {
            val msg = "Sign in with Google first to sync Firebase data."
            _lastFirebaseError.value = msg
            return Result.failure(IllegalStateException(msg))
        }
        val db = getDb() ?: run {
            val msg = "Firebase Firestore database is unavailable."
            _lastFirebaseError.value = msg
            return Result.failure(IllegalStateException(msg))
        }
        return try {
            withTimeout(45_000L) {
                // Refresh auth token silently so Firestore rules evaluate fresh credentials
                runCatching { currentUser.getIdToken(false).await() }

                val authEmail = currentUser.email?.trim()?.lowercase(Locale.ROOT).orEmpty()
                val isAdmin = role == StaffRole.ADMIN
                val isDeliveryBoy = role == StaffRole.DELIVERY_BOY

                if (isDeliveryBoy) {
                val assignedOrders = if (authEmail.isNotBlank()) {
                    fetchServerList(
                        db.collection("orders").whereEqualTo("deliveryBoyId", authEmail),
                        Order::class.java,
                        "orders"
                    )
                } else {
                    emptyList()
                }
                _firebaseQuotaExceeded.value = false
                _firebaseLive.value = true
                _firebaseStatus.value = CloudSyncStatus.LIVE_SYNCED
                _lastFirebaseError.value = null
                _lastFirebaseSyncMillis.value = System.currentTimeMillis()
                return@withTimeout Result.success(FullDatabaseSnapshot(orders = assignedOrders))
            }

            val parties = fetchServerList(db.collection("parties"), Party::class.java, "parties")
            val products = fetchServerList(db.collection("products"), Product::class.java, "products")
            val priceList = if (isAdmin || canViewPriceList) {
                runCatching {
                    fetchServerList(db.collection("price_list_items"), PriceListItem::class.java, "price_list_items")
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            val groupPhotos = runCatching {
                fetchServerList(db.collection("item_group_photos"), ItemGroupPhoto::class.java, "item_group_photos")
            }.getOrDefault(emptyList())

            val ordersQuery = if (isAdmin) {
                db.collection("orders")
            } else {
                db.collection("orders").whereEqualTo("createdByUid", uid)
            }
            val orders = fetchServerList(ordersQuery, Order::class.java, "orders")

            val paymentsQuery = if (isAdmin) {
                db.collection("payments")
            } else {
                db.collection("payments").whereEqualTo("createdByUid", uid)
            }
            val payments = fetchServerList(paymentsQuery, Payment::class.java, "payments")

            val staff = if (isAdmin) {
                runCatching {
                    fetchServerList(db.collection("staff"), StaffMember::class.java, "staff")
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }

            val movementsQuery = if (isAdmin) {
                db.collection("stock_movements")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(200)
            } else {
                db.collection("stock_movements")
                    .whereEqualTo("performedByUid", uid)
                    .limit(100)
            }
            val stockMovements = runCatching {
                fetchServerList(movementsQuery, StockMovement::class.java, "stock_movements")
            }.getOrDefault(emptyList())

            val chatMessages = runCatching {
                fetchServerList(
                    db.collection("chat_messages")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(150),
                    ChatMessage::class.java,
                    "chat_messages"
                ).sortedWith(compareBy<ChatMessage> { it.createdMillis() }.thenBy { it.id })
            }.getOrDefault(emptyList())

            // Also refresh firm_profiles & deleted_product_tombstones from server
            appContext?.let { ctx ->
                runCatching {
                    val firmsSnap = db.collection("firm_profiles").get(Source.SERVER).await()
                    var changed = false
                    firmsSnap.documents.forEach { doc ->
                        val data = doc.data ?: return@forEach
                        val details = CompanyDetailsStore.fromFirestoreMap(doc.id, data)
                        CompanyDetailsStore.saveFirmDetails(ctx, details, setAsActive = false)
                        changed = true
                    }
                    if (changed) {
                        _firmProfilesVersion.value = _firmProfilesVersion.value + 1
                    }
                }
            }
            runCatching {
                val tombSnap = db.collection("deleted_product_tombstones").get(Source.SERVER).await()
                if (!tombSnap.isEmpty) {
                    val ids = HashSet<String>(tombSnap.size())
                    val nameKeys = HashSet<String>(tombSnap.size())
                    tombSnap.documents.forEach { doc ->
                        val pid = (doc.getString("productId") ?: doc.id).trim()
                        if (pid.isNotBlank()) ids.add(pid)
                        val nk = doc.getString("nameKey").orEmpty().trim()
                        if (nk.isNotBlank()) nameKeys.add(nk)
                    }
                    lastCallbacks?.onDeletedProductTombstones(ids, nameKeys)
                }
            }
            runCatching {
                val foldersSnap = fetchServerList(
                    db.collection("catalog_folders"),
                    CatalogFolder::class.java,
                    "catalog_folders"
                )
                if (foldersSnap.isNotEmpty()) {
                    lastCallbacks?.onCatalogFolders(foldersSnap)
                }
            }

            _firebaseQuotaExceeded.value = false
            _firebaseLive.value = true
            _firebaseStatus.value = CloudSyncStatus.LIVE_SYNCED
            _lastFirebaseError.value = null
            _lastFirebaseSyncMillis.value = System.currentTimeMillis()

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
        } catch (te: TimeoutCancellationException) {
            _firebaseLive.value = false
            _firebaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
            _lastFirebaseError.value = "Firebase pull timed out — using local cached data."
            Result.failure(te)
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            handleFirestoreError(ex, OperationType.LIST, "full_server_pull")
            val fsEx = FirestoreSyncProvider.extractFirestoreException(ex)
            if (FirestoreSyncProvider.isQuotaExceededError(ex)) {
                _firebaseQuotaExceeded.value = true
                _firebaseLive.value = false
                _firebaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
                _lastFirebaseError.value = "Firebase daily quota reached. Local cache stays active."
            } else if (fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                _firebaseLive.value = false
                _firebaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
                _lastFirebaseError.value = "Firebase permission denied. Verify your Gmail is active in Staff."
            } else {
                _firebaseLive.value = false
                _firebaseStatus.value = CloudSyncStatus.OFFLINE_CACHE
                _lastFirebaseError.value = "Firebase pull failed: ${ex.message?.take(100) ?: "Network error"}"
            }
            Result.failure(ex)
        }
    }

    private fun tsMillis(updatedAt: com.google.firebase.Timestamp?, createdAt: com.google.firebase.Timestamp?, fallback: Long = 0L): Long =
        updatedAt?.toDate()?.time?.takeIf { it > 0L }
            ?: createdAt?.toDate()?.time?.takeIf { it > 0L }
            ?: fallback

    /**
     * Pushes records present in [mergedSnapshot] (e.g., created locally or pulled from Google Drive)
     * that are missing from or strictly newer than [firebaseSnapshot] up to Firebase Firestore,
     * following `firestore.rules` dependency order (`staff` -> `parties` -> `products` -> `orders`/`payments`).
     */
    suspend fun pushMissingOrNewerToFirebase(
        mergedSnapshot: FullDatabaseSnapshot,
        firebaseSnapshot: FullDatabaseSnapshot,
        role: StaffRole = lastRole ?: activeRole ?: StaffRole.EMPLOYEE,
        skipProductIds: Set<String> = emptySet(),
        allowCreateProductIds: Set<String> = emptySet(),
        dirtyOrderIds: Set<String> = emptySet(),
        assignmentOnlyOrderIds: Set<String> = emptySet(),
        onOrderPushed: (String) -> Unit = {}
    ): Result<Int> {
        val currentUid = Firebase.auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        if (_firebaseQuotaExceeded.value) return Result.success(0)
        if (role == StaffRole.DELIVERY_BOY) return Result.success(0)

        val isAdmin = role == StaffRole.ADMIN
        var pushed = 0
        val toleranceMs = 2_000L

        // 1. Staff (Admin only)
        if (isAdmin) {
            val fbStaff = firebaseSnapshot.staff.associateBy { it.email.trim().lowercase(Locale.ROOT) }
            for (member in mergedSnapshot.staff) {
                if (_firebaseQuotaExceeded.value) break
                val emailKey = member.email.trim().lowercase(Locale.ROOT)
                if (emailKey.length < 5) continue
                val existing = fbStaff[emailKey]
                val needsPush = existing == null ||
                    tsMillis(member.updatedAt, member.createdAt) > tsMillis(existing.updatedAt, existing.createdAt) + toleranceMs
                if (needsPush && upsertStaff(member, isUpdate = existing != null).isSuccess) {
                    pushed++
                }
            }
        }

        // 2. Parties (MUST exist in Firestore before orders/payments referencing partyId)
        val fbParties = firebaseSnapshot.parties.associateBy { it.id }
        val knownPartyIds = fbParties.keys.toMutableSet()
        for (party in mergedSnapshot.parties) {
            if (_firebaseQuotaExceeded.value) break
            if (party.id.isBlank() || party.name.isBlank()) continue
            val existing = fbParties[party.id]
            val needsPush = existing == null ||
                tsMillis(party.updatedAt, party.createdAt) > tsMillis(existing.updatedAt, existing.createdAt) + toleranceMs
            if (needsPush) {
                if (upsertParty(party, isUpdate = existing != null).isSuccess) {
                    pushed++
                    knownPartyIds.add(party.id)
                }
            } else {
                knownPartyIds.add(party.id)
            }
        }

        // 3. Products: NEVER re-create old/deleted products missing from Firebase server unless
        // explicitly created locally on this device (prevents stale cache zombie resurrection).
        val fbProducts = firebaseSnapshot.products.associateBy { it.id }
        val knownProductIds = fbProducts.keys.toMutableSet()
        for (product in mergedSnapshot.products) {
            if (_firebaseQuotaExceeded.value) break
            if (product.id.isBlank() || product.name.isBlank() || product.id in skipProductIds) continue
            if (MasterItemListImporter.isLegacyRetiredProductId(product.id)) continue
            val existing = fbProducts[product.id]
            val needsPush = if (existing == null) {
                product.id in allowCreateProductIds
            } else {
                tsMillis(product.updatedAt, product.createdAt) > tsMillis(existing.updatedAt, existing.createdAt) + toleranceMs
            }
            if (needsPush) {
                if (upsertProduct(product, isUpdate = existing != null).isSuccess) {
                    pushed++
                    knownProductIds.add(product.id)
                }
            } else if (existing != null) {
                knownProductIds.add(product.id)
            }
        }

        // 4. Price List Items (Admin only per firestore.rules)
        if (isAdmin) {
            val fbPriceList = firebaseSnapshot.priceListItems.associateBy { it.id }
            for (item in mergedSnapshot.priceListItems) {
                if (_firebaseQuotaExceeded.value) break
                if (item.id.isBlank() || item.name.isBlank()) continue
                val existing = fbPriceList[item.id]
                val needsPush = existing == null ||
                    tsMillis(item.updatedAt, item.createdAt) > tsMillis(existing.updatedAt, existing.createdAt) + toleranceMs
                if (needsPush && upsertPriceListItem(item, isUpdate = existing != null).isSuccess) {
                    pushed++
                }
            }
        }

        // 5. Item Group Photos
        val fbPhotos = firebaseSnapshot.itemGroupPhotos.associateBy { it.effectiveKey() }
        for (photo in mergedSnapshot.itemGroupPhotos) {
            if (_firebaseQuotaExceeded.value) break
            if (!photo.hasPhoto()) continue
            val key = photo.effectiveKey()
            val existing = fbPhotos[key]
            val needsPush = existing == null ||
                tsMillis(photo.updatedAt, photo.createdAt) > tsMillis(existing.updatedAt, existing.createdAt) + toleranceMs
            if (needsPush && upsertItemGroupPhoto(photo).isSuccess) {
                pushed++
            }
        }

        // 6. Orders: create orders missing from Firebase, or update ONLY orders explicitly dirty
        // locally on this device (prevents fast-clock phones from overwriting newer cloud edits!).
        // Pending Delivery Boy assignments strictly use field-only `assignDeliveryBoyOnly`.
        val fbOrders = firebaseSnapshot.orders.associateBy { it.id }
        for (order in mergedSnapshot.orders) {
            if (_firebaseQuotaExceeded.value) break
            if (order.id.isBlank() || order.orderNumber.isBlank()) continue
            if (order.partyId.isBlank()) continue
            val isAssignmentOnly = order.id in assignmentOnlyOrderIds
            if (!isAdmin && !isAssignmentOnly && order.createdByUid.isNotBlank() && order.createdByUid != currentUid) continue
            val existing = fbOrders[order.id]
            val needsPush = existing == null || order.id in dirtyOrderIds || isAssignmentOnly
            if (needsPush) {
                val pushRes = if (existing != null && isAssignmentOnly) {
                    assignDeliveryBoyOnly(order, clearDeliveryNotes = false)
                } else {
                    upsertOrder(order, isUpdate = existing != null)
                }
                if (pushRes.isSuccess) {
                    pushed++
                    onOrderPushed(order.id)
                }
            }
        }

        // 7. Payments
        val fbPayments = firebaseSnapshot.payments.associateBy { it.id }
        for (payment in mergedSnapshot.payments) {
            if (_firebaseQuotaExceeded.value) break
            if (payment.id.isBlank() || payment.amount <= 0.0) continue
            if (payment.partyId.isBlank()) continue
            if (!isAdmin && payment.createdByUid.isNotBlank() && payment.createdByUid != currentUid) continue
            val existing = fbPayments[payment.id]
            val needsPush = existing == null ||
                tsMillis(payment.updatedAt, payment.createdAt, payment.paymentDateMillis) >
                tsMillis(existing.updatedAt, existing.createdAt, existing.paymentDateMillis) + toleranceMs
            if (needsPush && upsertPayment(payment, isUpdate = existing != null).isSuccess) {
                pushed++
            }
        }

        // 8. Stock Movements (append-only, missing only)
        val fbMovIds = firebaseSnapshot.stockMovements.map { it.id }.toSet()
        for (mov in mergedSnapshot.stockMovements) {
            if (_firebaseQuotaExceeded.value) break
            if (mov.id.isBlank() || mov.id in fbMovIds) continue
            if (mov.productId.isBlank()) continue
            if (createStockMovement(mov).isSuccess) {
                pushed++
            }
        }

        // 9. Chat Messages (create-only for own messages missing from Firebase)
        val fbChatIds = firebaseSnapshot.chatMessages.map { it.id }.toSet()
        for (msg in mergedSnapshot.chatMessages) {
            if (_firebaseQuotaExceeded.value) break
            if (msg.id.isBlank() || msg.id in fbChatIds) continue
            if (msg.senderUid.isNotBlank() && msg.senderUid != currentUid) continue
            if (createChatMessage(msg).isSuccess) {
                pushed++
            }
        }

        return Result.success(pushed)
    }
}
