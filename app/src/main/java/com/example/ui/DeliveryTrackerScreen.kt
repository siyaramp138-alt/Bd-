package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BdEntFormatter
import com.example.data.LocalAppLanguage
import com.example.data.Order
import com.example.data.OrderSplitFamilySummary
import com.example.data.OrderStatus
import com.example.data.StaffMember
import com.example.data.StaffRole
import com.example.data.bi
import com.example.data.biText
import com.example.data.buildOrderSplitFamilyMap
import com.example.ui.theme.LocalBdEntColors

private enum class DeliveryTrackerFilter {
    ALL,
    ON_WAY,
    UNASSIGNED_DISPATCH,
    DELIVERED,
    PENDING,
    RETURNED
}

private data class DeliveryBoyLiveSnapshot(
    val member: StaffMember,
    val liveLocation: String,
    val liveLocationAtMillis: Long,
    val onWayCount: Int,
    val deliveredCount: Int,
    val returnedCount: Int
)

@Composable
fun DeliveryTrackerScreen(
    orders: List<Order>,
    staff: List<StaffMember>,
    isAdmin: Boolean,
    isMainAdmin: Boolean,
    onOpenOrder: (Order) -> Unit,
    onAssignDeliveryBoy: (order: Order, boy: StaffMember?) -> Unit,
    onManageTeam: () -> Unit,
    onSyncNow: () -> Unit,
    onSnackbarMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val semantic = LocalBdEntColors.current
    val colorScheme = MaterialTheme.colorScheme

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf(DeliveryTrackerFilter.ALL) }
    var selectedBoyEmail by rememberSaveable { mutableStateOf<String?>(null) }
    var assignTargetOrder by remember { mutableStateOf<Order?>(null) }

    // Exclude Sale Estimates & Purchase Orders; show all split deliveries separately for Admins and Employees
    val trackableOrders = remember(orders) {
        orders.filter { !it.isEstimate() && !it.isPurchaseOrder() }
    }
    val splitFamilyMap = remember(trackableOrders) {
        buildOrderSplitFamilyMap(trackableOrders)
    }

    val allDeliveryBoys = remember(staff) {
        staff
            .filter { it.resolvedRole() == StaffRole.DELIVERY_BOY }
            .sortedWith(compareByDescending<StaffMember> { it.active }.thenBy { it.name.lowercase() })
    }
    val activeDeliveryBoys = remember(allDeliveryBoys) {
        allDeliveryBoys.filter { it.active }
    }

    val deliveryBoySnapshots = remember(allDeliveryBoys, trackableOrders) {
        allDeliveryBoys.map { boy ->
            val boyOrders = trackableOrders.filter {
                it.deliveryBoyId.trim().equals(boy.email.trim(), ignoreCase = true)
            }
            val onWay = boyOrders.count { !it.isFinalDeliveryDone() }
            val delivered = boyOrders.count { it.isFinalDeliveryDone() && !it.hasReturnedItems() }
            val returned = boyOrders.count { it.hasReturnedItems() }

            // Pick the freshest GPS location between live ping on StaffMember and latest Delivery Proof
            val latestProofOrder = boyOrders
                .mapNotNull { ord -> ord.deliveryProof()?.let { proof -> proof to ord } }
                .filter { (proof, _) -> proof.location.isNotBlank() }
                .maxByOrNull { (proof, _) -> proof.completedAtMillis }

            val proofLoc = latestProofOrder?.first?.location.orEmpty()
            val proofMs = latestProofOrder?.first?.completedAtMillis ?: 0L
            val staffLoc = boy.lastLocationLabel.trim()
            val staffMs = boy.lastLocationAtMillis

            val (bestLoc, bestMs) = when {
                staffLoc.isNotBlank() && staffMs >= proofMs -> staffLoc to staffMs
                proofLoc.isNotBlank() -> proofLoc to proofMs
                staffLoc.isNotBlank() -> staffLoc to staffMs
                else -> "" to 0L
            }

            DeliveryBoyLiveSnapshot(
                member = boy,
                liveLocation = bestLoc,
                liveLocationAtMillis = bestMs,
                onWayCount = onWay,
                deliveredCount = delivered,
                returnedCount = returned
            )
        }
    }

    val deliveredCount = remember(trackableOrders) {
        trackableOrders.count {
            !it.isCancelled() &&
                (it.isFinalDeliveryDone() || it.isDeliveredOrderRecord() || it.effectiveOrderStatus() == OrderStatus.DELIVERED)
        }
    }
    val onWayCount = remember(trackableOrders) {
        trackableOrders.count {
            !it.isCancelled() &&
                !it.isFinalDeliveryDone() &&
                !it.isDeliveredOrderRecord() &&
                (it.hasAssignedDeliveryBoy() || it.effectiveOrderStatus() == OrderStatus.DISPATCHED)
        }
    }
    val unassignedDispatchCount = remember(trackableOrders) {
        trackableOrders.count {
            !it.isCancelled() &&
                !it.isFinalDeliveryDone() &&
                !it.isDeliveredOrderRecord() &&
                !it.hasAssignedDeliveryBoy() &&
                it.effectiveOrderStatus() == OrderStatus.DISPATCHED
        }
    }
    val pendingCount = remember(trackableOrders) {
        trackableOrders.count {
            val eff = it.effectiveOrderStatus()
            !it.isCancelled() &&
                !it.isFinalDeliveryDone() &&
                !it.isDeliveredOrderRecord() &&
                (eff == OrderStatus.PENDING || eff == OrderStatus.NOT_STOCK)
        }
    }
    val returnedCount = remember(trackableOrders) {
        trackableOrders.count { it.hasReturnedItems() }
    }

    val filteredOrders = remember(trackableOrders, selectedFilter, selectedBoyEmail, searchQuery, isAdmin) {
        val q = searchQuery.trim().lowercase()
        val boyEmailFilter = selectedBoyEmail?.trim()
        trackableOrders.filter { order ->
            if (isAdmin && !boyEmailFilter.isNullOrBlank()) {
                if (!order.deliveryBoyId.trim().equals(boyEmailFilter, ignoreCase = true)) return@filter false
            }
            val eff = order.effectiveOrderStatus()
            val matchesFilter = when (selectedFilter) {
                DeliveryTrackerFilter.ALL -> true
                DeliveryTrackerFilter.ON_WAY -> !order.isCancelled() &&
                    !order.isFinalDeliveryDone() &&
                    !order.isDeliveredOrderRecord() &&
                    (order.hasAssignedDeliveryBoy() || eff == OrderStatus.DISPATCHED)
                DeliveryTrackerFilter.UNASSIGNED_DISPATCH -> !order.isCancelled() &&
                    !order.isFinalDeliveryDone() &&
                    !order.isDeliveredOrderRecord() &&
                    !order.hasAssignedDeliveryBoy() &&
                    eff == OrderStatus.DISPATCHED
                DeliveryTrackerFilter.DELIVERED -> !order.isCancelled() &&
                    (order.isFinalDeliveryDone() || order.isDeliveredOrderRecord() || eff == OrderStatus.DELIVERED)
                DeliveryTrackerFilter.PENDING -> !order.isCancelled() &&
                    !order.isFinalDeliveryDone() &&
                    !order.isDeliveredOrderRecord() &&
                    (eff == OrderStatus.PENDING || eff == OrderStatus.NOT_STOCK)
                DeliveryTrackerFilter.RETURNED -> order.hasReturnedItems()
            }
            if (!matchesFilter) return@filter false
            if (q.isEmpty()) return@filter true
            order.orderNumber.lowercase().contains(q) ||
                order.partyName.lowercase().contains(q) ||
                order.orderLocation.lowercase().contains(q) ||
                order.deliveryBoyName.lowercase().contains(q) ||
                order.deliveryBoyId.lowercase().contains(q) ||
                order.items.any { it.productName.lowercase().contains(q) }
        }
    }

    fun openLocationInMaps(locationQuery: String) {
        val clean = locationQuery.trim()
        if (clean.isEmpty()) return
        val uri = Uri.parse("geo:0,0?q=${Uri.encode(clean)}")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        runCatching { context.startActivity(intent) }.onFailure {
            onSnackbarMessage(
                biText(
                    lang,
                    "No Maps app found to open location",
                    "लोकेशन खोलने के लिए Maps ऐप नहीं मिला"
                )
            )
        }
    }

    if (assignTargetOrder != null) {
        AssignDeliveryBoyDialog(
            order = assignTargetOrder!!,
            deliveryBoys = activeDeliveryBoys,
            onDismiss = { assignTargetOrder = null },
            onAssign = { selectedBoy ->
                val target = assignTargetOrder!!
                assignTargetOrder = null
                onAssignDeliveryBoy(target, selectedBoy)
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("delivery_tracker_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Header Card
        item(key = "delivery_tracker_header") {
            IosGlassCard(
                shape = RoundedCornerShape(22.dp),
                strong = true,
                accentBorderColor = colorScheme.primary,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocalShipping,
                                    contentDescription = bi("Delivery Tracking", "डिलीवरी ट्रैकिंग"),
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = if (isAdmin) {
                                        bi("Delivery Boy Live Tracking", "डिलीवरी बॉय लाइव ट्रैकिंग")
                                    } else {
                                        bi("My Order Delivery Status", "मेरे ऑर्डर की डिलीवरी स्थिति")
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onSurface
                                )
                                Text(
                                    text = if (isAdmin) {
                                        bi(
                                            "See where each Delivery Boy is & live delivery proof",
                                            "देखें हर डिलीवरी बॉय कहाँ है और डिलीवरी स्टेटस क्या है"
                                        )
                                    } else {
                                        bi(
                                            "Track whether your orders are Pending, On Way, or Delivered OK",
                                            "अपने ऑर्डर देखें कि अभी डिलीवरी हुई है या पेंडिंग है"
                                        )
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Summary Metrics Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isAdmin) {
                            DeliveryMetricPill(
                                label = bi("Boys", "बॉयज़"),
                                value = activeDeliveryBoys.size.toString(),
                                accent = colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            DeliveryMetricPill(
                                label = bi("Pending", "पेंडिंग"),
                                value = pendingCount.toString(),
                                accent = semantic.danger,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        DeliveryMetricPill(
                            label = bi("On Way", "रास्ते में"),
                            value = onWayCount.toString(),
                            accent = semantic.warning,
                            modifier = Modifier.weight(1f)
                        )
                        DeliveryMetricPill(
                            label = bi("Delivered", "डिलीवर"),
                            value = deliveredCount.toString(),
                            accent = semantic.success,
                            modifier = Modifier.weight(1f)
                        )
                        DeliveryMetricPill(
                            label = bi("Returned", "रिटर्न"),
                            value = returnedCount.toString(),
                            accent = Color(0xFFBE123C),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 2. Admin-Only Live Delivery Boys Location Directory ("Delivery Boy Kahan Hai")
        if (isAdmin) {
            item(key = "delivery_boys_section_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bi(
                            "Delivery Boys Live Location (${deliveryBoySnapshots.size})",
                            "डिलीवरी बॉय लाइव लोकेशन (${deliveryBoySnapshots.size})"
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface
                    )
                    if (!selectedBoyEmail.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = { selectedBoyEmail = null },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("delivery_tracker_clear_boy_filter")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = bi("Show All", "सभी दिखाएं"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (deliveryBoySnapshots.isEmpty()) {
                item(key = "delivery_boys_empty_card") {
                    IosGlassCard(
                        shape = RoundedCornerShape(18.dp),
                        strong = false,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PersonAdd,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = bi("No Delivery Boy added yet", "अभी कोई डिलीवरी बॉय नहीं जोड़ा गया है"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = bi(
                                    "Add a Delivery Boy's Gmail in the Team tab to assign orders and track their live GPS location.",
                                    "ऑर्डर असाइन करने और लाइव GPS लोकेशन देखने के लिए टीम टैब में डिलीवरी बॉय का Gmail जोड़ें।"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onManageTeam,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("delivery_tracker_add_boy_btn")
                            ) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(bi("Add Delivery Boy in Team", "टीम में डिलीवरी बॉय जोड़ें"))
                            }
                        }
                    }
                }
            } else {
                items(deliveryBoySnapshots, key = { "boy_${it.member.email}" }) { snap ->
                    val isSelectedBoy = selectedBoyEmail.equals(snap.member.email, ignoreCase = true)
                    DeliveryBoyLocationCard(
                        snapshot = snap,
                        selected = isSelectedBoy,
                        onSelectToggle = {
                            selectedBoyEmail = if (isSelectedBoy) null else snap.member.email
                        },
                        onOpenMap = { openLocationInMaps(snap.liveLocation) }
                    )
                }
            }
        }

        // 3. Search & Filter Strip for Orders
        item(key = "delivery_orders_search_filters") {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = bi("Clear", "हटाएं"))
                            }
                        }
                    },
                    placeholder = {
                        Text(
                            text = if (isAdmin) {
                                bi("Search order #, party, location, delivery boy...", "ऑर्डर #, पार्टी, लोकेशन, डिलीवरी बॉय खोजें...")
                            } else {
                                bi("Search your order #, party, item...", "अपना ऑर्डर #, पार्टी, आइटम खोजें...")
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("delivery_tracker_search_input")
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        FilterChip(
                            selected = selectedFilter == DeliveryTrackerFilter.ALL,
                            onClick = { selectedFilter = DeliveryTrackerFilter.ALL },
                            label = {
                                Text(bi("All (${trackableOrders.size})", "सभी (${trackableOrders.size})"))
                            },
                            modifier = Modifier.testTag("delivery_filter_all")
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedFilter == DeliveryTrackerFilter.ON_WAY,
                            onClick = { selectedFilter = DeliveryTrackerFilter.ON_WAY },
                            label = {
                                Text(bi("On Way ($onWayCount)", "रास्ते में ($onWayCount)"))
                            },
                            modifier = Modifier.testTag("delivery_filter_on_way")
                        )
                    }
                    if (isAdmin) {
                        item {
                            FilterChip(
                                selected = selectedFilter == DeliveryTrackerFilter.UNASSIGNED_DISPATCH,
                                onClick = { selectedFilter = DeliveryTrackerFilter.UNASSIGNED_DISPATCH },
                                label = {
                                    Text(bi("Need Boy ($unassignedDispatchCount)", "बॉय असाइन बाकी ($unassignedDispatchCount)"))
                                },
                                modifier = Modifier.testTag("delivery_filter_unassigned")
                            )
                        }
                    } else {
                        item {
                            FilterChip(
                                selected = selectedFilter == DeliveryTrackerFilter.PENDING,
                                onClick = { selectedFilter = DeliveryTrackerFilter.PENDING },
                                label = {
                                    Text(bi("Pending ($pendingCount)", "पेंडिंग ($pendingCount)"))
                                },
                                modifier = Modifier.testTag("delivery_filter_pending")
                            )
                        }
                    }
                    item {
                        FilterChip(
                            selected = selectedFilter == DeliveryTrackerFilter.DELIVERED,
                            onClick = { selectedFilter = DeliveryTrackerFilter.DELIVERED },
                            label = {
                                Text(bi("Delivered OK ($deliveredCount)", "डिलीवरी OK ($deliveredCount)"))
                            },
                            modifier = Modifier.testTag("delivery_filter_delivered")
                        )
                    }
                    if (returnedCount > 0) {
                        item {
                            FilterChip(
                                selected = selectedFilter == DeliveryTrackerFilter.RETURNED,
                                onClick = { selectedFilter = DeliveryTrackerFilter.RETURNED },
                                label = {
                                    Text(bi("Returned ($returnedCount)", "रिटर्न ($returnedCount)"))
                                },
                                modifier = Modifier.testTag("delivery_filter_returned")
                            )
                        }
                    }
                }
            }
        }

        // 4. Orders Delivery Status Cards
        if (filteredOrders.isEmpty()) {
            item(key = "delivery_orders_empty") {
                EmptyStateCard(
                    icon = Icons.Filled.LocalShipping,
                    title = if (isAdmin) {
                        bi("No matching delivery orders", "कोई मिलते-जुलते डिलीवरी ऑर्डर नहीं")
                    } else {
                        bi("No orders found", "आपका कोई ऑर्डर नहीं मिला")
                    },
                    subtitle = if (isAdmin) {
                        bi(
                            "Dispatch orders and assign a Delivery Boy to monitor live status here.",
                            "लाइव स्टेटस देखने के लिए ऑर्डर डिस्पैच करें और डिलीवरी बॉय असाइन करें।"
                        )
                    } else {
                        bi(
                            "Orders you create will appear here with real-time delivery status.",
                            "आपके बनाए हुए ऑर्डर यहाँ रियल-टाइम डिलीवरी स्टेटस के साथ दिखेंगे।"
                        )
                    }
                )
            }
        } else {
            items(filteredOrders, key = { "track_ord_${it.id}" }) { order ->
                DeliveryStatusOrderCard(
                    order = order,
                    splitFamilySummary = splitFamilyMap[order.splitFamilyKey()],
                    isAdmin = isAdmin,
                    isMainAdmin = isMainAdmin,
                    onOpenOrder = { onOpenOrder(order) },
                    onAssignBoy = { assignTargetOrder = order }
                )
            }
        }
    }
}

@Composable
private fun DeliveryMetricPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DeliveryBoyLocationCard(
    snapshot: DeliveryBoyLiveSnapshot,
    selected: Boolean,
    onSelectToggle: () -> Unit,
    onOpenMap: () -> Unit
) {
    val semantic = LocalBdEntColors.current
    val colorScheme = MaterialTheme.colorScheme
    val hasLoc = snapshot.liveLocation.isNotBlank()
    val borderAccent = if (selected) colorScheme.primary else if (hasLoc) semantic.success else colorScheme.outlineVariant

    IosGlassCard(
        shape = RoundedCornerShape(18.dp),
        strong = selected,
        accentBorderColor = borderAccent,
        onClick = onSelectToggle,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("delivery_boy_loc_card_${snapshot.member.email}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (hasLoc) semantic.successContainer else colorScheme.surfaceVariant
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MyLocation,
                            contentDescription = null,
                            tint = if (hasLoc) semantic.success else colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = snapshot.member.name.ifBlank { snapshot.member.email.substringBefore("@") },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = snapshot.member.email,
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                StatusPill(
                    text = if (selected) {
                        bi("FILTERED", "फ़िल्टर")
                    } else if (snapshot.member.active) {
                        bi("ACTIVE", "सक्रिय")
                    } else {
                        bi("INACTIVE", "निष्क्रिय")
                    },
                    containerColor = if (selected) {
                        colorScheme.primary
                    } else if (snapshot.member.active) {
                        semantic.successContainer
                    } else {
                        colorScheme.surfaceVariant
                    },
                    contentColor = if (selected) {
                        Color.White
                    } else if (snapshot.member.active) {
                        semantic.success
                    } else {
                        colorScheme.onSurfaceVariant
                    }
                )
            }

            // Live / Last Known GPS Location Row
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (hasLoc) semantic.successContainer.copy(alpha = 0.45f) else colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(
                    1.dp,
                    if (hasLoc) semantic.success.copy(alpha = 0.35f) else colorScheme.outlineVariant.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = if (hasLoc) semantic.success else colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hasLoc) {
                                snapshot.liveLocation
                            } else {
                                bi(
                                    "Waiting for GPS update from Delivery Boy app",
                                    "डिलीवरी बॉय ऐप से GPS अपडेट का इंतज़ार है"
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (hasLoc) FontWeight.Bold else FontWeight.Normal,
                            color = colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (snapshot.liveLocationAtMillis > 0L) {
                            Text(
                                text = bi(
                                    "Last seen: ${BdEntFormatter.formatDateTime(snapshot.liveLocationAtMillis)}",
                                    "अंतिम अपडेट: ${BdEntFormatter.formatDateTime(snapshot.liveLocationAtMillis)}"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (hasLoc) {
                        OutlinedButton(
                            onClick = onOpenMap,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("delivery_boy_open_map_${snapshot.member.email}")
                        ) {
                            Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = bi("Map", "मैप"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Order Counters for this Delivery Boy
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = bi("On Way: ${snapshot.onWayCount}", "रास्ते में: ${snapshot.onWayCount}"),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = semantic.warning
                )
                Text(
                    text = "•",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant
                )
                Text(
                    text = bi("Delivered: ${snapshot.deliveredCount}", "डिलीवर: ${snapshot.deliveredCount}"),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = semantic.success
                )
                if (snapshot.returnedCount > 0) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = bi("Return: ${snapshot.returnedCount}", "रिटर्न: ${snapshot.returnedCount}"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFBE123C)
                    )
                }
            }
        }
    }
}

@Composable
private fun DeliveryStatusOrderCard(
    order: Order,
    splitFamilySummary: OrderSplitFamilySummary? = null,
    isAdmin: Boolean,
    isMainAdmin: Boolean,
    onOpenOrder: () -> Unit,
    onAssignBoy: () -> Unit
) {
    val semantic = LocalBdEntColors.current
    val colorScheme = MaterialTheme.colorScheme
    val status = order.effectiveOrderStatus()
    val isFinalDone = order.isFinalDeliveryDone()
    val hasReturns = order.hasReturnedItems()
    val isFinalLocked = order.isFinalDeliveryLocked() && !isMainAdmin
    val pendingCount = order.strictPendingItemCount()
    val notStockCount = order.notStockItemCount()
    val cancelledCount = order.cancelledItemCount()
    val splitPartNo = order.splitPartNumber()
    val hasSplitFamily = (splitFamilySummary?.hasSplits == true) || order.isSplitChildOrder()
    val splitBadgeLabel = when {
        splitPartNo != null -> bi("SPLIT #$splitPartNo", "स्प्लिट #$splitPartNo")
        hasSplitFamily -> bi("MAIN ORDER", "मेन ऑर्डर")
        else -> ""
    }

    val (bannerText, bannerColor, bannerBg, bannerIcon) = when {
        hasReturns && isFinalDone -> Quadruple(
            bi("DELIVERED WITH RETURN", "रिटर्न के साथ फाइनल डिलीवरी"),
            Color(0xFFBE123C),
            Color(0xFFFFE4E6),
            Icons.AutoMirrored.Filled.AssignmentReturn
        )
        isFinalDone || status == OrderStatus.DELIVERED -> Quadruple(
            bi("DELIVERY OK — COMPLETED", "डिलीवरी OK — पूर्ण"),
            Color(0xFF15803D),
            Color(0xFFDCFCE7),
            Icons.Filled.CheckCircle
        )
        order.hasAssignedDeliveryBoy() -> Quadruple(
            bi(
                "OUT FOR DELIVERY • ${order.deliveryBoyName.ifBlank { order.deliveryBoyId }}",
                "डिलीवरी के लिए निकला • ${order.deliveryBoyName.ifBlank { order.deliveryBoyId }}"
            ),
            Color(0xFF0369A1),
            Color(0xFFE0F2FE),
            Icons.Filled.LocalShipping
        )
        status == OrderStatus.DISPATCHED -> Quadruple(
            bi("DISPATCHED — WAITING FOR DELIVERY", "डिस्पैच — डिलीवरी बाकी"),
            semantic.warning,
            semantic.warningContainer,
            Icons.Filled.LocalShipping
        )
        status == OrderStatus.NOT_STOCK -> Quadruple(
            bi("NOT IN STOCK ($notStockCount items)", "स्टॉक नहीं ($notStockCount आइटम)"),
            IosPalette.SystemPurple,
            IosPalette.SystemPurple.copy(alpha = 0.14f),
            Icons.Filled.Schedule
        )
        status == OrderStatus.CANCELLED -> Quadruple(
            bi("ORDER CANCELLED", "ऑर्डर कैंसल"),
            Color(0xFF475569),
            Color(0xFFE2E8F0),
            Icons.Filled.Close
        )
        else -> Quadruple(
            bi("NOT DELIVERED YET — PENDING", "अभी डिलीवरी नहीं हुई — पेंडिंग"),
            semantic.danger,
            semantic.danger.copy(alpha = 0.12f),
            Icons.Filled.Schedule
        )
    }

    IosGlassCard(
        shape = RoundedCornerShape(18.dp),
        strong = true,
        accentBorderColor = bannerColor,
        onClick = onOpenOrder,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("delivery_status_order_card_${order.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Big clear status banner ("abhi delivery hua h ki nahi")
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = bannerBg,
                border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = bannerIcon,
                        contentDescription = null,
                        tint = bannerColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = bannerText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = bannerColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Party & Order Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = order.partyName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (splitBadgeLabel.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (splitPartNo != null) Color(0xFFEDE9FE) else Color(0xFFDBEAFE)
                            ) {
                                Text(
                                    text = splitBadgeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (splitPartNo != null) Color(0xFF5B21B6) else Color(0xFF1D4ED8),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "${order.orderNumber} • ${BdEntFormatter.formatDateTime(order.orderDateMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = BdEntFormatter.formatInr(order.grandTotal, showDecimals = false),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.primary
                )
            }

            if (order.orderLocation.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = order.orderLocation,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val splitItemPreview = remember(order.items, order.status) {
                if (order.hasDeliveredPortion()) {
                    order.deliveredPortionItemsPreview()
                } else {
                    order.dispatchedItemsWithIndex().map { (_, li) ->
                        "${li.productName.trim()} ×${BdEntFormatter.formatQty(li.quantity)} ${li.unit.trim().ifBlank { "Pcs" }}"
                    }
                }
            }
            if (hasSplitFamily && splitItemPreview.isNotEmpty()) {
                val previewStr = remember(splitItemPreview) {
                    val head = splitItemPreview.take(3).joinToString(", ")
                    if (splitItemPreview.size > 3) "$head +${splitItemPreview.size - 3}" else head
                }
                Text(
                    text = previewStr,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isFinalDone || status == OrderStatus.DELIVERED) Color(0xFF15803D) else semantic.warning,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!isFinalDone && (pendingCount > 0 || notStockCount > 0 || cancelledCount > 0)) {
                Text(
                    text = buildString {
                        if (pendingCount > 0) append(bi("Pending Items: $pendingCount", "पेंडिंग आइटम: $pendingCount"))
                        if (pendingCount > 0 && notStockCount > 0) append(" • ")
                        if (notStockCount > 0) append(bi("Not Stock: $notStockCount", "स्टॉक नहीं: $notStockCount"))
                        if ((pendingCount > 0 || notStockCount > 0) && cancelledCount > 0) append(" • ")
                        if (cancelledCount > 0) append(bi("Cancelled: $cancelledCount", "कैंसल: $cancelledCount"))
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (pendingCount > 0) semantic.danger else if (notStockCount > 0) IosPalette.SystemPurple else Color(0xFF475569)
                )
            }

            if (order.hasAssignedDeliveryBoy() || isFinalDone || hasReturns) {
                OrderDeliveryProofAndReturnBox(
                    order = order,
                    isFinalLocked = isFinalLocked
                )
            }

            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isAdmin && !isFinalLocked) {
                    Button(
                        onClick = onAssignBoy,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0369A1),
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("delivery_tracker_assign_btn_${order.id}")
                    ) {
                        Icon(Icons.Filled.LocalShipping, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (order.hasAssignedDeliveryBoy()) {
                                bi("Change Boy", "बॉय बदलें")
                            } else {
                                bi("Assign Boy", "बॉय असाइन करें")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
                OutlinedButton(
                    onClick = onOpenOrder,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("delivery_tracker_open_btn_${order.id}")
                ) {
                    Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = bi("Open Slip", "स्लिप खोलें"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
