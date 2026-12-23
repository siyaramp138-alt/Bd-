package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LocalAppLanguage
import com.example.data.Order
import com.example.data.OrderLocationGroup
import com.example.data.OrderSplitFamilySummary
import com.example.data.OrderStatus
import com.example.data.bi
import com.example.data.biText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val MergeAccentOrange = Color(0xFFD97706)
private val MergeLockedSlate = Color(0xFF64748B)
private val ShortBorderColor = Color(0xFFE2E8F0)
private val ShortSlateDark = Color(0xFF0F172A)
private val ShortSlateMuted = Color(0xFF475569)

/**
 * Replaces the old Direct Deliver & Whole Split buttons inside the Order screen.
 * Allows Main Admin / Admin to merge accidental split entries back into 1 order using password `1000`.
 * Permanently locked once ANY part of the order has been delivered.
 */
@Composable
internal fun SplitEntryMergeActionSection(
    order: Order,
    splitFamilySummary: OrderSplitFamilySummary?,
    isBusy: Boolean,
    onMergeSplitEntries: (password: String) -> Unit,
    onShowNotice: (String) -> Unit
) {
    val lang = LocalAppLanguage.current
    var showPasswordDialog by remember(order.id) { mutableStateOf(false) }
    var passwordInput by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf<String?>(null) }

    val familyOrders = remember(order, splitFamilySummary) {
        buildList {
            splitFamilySummary?.mainOrder?.let { add(it) }
            splitFamilySummary?.splitOrders?.let { addAll(it) }
            if (none { it.id == order.id }) add(order)
        }
    }
    val hasSplitEntries = remember(familyOrders, order.orderNumber) {
        familyOrders.size >= 2 || order.isSplitChildOrder()
    }
    val isDeliveryLocked = remember(familyOrders) {
        familyOrders.any { ord ->
            ord.isDeliveredOrderRecord() ||
                ord.isFinalDeliveryDone() ||
                ord.hasDeliveredPortion() ||
                ord.items.any { it.delivered || it.deliveredQty > 0.0001 }
        }
    }

    val buttonColor = when {
        isDeliveryLocked -> MergeLockedSlate
        hasSplitEntries -> MergeAccentOrange
        else -> Color(0xFF334155)
    }

    OutlinedButton(
        enabled = !isBusy,
        onClick = {
            when {
                isDeliveryLocked -> {
                    onShowNotice(
                        biText(
                            lang,
                            "Order already delivered — no merge or change is allowed after delivery.",
                            "डिलीवरी हो चुकी है — एक बार डिलीवरी के बाद ऑर्डर में कोई बदलाव या मर्ज नहीं होगा।"
                        )
                    )
                }
                !hasSplitEntries -> {
                    onShowNotice(
                        biText(
                            lang,
                            "No split entry found in this order to merge.",
                            "इस ऑर्डर में मर्ज करने के लिए कोई स्प्लिट एंट्री नहीं है।"
                        )
                    )
                }
                else -> {
                    passwordInput = ""
                    passwordError = null
                    showPasswordDialog = true
                }
            }
        },
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.2.dp, buttonColor.copy(alpha = if (isDeliveryLocked) 0.45f else 0.9f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (hasSplitEntries && !isDeliveryLocked) Color(0xFFFFFBEB) else Color.White,
            contentColor = buttonColor
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("invoice_split_entry_merge_btn")
    ) {
        Icon(
            imageVector = if (isDeliveryLocked) Icons.Filled.Lock else Icons.Filled.CallMerge,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = when {
                isDeliveryLocked -> bi(
                    "Split Entry Merge (Locked — Delivered)",
                    "स्प्लिट एंट्री मर्ज (लॉक — डिलीवरी हो गई)"
                )
                hasSplitEntries -> bi(
                    "Split Entry Merge (${familyOrders.size} Parts)",
                    "स्प्लिट एंट्री मर्ज (${familyOrders.size} भाग)"
                )
                else -> bi(
                    "Split Entry Merge",
                    "स्प्लिट एंट्री मर्ज"
                )
            },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }

    if (showPasswordDialog) {
        val rootNum = splitFamilySummary?.rootOrderNumber?.ifBlank { order.rootOrderNumber() }
            ?: order.rootOrderNumber()
        AlertDialog(
            onDismissRequest = { showPasswordDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.CallMerge,
                    contentDescription = null,
                    tint = MergeAccentOrange
                )
            },
            title = {
                Text(
                    text = bi("Split Entry Merge", "स्प्लिट एंट्री मर्ज"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = bi(
                            "Merge all ${familyOrders.size} split entries of $rootNum back into a single Pending order. Enter admin password to confirm.",
                            "$rootNum के सभी ${familyOrders.size} स्प्लिट भाग वापस एक ऑर्डर में मर्ज हो जाएंगे। कन्फर्म करने के लिए पासवर्ड डालें।"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = ShortSlateMuted
                    )
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { next ->
                            passwordInput = next.filter { it.isDigit() }.take(8)
                            passwordError = null
                        },
                        label = { Text(bi("Password", "पासवर्ड")) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        isError = passwordError != null,
                        supportingText = passwordError?.let { err -> { Text(err) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("split_merge_password_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (passwordInput.trim() != "1000") {
                            passwordError = biText(
                                lang,
                                "Wrong password. Please enter valid password.",
                                "गलत पासवर्ड! सही पासवर्ड डालें।"
                            )
                        } else {
                            val pin = passwordInput.trim()
                            showPasswordDialog = false
                            onMergeSplitEntries(pin)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MergeAccentOrange,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("split_merge_confirm_btn")
                ) {
                    Text(bi("Merge Now", "मर्ज करें"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasswordDialog = false }) {
                    Text(bi("Cancel", "रद्द करें"))
                }
            }
        )
    }
}

/**
 * Compact, shortform-only "Party All Orders" card placed at the very bottom of the Order screen.
 * Automatically rolls over calendar history:
 * - Current month: Date rows directly (Date | WH/Ctr | Status | Order By)
 * - Completed months of current year: expandable Month folders
 * - Completed previous years: expandable Year folders -> Month folders -> Date rows
 */
@Composable
internal fun PartyAllOrdersShortCard(
    currentOrderId: String,
    partyName: String,
    partyOrders: List<Order>,
    onOpenOrder: (Order) -> Unit,
    modifier: Modifier = Modifier
) {
    if (partyOrders.isEmpty()) return

    var expanded by remember(currentOrderId) { mutableStateOf(true) }
    var clockMillis by remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            clockMillis = System.currentTimeMillis()
        }
    }

    val expandedMonthKeys = remember(currentOrderId) { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
    val expandedYearKeys = remember(currentOrderId) { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }

    val timeline = remember(partyOrders, clockMillis) {
        buildAutoRolloverTimeline(partyOrders, clockMillis)
    }
    val dateFmt = remember { SimpleDateFormat("dd MMM", Locale.ENGLISH) }

    @Composable
    fun CompactOrderRow(rowOrder: Order) {
        val isCurrent = rowOrder.id == currentOrderId
        val ts = if (rowOrder.orderDateMillis > 0L) {
            rowOrder.orderDateMillis
        } else {
            rowOrder.createdAt?.toDate()?.time ?: 0L
        }
        val shortDate = if (ts > 0L) dateFmt.format(Date(ts)) else "--"
        val shortOrigin = shortWarehouseOrCounterLabel(rowOrder)
        val (statusText, statusBg, statusFg) = shortStatusBadge(rowOrder)
        val shortStaff = rowOrder.createdByName.trim().ifBlank { "Staff" }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isCurrent) Color(0xFFEFF6FF) else Color.Transparent,
                    RoundedCornerShape(6.dp)
                )
                .clickable(enabled = !isCurrent) { onOpenOrder(rowOrder) }
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = shortDate,
                fontSize = 11.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                color = ShortSlateDark,
                maxLines = 1,
                modifier = Modifier.width(50.dp)
            )
            Text(
                text = shortOrigin,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = ShortSlateDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1.1f)
                    .padding(end = 4.dp)
            )
            Box(modifier = Modifier.width(68.dp)) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusBg
                ) {
                    Text(
                        text = statusText,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusFg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Text(
                text = shortStaff,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = ShortSlateMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp)
            )
        }
    }

    @Composable
    fun ColumnLegendRow() {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFF8FAFC), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Date", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ShortSlateMuted, modifier = Modifier.width(50.dp))
            Text("WH / Ctr", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ShortSlateMuted, modifier = Modifier.weight(1.1f))
            Text("Status", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ShortSlateMuted, modifier = Modifier.width(68.dp))
            Text("Order By", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ShortSlateMuted, modifier = Modifier.weight(1f))
        }
    }

    @Composable
    fun MonthFolderBlock(monthBucket: RolloverMonthBucket) {
        val isMonthOpen = expandedMonthKeys[monthBucket.key] == true
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFFF8FAFC),
            border = BorderStroke(1.dp, Color(0xFFDBEAFE)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .testTag("party_history_month_${monthBucket.key}")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { expandedMonthKeys[monthBucket.key] = !isMonthOpen }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = monthBucket.monthLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1D4ED8)
                        )
                        Text(
                            text = bi(
                                "${monthBucket.orderCount} order${if (monthBucket.orderCount == 1) "" else "s"} • ${monthBucket.dayCount} day${if (monthBucket.dayCount == 1) "" else "s"}",
                                "${monthBucket.orderCount} ऑर्डर • ${monthBucket.dayCount} दिन"
                            ),
                            fontSize = 10.sp,
                            color = ShortSlateMuted
                        )
                    }
                    Icon(
                        imageVector = if (isMonthOpen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = Color(0xFF1D4ED8),
                        modifier = Modifier.size(20.dp)
                    )
                }
                AnimatedVisibility(visible = isMonthOpen) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White)
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        ColumnLegendRow()
                        val monthOrders = monthBucket.dateBuckets.flatMap { it.orders }.map { it.order }
                        monthOrders.forEachIndexed { idx, rowOrder ->
                            CompactOrderRow(rowOrder)
                            if (idx < monthOrders.lastIndex) {
                                HorizontalDivider(color = Color(0xFFF1F5F9))
                            }
                        }
                    }
                }
            }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("party_all_orders_short_card"),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, ShortBorderColor),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { expanded = !expanded }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = Color(0xFF2563EB),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = bi("Party All Orders", "पार्टी के सभी ऑर्डर"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ShortSlateDark
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFEFF6FF)
                    ) {
                        Text(
                            text = "${partyOrders.size}",
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2563EB)
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = ShortSlateMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // 1. Current Month (Daily Date entries)
                    if (timeline.currentMonthDates.isNotEmpty()) {
                        Text(
                            text = bi(
                                "${timeline.currentMonthLabel} (Date-wise)",
                                "${timeline.currentMonthLabel} (तारीख अनुसार)"
                            ),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = ShortSlateMuted,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                        ColumnLegendRow()
                        val currentMonthOrders = timeline.currentMonthDates.flatMap { it.orders }.map { it.order }
                        currentMonthOrders.forEachIndexed { idx, rowOrder ->
                            CompactOrderRow(rowOrder)
                            if (idx < currentMonthOrders.lastIndex) {
                                HorizontalDivider(color = Color(0xFFF1F5F9))
                            }
                        }
                    }

                    // 2. Completed Months of Current Year (Auto-rolled into Month folders)
                    if (timeline.completedMonthsCurrentYear.isNotEmpty()) {
                        Text(
                            text = bi("Completed Months (${timeline.currentYear})", "पिछले महीने (${timeline.currentYear})"),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = ShortSlateMuted,
                            modifier = Modifier.padding(start = 4.dp, top = 6.dp)
                        )
                        timeline.completedMonthsCurrentYear.forEach { monthBucket ->
                            MonthFolderBlock(monthBucket)
                        }
                    }

                    // 3. Completed Previous Years (Auto-rolled into Year folders -> Month folders)
                    if (timeline.completedYears.isNotEmpty()) {
                        Text(
                            text = bi("Previous Years", "पिछले साल"),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = ShortSlateMuted,
                            modifier = Modifier.padding(start = 4.dp, top = 6.dp)
                        )
                        timeline.completedYears.forEach { yearBucket ->
                            val isYearOpen = expandedYearKeys[yearBucket.key] == true
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFFEF3C7).copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .testTag("party_history_year_${yearBucket.key}")
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clickable { expandedYearKeys[yearBucket.key] = !isYearOpen }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${yearBucket.year}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFFB45309)
                                            )
                                            Text(
                                                text = bi(
                                                    "${yearBucket.orderCount} orders • ${yearBucket.monthCount} months",
                                                    "${yearBucket.orderCount} ऑर्डर • ${yearBucket.monthCount} महीने"
                                                ),
                                                fontSize = 10.sp,
                                                color = ShortSlateMuted
                                            )
                                        }
                                        Icon(
                                            imageVector = if (isYearOpen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                            contentDescription = null,
                                            tint = Color(0xFFB45309),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    AnimatedVisibility(visible = isYearOpen) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color.White)
                                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                        ) {
                                            yearBucket.monthBuckets.forEach { mb ->
                                                MonthFolderBlock(mb)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun shortWarehouseOrCounterLabel(order: Order): String {
    return when (order.resolvedLocationGroup()) {
        OrderLocationGroup.LOCAL_INDORE -> "WH Local"
        OrderLocationGroup.OUT_OF_INDORE -> "WH Out"
        OrderLocationGroup.SHOP_ORDER -> "Counter"
        OrderLocationGroup.COUNTER_OUTSIDE -> "Ctr Out"
        null -> {
            val raw = order.orderLocation.trim()
            when {
                raw.contains("counter", ignoreCase = true) || raw.contains("shop", ignoreCase = true) -> "Counter"
                raw.contains("warehouse", ignoreCase = true) || raw.contains("godown", ignoreCase = true) -> "Warehouse"
                raw.isNotBlank() -> raw.take(10)
                else -> "WH"
            }
        }
    }
}

private fun shortStatusBadge(order: Order): Triple<String, Color, Color> {
    val effStatus = order.effectiveOrderStatus()
    return when {
        effStatus == OrderStatus.CANCELLED -> Triple("Cancelled", Color(0xFFE2E8F0), Color(0xFF475569))
        effStatus == OrderStatus.DELIVERED || order.isDeliveredOrderRecord() ->
            Triple("Delivered", Color(0xFFDCFCE7), Color(0xFF15803D))
        effStatus == OrderStatus.DISPATCHED || order.dispatchedItemCount() > 0 ->
            Triple("Dispatch", Color(0xFFFEF3C7), Color(0xFFB45309))
        effStatus == OrderStatus.NOT_STOCK ->
            Triple("Not Stock", Color(0xFFF3E8FF), Color(0xFF7C3AED))
        else -> Triple("Pending", Color(0xFFFEE2E2), Color(0xFFDC2626))
    }
}
