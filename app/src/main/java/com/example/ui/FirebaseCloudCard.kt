package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Sync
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LocalAppLanguage
import com.example.data.PrimaryDataStore
import com.example.data.bi
import com.example.data.biText
import com.example.ui.theme.LocalBdEntColors
import kotlinx.coroutines.launch

@Composable
fun FirebaseCloudCard(
    onSnackbarMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val semantic = LocalBdEntColors.current
    val scope = rememberCoroutineScope()

    val firebaseLive by PrimaryDataStore.firebaseLive.collectAsStateWithLifecycle()
    val firebaseQuotaExceeded by PrimaryDataStore.firebaseQuotaExceeded.collectAsStateWithLifecycle()
    val lastFirebaseError by PrimaryDataStore.lastFirebaseError.collectAsStateWithLifecycle()
    val hasPendingWrites by PrimaryDataStore.hasPendingLocalWrites.collectAsStateWithLifecycle()

    var isWorking by remember { mutableStateOf(false) }

    val firebaseAccent = Color(0xFFF59E0B)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (firebaseLive) semantic.success.copy(alpha = 0.42f) else firebaseAccent.copy(alpha = 0.42f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("firebase_cloud_card")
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
                            if (firebaseLive) semantic.success.copy(alpha = 0.14f)
                            else firebaseAccent.copy(alpha = 0.16f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (firebaseLive) Icons.Filled.CloudDone else Icons.Filled.CloudSync,
                        contentDescription = null,
                        tint = if (firebaseLive) semantic.success else firebaseAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bi("Firebase Real-Time Cloud", "Firebase रियल-टाइम क्लाउड"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when {
                            firebaseLive && hasPendingWrites -> bi(
                                "Syncing pending changes to Firebase Firestore...",
                                "बचे हुए बदलाव Firebase Firestore में सिंक हो रहे हैं..."
                            )
                            firebaseLive -> bi(
                                "Primary live cloud sync active across all team devices",
                                "सभी टीम डिवाइस पर प्राइमरी लाइव क्लाउड सिंक चालू है"
                            )
                            firebaseQuotaExceeded -> bi(
                                "Daily limit reached • Local cache keeps your work safe",
                                "डेली लिमिट पूरी • लोकल कैश में आपका डेटा सुरक्षित है"
                            )
                            else -> bi(
                                "Connecting to Firebase Firestore • Saved safely on device",
                                "Firebase Firestore से जुड़ रहा है • डेटा डिवाइस पर सुरक्षित है"
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val topPillText = when {
                    firebaseLive && hasPendingWrites -> bi("SYNCING", "सिंक...")
                    firebaseLive -> bi("LIVE", "लाइव")
                    firebaseQuotaExceeded -> bi("LIMIT", "लिमिट")
                    else -> bi("CACHE", "कैश")
                }
                StatusPill(
                    text = topPillText,
                    containerColor = if (firebaseLive) semantic.successContainer else semantic.warningContainer,
                    contentColor = if (firebaseLive) semantic.success else semantic.warning
                )
            }

            if (!lastFirebaseError.isNullOrBlank()) {
                Text(
                    text = "Firebase: $lastFirebaseError",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.danger
                )
            }

            Button(
                enabled = !isWorking,
                onClick = {
                    scope.launch {
                        isWorking = true
                        val syncRes = PrimaryDataStore.syncBothClouds(forceFullPull = true)
                        isWorking = false
                        syncRes
                            .onSuccess {
                                onSnackbarMessage(
                                    biText(
                                        lang,
                                        "Firebase cloud sync complete!",
                                        "Firebase क्लाउड सिंक पूरा हो गया!"
                                    )
                                )
                            }
                            .onFailure { err ->
                                onSnackbarMessage(
                                    err.message ?: biText(
                                        lang,
                                        "Sync paused — saved locally and will retry automatically.",
                                        "सिंक रुका हुआ है — डेटा लोकल सेव है, अपने आप फिर सिंक होगा।"
                                    )
                                )
                            }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (firebaseLive) semantic.success else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("firebase_sync_now_button")
            ) {
                if (isWorking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                } else {
                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    if (isWorking) bi("Syncing Firebase...", "Firebase सिंक हो रहा है...")
                    else bi("Sync Cloud Now", "अभी क्लाउड सिंक करें")
                )
            }
        }
    }
}
