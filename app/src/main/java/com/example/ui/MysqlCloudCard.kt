package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.BackupPayload
import com.example.data.LocalAppLanguage
import com.example.data.MysqlClient
import com.example.data.MysqlConfig
import com.example.data.MysqlConnectionState
import com.example.data.MysqlHealthResult
import com.example.data.PrimaryDataStore
import com.example.data.bi
import com.example.data.biText
import com.example.ui.theme.LocalBdEntColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MysqlCloudCard(
    onPulledBackup: (BackupPayload) -> Unit,
    onSnackbarMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val semantic = LocalBdEntColors.current
    val scope = rememberCoroutineScope()

    val isConfigured = remember { MysqlConfig.isConfigured }
    val displayHost = remember { MysqlConfig.displayHost() }
    val mysqlLive by PrimaryDataStore.mysqlLive.collectAsStateWithLifecycle()

    var isWorking by remember { mutableStateOf(false) }
    var progressLabel by remember { mutableStateOf("") }
    var healthResult by remember { mutableStateOf<MysqlHealthResult?>(null) }

    val mysqlAccent = Color(0xFF00758F)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, mysqlAccent.copy(alpha = 0.42f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("mysql_cloud_card")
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
                        .background(mysqlAccent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Dns,
                        contentDescription = null,
                        tint = mysqlAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bi("MySQL Database Sync", "MySQL डेटाबेस सिंक"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isConfigured) {
                            bi(
                                "Connected host: $displayHost • Live sync + permanent delete active",
                                "होस्ट: $displayHost • लाइव सिंक और परमानेंट डिलीट चालू"
                            )
                        } else {
                            bi(
                                "Connect your own MySQL server (phpMyAdmin / cPanel / Railway / VPS)",
                                "अपना MySQL सर्वर जोड़ें (phpMyAdmin / cPanel / Railway / VPS)"
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val pillText = when {
                    mysqlLive -> bi("MYSQL LIVE", "MYSQL लाइव")
                    isConfigured -> bi("READY", "तैयार")
                    else -> bi("ADD SECRETS", "SECRETS जोड़ें")
                }
                StatusPill(
                    text = pillText,
                    containerColor = if (mysqlLive) semantic.successContainer else semantic.warningContainer,
                    contentColor = if (mysqlLive) semantic.success else semantic.warning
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
                        color = mysqlAccent
                    )
                    Text(
                        text = progressLabel,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            healthResult?.let { result ->
                Text(
                    text = result.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = when (result.state) {
                        MysqlConnectionState.CONNECTED_READY -> semantic.success
                        MysqlConnectionState.AUTH_ERROR, MysqlConnectionState.NETWORK_ERROR -> semantic.danger
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            if (!isConfigured) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = bi(
                            "MySQL Setup (3 Easy Steps):\n1. Copy MySQL SQL below and run it in phpMyAdmin / MySQL (or import mysql/schema.sql).\n2. Upload mysql/api.php (for cPanel/Hostinger) OR deploy mysql/server.js (for Railway/Render/VPS) with your DB credentials & a secret MYSQL_API_KEY.\n3. Open AI Studio -> Secrets panel and add MYSQL_API_URL (https://...) and MYSQL_API_KEY.",
                            "MySQL सेटअप (3 आसान स्टेप्स):\n1. नीचे से MySQL SQL कॉपी करके phpMyAdmin / MySQL में चलाएं (या mysql/schema.sql इम्पोर्ट करें)।\n2. अपने सर्वर पर mysql/api.php (cPanel/Hostinger) या mysql/server.js (Railway/Render/VPS) होस्ट करें और DB डिटेल्स + MYSQL_API_KEY सेट करें।\n3. AI Studio -> Secrets पैनल में MYSQL_API_URL (https://...) और MYSQL_API_KEY जोड़ें।"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    enabled = !isWorking && isConfigured,
                    colors = ButtonDefaults.buttonColors(containerColor = mysqlAccent),
                    onClick = {
                        isWorking = true
                        progressLabel = biText(
                            lang,
                            "Syncing with MySQL...",
                            "MySQL के साथ सिंक हो रहा है..."
                        )
                        scope.launch {
                            val res = PrimaryDataStore.syncWithMysql(forceFullPull = true)
                            isWorking = false
                            progressLabel = ""
                            res.onSuccess {
                                onSnackbarMessage(
                                    biText(
                                        lang,
                                        "MySQL sync complete! All data is up to date.",
                                        "MySQL सिंक पूरा हुआ! सारा डेटा अपडेट है।"
                                    )
                                )
                            }.onFailure { err ->
                                onSnackbarMessage(
                                    err.message ?: biText(lang, "MySQL sync failed", "MySQL सिंक विफल रहा")
                                )
                            }
                        }
                    },
                    modifier = Modifier.testTag("mysql_sync_now_button")
                ) {
                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(bi("Sync MySQL", "MySQL सिंक करें"))
                }

                FilledTonalButton(
                    enabled = !isWorking && isConfigured,
                    onClick = {
                        isWorking = true
                        progressLabel = biText(lang, "Testing MySQL connection...", "MySQL कनेक्शन जांच हो रही है...")
                        scope.launch {
                            val res = MysqlClient.testConnection()
                            healthResult = res
                            isWorking = false
                            progressLabel = ""
                            onSnackbarMessage(res.message)
                        }
                    },
                    modifier = Modifier.testTag("mysql_test_connection_button")
                ) {
                    Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(bi("Test MySQL", "MySQL जांचें"))
                }

                OutlinedButton(
                    enabled = !isWorking && isConfigured,
                    onClick = {
                        isWorking = true
                        progressLabel = biText(lang, "Pushing all data to MySQL...", "सारा डेटा MySQL में भेजा जा रहा है...")
                        scope.launch {
                            PrimaryDataStore.flushPendingDeletes()
                            val result = MysqlClient.pushDatabaseSnapshot(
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
                                        "Synced ${summary.totalRecords} records to MySQL (${summary.partiesSynced} Parties, ${summary.productsSynced} Items, ${summary.ordersSynced} Orders)",
                                        "${summary.totalRecords} रिकॉर्ड MySQL में सिंक हो गए (${summary.partiesSynced} पार्टियाँ, ${summary.productsSynced} आइटम, ${summary.ordersSynced} ऑर्डर)"
                                    )
                                )
                            }.onFailure { err ->
                                onSnackbarMessage(
                                    err.message ?: biText(lang, "MySQL push failed", "MySQL में डेटा भेजना विफल रहा")
                                )
                            }
                        }
                    },
                    modifier = Modifier.testTag("mysql_push_all_button")
                ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(bi("Push All to MySQL", "MySQL में भेजें"))
                }

                OutlinedButton(
                    enabled = !isWorking && isConfigured,
                    onClick = {
                        isWorking = true
                        progressLabel = biText(lang, "Downloading from MySQL...", "MySQL से डेटा लोड हो रहा है...")
                        scope.launch {
                            val result = MysqlClient.pullFullBackup { msg ->
                                progressLabel = msg
                            }
                            isWorking = false
                            progressLabel = ""
                            result.onSuccess { payload ->
                                onPulledBackup(payload)
                            }.onFailure { err ->
                                onSnackbarMessage(
                                    err.message ?: biText(lang, "Could not load from MySQL", "MySQL से डेटा लोड नहीं हो सका")
                                )
                            }
                        }
                    },
                    modifier = Modifier.testTag("mysql_pull_backup_button")
                ) {
                    Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(bi("Pull from MySQL", "MySQL से लाएं"))
                }

                OutlinedButton(
                    enabled = !isWorking,
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("BD Enterprises MySQL Schema", MysqlClient.MYSQL_SCHEMA_SQL))
                        onSnackbarMessage(
                            biText(
                                lang,
                                "MySQL SQL schema copied! Paste & Run in phpMyAdmin -> SQL tab.",
                                "MySQL SQL स्कीमा कॉपी हो गया! phpMyAdmin -> SQL टैब में पेस्ट करके चलाएं।"
                            )
                        )
                    },
                    modifier = Modifier.testTag("mysql_copy_sql_button")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(bi("Copy MySQL SQL", "MySQL SQL कॉपी करें"))
                }
            }
        }
    }
}
