package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppNotificationItem
import com.example.data.BdEntFormatter
import com.example.data.NotificationCategory
import com.example.data.bi
import com.example.ui.theme.LocalBdEntColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsCenterSheet(
    notifications: List<AppNotificationItem>,
    alertsEnabled: Boolean,
    systemPermissionGranted: Boolean,
    lastBackgroundSyncMillis: Long = 0L,
    onToggleAlerts: (Boolean) -> Unit,
    onRequestSystemPermission: () -> Unit,
    onCheckBackgroundNow: () -> Unit,
    onMarkAllRead: () -> Unit,
    onClearAll: () -> Unit,
    onNotificationClick: (AppNotificationItem) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = LocalBdEntColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (alertsEnabled) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = bi("Live & Closed-App Alerts", "लाइव और बंद ऐप नोटिफिकेशन"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = bi(
                                "Orders, Sale Estimates, PI, Chat & Updates",
                                "ऑर्डर, सेल एस्टीमेट, PI, चैट और अपडेट्स"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = alertsEnabled,
                    onCheckedChange = onToggleAlerts,
                    modifier = Modifier.testTag("notifications_master_switch")
                )
            }

            // Closed-App Background Sync Status Banner
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (alertsEnabled) semantic.successContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (alertsEnabled) semantic.success.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudSync,
                        contentDescription = null,
                        tint = if (alertsEnabled) semantic.success else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (alertsEnabled) {
                                bi("Closed-App Notifications ON", "बंद ऐप में भी नोटिफिकेशन चालू")
                            } else {
                                bi("Background Notifications Paused", "बैकग्राउंड नोटिफिकेशन बंद हैं")
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (alertsEnabled) semantic.success else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (lastBackgroundSyncMillis > 0L) {
                                bi(
                                    "Checks automatically even when app is closed • Last check: ${BdEntFormatter.formatDateTime(lastBackgroundSyncMillis)}",
                                    "ऐप बंद होने पर भी ऑटो-चेक • आखिरी जाँच: ${BdEntFormatter.formatDateTime(lastBackgroundSyncMillis)}"
                                )
                            } else {
                                bi(
                                    "Checks automatically in background even when app is closed.",
                                    "ऐप बंद होने पर भी बैकग्राउंड में अपने आप अपडेट चेक करता है।"
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (alertsEnabled) {
                        FilledTonalButton(
                            onClick = onCheckBackgroundNow,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("notifications_check_bg_now_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(bi("Check", "चेक"), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // System Permission Prompt Banner if Android POST_NOTIFICATIONS is not granted
            if (!systemPermissionGranted) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.warningContainer,
                    border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bi("Enable Phone Notifications", "फ़ोन नोटिफिकेशन चालू करें"),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = semantic.warning
                            )
                            Text(
                                text = bi(
                                    "Allow alerts so new orders, estimates, and chat messages ring even when the app is closed.",
                                    "ऐप बंद होने पर भी नए ऑर्डर, एस्टीमेट और चैट मैसेज की तुरंत अलर्ट पाने के लिए अनुमति दें।"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        FilledTonalButton(
                            onClick = onRequestSystemPermission,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("enable_system_notifications_button")
                        ) {
                            Text(bi("Allow", "अनुमति दें"))
                        }
                    }
                }
            }

            // Action bar
            if (notifications.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bi("${notifications.size} recent update${if (notifications.size == 1) "" else "s"}", "${notifications.size} हाल के अपडेट"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = onMarkAllRead,
                            modifier = Modifier.testTag("notifications_mark_all_read_button")
                        ) {
                            Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(bi("Mark Read", "पढ़ा हुआ"))
                        }
                        TextButton(
                            onClick = onClearAll,
                            modifier = Modifier.testTag("notifications_clear_all_button")
                        ) {
                            Text(bi("Clear", "साफ़ करें"), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (notifications.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Notifications,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = bi("You're all caught up!", "सभी अपडेट देखे जा चुके हैं!"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = bi(
                            "New orders, sale estimates, PIs, team chat messages, and catalog updates will notify you automatically—even when the app is closed.",
                            "नए ऑर्डर, सेल एस्टीमेट, PI, टीम चैट मैसेज और आइटम अपडेट्स की सूचना ऐप बंद होने पर भी अपने आप मिलेगी।"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(notifications, key = { it.id }) { item ->
                        val icon = when (item.category) {
                            NotificationCategory.ORDER -> Icons.Filled.ReceiptLong
                            NotificationCategory.ESTIMATE -> Icons.Filled.RequestQuote
                            NotificationCategory.PI -> Icons.Filled.ShoppingBag
                            NotificationCategory.CHAT -> Icons.Filled.Forum
                            NotificationCategory.UPDATE -> Icons.Filled.Update
                        }
                        val tint = when (item.category) {
                            NotificationCategory.ORDER -> MaterialTheme.colorScheme.primary
                            NotificationCategory.ESTIMATE -> MaterialTheme.colorScheme.tertiary
                            NotificationCategory.PI -> MaterialTheme.colorScheme.secondary
                            NotificationCategory.CHAT -> semantic.success
                            NotificationCategory.UPDATE -> MaterialTheme.colorScheme.primary
                        }
                        val container = if (item.isRead) {
                            MaterialTheme.colorScheme.surface
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = container,
                            border = BorderStroke(
                                width = if (item.isRead) 1.dp else 1.25.dp,
                                color = if (item.isRead) MaterialTheme.colorScheme.outlineVariant else tint.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNotificationClick(item) }
                                .testTag("notification_item_${item.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = tint.copy(alpha = 0.14f),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = tint,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (item.isRead) FontWeight.Medium else FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = BdEntFormatter.formatDateTime(item.timestampMillis),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = item.body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
