package com.example.ui

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLanguage
import com.example.data.AppNotificationItem
import com.example.data.BdEntFormatter
import com.example.data.BdEntNotificationHelper
import com.example.data.LocalAppLanguage
import com.example.data.NotificationCategory
import com.example.data.Order
import com.example.data.OrderStatus
import com.example.data.bi
import com.example.data.biText
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalBdEntColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private const val DASH_FEED_PREFS = "bd_ent_dash_notif_feed_prefs"
private const val KEY_SYNTH_READ_IDS = "synth_read_ids_"

private enum class DashboardNotifTab {
    ALL,
    UNREAD
}

private enum class FeedBadgeStyle {
    GREEN_CHECK,
    AMBER_ALERT,
    BLUE_PROGRESS
}

private data class DashboardFeedEntry(
    val id: String,
    val actorName: String,
    val actionPrefix: String,
    val highlightSuffix: String,
    val timestampMillis: Long,
    val isRead: Boolean,
    val category: NotificationCategory,
    val badgeStyle: FeedBadgeStyle,
    val sourceNotification: AppNotificationItem? = null,
    val sourceOrder: Order? = null
)

@Composable
fun DashboardNotificationPanel(
    userKey: String,
    notifications: List<AppNotificationItem>,
    recentOrders: List<Order>,
    nowMillis: Long,
    onMarkAllRead: () -> Unit,
    onNotificationClick: (AppNotificationItem) -> Unit,
    onOrderClick: (Order) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val semantic = LocalBdEntColors.current
    val theme = LocalAppThemePreset.current
    val lang = LocalAppLanguage.current
    val isDark = semantic.isDark

    val primaryInk = if (isDark) theme.darkInk else theme.lightInk
    val secondaryInk = if (isDark) theme.darkSubInk else theme.lightSubInk
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color(0xFFCFDCEF)
    val accentBlue = Color(0xFF1D4ED8)
    val activeTabInk = if (isDark) Color(0xFFE2E8F0) else Color(0xFF0F294A)

    var selectedTab by remember { mutableStateOf(DashboardNotifTab.ALL) }
    var selectedCategory by remember { mutableStateOf<NotificationCategory?>(null) }
    var showFilterMenu by remember { mutableStateOf(false) }
    var showAllItems by remember { mutableStateOf(false) }

    // Persist read state for recent live order activity entries that don't yet have a stored notification record
    val prefsKey = remember(userKey) { KEY_SYNTH_READ_IDS + userKey.trim().lowercase(Locale.ROOT) }
    var synthReadIds by remember(prefsKey) {
        val prefs = context.getSharedPreferences(DASH_FEED_PREFS, Context.MODE_PRIVATE)
        val stored = prefs.getStringSet(prefsKey, emptySet())?.toSet().orEmpty()
        mutableStateOf(stored)
    }
    var readVersion by remember { mutableIntStateOf(0) }

    fun markSynthIdsRead(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val merged = (synthReadIds + ids).toList().takeLast(120).toSet()
        synthReadIds = merged
        readVersion++
        context.getSharedPreferences(DASH_FEED_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(prefsKey, merged)
            .apply()
    }

    // Merge real persisted notifications + recent live firm orders so the Dashboard feed is always real & live
    val feedEntries = remember(notifications, recentOrders, synthReadIds, readVersion, lang, nowMillis) {
        val existingOrderIds = notifications.mapNotNull { it.targetOrderId?.takeIf { id -> id.isNotBlank() } }.toSet()

        val fromNotifications = notifications.map { item ->
            val badge = when (item.category) {
                NotificationCategory.CHAT -> FeedBadgeStyle.BLUE_PROGRESS
                NotificationCategory.ESTIMATE -> FeedBadgeStyle.AMBER_ALERT
                NotificationCategory.PI -> FeedBadgeStyle.BLUE_PROGRESS
                NotificationCategory.UPDATE -> FeedBadgeStyle.GREEN_CHECK
                NotificationCategory.ORDER -> {
                    val lower = (item.title + " " + item.body).lowercase(Locale.ROOT)
                    when {
                        lower.contains("deliver") || lower.contains("complet") -> FeedBadgeStyle.GREEN_CHECK
                        lower.contains("dispatch") -> FeedBadgeStyle.BLUE_PROGRESS
                        lower.contains("pending") || lower.contains("not stock") -> FeedBadgeStyle.AMBER_ALERT
                        else -> FeedBadgeStyle.GREEN_CHECK
                    }
                }
            }
            val (prefix, suffix) = splitHighlightStatus(item.body)
            DashboardFeedEntry(
                id = "notif_${item.id}",
                actorName = item.title.ifBlank { biText(lang, "Workspace Alert", "वर्कस्पेस अलर्ट") },
                actionPrefix = prefix,
                highlightSuffix = suffix,
                timestampMillis = item.timestampMillis,
                isRead = item.isRead,
                category = item.category,
                badgeStyle = badge,
                sourceNotification = item
            )
        }

        val sortedRecentOrders = recentOrders
            .filter { it.id.isNotBlank() && it.id !in existingOrderIds }
            .sortedByDescending { ord ->
                maxOf(
                    ord.updatedAt?.toDate()?.time ?: 0L,
                    ord.placedDateTimeMillis()
                )
            }
            .take(12)

        val recentCutoffMs = nowMillis - 12L * 60L * 60L * 1000L
        val fromOrders = sortedRecentOrders.mapIndexed { idx, order ->
            val eventTs = maxOf(
                order.updatedAt?.toDate()?.time ?: 0L,
                order.placedDateTimeMillis()
            ).takeIf { it > 0L } ?: nowMillis
            val status = order.resolvedStatus()
            val synthId = "ord_${order.id}_${status.name}_$eventTs"
            val actor = order.createdByName.trim()
                .ifBlank { order.partyName.trim() }
                .ifBlank { order.orderNumber.ifBlank { biText(lang, "Order Update", "ऑर्डर अपडेट") } }
            val partyLabel = order.partyName.trim().ifBlank { order.orderNumber }
            val docTag = when {
                order.isEstimate() -> biText(lang, "Estimate", "एस्टीमेट")
                order.isPurchaseOrder() -> "PI"
                else -> biText(lang, "Order", "ऑर्डर")
            }
            val orderNo = order.orderNumber.trim().takeIf { it.isNotBlank() }?.let { " #$it" }.orEmpty()
            val amountPart = if (order.grandTotal > 0.0) " (${BdEntFormatter.formatInr(order.grandTotal)})" else ""

            val (actionText, statusHighlight, badge) = when {
                order.isEstimate() -> Triple(
                    biText(lang, "created $docTag$orderNo for \"$partyLabel\"$amountPart • ", "$partyLabel के लिए $docTag$orderNo बनाया$amountPart • "),
                    biText(lang, "Estimate.", "एस्टीमेट।"),
                    FeedBadgeStyle.AMBER_ALERT
                )
                order.isPurchaseOrder() -> Triple(
                    biText(lang, "created $docTag$orderNo for \"$partyLabel\"$amountPart • ", "$partyLabel के लिए $docTag$orderNo बनाया$amountPart • "),
                    biText(lang, "Proforma.", "प्रोफॉर्मा।"),
                    FeedBadgeStyle.BLUE_PROGRESS
                )
                status == OrderStatus.DELIVERED -> Triple(
                    biText(lang, "completed $docTag$orderNo for \"$partyLabel\"$amountPart — ", "$partyLabel का $docTag$orderNo पूरा हुआ$amountPart — "),
                    biText(lang, "Delivered.", "डिलीवर हुआ।"),
                    FeedBadgeStyle.GREEN_CHECK
                )
                status == OrderStatus.DISPATCHED -> Triple(
                    biText(lang, "moved $docTag$orderNo for \"$partyLabel\" to ", "$partyLabel का $docTag$orderNo अब "),
                    biText(lang, "Dispatched.", "डिस्पैच है।"),
                    FeedBadgeStyle.BLUE_PROGRESS
                )
                status == OrderStatus.NOT_STOCK -> Triple(
                    biText(lang, "marked $docTag$orderNo ($partyLabel) as ", "$partyLabel का $docTag$orderNo चिह्नित — "),
                    biText(lang, "Not Stock.", "नॉट स्टॉक।"),
                    FeedBadgeStyle.AMBER_ALERT
                )
                status == OrderStatus.CANCELLED -> Triple(
                    biText(lang, "cancelled $docTag$orderNo for \"$partyLabel\" — ", "$partyLabel का $docTag$orderNo — "),
                    biText(lang, "Cancelled.", "कैंसल हुआ।"),
                    FeedBadgeStyle.AMBER_ALERT
                )
                else -> Triple(
                    biText(lang, "placed $docTag$orderNo for \"$partyLabel\"$amountPart — ", "$partyLabel के लिए नया $docTag$orderNo$amountPart — "),
                    biText(lang, "Pending.", "पेंडिंग।"),
                    FeedBadgeStyle.AMBER_ALERT
                )
            }

            val cat = when {
                order.isEstimate() -> NotificationCategory.ESTIMATE
                order.isPurchaseOrder() -> NotificationCategory.PI
                else -> NotificationCategory.ORDER
            }
            val defaultUnread = idx < 2 && eventTs >= recentCutoffMs
            val isRead = (synthId in synthReadIds) || !defaultUnread

            DashboardFeedEntry(
                id = synthId,
                actorName = actor,
                actionPrefix = actionText,
                highlightSuffix = statusHighlight,
                timestampMillis = eventTs,
                isRead = isRead,
                category = cat,
                badgeStyle = badge,
                sourceOrder = order
            )
        }

        (fromNotifications + fromOrders)
            .sortedByDescending { it.timestampMillis }
            .take(25)
    }

    val unreadEntriesCount = remember(feedEntries) { feedEntries.count { !it.isRead } }

    val filteredEntries = remember(feedEntries, selectedTab, selectedCategory) {
        feedEntries.filter { entry ->
            val tabOk = when (selectedTab) {
                DashboardNotifTab.ALL -> true
                DashboardNotifTab.UNREAD -> !entry.isRead
            }
            val catOk = selectedCategory == null || entry.category == selectedCategory
            tabOk && catOk
        }
    }

    val visibleEntries = if (showAllItems) filteredEntries else filteredEntries.take(6)

    IosGlassCard(
        shape = RoundedCornerShape(22.dp),
        strong = true,
        elevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_notifications_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isDark) Color.Transparent else Color.White.copy(alpha = 0.88f))
        ) {
            // 1. Header Row: "Notifications" (left) + "Mark all as read" (right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bi("Notifications", "नोटिफिकेशन"),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = primaryInk,
                    maxLines = 1
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = unreadEntriesCount > 0 || notifications.any { !it.isRead }) {
                            onMarkAllRead()
                            markSynthIdsRead(feedEntries.filter { it.sourceOrder != null }.map { it.id })
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("dashboard_notif_mark_all_read")
                ) {
                    Text(
                        text = bi("Mark all as read", "सब पढ़ा हुआ करें"),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (unreadEntriesCount > 0) accentBlue else secondaryInk.copy(alpha = 0.6f)
                    )
                }
            }

            // 2. Tabs + Filter Funnel Row (All Notifications | Unread (N) | Filter Icon)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    NotificationTabItem(
                        label = bi("All Notifications", "सभी नोटिफिकेशन"),
                        selected = selectedTab == DashboardNotifTab.ALL,
                        activeColor = activeTabInk,
                        inactiveColor = secondaryInk,
                        underlineColor = if (isDark) accentBlue else Color(0xFF1E3A5F),
                        onClick = { selectedTab = DashboardNotifTab.ALL },
                        modifier = Modifier.testTag("dashboard_notif_tab_all")
                    )
                    NotificationTabItem(
                        label = bi("Unread ($unreadEntriesCount)", "अपठित ($unreadEntriesCount)"),
                        selected = selectedTab == DashboardNotifTab.UNREAD,
                        activeColor = activeTabInk,
                        inactiveColor = secondaryInk,
                        underlineColor = if (isDark) accentBlue else Color(0xFF1E3A5F),
                        onClick = { selectedTab = DashboardNotifTab.UNREAD },
                        modifier = Modifier.testTag("dashboard_notif_tab_unread")
                    )
                }

                Box {
                    IconButton(
                        onClick = { showFilterMenu = true },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("dashboard_notif_filter_button")
                    ) {
                        Icon(
                            imageVector = if (selectedCategory != null) Icons.Filled.FilterAlt else Icons.Outlined.FilterAlt,
                            contentDescription = bi("Filter Notifications", "फ़िल्टर करें"),
                            tint = if (selectedCategory != null) accentBlue else secondaryInk,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showFilterMenu,
                        onDismissRequest = { showFilterMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = bi("All Categories", "सभी श्रेणियाँ"),
                                    fontWeight = if (selectedCategory == null) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedCategory == null) accentBlue else primaryInk
                                )
                            },
                            onClick = {
                                selectedCategory = null
                                showFilterMenu = false
                            }
                        )
                        NotificationCategory.entries.forEach { cat ->
                            val label = when (cat) {
                                NotificationCategory.ORDER -> bi("Orders", "ऑर्डर")
                                NotificationCategory.ESTIMATE -> bi("Sale Estimates", "सेल एस्टीमेट")
                                NotificationCategory.PI -> bi("Proforma (PI)", "प्रोफॉर्मा (PI)")
                                NotificationCategory.CHAT -> bi("Team & Order Chat", "टीम और ऑर्डर चैट")
                                NotificationCategory.UPDATE -> bi("Updates & Catalog", "अपडेट्स और आइटम")
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = label,
                                        fontWeight = if (selectedCategory == cat) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selectedCategory == cat) accentBlue else primaryInk
                                    )
                                },
                                onClick = {
                                    selectedCategory = cat
                                    showFilterMenu = false
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(bi("Alert Settings", "अलर्ट सेटिंग्स")) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = null,
                                    tint = secondaryInk,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                showFilterMenu = false
                                onOpenNotificationSettings()
                            }
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.85.dp, color = dividerColor)

            // 3. Feed Rows or Clean Empty State
            if (visibleEntries.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsNone,
                        contentDescription = null,
                        tint = secondaryInk.copy(alpha = 0.55f),
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = if (selectedTab == DashboardNotifTab.UNREAD) {
                            bi("All caught up!", "सभी नोटिफिकेशन पढ़ लिए गए हैं!")
                        } else {
                            bi("No notifications yet", "अभी कोई नोटिफिकेशन नहीं है")
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryInk
                    )
                    Text(
                        text = bi(
                            "New orders, dispatch updates, estimates & team chat will appear here live.",
                            "नए ऑर्डर, डिस्पैच अपडेट, एस्टीमेट और टीम चैट यहाँ लाइव दिखेंगे।"
                        ),
                        fontSize = 11.5.sp,
                        color = secondaryInk
                    )
                }
            } else {
                visibleEntries.forEachIndexed { index, entry ->
                    DashboardNotificationRow(
                        entry = entry,
                        nowMillis = nowMillis,
                        lang = lang,
                        isDark = isDark,
                        primaryInk = primaryInk,
                        secondaryInk = secondaryInk,
                        accentBlue = accentBlue,
                        onClick = {
                            if (entry.sourceNotification != null) {
                                onNotificationClick(entry.sourceNotification)
                            } else if (entry.sourceOrder != null) {
                                markSynthIdsRead(listOf(entry.id))
                                onOrderClick(entry.sourceOrder)
                            }
                        }
                    )
                    if (index < visibleEntries.lastIndex) {
                        HorizontalDivider(
                            thickness = 0.75.dp,
                            color = dividerColor,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                }

                if (filteredEntries.size > 6) {
                    HorizontalDivider(thickness = 0.75.dp, color = dividerColor)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 42.dp)
                            .clickable { showAllItems = !showAllItems }
                            .padding(vertical = 8.dp)
                            .testTag("dashboard_notif_toggle_more")
                    ) {
                        Text(
                            text = if (showAllItems) {
                                bi("Show less", "कम दिखाएं")
                            } else {
                                bi(
                                    "Show ${filteredEntries.size - 6} more notifications",
                                    "${filteredEntries.size - 6} और नोटिफिकेशन देखें"
                                )
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accentBlue
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationTabItem(
    label: String,
    selected: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    underlineColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val textColor by animateColorAsState(
        targetValue = if (selected) activeColor else inactiveColor,
        animationSpec = tween(180),
        label = "notif_tab_color"
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(top = 6.dp)
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 6.dp)
        )
        Box(
            modifier = Modifier
                .width(if (selected) 78.dp else 0.dp)
                .height(2.2.dp)
                .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                .background(if (selected) underlineColor else Color.Transparent)
        )
    }
}

@Composable
private fun DashboardNotificationRow(
    entry: DashboardFeedEntry,
    nowMillis: Long,
    lang: AppLanguage,
    isDark: Boolean,
    primaryInk: Color,
    secondaryInk: Color,
    accentBlue: Color,
    onClick: () -> Unit
) {
    val rowBg = when {
        !entry.isRead && isDark -> Color(0xFF1A2942).copy(alpha = 0.78f)
        !entry.isRead -> Color(0xFFE6F0FD)
        else -> Color.Transparent
    }
    val avatarColors = remember(entry.actorName) { avatarGradientForName(entry.actorName) }
    val initials = remember(entry.actorName) { initialsForName(entry.actorName) }
    val (badgeBg, badgeIcon) = remember(entry.badgeStyle, entry.category) {
        badgeVisuals(entry.badgeStyle, entry.category)
    }
    val relativeTime = remember(entry.timestampMillis, nowMillis, lang) {
        formatRelativeTime(entry.timestampMillis, nowMillis, lang)
    }
    val bodyAnnotated: AnnotatedString = remember(entry.actionPrefix, entry.highlightSuffix, primaryInk, secondaryInk) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = secondaryInk, fontWeight = FontWeight.Normal)) {
                append(entry.actionPrefix)
            }
            if (entry.highlightSuffix.isNotBlank()) {
                withStyle(SpanStyle(color = primaryInk, fontWeight = FontWeight.SemiBold)) {
                    append(entry.highlightSuffix)
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp)
            .testTag("dashboard_notif_row_${entry.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Circular Avatar + bottom-right status badge (exact style from reference screenshot)
        Box(modifier = Modifier.size(42.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(avatarColors))
                    .border(
                        width = 1.dp,
                        color = if (isDark) Color.White.copy(alpha = 0.16f) else Color.White,
                        shape = CircleShape
                    )
            ) {
                Text(
                    text = initials,
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 0.dp, y = 0.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(badgeBg)
                    .border(1.6.dp, if (isDark) Color(0xFF151E30) else Color.White, CircleShape)
            ) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(9.5.dp)
                )
            }
        }

        // Actor / Title + Action description
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = entry.actorName,
                fontSize = 13.5.sp,
                fontWeight = if (entry.isRead) FontWeight.SemiBold else FontWeight.Bold,
                color = primaryInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = bodyAnnotated,
                fontSize = 11.8.sp,
                lineHeight = 15.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Right column: Unread blue dot (top) + Relative time (bottom)
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!entry.isRead) {
                Box(
                    modifier = Modifier
                        .size(7.5.dp)
                        .clip(CircleShape)
                        .background(accentBlue)
                )
            } else {
                Spacer(Modifier.height(7.5.dp))
            }
            Text(
                text = relativeTime,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                color = secondaryInk,
                maxLines = 1
            )
        }
    }
}

private fun badgeVisuals(style: FeedBadgeStyle, category: NotificationCategory): Pair<Color, ImageVector> =
    when {
        category == NotificationCategory.CHAT -> Color(0xFF2563EB) to Icons.Filled.Forum
        style == FeedBadgeStyle.GREEN_CHECK -> Color(0xFF22C55E) to Icons.Filled.Check
        style == FeedBadgeStyle.BLUE_PROGRESS -> Color(0xFF2563EB) to Icons.Filled.LocalShipping
        category == NotificationCategory.ESTIMATE -> Color(0xFFF59E0B) to Icons.Filled.Schedule
        else -> Color(0xFFF59E0B) to Icons.Filled.PriorityHigh
    }

private fun initialsForName(raw: String): String {
    val cleaned = raw
        .replace(Regex("^(New |Order Chat \\([^)]*\\): |Team Chat: |Message from |Item Updated: |New Item Added: |New Party Added: )", RegexOption.IGNORE_CASE), "")
        .trim()
    val parts = cleaned.split(" ", "-", "_", ":").filter { it.isNotBlank() && it.first().isLetterOrDigit() }
    return when {
        parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
        parts.size == 1 -> parts[0].take(2).uppercase(Locale.ROOT)
        else -> "BD"
    }
}

private fun avatarGradientForName(name: String): List<Color> {
    val palettes = listOf(
        listOf(Color(0xFF2563EB), Color(0xFF0EA5E9)),
        listOf(Color(0xFF10B981), Color(0xFF059669)),
        listOf(Color(0xFFF97316), Color(0xFFEA580C)),
        listOf(Color(0xFF8B5CF6), Color(0xFF6366F1)),
        listOf(Color(0xFFEC4899), Color(0xFFE11D48)),
        listOf(Color(0xFF0D9488), Color(0xFF0284C7)),
        listOf(Color(0xFF334155), Color(0xFF475569))
    )
    val idx = abs(name.hashCode()) % palettes.size
    return palettes[idx]
}

private fun splitHighlightStatus(body: String): Pair<String, String> {
    val keywords = listOf("Delivered", "Dispatched", "Pending", "Not Stock", "In Progress", "Overdue")
    for (kw in keywords) {
        val idx = body.lastIndexOf(kw, ignoreCase = true)
        if (idx > 0) {
            return body.substring(0, idx) to body.substring(idx)
        }
    }
    return body to ""
}

private fun formatRelativeTime(timestampMillis: Long, nowMillis: Long, lang: AppLanguage): String {
    if (timestampMillis <= 0L) return biText(lang, "Just now", "अभी")
    val diffMs = (nowMillis - timestampMillis).coerceAtLeast(0L)
    val mins = diffMs / 60_000L
    val hours = diffMs / 3_600_000L
    return when {
        mins < 1L -> biText(lang, "Just now", "अभी")
        mins < 60L -> biText(lang, "$mins min${if (mins == 1L) "" else "s"} ago", "$mins मि. पहले")
        hours < 24L -> biText(lang, "$hours hour${if (hours == 1L) "" else "s"} ago", "$hours घंटे पहले")
        else -> {
            val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val tsCal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
            val dayDiff = nowCal.get(Calendar.DAY_OF_YEAR) - tsCal.get(Calendar.DAY_OF_YEAR)
            if (nowCal.get(Calendar.YEAR) == tsCal.get(Calendar.YEAR) && dayDiff == 1) {
                biText(lang, "Yesterday", "कल")
            } else {
                SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(timestampMillis))
            }
        }
    }
}
