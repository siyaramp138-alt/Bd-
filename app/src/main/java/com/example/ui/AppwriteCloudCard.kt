package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.AppwriteSyncBridge
import com.example.data.LocalAppLanguage
import com.example.data.PrimaryDataStore
import com.example.data.bi
import com.example.data.biText
import com.example.ui.theme.LocalBdEntColors
import kotlinx.coroutines.launch

@Composable
fun AppwriteCloudCard(
    onSnackbarMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val semantic = LocalBdEntColors.current
    val scope = rememberCoroutineScope()

    val appwriteLive by PrimaryDataStore.appwriteLive.collectAsStateWithLifecycle()
    val lastAppwriteError by PrimaryDataStore.lastAppwriteError.collectAsStateWithLifecycle()

    var isPinging by remember { mutableStateOf(false) }
    var lastPingResult by remember { mutableStateOf<String?>(null) }
    var lastPingOk by remember { mutableStateOf<Boolean?>(null) }

    val appwriteAccent = Color(0xFFFD366E)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (appwriteLive || lastPingOk == true) semantic.success.copy(alpha = 0.42f)
            else appwriteAccent.copy(alpha = 0.38f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("appwrite_cloud_card")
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
                            if (appwriteLive || lastPingOk == true) semantic.success.copy(alpha = 0.14f)
                            else appwriteAccent.copy(alpha = 0.14f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (appwriteLive || lastPingOk == true) Icons.Filled.CloudDone else Icons.Filled.CloudQueue,
                        contentDescription = bi("Appwrite Cloud status", "Appwrite क्लाउड स्थिति"),
                        tint = if (appwriteLive || lastPingOk == true) semantic.success else appwriteAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bi(
                            "Appwrite Cloud (${AppwriteSyncBridge.APPWRITE_PROJECT_NAME})",
                            "Appwrite क्लाउड (${AppwriteSyncBridge.APPWRITE_PROJECT_NAME})"
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${AppwriteSyncBridge.APPWRITE_ENDPOINT} • ${AppwriteSyncBridge.APPWRITE_PROJECT_ID}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    text = if (appwriteLive || lastPingOk == true) bi("LIVE", "लाइव") else bi("CHECK", "जांचें"),
                    containerColor = if (appwriteLive || lastPingOk == true) semantic.successContainer else semantic.warningContainer,
                    contentColor = if (appwriteLive || lastPingOk == true) semantic.success else semantic.warning
                )
            }

            if (lastPingResult != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (lastPingOk == true) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = semantic.success,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = lastPingResult.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (lastPingOk == true) semantic.success else semantic.danger
                    )
                }
            } else if (!lastAppwriteError.isNullOrBlank()) {
                Text(
                    text = "Appwrite: $lastAppwriteError",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.danger
                )
            }

            Button(
                enabled = !isPinging,
                onClick = {
                    scope.launch {
                        isPinging = true
                        val pingRes = AppwriteSyncBridge.ping(context)
                        isPinging = false
                        pingRes
                            .onSuccess { msg ->
                                lastPingOk = true
                                lastPingResult = biText(
                                    lang,
                                    "Ping OK: $msg",
                                    "पिंग सफल: $msg"
                                )
                                onSnackbarMessage(
                                    biText(
                                        lang,
                                        "Appwrite ping successful!",
                                        "Appwrite पिंग सफल रहा!"
                                    )
                                )
                            }
                            .onFailure { err ->
                                lastPingOk = false
                                val errMsg = err.message ?: "Connection failed"
                                lastPingResult = biText(
                                    lang,
                                    "Ping failed: $errMsg",
                                    "पिंग विफल: $errMsg"
                                )
                                onSnackbarMessage(errMsg)
                            }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = appwriteAccent,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("appwrite_ping_button")
            ) {
                if (isPinging) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(bi("Pinging Appwrite...", "Appwrite पिंग हो रहा है..."))
                } else {
                    Icon(
                        imageVector = Icons.Filled.NetworkPing,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(bi("Send Ping (Test Connection)", "पिंग भेजें (कनेक्शन जांचें)"))
                }
            }
        }
    }
}
