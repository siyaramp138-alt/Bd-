package com.example.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BackupPayload
import com.example.data.BdEntFormatter
import com.example.data.DriveAuthOutcome
import com.example.data.GoogleDriveSyncManager
import com.example.data.GoogleDriveSyncState
import com.example.data.LocalAppLanguage
import com.example.data.bi
import com.example.data.biText
import com.example.ui.theme.LocalBdEntColors
import kotlinx.coroutines.launch

private enum class PendingDriveAction {
    SYNC_TWO_WAY,
    PULL_PREVIEW
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoogleDriveCloudCard(
    onPulledBackup: (BackupPayload) -> Unit,
    onSnackbarMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val semantic = LocalBdEntColors.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        GoogleDriveSyncManager.loadMetadata(context)
    }

    val syncState by GoogleDriveSyncManager.syncState.collectAsStateWithLifecycle()
    val isConnected by GoogleDriveSyncManager.isConnected.collectAsStateWithLifecycle()
    val driveLive by GoogleDriveSyncManager.driveLive.collectAsStateWithLifecycle()
    val needsReconnect by GoogleDriveSyncManager.needsReconnect.collectAsStateWithLifecycle()
    val hasPendingDriveWrites by GoogleDriveSyncManager.hasPendingDriveWrites.collectAsStateWithLifecycle()
    val autoSyncEnabled by GoogleDriveSyncManager.autoSyncEnabled.collectAsStateWithLifecycle()
    val lastSyncMillis by GoogleDriveSyncManager.lastSyncMillis.collectAsStateWithLifecycle()
    val lastRecordCount by GoogleDriveSyncManager.lastRecordCount.collectAsStateWithLifecycle()
    val lastError by GoogleDriveSyncManager.lastError.collectAsStateWithLifecycle()

    var pendingAction by remember { mutableStateOf<PendingDriveAction?>(null) }
    var progressLabel by remember { mutableStateOf("") }

    val driveAccent = Color(0xFF1A73E8)
    val isWorking = syncState == GoogleDriveSyncState.AUTHORIZING || syncState == GoogleDriveSyncState.SYNCING

    fun runDriveActionWithToken(action: PendingDriveAction, token: String) {
        scope.launch {
            when (action) {
                PendingDriveAction.SYNC_TWO_WAY -> {
                    val res = GoogleDriveSyncManager.syncTwoWayWithToken(context, token) { msg ->
                        progressLabel = msg
                    }
                    progressLabel = ""
                    res.onSuccess { summary ->
                        onSnackbarMessage(
                            biText(
                                lang,
                                "Google Drive synced! ${summary.recordCount} records saved in ${summary.fileName}.",
                                "Google Drive सिंक पूरा! ${summary.recordCount} रिकॉर्ड ${summary.fileName} में सेव हो गए।"
                            )
                        )
                    }.onFailure { err ->
                        onSnackbarMessage(
                            err.message ?: biText(lang, "Google Drive sync failed", "Google Drive सिंक विफल रहा")
                        )
                    }
                }
                PendingDriveAction.PULL_PREVIEW -> {
                    val res = GoogleDriveSyncManager.pullBackupForPreview(context, token) { msg ->
                        progressLabel = msg
                    }
                    progressLabel = ""
                    res.onSuccess { payload ->
                        onPulledBackup(payload)
                    }.onFailure { err ->
                        onSnackbarMessage(
                            err.message ?: biText(lang, "Could not load backup from Google Drive", "Google Drive से बैकअप लोड नहीं हो सका")
                        )
                    }
                }
            }
        }
    }

    val authLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        val action = pendingAction
        pendingAction = null
        if (activityResult.resultCode != Activity.RESULT_OK || activityResult.data == null) {
            progressLabel = ""
            onSnackbarMessage(
                biText(
                    lang,
                    "Google Drive permission cancelled.",
                    "Google Drive अनुमति रद्द की गई।"
                )
            )
            GoogleDriveSyncManager.loadMetadata(context)
            return@rememberLauncherForActivityResult
        }
        val tokenRes = GoogleDriveSyncManager.extractTokenFromActivityResult(context, activityResult.data)
        tokenRes.onSuccess { token ->
            if (action != null) {
                runDriveActionWithToken(action, token)
            }
        }.onFailure { err ->
            progressLabel = ""
            onSnackbarMessage(
                err.message ?: biText(lang, "Google Drive authorization failed.", "Google Drive अनुमति नहीं मिल सकी।")
            )
        }
    }

    fun startDriveAction(action: PendingDriveAction) {
        if (isWorking) return
        progressLabel = biText(
            lang,
            "Requesting Google Drive access...",
            "Google Drive अनुमति मांगी जा रही है..."
        )
        scope.launch {
            when (val outcome = GoogleDriveSyncManager.requestAuthorization(context)) {
                is DriveAuthOutcome.Authorized -> {
                    runDriveActionWithToken(action, outcome.accessToken)
                }
                is DriveAuthOutcome.NeedsResolution -> {
                    pendingAction = action
                    progressLabel = biText(
                        lang,
                        "Please allow Google Drive access...",
                        "कृपया Google Drive अनुमति दें..."
                    )
                    authLauncher.launch(IntentSenderRequest.Builder(outcome.pendingIntent.intentSender).build())
                }
                is DriveAuthOutcome.Failed -> {
                    progressLabel = ""
                    onSnackbarMessage(outcome.message)
                }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (syncState == GoogleDriveSyncState.SYNCED) semantic.success.copy(alpha = 0.42f)
            else driveAccent.copy(alpha = 0.42f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("google_drive_cloud_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (syncState == GoogleDriveSyncState.SYNCED) semantic.success.copy(alpha = 0.14f)
                            else driveAccent.copy(alpha = 0.14f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (syncState == GoogleDriveSyncState.SYNCED) Icons.Filled.CloudDone else Icons.Filled.CloudSync,
                        contentDescription = bi("Google Drive Sync", "Google Drive सिंक"),
                        tint = if (syncState == GoogleDriveSyncState.SYNCED) semantic.success else driveAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bi("Google Drive Realtime Sync", "Google Drive रियलटाइम सिंक"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when {
                            needsReconnect -> bi(
                                "Permission expired • Tap Reconnect to resume realtime Drive sync",
                                "अनुमति समाप्त • रियलटाइम Drive सिंक चालू रखने के लिए दोबारा जोड़ें"
                            )
                            isConnected && driveLive && lastSyncMillis > 0L -> bi(
                                "Live (works without Firebase) • Synced: ${BdEntFormatter.formatDateTime(lastSyncMillis)} • $lastRecordCount records",
                                "लाइव (Firebase के बिना भी चालू) • सिंक: ${BdEntFormatter.formatDateTime(lastSyncMillis)} • $lastRecordCount रिकॉर्ड"
                            )
                            isConnected && lastSyncMillis > 0L -> bi(
                                "Last synced: ${BdEntFormatter.formatDateTime(lastSyncMillis)} • $lastRecordCount records",
                                "अंतिम सिंक: ${BdEntFormatter.formatDateTime(lastSyncMillis)} • $lastRecordCount रिकॉर्ड"
                            )
                            isConnected -> bi(
                                "Connected • Saves to ${GoogleDriveSyncManager.syncFileName()}",
                                "जुड़ा हुआ • ${GoogleDriveSyncManager.syncFileName()} में सेव होता है"
                            )
                            else -> bi(
                                "Live database sync via Google Drive — works even without Firebase",
                                "Google Drive से लाइव डेटाबेस सिंक — Firebase के बिना भी चलता है"
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val pillText = when {
                    syncState == GoogleDriveSyncState.AUTHORIZING -> bi("AUTH...", "अनुमति...")
                    syncState == GoogleDriveSyncState.SYNCING || hasPendingDriveWrites -> bi("SYNCING", "सिंक...")
                    needsReconnect || syncState == GoogleDriveSyncState.NEEDS_RECONNECT -> bi("RECONNECT", "दोबारा जोड़ें")
                    driveLive && syncState == GoogleDriveSyncState.SYNCED -> bi("DRIVE LIVE", "ड्राइव लाइव")
                    syncState == GoogleDriveSyncState.READY || isConnected -> bi("CONNECTED", "जुड़ा हुआ")
                    syncState == GoogleDriveSyncState.ERROR -> bi("RETRY", "दोबारा")
                    else -> bi("CONNECT", "जोड़ें")
                }
                StatusPill(
                    text = pillText,
                    containerColor = when {
                        driveLive && !needsReconnect && syncState != GoogleDriveSyncState.ERROR -> semantic.successContainer
                        needsReconnect || syncState == GoogleDriveSyncState.ERROR -> MaterialTheme.colorScheme.errorContainer
                        isConnected -> semantic.successContainer
                        else -> semantic.warningContainer
                    },
                    contentColor = when {
                        driveLive && !needsReconnect && syncState != GoogleDriveSyncState.ERROR -> semantic.success
                        needsReconnect || syncState == GoogleDriveSyncState.ERROR -> semantic.danger
                        isConnected -> semantic.success
                        else -> semantic.warning
                    }
                )
            }

            if (isWorking && progressLabel.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = driveAccent
                    )
                    Text(
                        text = progressLabel,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (!lastError.isNullOrBlank()) {
                Text(
                    text = "Google Drive: $lastError",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.danger
                )
            }

            if (!isConnected) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = bi(
                            "Free & Secure: Saves inside your Google Drive folder \"BD Enterprises Sync\". This app only accesses its own sync file — all your personal Drive files stay private.",
                            "फ्री और सुरक्षित: आपके Google Drive के \"BD Enterprises Sync\" फोल्डर में सेव होता है। ऐप सिर्फ अपनी सिंक फ़ाइल देखता है — आपकी बाकी ड्राइव फ़ाइलें प्राइवेट रहती हैं।"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = bi("Realtime Auto-Sync (without Firebase)", "रियलटाइम ऑटो-सिंक (Firebase के बिना भी)"),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = bi(
                                "Saves every change automatically in ~2s & checks Drive every ${GoogleDriveSyncManager.REALTIME_POLL_INTERVAL_SECONDS}s even if Firebase is off",
                                "हर बदलाव ~2 सेकंड में अपने आप सेव होता है और Firebase बंद होने पर भी हर ${GoogleDriveSyncManager.REALTIME_POLL_INTERVAL_SECONDS}s में Drive चेक होता है"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoSyncEnabled,
                        onCheckedChange = { GoogleDriveSyncManager.setAutoSyncEnabled(context, it) },
                        modifier = Modifier.testTag("google_drive_auto_sync_switch")
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    enabled = !isWorking,
                    colors = ButtonDefaults.buttonColors(containerColor = driveAccent),
                    onClick = { startDriveAction(PendingDriveAction.SYNC_TWO_WAY) },
                    modifier = Modifier.testTag("google_drive_sync_now_button")
                ) {
                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            needsReconnect -> bi("Reconnect Drive", "Drive दोबारा जोड़ें")
                            isConnected -> bi("Sync Google Drive", "Drive सिंक करें")
                            else -> bi("Connect & Sync Drive", "Drive जोड़ें व सिंक करें")
                        }
                    )
                }

                FilledTonalButton(
                    enabled = !isWorking,
                    onClick = { startDriveAction(PendingDriveAction.PULL_PREVIEW) },
                    modifier = Modifier.testTag("google_drive_pull_backup_button")
                ) {
                    Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(bi("Restore from Drive", "Drive से लाएं"))
                }

                if (isConnected) {
                    OutlinedButton(
                        enabled = !isWorking,
                        onClick = {
                            GoogleDriveSyncManager.disconnect(context)
                            onSnackbarMessage(
                                biText(
                                    lang,
                                    "Google Drive sync disconnected. Your saved Drive file is untouched.",
                                    "Google Drive सिंक बंद हो गया। आपकी सेव की हुई फ़ाइल सुरक्षित है।"
                                )
                            )
                        },
                        modifier = Modifier.testTag("google_drive_disconnect_button")
                    ) {
                        Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(bi("Disconnect", "हटाएं"))
                    }
                }
            }
        }
    }
}
