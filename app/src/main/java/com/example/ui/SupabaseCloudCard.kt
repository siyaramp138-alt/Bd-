package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BackupPayload
import com.example.data.LocalAppLanguage
import com.example.data.PrimaryDataStore
import com.example.data.SupabaseClient
import com.example.data.SupabaseConfig
import com.example.data.SupabaseConnectionState
import com.example.data.SupabaseHealthResult
import com.example.data.bi
import com.example.data.biText
import com.example.ui.theme.LocalBdEntColors
import com.example.viewmodel.BdEntUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SupabaseCloudCard(
    state: BdEntUiState.Ready,
    onPulledBackup: (BackupPayload) -> Unit,
    onSnackbarMessage: (String) -> Unit,
    isAdmin: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val semantic = LocalBdEntColors.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        SupabaseConfig.init(context)
    }

    val configVersion by SupabaseConfig.configVersion.collectAsStateWithLifecycle()
    val isConfigured = remember(configVersion) { SupabaseConfig.isConfigured }
    val displayHost = remember(configVersion) { SupabaseConfig.displayHost() }
    val hasRuntimeOverride = remember(configVersion) { SupabaseConfig.hasRuntimeOverride }

    val firebaseLive by PrimaryDataStore.firebaseLive.collectAsStateWithLifecycle()
    val firebaseQuotaExceeded by PrimaryDataStore.firebaseQuotaExceeded.collectAsStateWithLifecycle()
    val lastFirebaseError by PrimaryDataStore.lastFirebaseError.collectAsStateWithLifecycle()
    val supabaseLive by PrimaryDataStore.supabaseLive.collectAsStateWithLifecycle()
    val supabaseSocketLive by PrimaryDataStore.supabaseRealtimeConnected.collectAsStateWithLifecycle()
    val lastSupabaseError by PrimaryDataStore.lastSupabaseError.collectAsStateWithLifecycle()

    var isWorking by remember { mutableStateOf(false) }
    var progressLabel by remember { mutableStateOf("") }
    var healthResult by remember { mutableStateOf<SupabaseHealthResult?>(null) }

    var showConnectForm by remember { mutableStateOf(false) }
    var urlInput by remember(configVersion) {
        mutableStateOf(if (SupabaseConfig.isConfigured) SupabaseConfig.rawUrl else "")
    }
    var keyInput by remember(configVersion) {
        mutableStateOf(if (SupabaseConfig.hasRuntimeOverride) SupabaseConfig.anonKey else "")
    }
    var showKeyPlain by remember { mutableStateOf(false) }

    val supabaseAccent = Color(0xFF10B981)
    val firebaseAccent = Color(0xFFF59E0B)
    val isDualLive = firebaseLive && (supabaseLive || supabaseSocketLive)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, supabaseAccent.copy(alpha = 0.42f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("supabase_cloud_card")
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
                        .background(supabaseAccent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Storage,
                        contentDescription = null,
                        tint = supabaseAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bi("Dual Real-Time Cloud", "ड्यूल रियल-टाइम क्लाउड"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isConfigured) {
                            bi(
                                "Firebase Firestore + Supabase ($displayHost) live together",
                                "Firebase Firestore + Supabase ($displayHost) दोनों एक साथ लाइव"
                            )
                        } else {
                            bi(
                                "Firebase Live active • Connect Supabase below or via Secrets to sync both clouds",
                                "Firebase लाइव चालू है • दोनों क्लाउड सिंक करने के लिए नीचे Supabase कनेक्ट करें"
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val topPillText = when {
                    isDualLive -> bi("BOTH LIVE", "दोनों लाइव")
                    supabaseLive || supabaseSocketLive -> bi("SUPABASE LIVE", "SUPABASE लाइव")
                    firebaseLive -> bi("FIREBASE LIVE", "FIREBASE लाइव")
                    else -> bi("CACHE", "कैश")
                }
                StatusPill(
                    text = topPillText,
                    containerColor = if (isDualLive || firebaseLive || supabaseLive) semantic.successContainer else semantic.warningContainer,
                    contentColor = if (isDualLive || firebaseLive || supabaseLive) semantic.success else semantic.warning
                )
            }

            // Individual live health badges for BOTH Firebase and Supabase
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        if (firebaseLive) semantic.success.copy(alpha = 0.35f) else firebaseAccent.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dual_firebase_status_card")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudDone,
                                contentDescription = null,
                                tint = if (firebaseLive) semantic.success else firebaseAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Firebase Firestore",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = when {
                                firebaseLive -> bi("Real-Time Live", "रियल-टाइम लाइव")
                                firebaseQuotaExceeded -> bi("Daily Limit (Supabase Active)", "डेली लिमिट (Supabase चालू)")
                                else -> bi("Connecting / Cache", "कनेक्ट / कैश")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (firebaseLive) semantic.success else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        if (supabaseLive || supabaseSocketLive) semantic.success.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dual_supabase_status_card")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Storage,
                                contentDescription = null,
                                tint = if (supabaseLive || supabaseSocketLive) supabaseAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Supabase Cloud",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = when {
                                !isConfigured -> bi("Not Connected", "कनेक्ट नहीं है")
                                supabaseSocketLive -> bi("Realtime Stream Live", "रियल-टाइम स्ट्रीम लाइव")
                                supabaseLive -> bi("Synced Live", "लाइव सिंक")
                                else -> bi("Connecting / Offline", "कनेक्ट / ऑफ़लाइन")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (supabaseLive || supabaseSocketLive) semantic.success else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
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
                        color = supabaseAccent
                    )
                    Text(
                        text = progressLabel,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (!lastFirebaseError.isNullOrBlank()) {
                Text(
                    text = "Firebase: $lastFirebaseError",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.danger
                )
            }

            if (!lastSupabaseError.isNullOrBlank()) {
                Text(
                    text = "Supabase: $lastSupabaseError",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.danger
                )
            }

            healthResult?.let { result ->
                Text(
                    text = result.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = when (result.state) {
                        SupabaseConnectionState.CONNECTED_READY -> semantic.success
                        SupabaseConnectionState.AUTH_ERROR, SupabaseConnectionState.NETWORK_ERROR -> semantic.danger
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            if (!isConfigured && !showConnectForm) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = bi(
                            "Connect your Supabase project to sync all Firebase data two-way:\n1. Tap 'Connect Supabase' below (or add SUPABASE_URL & SUPABASE_ANON_KEY in AI Studio Secrets).\n2. Copy SQL Schema below & run it once in Supabase Dashboard -> SQL Editor.",
                            "अपना Supabase प्रोजेक्ट कनेक्ट करके Firebase के साथ दोनों तरफ डेटा सिंक करें:\n1. नीचे 'Connect Supabase' दबाएं (या AI Studio Secrets में SUPABASE_URL और SUPABASE_ANON_KEY डालें)।\n2. नीचे से SQL Schema कॉपी करके Supabase SQL Editor में एक बार चलाएं।"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            AnimatedVisibility(visible = showConnectForm && isAdmin) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, supabaseAccent.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = bi("Connect Supabase Project", "Supabase प्रोजेक्ट कनेक्ट करें"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            label = { Text(bi("Supabase Project URL", "Supabase प्रोजेक्ट URL")) },
                            placeholder = { Text("https://xxxxx.supabase.co") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("supabase_url_input")
                        )
                        OutlinedTextField(
                            value = keyInput,
                            onValueChange = { keyInput = it },
                            label = { Text(bi("Anon / Publishable API Key", "Anon / Publishable API की")) },
                            placeholder = { Text("sb_publishable_... or eyJ...") },
                            singleLine = true,
                            visualTransformation = if (showKeyPlain) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(
                                    onClick = { showKeyPlain = !showKeyPlain },
                                    modifier = Modifier.testTag("supabase_toggle_key_visibility")
                                ) {
                                    Icon(
                                        imageVector = if (showKeyPlain) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (showKeyPlain) "Hide API key" else "Show API key"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("supabase_key_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                enabled = !isWorking,
                                colors = ButtonDefaults.buttonColors(containerColor = supabaseAccent),
                                onClick = {
                                    val saveRes = SupabaseConfig.saveRuntimeConfig(context, urlInput, keyInput)
                                    if (saveRes.isFailure) {
                                        onSnackbarMessage(
                                            saveRes.exceptionOrNull()?.message
                                                ?: biText(lang, "Invalid Supabase URL or Key", "गलत Supabase URL या Key")
                                        )
                                        return@Button
                                    }
                                    isWorking = true
                                    progressLabel = biText(
                                        lang,
                                        "Connecting Supabase & syncing Firebase data...",
                                        "Supabase कनेक्ट हो रहा है और Firebase डेटा सिंक हो रहा है..."
                                    )
                                    scope.launch {
                                        val health = SupabaseClient.testConnection()
                                        healthResult = health
                                        if (health.state == SupabaseConnectionState.CONNECTED_READY) {
                                            val syncRes = PrimaryDataStore.reconnectSupabaseAndSync(context)
                                            isWorking = false
                                            progressLabel = ""
                                            showConnectForm = false
                                            syncRes.onSuccess {
                                                onSnackbarMessage(
                                                    biText(
                                                        lang,
                                                        "Supabase connected & synced with Firebase!",
                                                        "Supabase कनेक्ट हो गया और Firebase के साथ सिंक हो गया!"
                                                    )
                                                )
                                            }.onFailure { err ->
                                                onSnackbarMessage(err.message ?: health.message)
                                            }
                                        } else {
                                            isWorking = false
                                            progressLabel = ""
                                            onSnackbarMessage(health.message)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("supabase_save_connect_button")
                            ) {
                                Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(bi("Save & Connect", "सेव और कनेक्ट करें"))
                            }

                            if (hasRuntimeOverride) {
                                OutlinedButton(
                                    enabled = !isWorking,
                                    onClick = {
                                        SupabaseConfig.clearRuntimeConfig(context)
                                        healthResult = null
                                        showConnectForm = false
                                        scope.launch {
                                            PrimaryDataStore.reconnectSupabaseAndSync(context)
                                        }
                                        onSnackbarMessage(
                                            biText(lang, "Supabase disconnected on this device.", "Supabase डिस्कनेक्ट हो गया।")
                                        )
                                    },
                                    modifier = Modifier.testTag("supabase_disconnect_button")
                                ) {
                                    Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(bi("Disconnect", "हटाएं"))
                                }
                            }
                        }
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    enabled = !isWorking,
                    colors = ButtonDefaults.buttonColors(containerColor = supabaseAccent),
                    onClick = {
                        isWorking = true
                        progressLabel = biText(
                            lang,
                            "Syncing Firebase <-> Supabase live...",
                            "Firebase और Supabase दोनों तरफ सिंक हो रहे हैं..."
                        )
                        scope.launch {
                            val res = PrimaryDataStore.syncBothClouds(forceFullPull = true)
                            isWorking = false
                            progressLabel = ""
                            res.onSuccess {
                                onSnackbarMessage(
                                    if (SupabaseConfig.isConfigured) {
                                        biText(
                                            lang,
                                            "Dual cloud sync complete! Firebase & Supabase are both up to date.",
                                            "ड्यूल क्लाउड सिंक पूरा हुआ! Firebase और Supabase दोनों अपडेट हैं।"
                                        )
                                    } else {
                                        biText(
                                            lang,
                                            "Firebase cloud synced! Connect Supabase to sync both clouds.",
                                            "Firebase क्लाउड सिंक हो गया! दोनों क्लाउड के लिए Supabase कनेक्ट करें।"
                                        )
                                    }
                                )
                            }.onFailure { err ->
                                onSnackbarMessage(
                                    err.message ?: biText(lang, "Sync issue occurred — check status above", "सिंक में समस्या आई — ऊपर स्टेटस देखें")
                                )
                            }
                        }
                    },
                    modifier = Modifier.testTag("dual_sync_now_button")
                ) {
                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(bi("Sync Both Clouds", "दोनों क्लाउड सिंक करें"))
                }

                if (isAdmin) {
                    FilledTonalButton(
                        enabled = !isWorking,
                        onClick = { showConnectForm = !showConnectForm },
                        modifier = Modifier.testTag("supabase_connect_toggle_button")
                    ) {
                        Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (isConfigured) bi("Supabase Keys", "Supabase सेटिंग")
                            else bi("Connect Supabase", "Supabase जोड़ें")
                        )
                    }
                }

                FilledTonalButton(
                    enabled = !isWorking && isConfigured,
                    onClick = {
                        isWorking = true
                        progressLabel = biText(lang, "Testing Supabase connection...", "Supabase कनेक्शन चेक हो रहा है...")
                        scope.launch {
                            val res = SupabaseClient.testConnection()
                            healthResult = res
                            isWorking = false
                            progressLabel = ""
                            onSnackbarMessage(res.message)
                        }
                    },
                    modifier = Modifier.testTag("supabase_test_connection_button")
                ) {
                    Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(bi("Test Supabase", "Supabase जांचें"))
                }

                OutlinedButton(
                    enabled = !isWorking && isConfigured,
                    onClick = {
                        isWorking = true
                        progressLabel = biText(lang, "Pushing all data to Supabase...", "सारा डेटा Supabase में भेजा जा रहा है...")
                        scope.launch {
                            PrimaryDataStore.flushPendingDeletes()
                            val result = SupabaseClient.pushDatabaseSnapshot(
                                snapshot = PrimaryDataStore.currentSnapshot()
                            ) { msg ->
                                progressLabel = msg
                            }
                            isWorking = false
                            progressLabel = ""
                            result.onSuccess { summary ->
                                onSnackbarMessage(
                                    biText(
                                        lang,
                                        "Synced ${summary.totalRecords} records to Supabase (${summary.partiesSynced} Parties, ${summary.productsSynced} Items, ${summary.ordersSynced} Orders)",
                                        "${summary.totalRecords} रिकॉर्ड Supabase में सिंक हो गए (${summary.partiesSynced} पार्टियाँ, ${summary.productsSynced} आइटम, ${summary.ordersSynced} ऑर्डर)"
                                    )
                                )
                            }.onFailure { err ->
                                onSnackbarMessage(err.message ?: biText(lang, "Supabase push failed", "Supabase पुश विफल रहा"))
                            }
                        }
                    },
                    modifier = Modifier.testTag("supabase_push_all_button")
                ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(bi("Push All to Supabase", "Supabase में भेजें"))
                }

                OutlinedButton(
                    enabled = !isWorking && isConfigured,
                    onClick = {
                        isWorking = true
                        progressLabel = biText(lang, "Downloading from Supabase...", "Supabase से डेटा लोड हो रहा है...")
                        scope.launch {
                            val result = SupabaseClient.pullFullBackup { msg ->
                                progressLabel = msg
                            }
                            isWorking = false
                            progressLabel = ""
                            result.onSuccess { payload ->
                                onPulledBackup(payload)
                            }.onFailure { err ->
                                onSnackbarMessage(err.message ?: biText(lang, "Could not load from Supabase", "Supabase से डेटा लोड नहीं हो सका"))
                            }
                        }
                    },
                    modifier = Modifier.testTag("supabase_pull_backup_button")
                ) {
                    Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(bi("Pull from Supabase", "Supabase से लाएं"))
                }

                OutlinedButton(
                    enabled = !isWorking,
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("BD Enterprises Supabase SQL", SupabaseClient.SCHEMA_SQL))
                        onSnackbarMessage(
                            biText(
                                lang,
                                "SQL schema (with Realtime!) copied. Paste & Run in Supabase SQL Editor.",
                                "SQL स्कीमा (Realtime सहित) कॉपी हो गया! Supabase SQL Editor में पेस्ट करके चलाएं।"
                            )
                        )
                    },
                    modifier = Modifier.testTag("supabase_copy_sql_button")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(bi("Copy SQL Schema", "SQL स्कीमा कॉपी करें"))
                }
            }
        }
    }
}
