package com.example.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

enum class GoogleDriveSyncState {
    NOT_CONNECTED,
    READY,
    AUTHORIZING,
    SYNCING,
    SYNCED,
    NEEDS_RECONNECT,
    ERROR
}

data class DriveSyncSummary(
    val fileName: String,
    val recordCount: Int,
    val syncedAtMillis: Long,
    val pulledRecords: Int = 0
)

data class DriveSyncPayload(
    val snapshot: FullDatabaseSnapshot,
    val catalogFolders: List<CatalogFolder> = emptyList(),
    val deletionTombstones: Map<String, Long> = emptyMap()
) {
    fun totalRecordCount(): Int = snapshot.totalRecordCount() + catalogFolders.size
}

sealed interface DriveAuthOutcome {
    data class Authorized(val accessToken: String) : DriveAuthOutcome
    data class NeedsResolution(val pendingIntent: PendingIntent) : DriveAuthOutcome
    data class Failed(val message: String) : DriveAuthOutcome
}

/**
 * Standalone Real-Time Google Drive REST API v3 sync engine for BD Enterprises Indore.
 * Works completely independently of Firebase (acts as a live cloud backend when Firebase is
 * offline, disabled, or hits its daily quota limit).
 *
 * Security & privacy design:
 * - Uses ONLY the least-privilege `drive.file` scope (accesses solely the folder/file created by this app).
 * - Never requests broad Drive or device storage permissions.
 * - Keeps OAuth access tokens strictly in memory for the HTTPS request (never logged or persisted).
 * - Persists only non-sensitive sync metadata (`connected`, `auto_sync`, `last_sync_ms`, `file_id`, `modified_time`).
 */
object GoogleDriveSyncManager {
    private const val TAG = "GoogleDriveSyncManager"
    const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"

    private const val PREFS_NAME = "bd_ent_google_drive_sync"
    private const val KEY_CONNECTED = "drive_connected"
    private const val KEY_AUTO_SYNC = "drive_auto_sync"
    private const val KEY_LAST_SYNC_MS = "drive_last_sync_ms"
    private const val KEY_FILE_ID = "drive_file_id"
    private const val KEY_FOLDER_ID = "drive_folder_id"
    private const val KEY_RECORD_COUNT = "drive_record_count"
    private const val KEY_LAST_MODIFIED_TIME = "drive_last_modified_time"

    private const val DRIVE_FOLDER_NAME = "BD Enterprises Sync"
    private const val DRIVE_SYNC_FILE_NAME = "bd_enterprises_cloud_sync.json"
    private const val DRIVE_API_BASE = "https://www.googleapis.com/drive/v3"
    private const val DRIVE_UPLOAD_BASE = "https://www.googleapis.com/upload/drive/v3"

    const val REALTIME_POLL_INTERVAL_SECONDS = 18
    private const val REALTIME_POLL_INTERVAL_MS = REALTIME_POLL_INTERVAL_SECONDS * 1_000L
    private const val LOCAL_PUSH_DEBOUNCE_MS = 2_000L

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(45, TimeUnit.SECONDS)
            .build()
    }

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val hasPendingLocalChanges = AtomicBoolean(false)

    @Volatile
    private var metaLoaded = false

    @Volatile
    private var pollLoopJob: Job? = null

    @Volatile
    private var debouncedPushJob: Job? = null

    @Volatile
    private var lastKnownModifiedTime: String = ""

    @Volatile
    private var sessionContext: Context? = null

    private val _syncState = MutableStateFlow(GoogleDriveSyncState.NOT_CONNECTED)
    val syncState: StateFlow<GoogleDriveSyncState> = _syncState.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _driveLive = MutableStateFlow(false)
    val driveLive: StateFlow<Boolean> = _driveLive.asStateFlow()

    private val _needsReconnect = MutableStateFlow(false)
    val needsReconnect: StateFlow<Boolean> = _needsReconnect.asStateFlow()

    private val _autoSyncEnabled = MutableStateFlow(false)
    val autoSyncEnabled: StateFlow<Boolean> = _autoSyncEnabled.asStateFlow()

    private val _lastSyncMillis = MutableStateFlow(0L)
    val lastSyncMillis: StateFlow<Long> = _lastSyncMillis.asStateFlow()

    private val _lastRecordCount = MutableStateFlow(0)
    val lastRecordCount: StateFlow<Int> = _lastRecordCount.asStateFlow()

    private val _hasPendingDriveWrites = MutableStateFlow(false)
    val hasPendingDriveWrites: StateFlow<Boolean> = _hasPendingDriveWrites.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    fun syncFileName(): String = "$DRIVE_FOLDER_NAME / $DRIVE_SYNC_FILE_NAME"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadMetadata(context: Context) {
        val appCtx = context.applicationContext
        if (sessionContext == null) sessionContext = appCtx
        val p = prefs(appCtx)
        val connected = p.getBoolean(KEY_CONNECTED, false)
        val autoSync = p.getBoolean(KEY_AUTO_SYNC, connected)
        val lastMs = p.getLong(KEY_LAST_SYNC_MS, 0L)
        val count = p.getInt(KEY_RECORD_COUNT, 0)
        val modTime = p.getString(KEY_LAST_MODIFIED_TIME, "").orEmpty()
        _isConnected.value = connected
        _autoSyncEnabled.value = autoSync
        _lastSyncMillis.value = lastMs
        _lastRecordCount.value = count
        lastKnownModifiedTime = modTime
        if (_syncState.value != GoogleDriveSyncState.SYNCING && _syncState.value != GoogleDriveSyncState.AUTHORIZING) {
            _syncState.value = when {
                !connected -> GoogleDriveSyncState.NOT_CONNECTED
                _needsReconnect.value -> GoogleDriveSyncState.NEEDS_RECONNECT
                lastMs > 0L -> GoogleDriveSyncState.SYNCED
                else -> GoogleDriveSyncState.READY
            }
        }
        metaLoaded = true
    }

    fun isAutoSyncReady(context: Context): Boolean {
        if (!metaLoaded) loadMetadata(context)
        return _isConnected.value && _autoSyncEnabled.value
    }

    fun setAutoSyncEnabled(context: Context, enabled: Boolean) {
        val appCtx = context.applicationContext
        prefs(appCtx).edit().putBoolean(KEY_AUTO_SYNC, enabled).apply()
        _autoSyncEnabled.value = enabled
        if (enabled && _isConnected.value) {
            startRealtimeLoop(appCtx)
            triggerImmediateSyncCheck(appCtx)
        } else if (!enabled) {
            pollLoopJob?.cancel()
            pollLoopJob = null
            debouncedPushJob?.cancel()
            debouncedPushJob = null
            _driveLive.value = false
        }
    }

    fun disconnect(context: Context) {
        pollLoopJob?.cancel()
        pollLoopJob = null
        debouncedPushJob?.cancel()
        debouncedPushJob = null
        hasPendingLocalChanges.set(false)
        _hasPendingDriveWrites.value = false
        lastKnownModifiedTime = ""
        prefs(context).edit()
            .putBoolean(KEY_CONNECTED, false)
            .putBoolean(KEY_AUTO_SYNC, false)
            .remove(KEY_FILE_ID)
            .remove(KEY_FOLDER_ID)
            .remove(KEY_LAST_MODIFIED_TIME)
            .apply()
        _isConnected.value = false
        _driveLive.value = false
        _needsReconnect.value = false
        _autoSyncEnabled.value = false
        _lastError.value = null
        _syncState.value = GoogleDriveSyncState.NOT_CONNECTED
        PrimaryDataStore.onDriveStatusChanged()
    }

    private fun markConnected(context: Context) {
        val p = prefs(context)
        val isFirstConnect = !p.getBoolean(KEY_CONNECTED, false)
        val editor = p.edit().putBoolean(KEY_CONNECTED, true)
        if (isFirstConnect) {
            editor.putBoolean(KEY_AUTO_SYNC, true)
            _autoSyncEnabled.value = true
        }
        editor.apply()
        _isConnected.value = true
        _needsReconnect.value = false
        startRealtimeLoop(context.applicationContext)
    }

    private fun saveSyncResultMeta(
        context: Context,
        folderId: String,
        fileId: String,
        recordCount: Int,
        syncedAtMs: Long,
        modifiedTime: String
    ) {
        val editor = prefs(context).edit()
            .putBoolean(KEY_CONNECTED, true)
            .putString(KEY_FOLDER_ID, folderId)
            .putString(KEY_FILE_ID, fileId)
            .putInt(KEY_RECORD_COUNT, recordCount)
            .putLong(KEY_LAST_SYNC_MS, syncedAtMs)
        if (modifiedTime.isNotBlank()) {
            editor.putString(KEY_LAST_MODIFIED_TIME, modifiedTime)
            lastKnownModifiedTime = modifiedTime
        }
        editor.apply()
        _isConnected.value = true
        _needsReconnect.value = false
        _driveLive.value = true
        _lastRecordCount.value = recordCount
        _lastSyncMillis.value = syncedAtMs
    }

    // --- REAL-TIME FOREGROUND LOOP & DEBOUNCED MUTATION AUTO-PUSH ---

    /**
     * Starts the lightweight foreground Google Drive realtime sync loop.
     * Runs independently of Firebase — checks file `modifiedTime` every ~18s and automatically
     * downloads/merges remote changes or pushes pending local changes silently.
     */
    fun startRealtimeLoop(context: Context) {
        val appCtx = context.applicationContext
        sessionContext = appCtx
        if (!metaLoaded) loadMetadata(appCtx)
        if (!_isConnected.value || !_autoSyncEnabled.value) return
        if (pollLoopJob?.isActive == true) return
        pollLoopJob = engineScope.launch {
            // Quick initial sync check right after opening the app
            delay(1_200L)
            while (isActive) {
                if (_isConnected.value && _autoSyncEnabled.value && !_needsReconnect.value) {
                    runCatching { pollOnceSilently(appCtx, forceUploadIfDirty = hasPendingLocalChanges.get()) }
                }
                delay(REALTIME_POLL_INTERVAL_MS)
            }
        }
    }

    fun stopRealtimeLoop() {
        pollLoopJob?.cancel()
        pollLoopJob = null
        debouncedPushJob?.cancel()
        debouncedPushJob = null
        // Keep _driveLive true only while actively polling inside a session
        _driveLive.value = false
        PrimaryDataStore.onDriveStatusChanged()
    }

    /**
     * Marks local data dirty after any create, edit, or delete (orders, parties, items, payments,
     * ledger, chat, folders, staff) and schedules a silent Google Drive push in ~2 seconds.
     * Works even when Firebase is offline or quota-exceeded!
     */
    fun notifyLocalMutation(context: Context?) {
        val appCtx = (context ?: sessionContext)?.applicationContext ?: return
        if (!isAutoSyncReady(appCtx)) return
        hasPendingLocalChanges.set(true)
        _hasPendingDriveWrites.value = true
        PrimaryDataStore.onDriveStatusChanged()

        debouncedPushJob?.cancel()
        debouncedPushJob = engineScope.launch {
            delay(LOCAL_PUSH_DEBOUNCE_MS)
            if (_isConnected.value && _autoSyncEnabled.value && !_needsReconnect.value) {
                runCatching { pollOnceSilently(appCtx, forceUploadIfDirty = true) }
            }
        }
    }

    /**
     * Triggers an immediate lightweight Google Drive check (e.g., on `ON_RESUME` or tap Sync).
     */
    fun triggerImmediateSyncCheck(context: Context?) {
        val appCtx = (context ?: sessionContext)?.applicationContext ?: return
        if (!isAutoSyncReady(appCtx)) return
        if (pollLoopJob?.isActive != true) {
            startRealtimeLoop(appCtx)
        }
        engineScope.launch {
            runCatching { pollOnceSilently(appCtx, forceUploadIfDirty = hasPendingLocalChanges.get()) }
        }
    }

    // --- AUTHORIZATION (LEAST-PRIVILEGE `drive.file` SCOPE ONLY) ---

    suspend fun requestAuthorization(context: Context): DriveAuthOutcome = withContext(Dispatchers.Main) {
        try {
            _syncState.value = GoogleDriveSyncState.AUTHORIZING
            _lastError.value = null
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
                .build()
            val authClient = Identity.getAuthorizationClient(context)
            val result = authClient.authorize(request).await()
            if (result.hasResolution()) {
                val pending = result.pendingIntent
                if (pending != null) {
                    DriveAuthOutcome.NeedsResolution(pending)
                } else {
                    _syncState.value = GoogleDriveSyncState.ERROR
                    val msg = "Google Drive permission dialog could not be opened."
                    _lastError.value = msg
                    DriveAuthOutcome.Failed(msg)
                }
            } else {
                val token = result.accessToken.orEmpty()
                if (token.isNotBlank()) {
                    markConnected(context)
                    DriveAuthOutcome.Authorized(token)
                } else {
                    _syncState.value = GoogleDriveSyncState.ERROR
                    val msg = "Google Drive did not return an access token."
                    _lastError.value = msg
                    DriveAuthOutcome.Failed(msg)
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Log.w(TAG, "Drive authorization failed: ${ex.message}")
            val msg = ex.message ?: "Google Drive authorization failed."
            _syncState.value = GoogleDriveSyncState.ERROR
            _lastError.value = msg
            DriveAuthOutcome.Failed(msg)
        }
    }

    fun extractTokenFromActivityResult(context: Context, data: Intent?): Result<String> {
        return try {
            val result = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)
            val token = result.accessToken.orEmpty()
            if (token.isNotBlank()) {
                markConnected(context)
                Result.success(token)
            } else {
                Result.failure(IllegalStateException("Google Drive permission was not granted."))
            }
        } catch (ex: Exception) {
            Log.w(TAG, "Drive intent result failed: ${ex.message}")
            Result.failure(ex)
        }
    }

    private suspend fun getSilentAccessToken(appCtx: Context): String? {
        return try {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
                .build()
            val result = Identity.getAuthorizationClient(appCtx).authorize(request).await()
            if (result.hasResolution()) {
                _needsReconnect.value = true
                _driveLive.value = false
                _syncState.value = GoogleDriveSyncState.NEEDS_RECONNECT
                PrimaryDataStore.onDriveStatusChanged()
                null
            } else {
                val token = result.accessToken.orEmpty()
                if (token.isNotBlank()) token else null
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Log.d(TAG, "Silent Drive auth skipped: ${ex.message}")
            _driveLive.value = false
            PrimaryDataStore.onDriveStatusChanged()
            null
        }
    }

    private suspend fun clearCachedToken(context: Context, token: String) {
        if (token.isBlank()) return
        runCatching {
            Identity.getAuthorizationClient(context)
                .clearToken(ClearTokenRequest.builder().setToken(token).build())
                .await()
        }
    }

    // --- SYNC OPERATIONS ---

    /**
     * Silently polls Google Drive (metadata-first to save bandwidth):
     * - If remote `modifiedTime` hasn't changed and there are no local dirty writes, skips download/upload.
     * - If remote `modifiedTime` changed, downloads & smart-merges newer records into `PrimaryDataStore`.
     * - If local mutations are pending, uploads the complete merged snapshot to Google Drive.
     */
    private suspend fun pollOnceSilently(context: Context, forceUploadIfDirty: Boolean): Result<DriveSyncSummary>? {
        val appCtx = context.applicationContext
        if (!isAutoSyncReady(appCtx)) return null
        val token = getSilentAccessToken(appCtx) ?: return null
        return performSyncedOperation(appCtx, token, forceFullRoundTrip = false, uploadIfDirty = forceUploadIfDirty)
    }

    /**
     * Used by `PrimaryDataStore.syncBothClouds()` to force a live two-way Google Drive sync
     * (even when Firebase is offline or quota-exceeded).
     */
    suspend fun trySilentBackupIfConnected(context: Context): Result<DriveSyncSummary>? {
        val appCtx = context.applicationContext
        if (!isAutoSyncReady(appCtx)) return null
        val token = getSilentAccessToken(appCtx) ?: return null
        return performSyncedOperation(appCtx, token, forceFullRoundTrip = true, uploadIfDirty = true)
    }

    /**
     * Explicit interactive two-way sync triggered from the Google Drive Card.
     */
    suspend fun syncTwoWayWithToken(
        context: Context,
        accessToken: String,
        onProgress: (String) -> Unit = {}
    ): Result<DriveSyncSummary> = performSyncedOperation(
        context = context.applicationContext,
        accessToken = accessToken,
        forceFullRoundTrip = true,
        uploadIfDirty = true,
        onProgress = onProgress
    )

    private suspend fun performSyncedOperation(
        context: Context,
        accessToken: String,
        forceFullRoundTrip: Boolean,
        uploadIfDirty: Boolean,
        onProgress: (String) -> Unit = {}
    ): Result<DriveSyncSummary> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        syncMutex.withLock {
            try {
                val showSpinner = forceFullRoundTrip
                if (showSpinner) {
                    _syncState.value = GoogleDriveSyncState.SYNCING
                }
                _lastError.value = null
                onProgress("Connecting to Google Drive...")

                val folderId = findOrCreateFolder(appCtx, accessToken)
                val existingFileMeta = findSyncFileMeta(appCtx, accessToken, folderId)
                val existingFileId = existingFileMeta?.first
                val remoteModTime = existingFileMeta?.second.orEmpty()
                val localDirty = uploadIfDirty && hasPendingLocalChanges.get()

                // Fast-path during realtime polling: nothing changed remotely or locally!
                if (!forceFullRoundTrip && !localDirty && existingFileId != null &&
                    remoteModTime.isNotBlank() && remoteModTime == lastKnownModifiedTime
                ) {
                    val alreadyLive = _driveLive.value
                    _driveLive.value = true
                    _needsReconnect.value = false
                    _syncState.value = GoogleDriveSyncState.SYNCED
                    if (!alreadyLive) PrimaryDataStore.onDriveStatusChanged()
                    return@withLock Result.success(
                        DriveSyncSummary(
                            fileName = syncFileName(),
                            recordCount = _lastRecordCount.value,
                            syncedAtMillis = _lastSyncMillis.value,
                            pulledRecords = 0
                        )
                    )
                }

                if (!showSpinner) {
                    _syncState.value = GoogleDriveSyncState.SYNCING
                }

                var pulledCount = 0
                val shouldDownload = existingFileId != null &&
                    (forceFullRoundTrip || remoteModTime.isBlank() || remoteModTime != lastKnownModifiedTime)

                if (shouldDownload && existingFileId != null) {
                    onProgress("Syncing latest data from Google Drive...")
                    val pulledResult = downloadPayloadById(accessToken, existingFileId)
                    if (pulledResult.isSuccess) {
                        val pulledPayload = pulledResult.getOrNull()
                        if (pulledPayload != null && (pulledPayload.totalRecordCount() > 0 || pulledPayload.deletionTombstones.isNotEmpty())) {
                            pulledCount = pulledPayload.totalRecordCount()
                            onProgress("Merging Drive changes safely...")
                            PrimaryDataStore.mergeFromDrivePayload(pulledPayload)
                        }
                    } else if (!localDirty && !forceFullRoundTrip) {
                        throw pulledResult.exceptionOrNull() ?: IOException("Drive download failed")
                    }
                }

                // Upload when forced, no Drive file exists yet, or local mutations happened
                val shouldUpload = forceFullRoundTrip || existingFileId == null || localDirty
                val finalSnapshot = PrimaryDataStore.currentSnapshot()
                val finalFolders = PrimaryDataStore.currentCatalogFolders()
                val finalTombstones = PrimaryDataStore.currentDeletionTombstonesForDrive()
                val totalCount = finalSnapshot.totalRecordCount() + finalFolders.size
                val nowMs = System.currentTimeMillis()

                if (shouldUpload) {
                    onProgress("Uploading live data to Google Drive...")
                    // Reset dirty flag before reading snapshot so any mutation during upload re-marks it dirty
                    hasPendingLocalChanges.set(false)
                    val payloadJson = serializePayload(
                        DriveSyncPayload(
                            snapshot = finalSnapshot,
                            catalogFolders = finalFolders,
                            deletionTombstones = finalTombstones
                        )
                    ).toString()
                    val (fileId, newModTime) = uploadPayloadJson(
                        token = accessToken,
                        folderId = folderId,
                        existingFileId = existingFileId,
                        payloadJson = payloadJson
                    )
                    saveSyncResultMeta(appCtx, folderId, fileId, totalCount, nowMs, newModTime)
                    _hasPendingDriveWrites.value = hasPendingLocalChanges.get()
                } else {
                    saveSyncResultMeta(
                        appCtx,
                        folderId,
                        existingFileId!!,
                        totalCount,
                        nowMs,
                        remoteModTime
                    )
                    _hasPendingDriveWrites.value = hasPendingLocalChanges.get()
                }

                _syncState.value = GoogleDriveSyncState.SYNCED
                _lastError.value = null
                PrimaryDataStore.onDriveStatusChanged()
                Result.success(
                    DriveSyncSummary(
                        fileName = syncFileName(),
                        recordCount = totalCount,
                        syncedAtMillis = nowMs,
                        pulledRecords = pulledCount
                    )
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: DriveAuthExpiredException) {
                clearCachedToken(appCtx, accessToken)
                val msg = "Google Drive session expired. Tap Reconnect to continue live sync."
                _driveLive.value = false
                _needsReconnect.value = true
                _syncState.value = GoogleDriveSyncState.NEEDS_RECONNECT
                _lastError.value = msg
                PrimaryDataStore.onDriveStatusChanged()
                Result.failure(IOException(msg, ex))
            } catch (ex: Exception) {
                Log.w(TAG, "Google Drive realtime sync failed: ${ex.message}")
                val msg = ex.message ?: "Google Drive sync failed."
                _driveLive.value = false
                if (uploadIfDirty) {
                    hasPendingLocalChanges.set(true)
                    _hasPendingDriveWrites.value = true
                }
                _syncState.value = GoogleDriveSyncState.ERROR
                _lastError.value = msg
                PrimaryDataStore.onDriveStatusChanged()
                Result.failure(ex)
            }
        }
    }

    /**
     * Downloads the saved Google Drive backup as a [BackupPayload] so Main Admin can preview
     * counts before restoring.
     */
    suspend fun pullBackupForPreview(
        context: Context,
        accessToken: String,
        onProgress: (String) -> Unit = {}
    ): Result<BackupPayload> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        syncMutex.withLock {
            try {
                _syncState.value = GoogleDriveSyncState.SYNCING
                _lastError.value = null
                onProgress("Finding backup in Google Drive...")

                val folderId = findOrCreateFolder(appCtx, accessToken)
                val fileMeta = findSyncFileMeta(appCtx, accessToken, folderId)
                val fileId = fileMeta?.first
                if (fileId.isNullOrBlank()) {
                    _syncState.value = if (_isConnected.value) GoogleDriveSyncState.READY else GoogleDriveSyncState.NOT_CONNECTED
                    return@withLock Result.failure(
                        IOException("No BD Enterprises sync file found in Google Drive yet. Run Sync Drive first.")
                    )
                }

                onProgress("Downloading backup from Google Drive...")
                val payload = downloadPayloadById(accessToken, fileId).getOrThrow()
                val snap = payload.snapshot
                _syncState.value = GoogleDriveSyncState.SYNCED
                _driveLive.value = true
                PrimaryDataStore.onDriveStatusChanged()
                Result.success(
                    BackupPayload(
                        exportedAtMillis = System.currentTimeMillis(),
                        parties = snap.parties,
                        products = snap.products,
                        orders = snap.orders,
                        payments = snap.payments,
                        priceListItems = snap.priceListItems
                    )
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: DriveAuthExpiredException) {
                clearCachedToken(appCtx, accessToken)
                val msg = "Google Drive session expired. Tap Reconnect to continue."
                _driveLive.value = false
                _needsReconnect.value = true
                _syncState.value = GoogleDriveSyncState.NEEDS_RECONNECT
                _lastError.value = msg
                PrimaryDataStore.onDriveStatusChanged()
                Result.failure(IOException(msg, ex))
            } catch (ex: Exception) {
                val msg = ex.message ?: "Could not read Google Drive backup."
                _syncState.value = GoogleDriveSyncState.ERROR
                _lastError.value = msg
                Result.failure(ex)
            }
        }
    }

    // --- GOOGLE DRIVE REST API V3 HELPERS ---

    private class DriveAuthExpiredException : IOException("Unauthorized")

    private fun Request.Builder.withBearer(token: String): Request.Builder =
        header("Authorization", "Bearer $token")
            .header("Accept", "application/json")

    private fun encodeQuery(q: String): String = URLEncoder.encode(q, "UTF-8")

    private fun findOrCreateFolder(context: Context, token: String): String {
        val cachedFolderId = prefs(context).getString(KEY_FOLDER_ID, "").orEmpty()
        if (cachedFolderId.isNotBlank() && fetchFileMeta(token, cachedFolderId) != null) {
            return cachedFolderId
        }
        val query = "mimeType='application/vnd.google-apps.folder' and name='$DRIVE_FOLDER_NAME' and trashed=false"
        val url = "$DRIVE_API_BASE/files?q=${encodeQuery(query)}&fields=files(id,name)&pageSize=5"
        val req = Request.Builder().url(url).get().withBearer(token).build()
        httpClient.newCall(req).execute().use { resp ->
            if (resp.code == 401) throw DriveAuthExpiredException()
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IOException("Drive folder search failed (HTTP ${resp.code}): ${extractDriveError(body)}")
            }
            val files = JSONObject(body).optJSONArray("files")
            val foundId = files?.optJSONObject(0)?.optString("id").orEmpty()
            if (foundId.isNotBlank()) {
                prefs(context).edit().putString(KEY_FOLDER_ID, foundId).apply()
                return foundId
            }
        }

        val meta = JSONObject()
            .put("name", DRIVE_FOLDER_NAME)
            .put("mimeType", "application/vnd.google-apps.folder")
        val createReq = Request.Builder()
            .url("$DRIVE_API_BASE/files?fields=id")
            .post(meta.toString().toRequestBody(JSON_MEDIA))
            .withBearer(token)
            .build()
        httpClient.newCall(createReq).execute().use { resp ->
            if (resp.code == 401) throw DriveAuthExpiredException()
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IOException("Drive folder create failed (HTTP ${resp.code}): ${extractDriveError(body)}")
            }
            val id = JSONObject(body).optString("id").orEmpty()
            if (id.isBlank()) throw IOException("Google Drive did not return a folder ID.")
            prefs(context).edit().putString(KEY_FOLDER_ID, id).apply()
            return id
        }
    }

    /** Returns Pair(fileId, modifiedTime) or null if the sync file doesn't exist yet. */
    private fun findSyncFileMeta(context: Context, token: String, folderId: String): Pair<String, String>? {
        val cachedFileId = prefs(context).getString(KEY_FILE_ID, "").orEmpty()
        if (cachedFileId.isNotBlank()) {
            fetchFileMeta(token, cachedFileId)?.let { return it }
        }
        val query = "'$folderId' in parents and name='$DRIVE_SYNC_FILE_NAME' and trashed=false"
        val url = "$DRIVE_API_BASE/files?q=${encodeQuery(query)}&fields=files(id,name,modifiedTime)&pageSize=5"
        val req = Request.Builder().url(url).get().withBearer(token).build()
        httpClient.newCall(req).execute().use { resp ->
            if (resp.code == 401) throw DriveAuthExpiredException()
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IOException("Drive file search failed (HTTP ${resp.code}): ${extractDriveError(body)}")
            }
            val files = JSONObject(body).optJSONArray("files")
            val obj = files?.optJSONObject(0) ?: return null
            val foundId = obj.optString("id").orEmpty()
            if (foundId.isBlank()) return null
            val modTime = obj.optString("modifiedTime").orEmpty()
            prefs(context).edit().putString(KEY_FILE_ID, foundId).apply()
            return foundId to modTime
        }
    }

    /** Lightweight metadata-only check (~200 bytes) returning Pair(id, modifiedTime) or null if missing/trashed. */
    private fun fetchFileMeta(token: String, fileId: String): Pair<String, String>? {
        val req = Request.Builder()
            .url("$DRIVE_API_BASE/files/$fileId?fields=id,modifiedTime,trashed")
            .get()
            .withBearer(token)
            .build()
        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw DriveAuthExpiredException()
                if (!resp.isSuccessful) return@use null
                val obj = JSONObject(resp.body?.string().orEmpty())
                if (obj.optBoolean("trashed", false)) return@use null
                val id = obj.optString("id").orEmpty()
                if (id.isBlank()) null else id to obj.optString("modifiedTime").orEmpty()
            }
        }.getOrElse { ex ->
            if (ex is DriveAuthExpiredException) throw ex
            null
        }
    }

    /** Returns Pair(fileId, modifiedTime) of the updated or newly created Drive file. */
    private fun uploadPayloadJson(
        token: String,
        folderId: String,
        existingFileId: String?,
        payloadJson: String
    ): Pair<String, String> {
        if (!existingFileId.isNullOrBlank()) {
            val req = Request.Builder()
                .url("$DRIVE_UPLOAD_BASE/files/$existingFileId?uploadType=media&fields=id,modifiedTime")
                .patch(payloadJson.toRequestBody(JSON_MEDIA))
                .withBearer(token)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw DriveAuthExpiredException()
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val obj = JSONObject(body.ifBlank { "{}" })
                    return obj.optString("id").ifBlank { existingFileId } to obj.optString("modifiedTime").orEmpty()
                }
                if (resp.code != 404) {
                    throw IOException("Drive upload failed (HTTP ${resp.code}): ${extractDriveError(body)}")
                }
            }
        }

        val boundary = "bd_ent_drive_${System.currentTimeMillis()}"
        val metadata = JSONObject()
            .put("name", DRIVE_SYNC_FILE_NAME)
            .put("mimeType", "application/json")
            .put("parents", JSONArray().put(folderId))
            .toString()

        val multipartBody = buildString {
            append("--").append(boundary).append("\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(metadata).append("\r\n")
            append("--").append(boundary).append("\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(payloadJson).append("\r\n")
            append("--").append(boundary).append("--\r\n")
        }

        val req = Request.Builder()
            .url("$DRIVE_UPLOAD_BASE/files?uploadType=multipart&fields=id,modifiedTime")
            .post(multipartBody.toRequestBody("multipart/related; boundary=$boundary".toMediaType()))
            .withBearer(token)
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (resp.code == 401) throw DriveAuthExpiredException()
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IOException("Drive create failed (HTTP ${resp.code}): ${extractDriveError(body)}")
            }
            val obj = JSONObject(body.ifBlank { "{}" })
            val newId = obj.optString("id").orEmpty()
            if (newId.isBlank()) throw IOException("Google Drive did not return a file ID.")
            return newId to obj.optString("modifiedTime").orEmpty()
        }
    }

    private fun downloadPayloadById(token: String, fileId: String): Result<DriveSyncPayload> {
        val req = Request.Builder()
            .url("$DRIVE_API_BASE/files/$fileId?alt=media")
            .get()
            .withBearer(token)
            .build()
        return try {
            httpClient.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw DriveAuthExpiredException()
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IOException("Drive download failed (HTTP ${resp.code}): ${extractDriveError(body)}")
                }
                Result.success(deserializePayload(body))
            }
        } catch (ex: DriveAuthExpiredException) {
            throw ex
        } catch (ex: Exception) {
            Result.failure(ex)
        }
    }

    private fun extractDriveError(body: String): String =
        runCatching {
            val errObj = JSONObject(body).optJSONObject("error")
            errObj?.optString("message").orEmpty()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: body.take(180)

    private fun serializePayload(payload: DriveSyncPayload): JSONObject = JSONObject().apply {
        val snapshot = payload.snapshot
        put("schema_version", 3)
        put("app", "BD Enterprises Indore")
        put("exported_at_millis", System.currentTimeMillis())
        put("parties", JSONArray().apply { snapshot.parties.forEach { put(CloudJsonCodec.partyToJson(it)) } })
        put("products", JSONArray().apply { snapshot.products.forEach { put(CloudJsonCodec.productToJson(it)) } })
        put("price_list_items", JSONArray().apply { snapshot.priceListItems.forEach { put(CloudJsonCodec.priceListItemToJson(it)) } })
        put("item_group_photos", JSONArray().apply { snapshot.itemGroupPhotos.forEach { put(CloudJsonCodec.groupPhotoToJson(it)) } })
        put("stock_movements", JSONArray().apply { snapshot.stockMovements.forEach { put(CloudJsonCodec.stockMovementToJson(it)) } })
        put("orders", JSONArray().apply { snapshot.orders.forEach { put(CloudJsonCodec.orderToJson(it)) } })
        put("payments", JSONArray().apply { snapshot.payments.forEach { put(CloudJsonCodec.paymentToJson(it)) } })
        put("staff", JSONArray().apply { snapshot.staff.forEach { put(CloudJsonCodec.staffToJson(it)) } })
        put("chat_messages", JSONArray().apply { snapshot.chatMessages.forEach { put(CloudJsonCodec.chatMessageToJson(it)) } })
        put("catalog_folders", JSONArray().apply {
            payload.catalogFolders.forEach { folder ->
                put(
                    JSONObject().apply {
                        put("id", folder.effectiveId())
                        put("path", folder.normalizedPath())
                        put("created_by_uid", folder.createdByUid)
                    }
                )
            }
        })
        put("deletion_tombstones", JSONObject().apply {
            payload.deletionTombstones.forEach { (k, v) ->
                if (!k.startsWith("orders:")) put(k, v)
            }
        })
    }

    private fun deserializePayload(rawJson: String): DriveSyncPayload {
        val root = JSONObject(rawJson.ifBlank { "{}" })
        val snapshot = FullDatabaseSnapshot(
            parties = parseArray(root, "parties", CloudJsonCodec::jsonToParty),
            products = parseArray(root, "products", CloudJsonCodec::jsonToProduct),
            priceListItems = parseArray(root, "price_list_items", CloudJsonCodec::jsonToPriceListItem),
            itemGroupPhotos = parseArray(root, "item_group_photos", CloudJsonCodec::jsonToGroupPhoto),
            stockMovements = parseArray(root, "stock_movements", CloudJsonCodec::jsonToStockMovement),
            orders = parseArray(root, "orders", CloudJsonCodec::jsonToOrder),
            payments = parseArray(root, "payments", CloudJsonCodec::jsonToPayment),
            staff = parseArray(root, "staff", CloudJsonCodec::jsonToStaff),
            chatMessages = parseArray(root, "chat_messages", CloudJsonCodec::jsonToChatMessage)
        )
        val folders = parseArray(root, "catalog_folders") { obj ->
            val path = normalizeCatalogFolderPath(obj.optString("path", ""))
            if (path.isBlank()) null
            else CatalogFolder(
                id = obj.optString("id", "").ifBlank { catalogFolderDocId(path) },
                path = path,
                createdByUid = obj.optString("created_by_uid", "")
            )
        }
        val tombstones = LinkedHashMap<String, Long>()
        root.optJSONObject("deletion_tombstones")?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                // Order Protection Law: never sync order tombstones across Drive snapshots
                if (k.isNotBlank() && !k.startsWith("orders:")) {
                    tombstones[k] = obj.optLong(k, System.currentTimeMillis())
                }
            }
        }
        return DriveSyncPayload(
            snapshot = snapshot,
            catalogFolders = folders,
            deletionTombstones = tombstones
        )
    }

    private fun <T> parseArray(root: JSONObject, key: String, mapper: (JSONObject) -> T?): List<T> {
        val arr = root.optJSONArray(key) ?: return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let(mapper)?.let { add(it) }
            }
        }
    }
}
