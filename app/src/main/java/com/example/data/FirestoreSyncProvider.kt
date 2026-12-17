package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Real-time synchronization status derived directly from Firestore snapshot listener metadata
 * (`isFromCache` and `hasPendingWrites`) across inventory and order collections.
 */
enum class CloudSyncStatus {
    CONNECTING,
    LIVE_SYNCED,
    SYNCING_CHANGES,
    OFFLINE_CACHE,
    ERROR
}

/**
 * Snapshot wrapper carrying both deserialized domain models and live Firestore cache/sync metadata.
 */
data class SyncedCollection<T>(
    val items: List<T>,
    val isFromCache: Boolean = false,
    val hasPendingWrites: Boolean = false,
    val syncedAtMillis: Long = System.currentTimeMillis(),
    val isQuotaExceeded: Boolean = false,
    val removedIds: Set<String> = emptySet(),
    val isFullSnapshot: Boolean = false
)

/**
 * Aggregated real-time synchronization state across local persistent cache and cloud Firestore
 * for inventory (`products`) and orders (`orders`).
 */
data class CloudSyncState(
    val status: CloudSyncStatus = CloudSyncStatus.CONNECTING,
    val inventoryCount: Int = 0,
    val ordersCount: Int = 0,
    val hasPendingLocalWrites: Boolean = false,
    val isUsingLocalCache: Boolean = false,
    val isQuotaExceeded: Boolean = false,
    val lastCloudSyncMillis: Long = 0L,
    val isSupabasePrimary: Boolean = false,
    val isLocalFreeMode: Boolean = false,
    val firebaseLive: Boolean = false,
    val supabaseLive: Boolean = false,
    val supabaseRealtimeSocket: Boolean = false,
    val firebaseQuotaExceeded: Boolean = false
) {
    val isDualLive: Boolean
        get() = firebaseLive && supabaseLive

    companion object {
        fun fromSnapshots(
            inventory: SyncedCollection<Product>,
            orders: SyncedCollection<Order>,
            additionalQuotaExceeded: Boolean = false,
            previousCloudSyncMillis: Long = 0L,
            firebaseLive: Boolean = PrimaryDataStore.firebaseLive.value,
            supabaseLive: Boolean = PrimaryDataStore.supabaseLive.value,
            supabaseRealtimeSocket: Boolean = PrimaryDataStore.supabaseRealtimeConnected.value,
            firebaseQuotaExceeded: Boolean = PrimaryDataStore.firebaseQuotaExceeded.value
        ): CloudSyncState {
            val isSupabaseConfigured = SupabaseConfig.isConfigured
            val pending = inventory.hasPendingWrites || orders.hasPendingWrites || PrimaryDataStore.hasPendingLocalWrites.value
            val anyCloudLive = firebaseLive || supabaseLive
            val quotaExceeded = firebaseQuotaExceeded || inventory.isQuotaExceeded || orders.isQuotaExceeded || additionalQuotaExceeded
            val status = when {
                pending -> CloudSyncStatus.SYNCING_CHANGES
                anyCloudLive -> CloudSyncStatus.LIVE_SYNCED
                PrimaryDataStore.syncStatus.value == CloudSyncStatus.CONNECTING -> CloudSyncStatus.CONNECTING
                else -> CloudSyncStatus.OFFLINE_CACHE
            }
            val latestServerSync = maxOf(
                previousCloudSyncMillis,
                PrimaryDataStore.lastCloudSyncMillis.value,
                if (!inventory.isFromCache) inventory.syncedAtMillis else 0L,
                if (!orders.isFromCache) orders.syncedAtMillis else 0L
            )
            return CloudSyncState(
                status = status,
                inventoryCount = inventory.items.size,
                ordersCount = orders.items.size,
                hasPendingLocalWrites = pending,
                isUsingLocalCache = !anyCloudLive,
                isQuotaExceeded = quotaExceeded && !supabaseLive,
                lastCloudSyncMillis = latestServerSync,
                isSupabasePrimary = isSupabaseConfigured,
                isLocalFreeMode = !anyCloudLive && !isSupabaseConfigured,
                firebaseLive = firebaseLive,
                supabaseLive = supabaseLive,
                supabaseRealtimeSocket = supabaseRealtimeSocket,
                firebaseQuotaExceeded = quotaExceeded
            )
        }
    }
}

/**
 * Single entry point for obtaining the configured named [FirebaseFirestore] database instance
 * (`R.string.firestore_database_id`) with unlimited persistent local disk caching enabled,
 * plus quota-safe cache-first delta sync helpers that drastically reduce daily cloud read units.
 */
object FirestoreSyncProvider {
    private const val TAG = "FirestoreSyncProvider"

    @Volatile
    private var configuredDatabaseId: String? = null

    private val _localDeletions = MutableSharedFlow<Pair<String, String>>(extraBufferCapacity = 64)
    val localDeletions: SharedFlow<Pair<String, String>> = _localDeletions.asSharedFlow()

    fun notifyLocalDeletion(collectionPath: String, documentId: String) {
        if (collectionPath.isNotBlank() && documentId.isNotBlank()) {
            _localDeletions.tryEmit(collectionPath to documentId)
        }
    }

    fun extractFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    fun isQuotaExceededError(error: Throwable?): Boolean {
        if (error == null) return false
        val fsEx = extractFirestoreException(error)
        if (fsEx?.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED) return true
        val msg = (fsEx?.message ?: error.message).orEmpty()
        return msg.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ||
            msg.contains("Quota limit exceeded", ignoreCase = true) ||
            msg.contains("Quota exceeded", ignoreCase = true)
    }

    fun isTransientOrQuotaError(error: Throwable?): Boolean {
        if (error == null) return false
        if (isQuotaExceededError(error)) return true
        val code = extractFirestoreException(error)?.code
        return code == FirebaseFirestoreException.Code.UNAVAILABLE ||
            code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
    }

    fun getDatabase(context: Context): FirebaseFirestore {
        val appContext = context.applicationContext
        val databaseId = appContext.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        if (configuredDatabaseId != databaseId) {
            synchronized(this) {
                if (configuredDatabaseId != databaseId) {
                    try {
                        val persistentCache = PersistentCacheSettings.newBuilder()
                            .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                            .build()
                        val settings = FirebaseFirestoreSettings.Builder()
                            .setLocalCacheSettings(persistentCache)
                            .build()
                        db.firestoreSettings = settings
                    } catch (e: IllegalStateException) {
                        // Firestore instance was already started earlier in this process;
                        // persistent cache is enabled by default on Android SDK.
                        Log.d(TAG, "Firestore settings already initialized for $databaseId: ${e.message}")
                    }
                    configuredDatabaseId = databaseId
                }
            }
        }
        return db
    }

    @Suppress("UNCHECKED_CAST")
    internal fun <T : Any> parseDocumentSafely(
        doc: DocumentSnapshot,
        clazz: Class<T>,
        collectionPath: String
    ): T? {
        return try {
            if (clazz == Order::class.java) {
                Order.fromFirestoreDocument(doc) as? T
            } else {
                doc.toObject(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        } catch (ex: Exception) {
            Log.w(TAG, "Skipped malformed $collectionPath/${doc.id}: ${ex.message}")
            null
        }
    }

    /**
     * Cache-first + `updatedAt` delta real-time observer for large collections (such as `parties`,
     * `products`, `price_list_items`, `orders`, `payments`).
     *
     * - If the local persistent disk cache already holds at least [deltaThreshold] documents with
     *   valid `updatedAt` timestamps, it serves all cached documents immediately (0 cloud reads!)
     *   and opens a single-field real-time delta listener (`whereGreaterThan("updatedAt", sinceTs)`)
     *   so only newly added or modified documents consume cloud read units.
     * - If Firestore returns `RESOURCE_EXHAUSTED` or `UNAVAILABLE`, it logs the structured error
     *   via [handleFirestoreError] and gracefully continues serving local disk cache with
     *   `isQuotaExceeded = true` instead of crashing the UI to a blank error screen.
     */
    fun <T : Any> observeCollectionOptimized(
        collection: CollectionReference,
        collectionPath: String,
        clazz: Class<T>,
        auth: FirebaseAuth,
        uid: String,
        deltaThreshold: Int = 25,
        requireFullBackfill: Boolean = false,
        onFullBackfillComplete: (() -> Unit)? = null
    ): Flow<SyncedCollection<T>> = channelFlow {
        val itemMap = LinkedHashMap<String, T>()
        val locallyDeletedIds = mutableSetOf<String>()
        var maxUpdatedAt: Timestamp? = null
        var cacheHasPendingWrites = false

        try {
            val cachedSnap = collection.get(Source.CACHE).await()
            cacheHasPendingWrites = cachedSnap.metadata.hasPendingWrites()
            for (doc in cachedSnap.documents) {
                if (PrimaryDataStore.isTombstoned(collectionPath, doc.id)) continue
                val obj = parseDocumentSafely(doc, clazz, collectionPath)
                if (obj != null) {
                    itemMap[doc.id] = obj
                }
                val ts = runCatching { doc.getTimestamp("updatedAt") }.getOrNull()
                if (ts != null && (maxUpdatedAt == null || ts > maxUpdatedAt!!)) {
                    maxUpdatedAt = ts
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Log.d(TAG, "Local cache miss for $collectionPath: ${ex.message}")
        }

        // Always emit local cache immediately (0 cloud reads, instant UI on startup)
        if (itemMap.isNotEmpty()) {
            send(
                SyncedCollection(
                    items = itemMap.values.toList(),
                    isFromCache = true,
                    hasPendingWrites = cacheHasPendingWrites,
                    syncedAtMillis = System.currentTimeMillis(),
                    isQuotaExceeded = false
                )
            )
        }

        // If a one-time historical backfill is requested (e.g. fresh install / upgrade for Admin orders),
        // fetch the full collection ONCE from server to guarantee 100% of old + new documents are in
        // persistent disk cache, then immediately switch to the ultra-low-read delta listener!
        if (requireFullBackfill) {
            try {
                val fullSnap = kotlinx.coroutines.withTimeout(45_000L) {
                    collection.get(Source.SERVER).await()
                }
                val serverList = synchronized(itemMap) {
                    for (doc in fullSnap.documents) {
                        if (PrimaryDataStore.isTombstoned(collectionPath, doc.id)) continue
                        val obj = parseDocumentSafely(doc, clazz, collectionPath)
                        if (obj != null) {
                            itemMap[doc.id] = obj
                        }
                        val ts = runCatching { doc.getTimestamp("updatedAt") }.getOrNull()
                        if (ts != null && (maxUpdatedAt == null || ts > maxUpdatedAt!!)) {
                            maxUpdatedAt = ts
                        }
                    }
                    itemMap.values.toList()
                }
                onFullBackfillComplete?.invoke()
                send(
                    SyncedCollection(
                        items = serverList,
                        isFromCache = fullSnap.metadata.isFromCache,
                        hasPendingWrites = fullSnap.metadata.hasPendingWrites(),
                        syncedAtMillis = System.currentTimeMillis(),
                        isQuotaExceeded = false,
                        removedIds = emptySet(),
                        isFullSnapshot = !fullSnap.metadata.isFromCache && !fullSnap.metadata.hasPendingWrites()
                    )
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (error: Throwable) {
                val firestoreError = extractFirestoreException(error)
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, collectionPath)
                }
                if (isQuotaExceededError(error)) {
                    val fallbackList = synchronized(itemMap) { itemMap.values.toList() }
                    send(
                        SyncedCollection(
                            items = fallbackList,
                            isFromCache = true,
                            hasPendingWrites = cacheHasPendingWrites,
                            syncedAtMillis = System.currentTimeMillis(),
                            isQuotaExceeded = true
                        )
                    )
                    return@channelFlow
                }
                // Transient error or timeout during backfill: continue below to live delta/collection listener
                Log.w(TAG, "Full backfill deferred for $collectionPath: ${error.message}")
            }
        }

        if (itemMap.size >= deltaThreshold && maxUpdatedAt != null) {
            // Reflect local deletions immediately without extra cloud reads
            val deletionJob = launch {
                localDeletions
                    .filter { it.first == collectionPath }
                    .collect { (_, deletedId) ->
                        val removed = synchronized(itemMap) {
                            locallyDeletedIds.add(deletedId)
                            itemMap.remove(deletedId) != null
                        }
                        if (removed) {
                            val snapshotList = synchronized(itemMap) { itemMap.values.toList() }
                            send(
                                SyncedCollection(
                                    items = snapshotList,
                                    isFromCache = false,
                                    hasPendingWrites = false,
                                    syncedAtMillis = System.currentTimeMillis(),
                                    isQuotaExceeded = false
                                )
                            )
                        }
                    }
            }

            // Listen ONLY for documents created/modified after the cached high-water mark
            // (300s overlap window handles device clock skew with minimal extra reads)
            val overlapSeconds = (maxUpdatedAt!!.seconds - 300L).coerceAtLeast(0L)
            val deltaQuery = collection.whereGreaterThan("updatedAt", Timestamp(overlapSeconds, 0))

            try {
                deltaQuery
                    .snapshots(MetadataChanges.INCLUDE)
                    .collect { deltaSnap ->
                        val snapshotList = synchronized(itemMap) {
                            for (change in deltaSnap.documentChanges) {
                                val doc = change.document
                                if (change.type == DocumentChange.Type.REMOVED) {
                                    // CRITICAL: Never treat REMOVED in a `whereGreaterThan("updatedAt", ...)`
                                    // delta query as a Firestore deletion! Local latency-compensated writes
                                    // using FieldValue.serverTimestamp() temporarily have an unresolved
                                    // updatedAt timestamp, causing Firestore SDK to emit REMOVED for every
                                    // updated document right after Save. Keep the item in itemMap so updates
                                    // never auto-delete orders or records.
                                    continue
                                }
                                if (doc.id in locallyDeletedIds || PrimaryDataStore.isTombstoned(collectionPath, doc.id)) {
                                    itemMap.remove(doc.id)
                                    continue
                                }
                                val obj = parseDocumentSafely(doc, clazz, collectionPath)
                                if (obj != null) {
                                    itemMap[doc.id] = obj
                                }
                            }
                            for (doc in deltaSnap.documents) {
                                if (doc.id in locallyDeletedIds || PrimaryDataStore.isTombstoned(collectionPath, doc.id)) {
                                    itemMap.remove(doc.id)
                                    continue
                                }
                                val obj = parseDocumentSafely(doc, clazz, collectionPath)
                                if (obj != null) {
                                    itemMap[doc.id] = obj
                                }
                            }
                            itemMap.values.toList()
                        }
                        send(
                            SyncedCollection(
                                items = snapshotList,
                                isFromCache = deltaSnap.metadata.isFromCache,
                                hasPendingWrites = deltaSnap.metadata.hasPendingWrites(),
                                syncedAtMillis = System.currentTimeMillis(),
                                isQuotaExceeded = false,
                                removedIds = emptySet(),
                                isFullSnapshot = false
                            )
                        )
                    }
            } catch (ce: CancellationException) {
                deletionJob.cancel()
                throw ce
            } catch (error: Throwable) {
                deletionJob.cancel()
                val firestoreError = extractFirestoreException(error)
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, collectionPath)
                }
                if (isTransientOrQuotaError(error)) {
                    val fallbackList = synchronized(itemMap) { itemMap.values.toList() }
                    send(
                        SyncedCollection(
                            items = fallbackList,
                            isFromCache = true,
                            hasPendingWrites = cacheHasPendingWrites,
                            syncedAtMillis = System.currentTimeMillis(),
                            isQuotaExceeded = isQuotaExceededError(error)
                        )
                    )
                } else {
                    throw error
                }
            } finally {
                deletionJob.cancel()
            }
        } else {
            // Small collection or first-time cold install (cache not yet seeded)
            try {
                collection
                    .snapshots(MetadataChanges.INCLUDE)
                    .collect { snapshot ->
                        val items = snapshot.documents.mapNotNull { doc ->
                            if (PrimaryDataStore.isTombstoned(collectionPath, doc.id)) null
                            else parseDocumentSafely(doc, clazz, collectionPath)
                        }
                        val isConfirmedServerSnapshot = !snapshot.metadata.isFromCache && !snapshot.metadata.hasPendingWrites()
                        if (isConfirmedServerSnapshot) {
                            onFullBackfillComplete?.invoke()
                        }
                        val removed = if (isConfirmedServerSnapshot) {
                            snapshot.documentChanges
                                .asSequence()
                                .filter { it.type == DocumentChange.Type.REMOVED }
                                .map { it.document.id }
                                .filter { it.isNotBlank() }
                                .toSet()
                        } else {
                            emptySet()
                        }
                        send(
                            SyncedCollection(
                                items = items,
                                isFromCache = snapshot.metadata.isFromCache,
                                hasPendingWrites = snapshot.metadata.hasPendingWrites(),
                                syncedAtMillis = System.currentTimeMillis(),
                                isQuotaExceeded = false,
                                removedIds = removed,
                                isFullSnapshot = isConfirmedServerSnapshot
                            )
                        )
                    }
            } catch (ce: CancellationException) {
                throw ce
            } catch (error: Throwable) {
                val firestoreError = extractFirestoreException(error)
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, collectionPath)
                }
                if (isTransientOrQuotaError(error)) {
                    val cachedFallback = try {
                        collection.get(Source.CACHE).await()
                            .documents.mapNotNull { doc ->
                                if (PrimaryDataStore.isTombstoned(collectionPath, doc.id)) null
                                else parseDocumentSafely(doc, clazz, collectionPath)
                            }
                    } catch (_: Exception) {
                        itemMap.values.toList()
                    }
                    send(
                        SyncedCollection(
                            items = cachedFallback,
                            isFromCache = true,
                            hasPendingWrites = cacheHasPendingWrites,
                            syncedAtMillis = System.currentTimeMillis(),
                            isQuotaExceeded = isQuotaExceededError(error)
                        )
                    )
                } else {
                    throw error
                }
            }
        }
    }

    /**
     * Real-time query observer with immediate cache-first emission and graceful `Source.CACHE`
     * fallback on `RESOURCE_EXHAUSTED` or transient network unavailability.
     */
    fun <T : Any> observeQueryWithCacheFallback(
        query: Query,
        collectionPath: String,
        clazz: Class<T>,
        auth: FirebaseAuth,
        uid: String
    ): Flow<SyncedCollection<T>> = flow {
        // Emit cached results immediately so the UI never appears empty while waiting on network
        val initialCached = try {
            query.get(Source.CACHE).await().documents.mapNotNull { doc ->
                if (PrimaryDataStore.isTombstoned(collectionPath, doc.id)) null
                else parseDocumentSafely(doc, clazz, collectionPath)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            emptyList()
        }
        if (initialCached.isNotEmpty()) {
            emit(
                SyncedCollection(
                    items = initialCached,
                    isFromCache = true,
                    hasPendingWrites = false,
                    syncedAtMillis = System.currentTimeMillis(),
                    isQuotaExceeded = false
                )
            )
        }
        emitAll(
            query
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    val isConfirmedServerSnapshot = !snapshot.metadata.isFromCache && !snapshot.metadata.hasPendingWrites()
                    val removed = if (isConfirmedServerSnapshot) {
                        snapshot.documentChanges
                            .asSequence()
                            .filter { it.type == DocumentChange.Type.REMOVED }
                            .map { it.document.id }
                            .filter { it.isNotBlank() }
                            .toSet()
                    } else {
                        emptySet()
                    }
                    val safeItems = snapshot.documents.mapNotNull { doc ->
                        if (PrimaryDataStore.isTombstoned(collectionPath, doc.id)) null
                        else parseDocumentSafely(doc, clazz, collectionPath)
                    }
                    SyncedCollection(
                        items = safeItems,
                        isFromCache = snapshot.metadata.isFromCache,
                        hasPendingWrites = snapshot.metadata.hasPendingWrites(),
                        syncedAtMillis = System.currentTimeMillis(),
                        isQuotaExceeded = false,
                        removedIds = removed,
                        isFullSnapshot = isConfirmedServerSnapshot
                    )
                }
                .catch { error ->
                    val firestoreError = extractFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, collectionPath)
                    }
                    if (isTransientOrQuotaError(error)) {
                        val cachedItems = try {
                            query.get(Source.CACHE).await().documents.mapNotNull { doc ->
                                if (PrimaryDataStore.isTombstoned(collectionPath, doc.id)) null
                                else parseDocumentSafely(doc, clazz, collectionPath)
                            }
                        } catch (_: Exception) {
                            initialCached
                        }
                        emit(
                            SyncedCollection(
                                items = cachedItems,
                                isFromCache = true,
                                hasPendingWrites = false,
                                syncedAtMillis = System.currentTimeMillis(),
                                isQuotaExceeded = isQuotaExceededError(error)
                            )
                        )
                    } else {
                        throw error
                    }
                }
        )
    }
}
