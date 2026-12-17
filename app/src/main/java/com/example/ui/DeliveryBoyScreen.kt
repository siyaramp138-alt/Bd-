package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.data.BdEntFormatter
import com.example.data.DeliveryItemOutcome
import com.example.data.DeliveryProofType
import com.example.data.DeviceLocationHelper
import com.example.data.LocalAppLanguage
import com.example.data.Order
import com.example.data.OrderLineItem
import com.example.data.OutsideTransportMode
import com.example.data.biText
import com.example.ui.theme.LocalBdEntColors
import kotlinx.coroutines.launch

private data class DeliveryItemDraft(
    val returned: Boolean = false,
    val returnQtyText: String = "",
    val returnReason: String = ""
)

private sealed interface DeliveryVoiceTarget {
    data class ReturnItem(val itemIndex: Int) : DeliveryVoiceTarget
    data object ExtraReturn : DeliveryVoiceTarget
}

/**
 * Strictly isolated Delivery Boy workspace (defaults to simple everyday Hindi):
 * - Shows ONLY orders assigned to the signed-in Delivery Boy's Gmail.
 * - ZERO prices / rates / GST / totals are ever rendered anywhere on this screen.
 * - Item-wise manual Delivered / Return toggle with Voice-to-Text on Return items.
 * - Outside Orders require manual Bilty Details (Bilty No + Location) OR Bus Details (Bus No + Driver No + Location).
 * - Extra Return Item section at the very bottom (with Voice-to-Text support).
 * - Once Final Delivery is clicked, order is strictly locked to View Only (cannot be edited by Delivery Boy).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeliveryBoyScreen(
    deliveryBoyName: String,
    deliveryBoyEmail: String,
    orders: List<Order>,
    busy: Boolean,
    snackbarHostState: SnackbarHostState,
    onRefreshSync: () -> Unit,
    onUpdateLiveLocation: (locationLabel: String, silent: Boolean) -> Unit = { _, _ -> },
    onSubmitDelivery: (
        order: Order,
        itemOutcomes: List<DeliveryItemOutcome>,
        proofType: DeliveryProofType,
        locationLabel: String,
        note: String,
        extraReturnItems: String,
        outsideTransportMode: String,
        biltyNumber: String,
        biltyLocation: String,
        busNumber: String,
        busDriverPhone: String,
        busLocation: String
    ) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val language = LocalAppLanguage.current
    val semantic = LocalBdEntColors.current
    val colorScheme = MaterialTheme.colorScheme

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = To Deliver, 1 = Completed / Return
    var showReturnedOnly by rememberSaveable { mutableStateOf(false) }
    var selectedOrderId by rememberSaveable { mutableStateOf<String?>(null) }
    var liveLocationLabel by rememberSaveable(deliveryBoyEmail) { mutableStateOf("") }
    var liveLocationAtMillis by rememberSaveable(deliveryBoyEmail) { mutableLongStateOf(0L) }
    var locatingLive by remember { mutableStateOf(false) }

    fun captureAndPublishLiveLocation(silent: Boolean) {
        if (locatingLive) return
        scope.launch {
            locatingLive = true
            val res = DeviceLocationHelper.fetchCurrentLocationLabel(context)
            locatingLive = false
            res.onSuccess { label ->
                liveLocationLabel = label
                liveLocationAtMillis = System.currentTimeMillis()
                onUpdateLiveLocation(label, silent)
            }.onFailure { err ->
                if (!silent) {
                    snackbarHostState.showSnackbar(
                        err.message ?: biText(
                            language,
                            "Turn on GPS to share live location",
                            "लाइव लोकेशन के लिए GPS चालू करें"
                        )
                    )
                }
            }
        }
    }

    val liveLocationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            captureAndPublishLiveLocation(silent = false)
        } else {
            scope.launch {
                snackbarHostState.showSnackbar(
                    biText(
                        language,
                        "Location permission is needed to share your live location with Admin",
                        "एडमिन को लाइव लोकेशन दिखाने के लिए लोकेशन अनुमति जरूरी है"
                    )
                )
            }
        }
    }

    LaunchedEffect(deliveryBoyEmail) {
        if (DeviceLocationHelper.hasLocationPermission(context)) {
            captureAndPublishLiveLocation(silent = true)
        }
    }

    val activeOrders = remember(orders) {
        orders.filter { !it.isFinalDeliveryDone() }
    }
    val completedOrders = remember(orders) {
        orders.filter { it.isFinalDeliveryDone() }
    }
    val returnedOrders = remember(completedOrders) {
        completedOrders.filter { it.hasReturnedItems() }
    }
    val displayedOrders = remember(selectedTab, showReturnedOnly, activeOrders, completedOrders, returnedOrders) {
        when (selectedTab) {
            0 -> activeOrders
            else -> if (showReturnedOnly) returnedOrders else completedOrders
        }
    }
    val selectedOrder = remember(orders, selectedOrderId) {
        selectedOrderId?.let { id -> orders.firstOrNull { it.id == id } }
    }
    val selectedSerialNumber = remember(displayedOrders, orders, selectedOrder) {
        if (selectedOrder == null) 0
        else {
            val idxInTab = displayedOrders.indexOfFirst { it.id == selectedOrder.id }
            if (idxInTab >= 0) idxInTab + 1 else (orders.indexOfFirst { it.id == selectedOrder.id } + 1).coerceAtLeast(1)
        }
    }

    // If an Admin/Staff deletes or reassigns the currently opened order to another Delivery Boy,
    // immediately close its detail view and notify the Delivery Boy.
    LaunchedEffect(orders, selectedOrderId) {
        val openId = selectedOrderId
        if (openId != null && orders.none { it.id == openId }) {
            selectedOrderId = null
            snackbarHostState.showSnackbar(
                biText(
                    language,
                    "Order was removed or reassigned to another Delivery Boy.",
                    "यह ऑर्डर हटा दिया गया है या दूसरे डिलीवरी बॉय को दे दिया गया है।"
                )
            )
        }
    }

    BackHandler(enabled = selectedOrder != null) {
        selectedOrderId = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colorScheme.surface
                ),
                navigationIcon = {
                    if (selectedOrder != null) {
                        IconButton(
                            onClick = { selectedOrderId = null },
                            modifier = Modifier.testTag("delivery_boy_detail_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = biText(language, "Back to party list", "पार्टी लिस्ट पर वापस जाएं")
                            )
                        }
                    }
                },
                title = {
                    if (selectedOrder != null) {
                        Column {
                            Text(
                                text = "$selectedSerialNumber. ${selectedOrder.partyName.ifBlank { selectedOrder.orderNumber }}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append(selectedOrder.orderNumber)
                                    if (selectedOrder.orderLocation.isNotBlank()) {
                                        append(" • ${selectedOrder.orderLocation}")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalShipping,
                                    contentDescription = biText(language, "Delivery Boy", "डिलीवरी बॉय"),
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = deliveryBoyName.ifBlank { biText(language, "Delivery Boy", "डिलीवरी बॉय") },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = deliveryBoyEmail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                },
                actions = {
                    LanguageSwitcherPill(onDarkBackground = false)
                    IconButton(
                        onClick = onRefreshSync,
                        modifier = Modifier.testTag("delivery_boy_sync_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = biText(language, "Sync", "सिंक")
                        )
                    }
                    if (selectedOrder == null) {
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("delivery_boy_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = biText(language, "Sign out", "साइन आउट"),
                                tint = semantic.danger
                            )
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 14.dp)
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                if (selectedOrder != null) {
                    // Dedicated full delivery detail screen when Delivery Boy clicks a Party Name
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "detail_${selectedOrder.id}") {
                            if (selectedOrder.isFinalDeliveryDone()) {
                                DeliveryBoyCompletedOrderCard(order = selectedOrder)
                            } else {
                                DeliveryBoyActiveOrderCard(
                                    order = selectedOrder,
                                    busy = busy,
                                    snackbarHostState = snackbarHostState,
                                    onSubmitDelivery = onSubmitDelivery
                                )
                            }
                        }
                    }
                } else {
                    // Foreground Live GPS Location Banner (visible to Admins in Delivery tab)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (liveLocationLabel.isNotBlank()) {
                            semantic.successContainer.copy(alpha = 0.65f)
                        } else {
                            colorScheme.primaryContainer.copy(alpha = 0.45f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (liveLocationLabel.isNotBlank()) {
                                semantic.success.copy(alpha = 0.40f)
                            } else {
                                colorScheme.primary.copy(alpha = 0.30f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delivery_boy_live_location_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = biText(language, "Live GPS", "लाइव GPS"),
                                tint = if (liveLocationLabel.isNotBlank()) semantic.success else colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (liveLocationLabel.isNotBlank()) {
                                        liveLocationLabel
                                    } else {
                                        biText(
                                            language,
                                            "Share live GPS location for Admin",
                                            "अपनी अभी की लोकेशन चालू करें"
                                        )
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (liveLocationAtMillis > 0L) {
                                    Text(
                                        text = biText(
                                            language,
                                            "Updated ${BdEntFormatter.formatDateTime(liveLocationAtMillis)}",
                                            "अपडेट समय: ${BdEntFormatter.formatDateTime(liveLocationAtMillis)}"
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    if (DeviceLocationHelper.hasLocationPermission(context)) {
                                        captureAndPublishLiveLocation(silent = false)
                                    } else {
                                        liveLocationPermissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    }
                                },
                                enabled = !locatingLive,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("delivery_boy_share_location_btn")
                            ) {
                                if (locatingLive) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = biText(language, "Update GPS", "लोकेशन लें"),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Compact summary strip (counts ONLY — never prices!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DeliveryTabPill(
                            selected = selectedTab == 0,
                            label = biText(language, "To Deliver (${activeOrders.size})", "देने वाले ऑर्डर (${activeOrders.size})"),
                            accentColor = colorScheme.primary,
                            onClick = { selectedTab = 0 },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("delivery_boy_tab_active")
                        )
                        DeliveryTabPill(
                            selected = selectedTab == 1,
                            label = biText(language, "Final Done (${completedOrders.size})", "पूरे हुए ऑर्डर (${completedOrders.size})"),
                            accentColor = semantic.success,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("delivery_boy_tab_completed")
                        )
                    }

                    // Separate Return filter chip when viewing Completed / Returned deliveries
                    if (selectedTab == 1 && returnedOrders.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = !showReturnedOnly,
                                onClick = { showReturnedOnly = false },
                                label = {
                                    Text(biText(language, "All Final (${completedOrders.size})", "सभी पूरे ऑर्डर (${completedOrders.size})"))
                                },
                                modifier = Modifier.testTag("delivery_boy_filter_all_final")
                            )
                            FilterChip(
                                selected = showReturnedOnly,
                                onClick = { showReturnedOnly = true },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.AssignmentReturn,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = semantic.danger
                                    )
                                },
                                label = {
                                    Text(biText(language, "Returned (${returnedOrders.size})", "वापस आया माल (${returnedOrders.size})"))
                                },
                                modifier = Modifier.testTag("delivery_boy_filter_returned")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (displayedOrders.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocalShipping,
                                        contentDescription = null,
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        text = if (selectedTab == 0) {
                                            biText(language, "No Deliveries Assigned Yet", "अभी कोई ऑर्डर नहीं मिला है")
                                        } else {
                                            biText(language, "No Completed Deliveries", "अभी कोई डिलीवरी पूरी नहीं हुई है")
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (selectedTab == 0) {
                                            biText(
                                                language,
                                                "Orders assigned to your Gmail by Admin will appear here automatically.",
                                                "जब एडमिन आपको कोई ऑर्डर देंगे, तो वह यहाँ अपने आप दिख जाएगा।"
                                            )
                                        } else {
                                            biText(
                                                language,
                                                "Completed & Returned deliveries appear here in View-Only mode.",
                                                "पूरी हुई और वापस आई डिलीवरी यहाँ सिर्फ देखने के लिए दिखेंगी।"
                                            )
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        // Clean numbered Party Name list (1. RAFIQ, 2. VINOD ...) — tap any party to open full details
                        Text(
                            text = biText(
                                language,
                                "Tap a Party Name to open delivery details",
                                "डिलीवरी डिटेल देखने के लिए पार्टी के नाम पर क्लिक करें"
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(displayedOrders, key = { _, order -> order.id }) { index, order ->
                                DeliveryPartyListCard(
                                    serialNumber = index + 1,
                                    order = order,
                                    onClick = { selectedOrderId = order.id }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeliveryPartyListCard(
    serialNumber: Int,
    order: Order,
    onClick: () -> Unit
) {
    val language = LocalAppLanguage.current
    val semantic = LocalBdEntColors.current
    val colorScheme = MaterialTheme.colorScheme
    val isDone = order.isFinalDeliveryDone()
    val hasReturn = order.hasReturnedItems()
    val itemCount = remember(order) { deliverableItemsForDeliveryBoy(order).size }

    val badgeColor = when {
        hasReturn -> semantic.danger
        isDone -> semantic.success
        else -> colorScheme.primary
    }
    val cardBorder = when {
        hasReturn -> semantic.danger.copy(alpha = 0.35f)
        isDone -> semantic.success.copy(alpha = 0.35f)
        else -> colorScheme.outlineVariant
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.dp, cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .testTag("delivery_party_row_$serialNumber")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = serialNumber.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "$serialNumber. ${order.partyName.ifBlank { order.orderNumber }}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = buildString {
                            append(order.orderNumber)
                            append(" • ")
                            append(biText(language, "$itemCount items", "$itemCount आइटम"))
                            if (order.orderLocation.isNotBlank()) {
                                append(" • ${order.orderLocation}")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isDone) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (hasReturn) semantic.dangerContainer else semantic.successContainer
                        ) {
                            Text(
                                text = if (hasReturn) {
                                    biText(language, "RETURN", "वापसी")
                                } else {
                                    biText(language, "DONE", "पूरा")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (hasReturn) semantic.danger else semantic.success,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(badgeColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = biText(language, "Open details", "डिटेल खोलें"),
                    tint = badgeColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun DeliveryTabPill(
    selected: Boolean,
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accentColor else colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = if (selected) null else BorderStroke(1.dp, colorScheme.outlineVariant),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Selects only dispatched items when any item is dispatched, otherwise all non-NotStock items
 * so the Delivery Boy sees strictly what they need to deliver.
 */
private fun deliverableItemsForDeliveryBoy(order: Order): List<Pair<Int, OrderLineItem>> {
    val dispatched = order.items.mapIndexedNotNull { idx, item ->
        if (order.isItemDispatched(item)) idx to item else null
    }
    if (dispatched.isNotEmpty()) return dispatched
    val nonNotStock = order.items.mapIndexedNotNull { idx, item ->
        if (!order.isItemNotStock(item)) idx to item else null
    }
    return nonNotStock.ifEmpty { order.items.mapIndexed { idx, item -> idx to item } }
}

@Composable
private fun DeliveryBoyActiveOrderCard(
    order: Order,
    busy: Boolean,
    snackbarHostState: SnackbarHostState,
    onSubmitDelivery: (
        order: Order,
        itemOutcomes: List<DeliveryItemOutcome>,
        proofType: DeliveryProofType,
        locationLabel: String,
        note: String,
        extraReturnItems: String,
        outsideTransportMode: String,
        biltyNumber: String,
        biltyLocation: String,
        busNumber: String,
        busDriverPhone: String,
        busLocation: String
    ) -> Unit
) {
    val language = LocalAppLanguage.current
    val semantic = LocalBdEntColors.current
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val isOutsideOrder = remember(order.id, order.orderLocation) { order.isOutsideOrder() }
    val deliverableItems = remember(order.id, order.items) {
        deliverableItemsForDeliveryBoy(order)
    }

    // Per-item draft state (Delivered vs Return + return qty + voice/text reason)
    val itemDrafts = remember(order.id) {
        mutableStateMapOf<Int, DeliveryItemDraft>()
    }

    var selectedProofType by remember(order.id) { mutableStateOf<DeliveryProofType?>(null) }
    var capturedLocation by remember(order.id) { mutableStateOf("") }
    var locationAttempted by remember(order.id) { mutableStateOf(false) }
    var capturingLocation by remember(order.id) { mutableStateOf(false) }
    var locationError by remember(order.id) { mutableStateOf<String?>(null) }
    var handoverNote by remember(order.id) { mutableStateOf("") }

    // Extra Return Item state (always at the very bottom)
    var extraReturnItems by remember(order.id) { mutableStateOf("") }

    // Outside Order manual transport details (Bilty OR Bus)
    var outsideMode by remember(order.id) { mutableStateOf(OutsideTransportMode.BILTY) }
    var biltyNumber by remember(order.id) { mutableStateOf("") }
    var biltyLocation by remember(order.id) { mutableStateOf("") }
    var busNumber by remember(order.id) { mutableStateOf("") }
    var busDriverPhone by remember(order.id) { mutableStateOf("") }
    var busLocation by remember(order.id) { mutableStateOf("") }

    // Speech-to-Text launcher for Return Item & Extra Return Item
    var pendingVoiceTarget by remember(order.id) { mutableStateOf<DeliveryVoiceTarget?>(null) }
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val target = pendingVoiceTarget
        pendingVoiceTarget = null
        if (result.resultCode == Activity.RESULT_OK && target != null) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotBlank()) {
                when (target) {
                    is DeliveryVoiceTarget.ReturnItem -> {
                        val idx = target.itemIndex
                        val item = order.items.getOrNull(idx)
                        val current = itemDrafts[idx] ?: DeliveryItemDraft(
                            returned = true,
                            returnQtyText = item?.let { BdEntFormatter.formatQty(it.quantity) }.orEmpty(),
                            returnReason = ""
                        )
                        val merged = if (current.returnReason.isBlank()) {
                            spoken
                        } else {
                            "${current.returnReason.trim()}, $spoken"
                        }.take(300)
                        itemDrafts[idx] = current.copy(returned = true, returnReason = merged)
                    }
                    DeliveryVoiceTarget.ExtraReturn -> {
                        extraReturnItems = if (extraReturnItems.isBlank()) {
                            spoken
                        } else {
                            "${extraReturnItems.trim()}\n$spoken"
                        }.take(360)
                    }
                }
            }
        }
    }

    fun startVoiceToText(target: DeliveryVoiceTarget, promptText: String) {
        pendingVoiceTarget = target
        val speechLocale = if (language == AppLanguage.HINDI) "hi-IN" else "en-IN"
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLocale)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, speechLocale)
            putExtra(RecognizerIntent.EXTRA_PROMPT, promptText)
        }
        try {
            voiceLauncher.launch(intent)
        } catch (_: Exception) {
            pendingVoiceTarget = null
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    biText(
                        language,
                        "Voice typing is not available on this phone. Please type instead.",
                        "इस फोन में बोलकर लिखने की सुविधा चालू नहीं है। कृपया हाथ से लिख दें।"
                    )
                )
            }
        }
    }

    fun triggerGpsCapture() {
        locationAttempted = true
        capturingLocation = true
        locationError = null
        coroutineScope.launch {
            val res = DeviceLocationHelper.fetchCurrentLocationLabel(context)
            capturingLocation = false
            res.onSuccess { label ->
                capturedLocation = label
                locationError = null
            }.onFailure { err ->
                locationError = err.message ?: biText(
                    language,
                    "GPS unavailable. Turn on Location or enter delivery area below.",
                    "GPS नहीं मिला। फोन की लोकेशन चालू करें या नीचे जगह का नाम लिख दें।"
                )
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            triggerGpsCapture()
        } else {
            locationAttempted = true
            locationError = biText(
                language,
                "Location permission denied. Allow Location permission or enter area below.",
                "लोकेशन की अनुमति नहीं मिली। अनुमति दें या नीचे जगह का नाम लिखें।"
            )
        }
    }

    // Determine whether all items are marked full return
    val allItemsFullReturned = deliverableItems.isNotEmpty() && deliverableItems.all { (idx, item) ->
        val draft = itemDrafts[idx] ?: DeliveryItemDraft()
        if (!draft.returned) {
            false
        } else {
            val parsedRet = draft.returnQtyText.toDoubleOrNull() ?: item.quantity
            parsedRet >= item.quantity - 0.0001
        }
    }
    val anyItemReturned = deliverableItems.any { (idx, _) ->
        itemDrafts[idx]?.returned == true
    } || extraReturnItems.isNotBlank()

    val effectiveProofType: DeliveryProofType? = if (allItemsFullReturned) {
        DeliveryProofType.RETURN_AND_LOCATION
    } else {
        selectedProofType
    }

    val outsideDetailsValid = if (!isOutsideOrder) {
        true
    } else {
        when (outsideMode) {
            OutsideTransportMode.BILTY -> biltyNumber.trim().isNotEmpty() && biltyLocation.trim().isNotEmpty()
            OutsideTransportMode.BUS -> busNumber.trim().isNotEmpty() &&
                busDriverPhone.trim().isNotEmpty() &&
                busLocation.trim().isNotEmpty()
        }
    }

    val manualOutsideLocation = if (isOutsideOrder) {
        when (outsideMode) {
            OutsideTransportMode.BILTY -> biltyLocation.trim()
            OutsideTransportMode.BUS -> busLocation.trim()
        }
    } else {
        ""
    }
    val effectiveLocation = capturedLocation.trim().ifBlank { manualOutsideLocation }
    val hasValidLocation = effectiveLocation.length >= 2
    val canSubmit = !busy && !capturingLocation && hasValidLocation && effectiveProofType != null && outsideDetailsValid

    val quickReturnReasons = remember(language) {
        listOf(
            biText(language, "Party Refused", "पार्टी ने मना किया"),
            biText(language, "Damaged", "माल खराब / टूटा है"),
            biText(language, "Wrong Item", "गलत माल आ गया"),
            biText(language, "Qty Issue", "गिनती कम / ज्यादा है")
        )
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.2.dp, colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("delivery_boy_active_order_${order.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: Party Name ONLY + Order # + Outside Badge + Call button (ZERO PRICES!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colorScheme.primaryContainer
                        ) {
                            Text(
                                text = order.orderNumber.ifBlank { "ORDER" },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (isOutsideOrder) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = semantic.warningContainer
                            ) {
                                Text(
                                    text = biText(language, "OUTSIDE ORDER", "बाहर का ऑर्डर"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.warning,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (anyItemReturned) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = semantic.dangerContainer
                            ) {
                                Text(
                                    text = biText(language, "RETURN", "वापसी"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.danger,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = order.partyName.ifBlank { biText(language, "Party", "पार्टी") },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = colorScheme.onSurface
                    )
                    if (order.orderLocation.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = order.orderLocation,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (order.transportName.isNotBlank()) {
                        Text(
                            text = biText(language, "Transport: ", "ट्रांसपोर्ट: ") + order.transportName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.primary
                        )
                    }
                    if (order.placedDateTimeMillis() > 0L) {
                        Text(
                            text = BdEntFormatter.formatDateTime(order.placedDateTimeMillis()),
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (order.partyMobile.isNotBlank()) {
                    Surface(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.partyMobile.trim()}"))
                                )
                            }
                        },
                        shape = CircleShape,
                        color = semantic.successContainer,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("delivery_boy_call_party_${order.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Call,
                                contentDescription = biText(language, "Call party", "पार्टी को फोन करें"),
                                tint = semantic.success,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.7f))

            // Items section: ONLY Item Name + Quantity/Unit + Manual Delivered / Return + Voice-to-Text
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Inventory2,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = biText(
                        language,
                        "Items (${deliverableItems.size}) — Tap Delivered or Return Item",
                        "देने वाला माल (${deliverableItems.size}) — माल दे दिया या वापस आया चुनें"
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                deliverableItems.forEach { (itemIndex, item) ->
                    val draft = itemDrafts[itemIndex] ?: DeliveryItemDraft(
                        returned = false,
                        returnQtyText = BdEntFormatter.formatQty(item.quantity),
                        returnReason = ""
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (draft.returned) {
                            semantic.dangerContainer.copy(alpha = 0.45f)
                        } else {
                            semantic.successContainer.copy(alpha = 0.35f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (draft.returned) semantic.danger.copy(alpha = 0.55f) else semantic.success.copy(alpha = 0.4f)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // ONLY Item Name + Quantity + Unit (STRICTLY NO PRICE!)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.productName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colorScheme.onSurface
                                    )
                                    if (item.description.isNotBlank()) {
                                        Text(
                                            text = item.description,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = colorScheme.surface
                                ) {
                                    Text(
                                        text = "${BdEntFormatter.formatQty(item.quantity)} ${item.unit.ifBlank { "Pcs" }}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            // Per-item Manual Delivered vs Return Item buttons (>= 48dp touch target)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    onClick = {
                                        itemDrafts[itemIndex] = draft.copy(returned = false)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (!draft.returned) semantic.success else colorScheme.surface,
                                    border = if (!draft.returned) null else BorderStroke(1.dp, colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("delivery_item_delivered_${order.id}_$itemIndex")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = if (!draft.returned) Color.White else semantic.success,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = biText(language, "Delivered", "माल दे दिया"),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (!draft.returned) Color.White else colorScheme.onSurface
                                        )
                                    }
                                }
                                Surface(
                                    onClick = {
                                        itemDrafts[itemIndex] = draft.copy(
                                            returned = true,
                                            returnQtyText = draft.returnQtyText.ifBlank {
                                                BdEntFormatter.formatQty(item.quantity)
                                            }
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (draft.returned) semantic.danger else colorScheme.surface,
                                    border = if (draft.returned) null else BorderStroke(1.dp, colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("delivery_item_return_${order.id}_$itemIndex")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.AssignmentReturn,
                                            contentDescription = null,
                                            tint = if (draft.returned) Color.White else semantic.danger,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = biText(language, "Return Item", "माल वापस आया"),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (draft.returned) Color.White else semantic.danger
                                        )
                                    }
                                }
                            }

                            // Inline Return Qty + Voice-to-Text + Return Text when marked Return Item
                            if (draft.returned) {
                                val retQtyVal = (draft.returnQtyText.toDoubleOrNull() ?: item.quantity)
                                    .coerceIn(0.0, item.quantity)
                                val deliveredPortion = maxOf(0.0, item.quantity - retQtyVal)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    // Prominent Voice-to-Text button so Delivery Boy can simply speak return details
                                    FilledTonalButton(
                                        onClick = {
                                            startVoiceToText(
                                                target = DeliveryVoiceTarget.ReturnItem(itemIndex),
                                                promptText = biText(
                                                    language,
                                                    "Speak return details for ${item.productName}",
                                                    "${item.productName} के बारे में बोलें (कितना व क्यों वापस आया)"
                                                )
                                            )
                                        },
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = semantic.danger.copy(alpha = 0.14f),
                                            contentColor = semantic.danger
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("delivery_item_voice_return_${order.id}_$itemIndex")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Mic,
                                            contentDescription = biText(language, "Speak return text", "बोलकर लिखें"),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = biText(
                                                language,
                                                "Speak Return Details (Voice to Text)",
                                                "बोलकर लिखें (माइक दबाकर बोलें)"
                                            ),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Text(
                                        text = biText(
                                            language,
                                            "Tap mic and speak if you don't want to type — your voice saves as text in this item.",
                                            "अगर टाइप करना नहीं आता तो माइक दबाकर बोलें — आपकी बात अपने आप लिखकर सेव हो जाएगी।"
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.onSurfaceVariant
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = draft.returnQtyText,
                                            onValueChange = { raw ->
                                                val clean = raw.filter { it.isDigit() || it == '.' }
                                                itemDrafts[itemIndex] = draft.copy(returnQtyText = clean)
                                            },
                                            label = {
                                                Text(biText(language, "Return Qty (${item.unit})", "कितना वापस आया (${item.unit})"))
                                            },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("delivery_item_return_qty_${order.id}_$itemIndex")
                                        )
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = biText(language, "Return:", "वापस:") +
                                                    " ${BdEntFormatter.formatQty(retQtyVal)} ${item.unit}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = semantic.danger
                                            )
                                            if (deliveredPortion > 0.0001) {
                                                Text(
                                                    text = biText(language, "Delivered:", "दे दिया:") +
                                                        " ${BdEntFormatter.formatQty(deliveredPortion)} ${item.unit}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = semantic.success
                                                )
                                            }
                                        }
                                    }

                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(quickReturnReasons) { reasonChip ->
                                            FilterChip(
                                                selected = draft.returnReason.equals(reasonChip, ignoreCase = true),
                                                onClick = {
                                                    itemDrafts[itemIndex] = draft.copy(returnReason = reasonChip)
                                                },
                                                label = { Text(reasonChip, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }

                                    OutlinedTextField(
                                        value = draft.returnReason,
                                        onValueChange = { text ->
                                            itemDrafts[itemIndex] = draft.copy(returnReason = text.take(300))
                                        },
                                        label = {
                                            Text(biText(language, "Return Note / Voice Text", "वापसी की बात (लिखें या बोलकर डालें)"))
                                        },
                                        minLines = 2,
                                        maxLines = 4,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("delivery_item_return_text_${order.id}_$itemIndex")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Outside Order Transport Details (Bilty Details OR Bus Details) — REQUIRED for Outside Orders
            if (isOutsideOrder) {
                HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.7f))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (outsideDetailsValid) {
                        semantic.successContainer.copy(alpha = 0.32f)
                    } else {
                        semantic.warningContainer.copy(alpha = 0.42f)
                    },
                    border = BorderStroke(
                        1.2.dp,
                        if (outsideDetailsValid) semantic.success.copy(alpha = 0.7f) else semantic.warning
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("delivery_outside_transport_card_${order.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalShipping,
                                contentDescription = null,
                                tint = if (outsideDetailsValid) semantic.success else semantic.warning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = biText(
                                    language,
                                    "Outside Order Details (Required)",
                                    "बाहर के ऑर्डर की जानकारी (ज़रूरी)"
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = colorScheme.onSurface
                            )
                        }

                        // Selector: Bilty Details vs Bus Details
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val biltySelected = outsideMode == OutsideTransportMode.BILTY
                            val busSelected = outsideMode == OutsideTransportMode.BUS

                            Surface(
                                onClick = { outsideMode = OutsideTransportMode.BILTY },
                                shape = RoundedCornerShape(12.dp),
                                color = if (biltySelected) colorScheme.primary else colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (biltySelected) colorScheme.primary else colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("delivery_outside_mode_bilty_${order.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = null,
                                        tint = if (biltySelected) Color.White else colorScheme.primary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = biText(language, "Bilty Details", "बिल्टी डालें"),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (biltySelected) Color.White else colorScheme.onSurface
                                    )
                                }
                            }

                            Surface(
                                onClick = { outsideMode = OutsideTransportMode.BUS },
                                shape = RoundedCornerShape(12.dp),
                                color = if (busSelected) colorScheme.primary else colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (busSelected) colorScheme.primary else colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("delivery_outside_mode_bus_${order.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DirectionsBus,
                                        contentDescription = null,
                                        tint = if (busSelected) Color.White else colorScheme.primary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = biText(language, "Bus Details", "बस की जानकारी"),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (busSelected) Color.White else colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        if (outsideMode == OutsideTransportMode.BILTY) {
                            OutlinedTextField(
                                value = biltyNumber,
                                onValueChange = { biltyNumber = it.take(60) },
                                label = {
                                    Text(biText(language, "Bilty Number *", "बिल्टी नंबर *"))
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("delivery_bilty_number_${order.id}")
                            )
                            OutlinedTextField(
                                value = biltyLocation,
                                onValueChange = { biltyLocation = it.take(120) },
                                label = {
                                    Text(biText(language, "Bilty / Transport Location *", "बिल्टी / ट्रांसपोर्ट लोकेशन *"))
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("delivery_bilty_location_${order.id}")
                            )
                        } else {
                            OutlinedTextField(
                                value = busNumber,
                                onValueChange = { busNumber = it.take(60) },
                                label = {
                                    Text(biText(language, "Bus Number *", "बस नंबर *"))
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("delivery_bus_number_${order.id}")
                            )
                            OutlinedTextField(
                                value = busDriverPhone,
                                onValueChange = { busDriverPhone = it.take(40) },
                                label = {
                                    Text(biText(language, "Driver Mobile Number *", "ड्राइवर का मोबाइल नंबर *"))
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("delivery_bus_driver_${order.id}")
                            )
                            OutlinedTextField(
                                value = busLocation,
                                onValueChange = { busLocation = it.take(120) },
                                label = {
                                    Text(biText(language, "Bus Location / Stand *", "बस लोकेशन / जगह *"))
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("delivery_bus_location_${order.id}")
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.7f))

            // Handover Option: Cash + Location OR Bill Sign + Location (auto Return + Location if all items returned)
            Text(
                text = biText(
                    language,
                    "Party Handover Option (Required)",
                    "पार्टी से क्या लिया (ज़रूरी)"
                ),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colorScheme.onSurface
            )

            if (allItemsFullReturned) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = semantic.dangerContainer,
                    border = BorderStroke(1.dp, semantic.danger.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.AssignmentReturn,
                            contentDescription = null,
                            tint = semantic.danger
                        )
                        Text(
                            text = biText(
                                language,
                                "All items marked Return — Return + Location will be recorded.",
                                "सारा माल वापस आया है — वापसी + लोकेशन सेव होगा।"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = semantic.danger
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val cashSelected = selectedProofType == DeliveryProofType.CASH_AND_LOCATION
                    val billSelected = selectedProofType == DeliveryProofType.BILL_SIGN_AND_LOCATION

                    Surface(
                        onClick = { selectedProofType = DeliveryProofType.CASH_AND_LOCATION },
                        shape = RoundedCornerShape(14.dp),
                        color = if (cashSelected) semantic.success else colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(
                            1.2.dp,
                            if (cashSelected) semantic.success else colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("delivery_mode_cash_${order.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Payments,
                                contentDescription = null,
                                tint = if (cashSelected) Color.White else semantic.success,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = biText(language, "Cash +\nLocation", "कैश लिया +\nलोकेशन"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (cashSelected) Color.White else colorScheme.onSurface
                            )
                        }
                    }

                    Surface(
                        onClick = { selectedProofType = DeliveryProofType.BILL_SIGN_AND_LOCATION },
                        shape = RoundedCornerShape(14.dp),
                        color = if (billSelected) colorScheme.primary else colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(
                            1.2.dp,
                            if (billSelected) colorScheme.primary else colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("delivery_mode_bill_sign_${order.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                tint = if (billSelected) Color.White else colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = biText(language, "Bill Sign +\nLocation", "बिल साइन +\nलोकेशन"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (billSelected) Color.White else colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Mandatory Location Capture Block
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (hasValidLocation) {
                    semantic.successContainer.copy(alpha = 0.55f)
                } else {
                    semantic.warningContainer.copy(alpha = 0.5f)
                },
                border = BorderStroke(
                    1.dp,
                    if (hasValidLocation) semantic.success else semantic.warning
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = null,
                                tint = if (hasValidLocation) semantic.success else semantic.warning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = biText(
                                    language,
                                    "Live Location (Mandatory)",
                                    "अभी की लोकेशन (ज़रूरी)"
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface
                            )
                        }
                        if (hasValidLocation) {
                            Text(
                                text = biText(language, "VERIFIED", "लोकेशन मिल गई"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = semantic.success
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (DeviceLocationHelper.hasLocationPermission(context)) {
                                triggerGpsCapture()
                            } else {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        enabled = !capturingLocation && !busy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("delivery_capture_location_${order.id}")
                    ) {
                        if (capturingLocation) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(biText(language, "Detecting GPS Location...", "लोकेशन ढूंढ रहे हैं..."))
                        } else {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (capturedLocation.isNotBlank()) {
                                    biText(language, "Refresh GPS Location", "लोकेशन फिर से लें")
                                } else {
                                    biText(language, "Capture Current GPS Location", "अभी की लोकेशन डालें")
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (effectiveLocation.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = semantic.success,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = effectiveLocation,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurface
                            )
                        }
                    }

                    if (locationError != null) {
                        Text(
                            text = locationError.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.danger
                        )
                    }

                    // Fallback manual location input shown after GPS attempt if GPS fix unavailable indoors
                    if (locationAttempted && !capturingLocation && (locationError != null || capturedLocation.trim().length < 2)) {
                        OutlinedTextField(
                            value = capturedLocation,
                            onValueChange = { capturedLocation = it.take(120) },
                            label = {
                                Text(biText(language, "Enter Delivery Area / Shop Location*", "दुकान या जगह का नाम लिखें*"))
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("delivery_manual_location_${order.id}")
                        )
                    }
                }
            }

            // Optional brief note (e.g., receiver name)
            OutlinedTextField(
                value = handoverNote,
                onValueChange = { handoverNote = it.take(100) },
                label = {
                    Text(biText(language, "Receiver Name / Note (optional)", "माल लेने वाले का नाम / नोट (ज़रूरी नहीं)"))
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Extra Return Item Column — ALWAYS AT THE VERY BOTTOM (just above Complete Final Delivery)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (extraReturnItems.isNotBlank()) {
                    semantic.dangerContainer.copy(alpha = 0.45f)
                } else {
                    colorScheme.surfaceVariant.copy(alpha = 0.45f)
                },
                border = BorderStroke(
                    1.1.dp,
                    if (extraReturnItems.isNotBlank()) semantic.danger.copy(alpha = 0.65f) else colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("delivery_extra_return_card_${order.id}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.AssignmentReturn,
                                contentDescription = null,
                                tint = semantic.danger,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = biText(
                                    language,
                                    "Extra Return Item (Optional)",
                                    "अलग से वापस आया माल (Extra Return)"
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = colorScheme.onSurface
                            )
                        }
                    }

                    Text(
                        text = biText(
                            language,
                            "If party returned any extra item outside this order list, write or speak it here.",
                            "अगर पार्टी ने इस ऑर्डर के अलावा कोई और माल वापस दिया हो, तो यहाँ लिखें या बोलकर डालें।"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant
                    )

                    FilledTonalButton(
                        onClick = {
                            startVoiceToText(
                                target = DeliveryVoiceTarget.ExtraReturn,
                                promptText = biText(
                                    language,
                                    "Speak extra returned item name and quantity",
                                    "अलग से वापस आए माल का नाम और गिनती बोलें"
                                )
                            )
                        },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = semantic.danger.copy(alpha = 0.14f),
                            contentColor = semantic.danger
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("delivery_extra_return_voice_${order.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = biText(language, "Speak extra return item", "बोलकर लिखें"),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = biText(
                                language,
                                "Speak Extra Return Item (Voice to Text)",
                                "बोलकर लिखें (माइक दबाएं)"
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedTextField(
                        value = extraReturnItems,
                        onValueChange = { extraReturnItems = it.take(360) },
                        label = {
                            Text(
                                biText(
                                    language,
                                    "Extra Return Item Name & Qty",
                                    "अलग से वापस आए माल की जानकारी"
                                )
                            )
                        },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delivery_extra_return_input_${order.id}")
                    )
                }
            }

            // Mandatory warning when location, proof mode, or outside Bilty/Bus details missing
            if (!hasValidLocation || effectiveProofType == null || !outsideDetailsValid) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = semantic.danger,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = when {
                            !outsideDetailsValid -> if (outsideMode == OutsideTransportMode.BILTY) {
                                biText(
                                    language,
                                    "Enter both Bilty Number and Location for this Outside Order.",
                                    "बाहर के ऑर्डर के लिए बिल्टी नंबर और लोकेशन दोनों लिखना ज़रूरी है।"
                                )
                            } else {
                                biText(
                                    language,
                                    "Enter Bus Number, Driver Number, and Location for this Outside Order.",
                                    "बस की जानकारी में बस नंबर, ड्राइवर का नंबर और लोकेशन तीनों लिखना ज़रूरी है।"
                                )
                            }
                            !hasValidLocation -> biText(
                                language,
                                "Location is mandatory — delivery cannot be completed without location.",
                                "लोकेशन डालना ज़रूरी है — बिना लोकेशन के डिलीवरी पूरी नहीं होगी।"
                            )
                            else -> biText(
                                language,
                                "Select Cash + Location or Bill Sign + Location to complete.",
                                "डिलीवरी पूरी करने के लिए कैश लिया या बिल साइन में से एक चुनें।"
                            )
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = semantic.danger
                    )
                }
            }

            Button(
                onClick = {
                    val mode = effectiveProofType ?: return@Button
                    val outcomes = deliverableItems.map { (idx, item) ->
                        val draft = itemDrafts[idx] ?: DeliveryItemDraft()
                        val retQty = if (draft.returned) {
                            (draft.returnQtyText.toDoubleOrNull() ?: item.quantity).coerceIn(0.0, item.quantity)
                        } else {
                            0.0
                        }
                        DeliveryItemOutcome(
                            itemIndex = idx,
                            returned = draft.returned,
                            returnedQty = retQty,
                            returnReason = draft.returnReason
                        )
                    }
                    onSubmitDelivery(
                        order,
                        outcomes,
                        mode,
                        effectiveLocation,
                        handoverNote.trim(),
                        extraReturnItems.trim(),
                        if (isOutsideOrder) outsideMode.code else "",
                        if (isOutsideOrder && outsideMode == OutsideTransportMode.BILTY) biltyNumber.trim() else "",
                        if (isOutsideOrder && outsideMode == OutsideTransportMode.BILTY) biltyLocation.trim() else "",
                        if (isOutsideOrder && outsideMode == OutsideTransportMode.BUS) busNumber.trim() else "",
                        if (isOutsideOrder && outsideMode == OutsideTransportMode.BUS) busDriverPhone.trim() else "",
                        if (isOutsideOrder && outsideMode == OutsideTransportMode.BUS) busLocation.trim() else ""
                    )
                },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (anyItemReturned) semantic.danger else semantic.success
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("delivery_submit_final_${order.id}")
            ) {
                Icon(
                    imageVector = if (anyItemReturned) Icons.AutoMirrored.Filled.AssignmentReturn else Icons.Default.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (allItemsFullReturned) {
                        biText(language, "Submit Return (Final Delivery)", "वापसी सेव करें (फाइनल डिलीवरी)")
                    } else if (anyItemReturned) {
                        biText(language, "Complete Final Delivery + Return", "फाइनल डिलीवरी + वापसी सेव करें")
                    } else {
                        biText(language, "Complete Final Delivery", "फाइनल डिलीवरी पूरी करें")
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun DeliveryBoyCompletedOrderCard(
    order: Order
) {
    val language = LocalAppLanguage.current
    val semantic = LocalBdEntColors.current
    val colorScheme = MaterialTheme.colorScheme
    val proof = order.deliveryProof()
    val returnedItems = remember(order.items) { order.returnedItemsWithIndex() }
    val hasAnyReturn = returnedItems.isNotEmpty() || proof?.hasExtraReturnItems() == true
    val deliveredItems = remember(order.items) {
        order.items.filter { !order.isItemReturned(it) && !order.isItemNotStock(it) }
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(
            1.2.dp,
            if (hasAnyReturn) semantic.danger.copy(alpha = 0.55f) else semantic.success.copy(alpha = 0.55f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("delivery_boy_completed_order_${order.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header with FINAL DELIVERY + optional RETURN badge (ZERO PRICES!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = semantic.successContainer
                    ) {
                        Text(
                            text = biText(language, "FINAL DELIVERY", "फाइनल डिलीवरी हो गई"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = semantic.success,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (hasAnyReturn) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = semantic.dangerContainer
                        ) {
                            Text(
                                text = biText(
                                    language,
                                    "RETURN",
                                    "वापसी"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = semantic.danger,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Text(
                    text = order.orderNumber,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurfaceVariant
                )
            }

            // Party Name ONLY (NO PRICE!)
            Text(
                text = order.partyName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = colorScheme.onSurface
            )

            // Proof summary (Cash / Bill Sign / Return + Location + Time + Outside Bilty/Bus details)
            if (proof != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = biText(language, proof.proofType.labelEn, proof.proofType.labelHi),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.primary
                        )
                        if (proof.location.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = semantic.success,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = proof.location,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurface
                                )
                            }
                        }
                        if (proof.hasOutsideTransportDetails()) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 2.dp),
                                color = colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                            when (proof.resolvedOutsideMode()) {
                                OutsideTransportMode.BILTY -> {
                                    Text(
                                        text = biText(language, "Bilty No: ", "बिल्टी नंबर: ") + proof.biltyNumber,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colorScheme.onSurface
                                    )
                                    if (proof.biltyLocation.isNotBlank()) {
                                        Text(
                                            text = biText(language, "Bilty Location: ", "बिल्टी लोकेशन: ") + proof.biltyLocation,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                OutsideTransportMode.BUS -> {
                                    Text(
                                        text = biText(language, "Bus No: ", "बस नंबर: ") + proof.busNumber,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colorScheme.onSurface
                                    )
                                    if (proof.busDriverPhone.isNotBlank()) {
                                        Text(
                                            text = biText(language, "Driver No: ", "ड्राइवर नंबर: ") + proof.busDriverPhone,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colorScheme.onSurface
                                        )
                                    }
                                    if (proof.busLocation.isNotBlank()) {
                                        Text(
                                            text = biText(language, "Bus Location: ", "बस लोकेशन: ") + proof.busLocation,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                null -> Unit
                            }
                        }
                        if (proof.completedAtMillis > 0L) {
                            Text(
                                text = BdEntFormatter.formatDateTime(proof.completedAtMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        if (proof.note.isNotBlank()) {
                            Text(
                                text = biText(language, "Note: ", "नोट: ") + proof.note,
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        if (proof.editedByName.isNotBlank()) {
                            Text(
                                text = biText(
                                    language,
                                    "Edited by Admin: ${proof.editedByName}",
                                    "एडमिन द्वारा सुधारा गया: ${proof.editedByName}"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Delivered items list (Name + Qty ONLY — NO PRICE!)
            if (deliveredItems.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = biText(language, "Delivered Items", "दिया गया माल"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = semantic.success
                    )
                    deliveredItems.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "• ${item.productName}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${BdEntFormatter.formatQty(item.quantity)} ${item.unit.ifBlank { "Pcs" }}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Separate Returned Items Box (Name + Returned Qty + Voice/Typed Reason — NO PRICE!)
            if (returnedItems.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.dangerContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, semantic.danger.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.AssignmentReturn,
                                contentDescription = null,
                                tint = semantic.danger,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = biText(language, "Returned Items", "वापस आया माल"),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = semantic.danger
                            )
                        }
                        returnedItems.forEach { (_, item) ->
                            val retQty = order.itemReturnedQty(item)
                            val delivPortion = maxOf(0.0, item.quantity - retQty)
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "• ${item.productName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = biText(language, "Ret:", "वापस:") +
                                            " ${BdEntFormatter.formatQty(retQty)} ${item.unit.ifBlank { "Pcs" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = semantic.danger
                                    )
                                }
                                if (delivPortion > 0.0001) {
                                    Text(
                                        text = biText(language, "Delivered:", "दे दिया:") +
                                            " ${BdEntFormatter.formatQty(delivPortion)} ${item.unit.ifBlank { "Pcs" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.success
                                    )
                                }
                                if (item.returnReason.isNotBlank()) {
                                    Text(
                                        text = biText(language, "Note: ", "लिखा हुआ: ") + item.returnReason,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Extra Return Item Box at bottom
            if (proof?.hasExtraReturnItems() == true) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.dangerContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, semantic.danger.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = biText(language, "Extra Return Item", "अलग से वापस आया माल"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = semantic.danger
                        )
                        Text(
                            text = proof.extraReturnItems,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurface
                        )
                    }
                }
            }

            // Strict View-Only lock notice — ZERO edit actions for Delivery Boy
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = biText(
                        language,
                        "View Only — Final Delivery locked. Only Main Admin & Admin can edit.",
                        "सिर्फ देखने के लिए — फाइनल डिलीवरी लॉक हो चुकी है। अब सिर्फ मेन एडमिन और एडमिन बदलाव कर सकते हैं।"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
