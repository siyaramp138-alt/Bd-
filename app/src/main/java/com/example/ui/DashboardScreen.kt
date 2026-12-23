package com.example.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RemoveShoppingCart
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AccessResolution
import com.example.data.AppNotificationItem
import com.example.data.BdEntFormatter
import com.example.data.BusinessFirm
import com.example.data.CompanyDetails
import com.example.data.CompanyDetailsStore
import com.example.data.LocalAppLanguage
import com.example.data.LocationGroupMetric
import com.example.data.Order
import com.example.data.OrderLocationGroup
import com.example.data.OrderStatus
import com.example.data.StaffRole
import com.example.data.bi
import com.example.data.biText
import com.example.data.buildOrderSplitFamilyMap
import com.example.data.localizedLabel
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalBdEntColors
import com.example.ui.theme.MonoCurrencyMedium
import com.example.viewmodel.BdEntUiState
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    state: BdEntUiState.Ready,
    access: AccessResolution.Authorized,
    companyDetails: CompanyDetails = CompanyDetails(),
    firmProfilesVersion: Int = 0,
    onSelectFirm: (BusinessFirm) -> Unit = {},
    onNewOrder: () -> Unit,
    onNewEstimate: () -> Unit,
    onNewPurchaseOrder: () -> Unit = {},
    onAddItem: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenItems: () -> Unit,
    onOpenPriceList: () -> Unit = {},
    onOpenLocationGroup: (OrderLocationGroup) -> Unit,
    onNewOrderForLocationGroup: (OrderLocationGroup) -> Unit,
    onOpenOrderInvoice: (Order) -> Unit,
    onOpenPendingOrders: () -> Unit = {},
    onOpenDispatchedOrders: () -> Unit = onOpenOrders,
    onOpenNotStockOrders: () -> Unit = onOpenOrders,
    onOpenReports: () -> Unit = {},
    onOpenTeamSettings: () -> Unit = {},
    onOpenSettingsMenu: () -> Unit = {},
    unreadNotificationCount: Int = 0,
    notifications: List<AppNotificationItem> = emptyList(),
    onMarkAllNotificationsRead: () -> Unit = {},
    onNotificationItemClick: (AppNotificationItem) -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onSyncNow: () -> Unit = {}
) {
    val semantic = LocalBdEntColors.current
    val lang = LocalAppLanguage.current
    val isDark = semantic.isDark
    val theme = LocalAppThemePreset.current
    val isAdmin = access.role == StaffRole.ADMIN
    val isBootstrapOwner = access.isBootstrapOwner
    val isMainAdmin = access.isMainAdmin
    val allowedGroups = access.allowedLocationGroups()
    val hasLocationAccess = isMainAdmin || allowedGroups.isNotEmpty()
    val canCreateOrder = (isMainAdmin || access.canCreateOrder) && hasLocationAccess
    val canCreateEstimate = (isMainAdmin || access.canCreateEstimate) && hasLocationAccess
    val canCreatePurchaseOrder = (isMainAdmin || access.canCreatePurchaseOrder) && hasLocationAccess
    val canCreateItem = isMainAdmin || access.canCreateItem

    val context = LocalContext.current
    val activeFirm = companyDetails.resolvedFirm()

    // Live details for all 3 firms (updates automatically when Main Admin uploads a firm logo)
    val allFirmDetails = remember(firmProfilesVersion, companyDetails) {
        BusinessFirm.entries.map { CompanyDetailsStore.loadFirm(context, it) }
    }
    val activeFirmDetails = remember(allFirmDetails, activeFirm, companyDetails) {
        allFirmDetails.firstOrNull { it.resolvedFirm() == activeFirm } ?: companyDetails
    }

    // Live device clock (ticks every 15s for real-time HH / mm / Day / Date)
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }
    val clockHour = remember(nowMillis) {
        SimpleDateFormat("HH", Locale.getDefault()).format(Date(nowMillis))
    }
    val clockMinute = remember(nowMillis) {
        SimpleDateFormat("mm", Locale.getDefault()).format(Date(nowMillis))
    }
    val clockDay = remember(nowMillis) {
        SimpleDateFormat("EEE", Locale.ENGLISH).format(Date(nowMillis))
    }
    val clockDayMonth = remember(nowMillis) {
        SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(nowMillis))
    }
    val clockYear = remember(nowMillis) {
        SimpleDateFormat("yyyy", Locale.getDefault()).format(Date(nowMillis))
    }

    // Optional signed-in Google account avatar bitmap (graceful monogram fallback offline)
    val userPhotoUrl = remember {
        runCatching { FirebaseAuth.getInstance().currentUser?.photoUrl?.toString().orEmpty() }.getOrDefault("")
    }
    val userAvatarBitmap by produceState<Bitmap?>(initialValue = null, key1 = userPhotoUrl) {
        if (userPhotoUrl.isNotBlank()) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    URL(userPhotoUrl).openStream().use { BitmapFactory.decodeStream(it) }
                }.getOrNull()
            }
        }
    }

    val allFirmOrders = remember(state.orders, activeFirm) {
        state.orders.filter { it.resolvedFirm(context) == activeFirm }
    }
    val dashboardSplitFamilyMap = remember(allFirmOrders) {
        buildOrderSplitFamilyMap(allFirmOrders.filterNot { it.isEstimate() || it.isPurchaseOrder() })
    }
    val firmOrders = remember(allFirmOrders, isAdmin) {
        if (isAdmin) allFirmOrders else allFirmOrders.filterNot { it.isSplitChildOrder() }
    }
    val confirmedOrders = remember(firmOrders) { firmOrders.filterNot { it.isEstimate() || it.isPurchaseOrder() } }
    val pendingOrdersCount = remember(confirmedOrders, dashboardSplitFamilyMap, isAdmin) {
        confirmedOrders.count { order ->
            val fam = if (!isAdmin) dashboardSplitFamilyMap[order.splitFamilyKey()] else null
            order.effectiveOrderStatus() == OrderStatus.PENDING ||
                order.strictPendingItemCount() > 0 ||
                (fam != null && fam.splitOrders.any { it.effectiveOrderStatus() == OrderStatus.PENDING || it.strictPendingItemCount() > 0 })
        }
    }
    val dispatchedOrdersCount = remember(confirmedOrders, dashboardSplitFamilyMap, isAdmin) {
        confirmedOrders.count { order ->
            val fam = if (!isAdmin) dashboardSplitFamilyMap[order.splitFamilyKey()] else null
            order.effectiveOrderStatus() == OrderStatus.DISPATCHED ||
                order.dispatchedItemCount() > 0 ||
                (fam != null && fam.splitOrders.any { it.effectiveOrderStatus() == OrderStatus.DISPATCHED || it.dispatchedItemCount() > 0 })
        }
    }
    val notStockOrdersCount = remember(confirmedOrders, dashboardSplitFamilyMap, isAdmin) {
        confirmedOrders.count { order ->
            val fam = if (!isAdmin) dashboardSplitFamilyMap[order.splitFamilyKey()] else null
            order.effectiveOrderStatus() == OrderStatus.NOT_STOCK ||
                order.notStockItemCount() > 0 ||
                (fam != null && fam.splitOrders.any { it.effectiveOrderStatus() == OrderStatus.NOT_STOCK || it.notStockItemCount() > 0 })
        }
    }

    val locationMetrics = remember(firmOrders, isMainAdmin, allowedGroups) {
        OrderLocationGroup.entries
            .filter { isMainAdmin || it in allowedGroups }
            .map { group ->
                val groupRecords = firmOrders.filter { it.resolvedLocationGroup() == group }
                val groupSaleOrders = groupRecords.filter { it.isSaleOrder() }
                LocationGroupMetric(
                    group = group,
                    orderCount = groupSaleOrders.size,
                    estimateCount = groupRecords.count { it.isEstimate() },
                    purchaseOrderCount = groupRecords.count { it.isPurchaseOrder() },
                    deliveryNoteCount = groupRecords.count { it.isDeliveryNote() },
                    totalValue = groupSaleOrders.sumOf { it.grandTotal }
                )
            }
    }
    val locationMetricByGroup = remember(locationMetrics) {
        locationMetrics.associateBy { it.group }
    }

    var quickSearchQuery by remember { mutableStateOf("") }
    val trimmedQuickQuery = quickSearchQuery.trim().lowercase(Locale.ROOT)
    val matchedQuickOrders = remember(firmOrders, trimmedQuickQuery) {
        if (trimmedQuickQuery.isEmpty()) emptyList()
        else firmOrders.filter { o ->
            o.partyName.lowercase(Locale.ROOT).contains(trimmedQuickQuery) ||
                o.orderNumber.lowercase(Locale.ROOT).contains(trimmedQuickQuery) ||
                o.orderLocation.lowercase(Locale.ROOT).contains(trimmedQuickQuery) ||
                o.items.any { it.productName.lowercase(Locale.ROOT).contains(trimmedQuickQuery) }
        }.take(6)
    }

    val roleLabel = remember(access, lang) {
        when {
            access.isBootstrapOwner || access.isMainAdmin -> biText(lang, "Main Admin", "मेन एडमिन")
            access.role == StaffRole.ADMIN -> biText(lang, "Admin", "एडमिन")
            else -> access.role.localizedLabel(lang)
        }
    }
    val designationLabel = remember(access, lang) {
        when {
            access.isBootstrapOwner || access.isMainAdmin -> biText(lang, "Main Admin / Operations", "मेन एडमिन / ऑपरेशंस")
            access.role == StaffRole.ADMIN -> biText(lang, "Admin / Operations", "एडमिन / ऑपरेशंस")
            else -> biText(lang, "${access.role.localizedLabel(lang)} • Staff", "${access.role.localizedLabel(lang)} • स्टाफ")
        }
    }
    val primaryLocationLabel = remember(isMainAdmin, allowedGroups, lang) {
        when {
            isMainAdmin || allowedGroups.size >= OrderLocationGroup.entries.size ->
                biText(lang, "Warehouse HQ", "वेयरहाउस मुख्यालय")
            allowedGroups.isNotEmpty() ->
                allowedGroups.first().localizedLabel(lang)
            else -> biText(lang, "Indore HQ", "इंदौर")
        }
    }

    var showQuickCreateMenu by remember { mutableStateOf(false) }

    val primaryInk = theme.lightInk
    val secondaryInk = theme.lightSubInk

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 10.dp, end = 12.dp, top = 10.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // =========================================================================
            // 1. LEFT VERTICAL FLOATING SOFT PEARL TASKBAR (with Active Firm Logo at bottom)
            // =========================================================================
            IosGlassCard(
                shape = RoundedCornerShape(30.dp),
                strong = true,
                elevation = 11.dp,
                modifier = Modifier
                    .width(58.dp)
                    .fillMaxHeight()
                    .testTag("dashboard_left_taskbar")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 10.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Top 4 Glowing Location Shortcut Buttons (Warehouse Local, Warehouse Outside, Counter Local, Counter Outside)
                        val locationTaskbarSpecs = listOf(
                            Triple(OrderLocationGroup.LOCAL_INDORE, Icons.Filled.Warehouse, Color(0xFF2563EB)),
                            Triple(OrderLocationGroup.OUT_OF_INDORE, Icons.Filled.LocalShipping, Color(0xFFF97316)),
                            Triple(OrderLocationGroup.SHOP_ORDER, Icons.Filled.Storefront, Color(0xFF10B981)),
                            Triple(OrderLocationGroup.COUNTER_OUTSIDE, Icons.Filled.Public, Color(0xFF8B5CF6))
                        )
                        locationTaskbarSpecs.forEach { (group, icon, glowColor) ->
                            val isAllowed = isMainAdmin || group in allowedGroups
                            if (isAllowed) {
                                val count = locationMetricByGroup[group]?.orderCount ?: 0
                                TaskbarGlowIconButton(
                                    icon = icon,
                                    contentDescription = group.localizedLabel(lang),
                                    glowColor = glowColor,
                                    badgeCount = count.takeIf { it > 0 },
                                    badgeBg = glowColor,
                                    isDark = isDark,
                                    onClick = { onOpenLocationGroup(group) },
                                    modifier = Modifier.testTag("dashboard_loc_group_${group.name.lowercase(Locale.ROOT)}")
                                )
                            }
                        }

                        // Subtle divider separating Locations & Quick Actions
                        Box(
                            modifier = Modifier
                                .padding(vertical = 2.dp)
                                .width(26.dp)
                                .height(1.dp)
                                .background(
                                    if (isDark) Color.White.copy(alpha = 0.14f)
                                    else Color(0xFFD2DCEB)
                                )
                        )

                        // Quick Action 1: New Order Cart
                        TaskbarGlowIconButton(
                            icon = Icons.Filled.ShoppingCart,
                            contentDescription = bi("New Order", "नया ऑर्डर"),
                            glowColor = if (isDark) Color(0xFF60A5FA) else Color(0xFF1E293B),
                            badgeCount = null,
                            isDark = isDark,
                            onClick = { if (canCreateOrder) onNewOrder() else onOpenOrders() },
                            modifier = Modifier.testTag("quick_new_order_button")
                        )

                        // Quick Action 2: Pending Orders Clock
                        TaskbarGlowIconButton(
                            icon = Icons.Filled.Schedule,
                            contentDescription = bi("Pending Orders", "पेंडिंग ऑर्डर"),
                            glowColor = Color(0xFFF59E0B),
                            badgeCount = pendingOrdersCount.takeIf { it > 0 },
                            badgeBg = Color(0xFFEA580C),
                            isDark = isDark,
                            onClick = onOpenPendingOrders,
                            modifier = Modifier.testTag("dashboard_pending_orders_card")
                        )

                        // Quick Action 3: Dispatched Truck
                        TaskbarGlowIconButton(
                            icon = Icons.Filled.LocalShipping,
                            contentDescription = bi("Dispatched Orders", "डिस्पैच ऑर्डर"),
                            glowColor = Color(0xFF0D9488),
                            badgeCount = dispatchedOrdersCount.takeIf { it > 0 },
                            badgeBg = Color(0xFF0D9488),
                            isDark = isDark,
                            onClick = onOpenDispatchedOrders,
                            modifier = Modifier.testTag("dashboard_dispatch_orders_card")
                        )

                        // Quick Action 4: Not Stock Box
                        TaskbarGlowIconButton(
                            icon = Icons.Filled.RemoveShoppingCart,
                            contentDescription = bi("Not Stock Orders", "नॉट स्टॉक ऑर्डर"),
                            glowColor = Color(0xFFEF4444),
                            badgeCount = notStockOrdersCount.takeIf { it > 0 },
                            badgeBg = Color(0xFFDC2626),
                            isDark = isDark,
                            onClick = onOpenNotStockOrders,
                            modifier = Modifier.testTag("dashboard_not_stock_orders_card")
                        )

                        // Quick Action 5: Notifications Bell
                        TaskbarGlowIconButton(
                            icon = Icons.Filled.Notifications,
                            contentDescription = bi("Notifications", "नोटिफिकेशन"),
                            glowColor = Color(0xFFF59E0B),
                            badgeCount = unreadNotificationCount.takeIf { it > 0 },
                            badgeBg = Color(0xFFEF4444),
                            isDark = isDark,
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("dashboard_notifications_bell")
                        )

                        // Quick Action 6: Colorful "+" Quick Create Menu
                        Box {
                            TaskbarGlowIconButton(
                                icon = Icons.Filled.Add,
                                contentDescription = bi("Quick Create", "नया बनाएं"),
                                glowColor = Color(0xFF8B5CF6),
                                badgeCount = null,
                                isDark = isDark,
                                onClick = { showQuickCreateMenu = true },
                                modifier = Modifier.testTag("dashboard_taskbar_plus_button")
                            )
                            DropdownMenu(
                                expanded = showQuickCreateMenu,
                                onDismissRequest = { showQuickCreateMenu = false }
                            ) {
                                if (canCreateOrder) {
                                    DropdownMenuItem(
                                        text = { Text(bi("New Sale Order", "नया सेल ऑर्डर")) },
                                        leadingIcon = {
                                            Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = Color(0xFF2563EB))
                                        },
                                        onClick = {
                                            showQuickCreateMenu = false
                                            onNewOrder()
                                        }
                                    )
                                }
                                if (canCreateEstimate) {
                                    DropdownMenuItem(
                                        text = { Text(bi("New Sale Estimate", "नया सेल एस्टीमेट")) },
                                        leadingIcon = {
                                            Icon(Icons.Filled.RequestQuote, contentDescription = null, tint = Color(0xFFF97316))
                                        },
                                        onClick = {
                                            showQuickCreateMenu = false
                                            onNewEstimate()
                                        }
                                    )
                                }
                                if (canCreatePurchaseOrder) {
                                    DropdownMenuItem(
                                        text = { Text(bi("New Proforma (PI)", "नया प्रोफॉर्मा (PI)")) },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Description, contentDescription = null, tint = Color(0xFF7C3AED))
                                        },
                                        onClick = {
                                            showQuickCreateMenu = false
                                            onNewPurchaseOrder()
                                        }
                                    )
                                }
                                if (canCreateItem) {
                                    DropdownMenuItem(
                                        text = { Text(bi("Add New Item", "नया आइटम जोड़ें")) },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Inventory2, contentDescription = null, tint = Color(0xFF059669))
                                        },
                                        onClick = {
                                            showQuickCreateMenu = false
                                            onAddItem()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(bi("View All Orders", "सभी ऑर्डर देखें")) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.ShoppingCart, contentDescription = null, tint = Color(0xFF334155))
                                    },
                                    onClick = {
                                        showQuickCreateMenu = false
                                        onOpenOrders()
                                    }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    // =========================================================================
                    // BOTTOM PINNED DYNAMIC ACTIVE FIRM LOGO (switches live with selected firm!)
                    // =========================================================================
                    val firmRingColor = when (activeFirm) {
                        BusinessFirm.BD_ENTERPRISES -> Color(0xFF16A34A)
                        BusinessFirm.SHARDA_SALES_CORPORATION -> Color(0xFFEA580C)
                        BusinessFirm.SHREE_NARAYAN_GROUP -> Color(0xFF2563EB)
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .shadow(
                                elevation = 8.dp,
                                shape = CircleShape,
                                ambientColor = firmRingColor.copy(alpha = 0.40f),
                                spotColor = firmRingColor.copy(alpha = 0.45f)
                            )
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(1.8.dp, firmRingColor.copy(alpha = 0.65f), CircleShape)
                            .clickable {
                                val firms = BusinessFirm.entries
                                val nextFirm = firms[(firms.indexOf(activeFirm) + 1) % firms.size]
                                onSelectFirm(nextFirm)
                            }
                            .testTag("dashboard_taskbar_active_firm_logo")
                    ) {
                        AnimatedContent(
                            targetState = activeFirmDetails,
                            transitionSpec = {
                                (fadeIn() + scaleIn(initialScale = 0.85f)) togetherWith
                                    (fadeOut() + scaleOut(targetScale = 0.85f))
                            },
                            label = "active_firm_logo_transition"
                        ) { details ->
                            FirmLogoAvatar(
                                firm = details.resolvedFirm(),
                                logoBase64 = details.logoBase64,
                                size = 40.dp,
                                circular = true
                            )
                        }
                    }
                }
            }

            // =========================================================================
            // 2. RIGHT MAIN CONTENT AREA (3 Firm Cards + Live Clock + Profile Card)
            // =========================================================================
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentPadding = PaddingValues(top = 2.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Top Row: 3 Raised Soft Pearl Brand Cards — Logo-Only View (BD | SSC | SNG)
                item(key = "dashboard_firm_cards_row") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_bhagwa_hero_card"),
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        allFirmDetails.forEach { details ->
                            val firm = details.resolvedFirm()
                            val isSelected = firm == activeFirm
                            val accent = when (firm) {
                                BusinessFirm.BD_ENTERPRISES -> Color(0xFF1B8A3D)
                                BusinessFirm.SHARDA_SALES_CORPORATION -> Color(0xFFEA580C)
                                BusinessFirm.SHREE_NARAYAN_GROUP -> Color(0xFF1565C0)
                            }
                            IosGlassCard(
                                shape = RoundedCornerShape(20.dp),
                                strong = true,
                                accentBorderColor = if (isSelected) accent else null,
                                tintOverlay = if (isSelected) accent.copy(alpha = if (isDark) 0.16f else 0.06f) else Color.Transparent,
                                elevation = if (isSelected) 11.dp else 7.dp,
                                onClick = { onSelectFirm(firm) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dashboard_firm_card_${firm.id}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isDark) Color.Transparent else Color.White)
                                        .padding(horizontal = 6.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    FirmLogoAvatar(
                                        firm = firm,
                                        logoBase64 = details.logoBase64,
                                        size = 66.dp
                                    )
                                    // Subtle active indicator pill under selected firm logo
                                    Box(
                                        modifier = Modifier
                                            .height(3.dp)
                                            .width(if (isSelected) 28.dp else 0.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(accent)
                                    )
                                }
                            }
                        }
                    }
                }

                // Middle Hero: Compact Profile Header (left) right beside Live Stacked Digital Clock (right)
                item(key = "dashboard_live_clock_block") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 4.dp)
                            .testTag("dashboard_live_clock"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Compact Profile Card (only Avatar + online dot + Name + Designation + Gmail)
                        IosGlassCard(
                            shape = RoundedCornerShape(18.dp),
                            strong = true,
                            elevation = 8.dp,
                            onClick = onOpenTeamSettings,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_profile_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                Box(modifier = Modifier.size(44.dp)) {
                                    val initials = remember(access.displayName) {
                                        access.displayName
                                            .trim()
                                            .split(" ")
                                            .filter { it.isNotBlank() }
                                            .take(2)
                                            .joinToString("") { it.first().uppercaseChar().toString() }
                                            .ifBlank { "BD" }
                                    }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(42.dp)
                                            .shadow(5.dp, CircleShape)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(Color(0xFF2563EB), Color(0xFF0EA5E9))
                                                )
                                            )
                                            .border(1.8.dp, Color.White, CircleShape)
                                    ) {
                                        if (userAvatarBitmap != null) {
                                            Image(
                                                bitmap = userAvatarBitmap!!.asImageBitmap(),
                                                contentDescription = access.displayName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text(
                                                text = initials,
                                                color = Color.White,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    }
                                    // Green online dot
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .offset(x = (-1).dp, y = (-1).dp)
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF22C55E))
                                            .border(1.8.dp, Color.White, CircleShape)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = access.displayName.ifBlank { bi("Workspace User", "यूज़र") },
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = primaryInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${bi("Designation", "पद")}: $designationLabel",
                                        fontSize = 9.8.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = secondaryInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Gmail: ${access.email}",
                                        fontSize = 9.8.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = secondaryInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Live Stacked Digital Clock + Vertical Midnight Day Pill + Live Date
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(end = 2.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy((-8).dp)
                            ) {
                                Text(
                                    text = clockHour,
                                    fontSize = 44.sp,
                                    lineHeight = 46.sp,
                                    fontWeight = FontWeight.Light,
                                    letterSpacing = 0.5.sp,
                                    color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF2A3444)
                                )
                                Text(
                                    text = clockMinute,
                                    fontSize = 44.sp,
                                    lineHeight = 46.sp,
                                    fontWeight = FontWeight.Light,
                                    letterSpacing = 0.5.sp,
                                    color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF2A3444)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .width(26.dp)
                                        .height(54.dp)
                                        .shadow(
                                            elevation = 7.dp,
                                            shape = RoundedCornerShape(50),
                                            ambientColor = Color(0xFF0F172A).copy(alpha = 0.38f),
                                            spotColor = Color(0xFF0F172A).copy(alpha = 0.42f)
                                        )
                                        .clip(RoundedCornerShape(50))
                                        .background(if (isDark) Color(0xFF2563EB) else Color(0xFF131926))
                                ) {
                                    Text(
                                        text = clockDay,
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.rotate(90f)
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = clockDayMonth,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = primaryInk
                                    )
                                    Text(
                                        text = clockYear,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = secondaryInk
                                    )
                                }
                            }
                        }
                    }
                }

                // Below the fold: Clean Quick Search Bar for instant order lookup
                item(key = "dashboard_quick_search_bar") {
                    OutlinedTextField(
                        value = quickSearchQuery,
                        onValueChange = { quickSearchQuery = it },
                        placeholder = {
                            Text(
                                text = bi("Quick search party, order #, item...", "पार्टी, ऑर्डर #, आइटम खोजें..."),
                                fontSize = 13.sp,
                                color = secondaryInk
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = Color(0xFF4B6D9B),
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            if (quickSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { quickSearchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = bi("Clear", "साफ़ करें"),
                                        tint = secondaryInk
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF1D4ED8),
                            unfocusedBorderColor = if (isDark) theme.darkCardBorder else Color(0xFFAEC0DA),
                            focusedContainerColor = if (isDark) theme.darkCardTop else Color.White,
                            unfocusedContainerColor = if (isDark) theme.darkSurface else Color(0xFFF4F8FE)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_quick_search_input")
                    )
                }

                if (trimmedQuickQuery.isNotEmpty()) {
                    if (matchedQuickOrders.isEmpty()) {
                        item(key = "dashboard_search_empty") {
                            IosGlassCard(
                                shape = RoundedCornerShape(16.dp),
                                elevation = 5.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = bi("No matching orders found.", "कोई मिलता-जुलता ऑर्डर नहीं मिला।"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = secondaryInk,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    } else {
                        items(matchedQuickOrders, key = { "dash_q_${it.id}" }) { order ->
                            IosGlassCard(
                                shape = RoundedCornerShape(16.dp),
                                elevation = 6.dp,
                                onClick = { onOpenOrderInvoice(order) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = order.partyName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = primaryInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${order.orderNumber} • ${order.orderLocation.ifBlank { order.effectiveOrderStatus().localizedLabel(lang) }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = secondaryInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = BdEntFormatter.formatInr(order.grandTotal),
                                        style = MonoCurrencyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = primaryInk
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskbarGlowIconButton(
    icon: ImageVector,
    contentDescription: String,
    glowColor: Color,
    badgeCount: Int?,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeBg: Color = glowColor
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(44.dp)
    ) {
        val shape = RoundedCornerShape(13.dp)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .shadow(
                    elevation = 8.dp,
                    shape = shape,
                    ambientColor = glowColor.copy(alpha = 0.45f),
                    spotColor = glowColor.copy(alpha = 0.55f),
                    clip = false
                )
                .clip(shape)
                .background(
                    if (isDark) {
                        Brush.linearGradient(
                            listOf(glowColor.copy(alpha = 0.30f), Color(0xFF1A2438))
                        )
                    } else {
                        Brush.linearGradient(
                            listOf(Color.White, glowColor.copy(alpha = 0.24f))
                        )
                    }
                )
                .border(
                    width = 1.2.dp,
                    color = if (isDark) glowColor.copy(alpha = 0.48f) else glowColor.copy(alpha = 0.32f),
                    shape = shape
                )
                .clickable(onClick = onClick)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = glowColor,
                modifier = Modifier.size(21.dp)
            )
        }
        if (badgeCount != null && badgeCount > 0) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 1.dp, y = (-1).dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(badgeBg)
                    .border(1.2.dp, Color.White, CircleShape)
            ) {
                Text(
                    text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                    color = Color.White,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 9.sp
                )
            }
        }
    }
}
