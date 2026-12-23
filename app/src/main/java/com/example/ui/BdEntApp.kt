package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.RequestQuote
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.RequestQuote
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import androidx.compose.runtime.rememberCoroutineScope
import com.example.data.AccessResolution
import com.example.data.AppLanguage
import com.example.data.AppNotificationItem
import com.example.data.BdEntFormatter
import com.example.data.BdEntNotificationHelper
import com.example.data.BdEntRepository
import com.example.data.BusinessFirm
import com.example.data.ChatRepository
import com.example.data.CompanyDetailsStore
import com.example.data.FirestoreDualBridge
import com.example.data.LocalAppLanguage
import com.example.data.LocalOnLanguageSelected
import com.example.data.NotificationCategory
import com.example.data.NotificationNavRequest
import com.example.data.Order
import com.example.data.OrderDocumentType
import com.example.data.OrderLocationGroup
import com.example.data.OrderRepository
import com.example.data.OrderStatus
import com.example.data.Party
import com.example.data.PartyCityResolver
import com.example.data.Product
import com.example.data.StaffRole
import com.example.data.bi
import com.example.data.biText
import com.example.data.buildEstimateStatusSummary
import com.example.data.buildOrderSplitFamilyMap
import com.example.data.isEmployeeNewItemFolder
import com.example.data.localizedLabel
import com.example.data.EMPLOYEE_NEW_ITEMS_FOLDER
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalBdEntColors
import com.example.viewmodel.BdEntUiState
import com.example.viewmodel.BdEntViewModel
import com.example.viewmodel.ChatUiState
import com.example.viewmodel.ChatViewModel
import com.example.viewmodel.OrderUiState
import com.example.viewmodel.OrderViewModel
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

private enum class BdEntTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val accentColor: Color,
    val testTag: String
) {
    DASHBOARD(R.string.tab_dashboard, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, Color(0xFF2563EB), "nav_dashboard"),
    ORDERS(R.string.tab_orders, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, Color(0xFFF97316), "nav_orders"),
    DELIVERY(R.string.tab_delivery, Icons.Rounded.LocalShipping, Icons.Outlined.LocalShipping, Color(0xFF10B981), "nav_delivery"),
    DAY_ANALYST(R.string.tab_day_analyst, Icons.Rounded.Assessment, Icons.Outlined.Assessment, Color(0xFF8B5CF6), "nav_day_analyst"),
    MORE(R.string.tab_more, Icons.Rounded.GridView, Icons.Outlined.GridView, Color(0xFFEC4899), "nav_more"),
    ESTIMATES(R.string.tab_estimates, Icons.Rounded.Description, Icons.Outlined.Description, Color(0xFFF26522), "nav_estimates"),
    PARTIES(R.string.tab_parties, Icons.Rounded.Groups, Icons.Outlined.Groups, Color(0xFF2563EB), "nav_parties"),
    STOCK(R.string.tab_items, Icons.Rounded.Inventory2, Icons.Outlined.Inventory2, Color(0xFFEA580C), "nav_stock"),
    PRICE_LIST(R.string.tab_price_list, Icons.Rounded.RequestQuote, Icons.Outlined.RequestQuote, Color(0xFFD97706), "nav_price_list"),
    BACKUP(R.string.tab_backup, Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, Color(0xFF7C3AED), "nav_backup"),
    PI(R.string.tab_pi, Icons.Rounded.ShoppingBag, Icons.Outlined.ShoppingBag, Color(0xFF0D9488), "nav_pi"),
    DELIVERED_ARCHIVE(R.string.tab_delivered_orders, Icons.Rounded.TaskAlt, Icons.Outlined.TaskAlt, Color(0xFF16A34A), "nav_delivered_archive")
}

private val MORE_MENU_TABS: Set<BdEntTab> = setOf(
    BdEntTab.ESTIMATES,
    BdEntTab.PARTIES,
    BdEntTab.STOCK,
    BdEntTab.PRICE_LIST,
    BdEntTab.BACKUP,
    BdEntTab.PI,
    BdEntTab.DELIVERED_ARCHIVE
)

private data class OrderNotificationDigest(
    val documentType: String,
    val status: String,
    val grandTotal: Double,
    val itemCount: Int,
    val deliveredItemCount: Int
)

private data class CatalogItemDigest(
    val name: String,
    val rate: Double,
    val category: String,
    val subGroup: String
)

@Composable
fun BdEntWorkspace(
    user: FirebaseUser,
    access: AccessResolution.Authorized,
    pendingNotificationNav: NotificationNavRequest? = null,
    onNotificationNavConsumed: () -> Unit = {},
    onRefreshAccess: () -> Unit = {},
    onSignOut: () -> Unit
) {
    val isAdmin = access.role == StaffRole.ADMIN
    val isBootstrapOwner = access.isBootstrapOwner
    val isMainAdmin = access.isMainAdmin
    val allowedLocationGroups = remember(access) { access.allowedLocationGroups() }
    val hasLocationAccess = isMainAdmin || allowedLocationGroups.isNotEmpty()
    val canCreateOrder = (isMainAdmin || access.canCreateOrder) && hasLocationAccess
    val canCreateEstimate = (isMainAdmin || access.canCreateEstimate) && hasLocationAccess
    val canCreatePurchaseOrder = (isMainAdmin || access.canCreatePurchaseOrder) && hasLocationAccess
    val canDeliverOrder = isMainAdmin || access.canDeliverOrder
    val canCreateItem = isMainAdmin || access.canCreateItem
    val canViewPriceList = isMainAdmin || access.canViewPriceList
    val canDelete = isMainAdmin
    val workspaceContext = LocalContext.current
    val workspaceScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    DisposableEffect(user.uid, access.role, canViewPriceList, isMainAdmin) {
        com.example.data.PrimaryDataStore.startRealtimeSession(
            context = workspaceContext,
            uid = user.uid,
            role = access.role,
            canViewPriceList = canViewPriceList,
            isMainAdmin = isMainAdmin
        )
        onDispose {
            com.example.data.PrimaryDataStore.stopRealtimeSession()
        }
    }

    val orderViewModel: OrderViewModel = viewModel(
        key = "${user.uid}_${access.role.name}_${isMainAdmin}_${canDeliverOrder}_${canDelete}_orders",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                OrderViewModel(
                    orderRepository = OrderRepository(app),
                    currentRole = access.role,
                    isMainAdmin = isMainAdmin,
                    canDeliverOrder = canDeliverOrder,
                    canDelete = canDelete
                )
            }
        }
    )

    val isOrderBusy by orderViewModel.busy.collectAsStateWithLifecycle()

    LaunchedEffect(orderViewModel) {
        orderViewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Dedicated, Strictly Restricted Delivery Boy Workspace (Defaults to simple everyday Hindi; Zero Prices)
    if (access.role == StaffRole.DELIVERY_BOY) {
        val deliveryOrdersState by orderViewModel.uiState.collectAsStateWithLifecycle()
        val assignedOrders = (deliveryOrdersState as? OrderUiState.Ready)?.orders.orEmpty()
        val deliveryFirebaseLive by com.example.data.PrimaryDataStore.firebaseLive.collectAsStateWithLifecycle()
        val deliveryFirebaseError by com.example.data.PrimaryDataStore.lastFirebaseError.collectAsStateWithLifecycle()
        val deliverySyncStatus by com.example.data.PrimaryDataStore.syncStatus.collectAsStateWithLifecycle()
        val deliveryLifecycleOwner = LocalLifecycleOwner.current
        var deliveryBoyLanguage by rememberSaveable(user.uid) { mutableStateOf(AppLanguage.HINDI) }
        var manualSyncRunning by remember { mutableStateOf(false) }

        DisposableEffect(deliveryLifecycleOwner, user.uid) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    com.example.data.PrimaryDataStore.refreshOrdersFromServerAsync(force = true)
                }
            }
            deliveryLifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                deliveryLifecycleOwner.lifecycle.removeObserver(observer)
            }
        }

        // Foreground safety-net poll in case a mobile network switches towers or stalls the Firestore socket
        LaunchedEffect(user.uid) {
            while (true) {
                kotlinx.coroutines.delay(25_000L)
                com.example.data.PrimaryDataStore.refreshOrdersFromServerAsync(force = true)
            }
        }

        CompositionLocalProvider(
            LocalAppLanguage provides deliveryBoyLanguage,
            LocalOnLanguageSelected provides { deliveryBoyLanguage = it }
        ) {
            DeliveryBoyScreen(
                deliveryBoyName = access.displayName,
                deliveryBoyEmail = access.email,
                orders = assignedOrders,
                busy = isOrderBusy,
                firebaseLive = deliveryFirebaseLive,
                firebaseError = deliveryFirebaseError,
                isSyncing = manualSyncRunning || deliverySyncStatus == com.example.data.CloudSyncStatus.SYNCING_CHANGES ||
                    deliverySyncStatus == com.example.data.CloudSyncStatus.CONNECTING,
                snackbarHostState = snackbarHostState,
                onRefreshSync = {
                    if (!manualSyncRunning) {
                        manualSyncRunning = true
                        workspaceScope.launch {
                            val result = com.example.data.PrimaryDataStore.syncBothClouds(forceFullPull = true)
                            manualSyncRunning = false
                            result.onFailure { err ->
                                snackbarHostState.showSnackbar(
                                    err.message?.takeIf { it.isNotBlank() } ?: biText(
                                        deliveryBoyLanguage,
                                        "Sync failed. Check internet and try again.",
                                        "सिंक नहीं हो पाया। इंटरनेट जांचकर फिर कोशिश करें।"
                                    )
                                )
                            }
                        }
                    }
                    orderViewModel.retrySync()
                },
                onUpdateLiveLocation = { locationLabel, silent ->
                    orderViewModel.updateDeliveryBoyLiveLocation(locationLabel, silent)
                },
                onSubmitDelivery = { order, itemOutcomes, proofType, locationLabel, note, extraReturnItems, outsideMode, biltyNo, biltyLoc, busNo, busDriver, busLoc ->
                    orderViewModel.submitDeliveryBoyCompletion(
                        order = order,
                        itemOutcomes = itemOutcomes,
                        proofType = proofType,
                        locationLabel = locationLabel,
                        note = note,
                        extraReturnItems = extraReturnItems,
                        outsideTransportMode = outsideMode,
                        biltyNumber = biltyNo,
                        biltyLocation = biltyLoc,
                        busNumber = busNo,
                        busDriverPhone = busDriver,
                        busLocation = busLoc
                    )
                },
                onSignOut = onSignOut
            )
        }
        return
    }

    val viewModel: BdEntViewModel = viewModel(
        key = "${user.uid}_${access.role.name}_${isBootstrapOwner}_${isMainAdmin}_${canDeliverOrder}_${canCreateItem}_${canViewPriceList}_${canDelete}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                BdEntViewModel(
                    repository = BdEntRepository(app),
                    currentRole = access.role,
                    isBootstrapOwner = isBootstrapOwner,
                    isMainAdmin = isMainAdmin,
                    canDeliverOrder = canDeliverOrder,
                    canCreateItem = canCreateItem,
                    canViewPriceList = canViewPriceList,
                    canDelete = canDelete,
                    initialAllowedLocationGroups = allowedLocationGroups
                )
            }
        }
    )

    val chatViewModel: ChatViewModel = viewModel(
        key = "${user.uid}_${access.role.name}_chat",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                ChatViewModel(
                    chatRepository = ChatRepository(app),
                    currentUid = user.uid,
                    senderDisplayName = access.displayName,
                    senderRole = access.role,
                    appContext = app
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val deletedEntries by viewModel.deletedEntries.collectAsStateWithLifecycle()
    val chatUiState by chatViewModel.uiState.collectAsStateWithLifecycle()
    val orderChatUiState by chatViewModel.orderChatUiState.collectAsStateWithLifecycle()
    val isChatSending by chatViewModel.sending.collectAsStateWithLifecycle()
    val unreadChatCount = (chatUiState as? ChatUiState.Ready)?.unreadCount ?: 0
    val orderChatCounts = remember(chatUiState) {
        (chatUiState as? ChatUiState.Ready)?.messages.orEmpty()
            .filter { it.isOrderChatMessage() }
            .groupingBy { it.orderId }
            .eachCount()
    }
    val orderChatUnseenCounts = remember(chatUiState, user.uid) {
        (chatUiState as? ChatUiState.Ready)?.messages.orEmpty()
            .filter { it.isOrderChatMessage() && it.isUnseenFor(user.uid) }
            .groupingBy { it.orderId }
            .eachCount()
    }
    val isMainBusy by viewModel.busy.collectAsStateWithLifecycle()
    val masterImportProgress by viewModel.masterImportProgress.collectAsStateWithLifecycle()
    val partyImportProgress by viewModel.partyImportProgress.collectAsStateWithLifecycle()
    val isBusy = isMainBusy || isOrderBusy

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(chatViewModel) {
        chatViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    var companyDetails by remember { mutableStateOf(CompanyDetailsStore.load(context)) }
    var orderFirmTick by remember { mutableLongStateOf(0L) }
    val firmProfilesVersion by FirestoreDualBridge.firmProfilesVersion.collectAsStateWithLifecycle()
    LaunchedEffect(firmProfilesVersion) {
        if (firmProfilesVersion > 0) {
            companyDetails = CompanyDetailsStore.load(context)
            orderFirmTick++
        }
    }
    var currentTab by rememberSaveable { mutableStateOf(BdEntTab.DASHBOARD) }

    // Full-screen Sub-routes
    var showCreateOrder by rememberSaveable { mutableStateOf(false) }
    var showReportsScreen by rememberSaveable { mutableStateOf(false) }
    var showChatRoom by rememberSaveable { mutableStateOf(false) }
    var chattingOrderId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingOrderId by rememberSaveable { mutableStateOf<String?>(null) }
    var createDocumentTypeRaw by rememberSaveable { mutableStateOf(OrderDocumentType.ORDER.name) }
    var prefilledOrderLocation by rememberSaveable { mutableStateOf("") }
    var prefilledOrderProducts by remember { mutableStateOf<List<Product>>(emptyList()) }
    var ordersTypeFilterRaw by rememberSaveable { mutableStateOf<String?>(null) }
    var ordersLocationGroupRaw by rememberSaveable { mutableStateOf<String?>(null) }
    var ordersStatusFilterRaw by rememberSaveable { mutableStateOf<String?>(null) }
    var ordersPendingItemsMode by rememberSaveable { mutableStateOf(false) }
    var viewingInvoiceOrderId by rememberSaveable { mutableStateOf<String?>(null) }
    var invoiceStartPendingOnly by rememberSaveable { mutableStateOf(false) }

    // Reusable Dialog States
    var showPartyDialog by remember { mutableStateOf(false) }
    var editingParty by remember { mutableStateOf<Party?>(null) }
    var prefilledPartyCity by remember { mutableStateOf("") }
    var lastCreatedPartyId by remember { mutableStateOf<String?>(null) }
    var showProductDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var prefilledProductGroup by remember { mutableStateOf("") }
    var prefilledProductSubGroup by remember { mutableStateOf("") }

    val canCreateAnyOrderDoc = canCreateOrder || canCreateEstimate || canCreatePurchaseOrder
    fun openCreateOrderWithProducts(selectedProducts: List<Product>) {
        if (selectedProducts.isEmpty() || !canCreateAnyOrderDoc) return
        createDocumentTypeRaw = when {
            canCreateOrder -> OrderDocumentType.ORDER.name
            canCreateEstimate -> OrderDocumentType.ESTIMATE.name
            else -> OrderDocumentType.PURCHASE_ORDER.name
        }
        editingOrderId = null
        prefilledOrderLocation = ""
        prefilledOrderProducts = selectedProducts
        showCreateOrder = true
    }

    var showMoreMenuSheet by remember { mutableStateOf(false) }

    val primaryNavTabs = remember {
        listOf(
            BdEntTab.DASHBOARD,
            BdEntTab.ORDERS,
            BdEntTab.DELIVERY,
            BdEntTab.DAY_ANALYST,
            BdEntTab.MORE
        )
    }

    LaunchedEffect(isMainAdmin, isAdmin, canViewPriceList) {
        if ((currentTab == BdEntTab.PRICE_LIST && !isMainAdmin && !canViewPriceList) ||
            (currentTab == BdEntTab.ESTIMATES && !isAdmin) ||
            currentTab == BdEntTab.MORE
        ) {
            currentTab = BdEntTab.DASHBOARD
        }
    }

    BackHandler(
        enabled = !showCreateOrder &&
            !showReportsScreen &&
            !showChatRoom &&
            chattingOrderId == null &&
            viewingInvoiceOrderId == null &&
            currentTab != BdEntTab.DASHBOARD
    ) {
        currentTab = BdEntTab.DASHBOARD
    }

    LaunchedEffect(allowedLocationGroups, isMainAdmin, isAdmin) {
        viewModel.setAllowedLocationGroups(allowedLocationGroups)
        val currentLocFilter = OrderLocationGroup.fromRaw(ordersLocationGroupRaw)
        if (!isMainAdmin && currentLocFilter != null && currentLocFilter !in allowedLocationGroups) {
            ordersLocationGroupRaw = null
        }
    }

    val readyState = uiState as? BdEntUiState.Ready
    val activeDeliveryBoys = remember(readyState?.staff) {
        readyState?.staff.orEmpty().filter { it.active && it.resolvedRole() == StaffRole.DELIVERY_BOY }
    }
    LaunchedEffect(
        readyState != null,
        isAdmin,
        readyState?.syncState?.firebaseLive,
        readyState?.syncState?.isQuotaExceeded
    ) {
        if (readyState != null && isAdmin && !readyState.syncState.isQuotaExceeded && readyState.syncState.firebaseLive) {
            viewModel.autoTriggerMasterImportIfNeeded(context)
            viewModel.autoTriggerPartyImportIfNeeded(context)
        }
    }
    val rawOrdersList = readyState?.orders.orEmpty()
    val currentOrdersList = remember(rawOrdersList, isMainAdmin, isAdmin, allowedLocationGroups) {
        when {
            isMainAdmin -> rawOrdersList
            isAdmin -> rawOrdersList.filter { order ->
                val group = order.resolvedLocationGroup()
                if (group != null) {
                    group in allowedLocationGroups
                } else {
                    allowedLocationGroups.size >= OrderLocationGroup.entries.size
                }
            }
            // Employee orders are already strictly scoped by OrderRepository to their own orders + split/delivered parts
            else -> rawOrdersList
        }
    }
    val existingTransports = remember(readyState?.parties, currentOrdersList) {
        (
            readyState?.parties.orEmpty().map { it.transportName.trim() } +
                currentOrdersList.map { it.transportName.trim() }
            )
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
    }

    val existingPartyCities = remember(readyState?.parties) {
        readyState?.parties.orEmpty()
            .map { it.effectiveCity() }
            .filter { it.isNotBlank() && !it.equals(PartyCityResolver.OTHER_CITY, ignoreCase = true) }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
    }

    // --- LIVE & CLOSED-APP BACKGROUND NOTIFICATIONS (Orders, Sale Estimates, PI, Chat, Items & Price List) ---
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var alertsEnabled by remember { mutableStateOf(BdEntNotificationHelper.isAlertsEnabled(context)) }
    var systemNotifPermissionGranted by remember {
        mutableStateOf(BdEntNotificationHelper.hasSystemPermission(context))
    }
    var notificationsList by remember(user.uid) {
        mutableStateOf(BdEntNotificationHelper.loadNotificationHistory(context, user.uid))
    }
    var lastBackgroundSyncMillis by remember(user.uid) {
        mutableLongStateOf(BdEntNotificationHelper.getLastBackgroundSyncMillis(context, user.uid))
    }
    val unreadNotificationCount = remember(notificationsList) {
        notificationsList.count { !it.isRead }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, user.uid) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                systemNotifPermissionGranted = BdEntNotificationHelper.hasSystemPermission(context)
                notificationsList = BdEntNotificationHelper.loadNotificationHistory(context, user.uid)
                lastBackgroundSyncMillis = BdEntNotificationHelper.getLastBackgroundSyncMillis(context, user.uid)
                com.example.data.PrimaryDataStore.refreshOrdersFromServerAsync()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        systemNotifPermissionGranted = granted || BdEntNotificationHelper.hasSystemPermission(context)
        if (systemNotifPermissionGranted) {
            if (alertsEnabled) {
                BdEntNotificationHelper.scheduleBackgroundNotifications(context)
            }
            viewModel.emitMessage(
                biText(
                    lang,
                    "Notifications enabled (even when app is closed)",
                    "नोटिफिकेशन चालू हो गए (ऐप बंद होने पर भी मिलेंगे)"
                )
            )
        }
    }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            systemNotifPermissionGranted = BdEntNotificationHelper.hasSystemPermission(context)
        }
    }

    LaunchedEffect(user.uid, alertsEnabled) {
        BdEntNotificationHelper.ensureChannels(context)
        systemNotifPermissionGranted = BdEntNotificationHelper.hasSystemPermission(context)
        if (alertsEnabled) {
            BdEntNotificationHelper.scheduleBackgroundNotifications(context)
        } else {
            BdEntNotificationHelper.cancelBackgroundNotifications(context)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !systemNotifPermissionGranted &&
            !BdEntNotificationHelper.wasPermissionAsked(context)
        ) {
            BdEntNotificationHelper.markPermissionAsked(context)
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun recordAndDispatchNotification(
        id: String,
        category: NotificationCategory,
        channelId: String,
        title: String,
        body: String,
        targetTab: String,
        targetOrderId: String? = null,
        timestampMillis: Long = System.currentTimeMillis(),
        postSystemAlert: Boolean = true
    ) {
        val newItem = AppNotificationItem(
            id = id,
            category = category,
            title = title,
            body = body,
            timestampMillis = timestampMillis,
            targetTab = targetTab,
            targetOrderId = targetOrderId,
            isRead = false
        )
        val updated = (listOf(newItem) + notificationsList.filterNot { it.id == id }).take(60)
        notificationsList = updated
        BdEntNotificationHelper.saveNotificationHistory(context, user.uid, updated)
        if (postSystemAlert && alertsEnabled) {
            BdEntNotificationHelper.postSystemNotification(
                context = context,
                channelId = channelId,
                title = title,
                body = body,
                targetTab = targetTab,
                targetOrderId = targetOrderId
            )
        }
    }

    // Handle notification tap deep-link routing
    LaunchedEffect(pendingNotificationNav) {
        val req = pendingNotificationNav ?: return@LaunchedEffect
        when (req.targetTab) {
            BdEntNotificationHelper.TAB_CHAT -> {
                chattingOrderId = null
                viewingInvoiceOrderId = null
                showCreateOrder = false
                showReportsScreen = false
                showChatRoom = true
            }
            BdEntNotificationHelper.TAB_ORDER_CHAT -> {
                showChatRoom = false
                showCreateOrder = false
                showReportsScreen = false
                currentTab = BdEntTab.ORDERS
                if (!req.targetOrderId.isNullOrBlank()) {
                    chattingOrderId = req.targetOrderId
                } else {
                    showChatRoom = true
                }
            }
            BdEntNotificationHelper.TAB_ORDERS -> {
                showChatRoom = false
                chattingOrderId = null
                showCreateOrder = false
                showReportsScreen = false
                currentTab = BdEntTab.ORDERS
                if (!req.targetOrderId.isNullOrBlank()) {
                    invoiceStartPendingOnly = false
                    viewingInvoiceOrderId = req.targetOrderId
                }
            }
            BdEntNotificationHelper.TAB_STOCK -> {
                showChatRoom = false
                chattingOrderId = null
                viewingInvoiceOrderId = null
                currentTab = BdEntTab.STOCK
            }
            BdEntNotificationHelper.TAB_PARTIES -> {
                showChatRoom = false
                chattingOrderId = null
                viewingInvoiceOrderId = null
                currentTab = BdEntTab.PARTIES
            }
        }
        onNotificationNavConsumed()
    }

    // 1. Live Orders / Sale Estimates / PI / Delivery Note Watcher
    val knownOrderDigests = remember(user.uid) { mutableMapOf<String, OrderNotificationDigest>() }
    var ordersSeeded by remember(user.uid) { mutableStateOf(false) }

    LaunchedEffect(readyState != null, currentOrdersList) {
        if (readyState == null) return@LaunchedEffect
        val latestOrderTs = currentOrdersList.maxOfOrNull { order ->
            maxOf(
                order.updatedAt?.toDate()?.time ?: 0L,
                order.createdAt?.toDate()?.time ?: 0L,
                order.orderDateMillis
            )
        } ?: 0L

        if (!ordersSeeded) {
            val prevSeenOrderMs = BdEntNotificationHelper.getLastSeenOrderMillis(context, user.uid)
            currentOrdersList.forEach { order ->
                knownOrderDigests[order.id] = OrderNotificationDigest(
                    documentType = order.documentType,
                    status = order.status,
                    grandTotal = order.grandTotal,
                    itemCount = order.items.size,
                    deliveredItemCount = order.items.count { it.delivered }
                )
            }
            if (prevSeenOrderMs > 0L) {
                val unseenRecent = currentOrdersList.filter { order ->
                    val ts = maxOf(
                        order.updatedAt?.toDate()?.time ?: 0L,
                        order.createdAt?.toDate()?.time ?: 0L
                    )
                    ts > prevSeenOrderMs && order.createdByUid != user.uid
                }.take(5)
                unseenRecent.forEach { order ->
                    val docType = order.resolvedDocumentType()
                    val cat = when (docType) {
                        OrderDocumentType.ESTIMATE -> NotificationCategory.ESTIMATE
                        OrderDocumentType.PURCHASE_ORDER -> NotificationCategory.PI
                        else -> NotificationCategory.ORDER
                    }
                    val title = biText(
                        lang,
                        "New ${docType.label}: ${order.orderNumber}",
                        "नया ${docType.label}: ${order.orderNumber}"
                    )
                    val body = "${order.partyName} • ${BdEntFormatter.formatInr(order.grandTotal)}"
                    recordAndDispatchNotification(
                        id = "order_missed_${order.id}",
                        category = cat,
                        channelId = BdEntNotificationHelper.CHANNEL_ORDERS,
                        title = title,
                        body = body,
                        targetTab = BdEntNotificationHelper.TAB_ORDERS,
                        targetOrderId = order.id,
                        timestampMillis = order.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        postSystemAlert = (order == unseenRecent.first())
                    )
                }
            }
            BdEntNotificationHelper.saveLastSeenOrderMillis(
                context,
                user.uid,
                maxOf(latestOrderTs, System.currentTimeMillis())
            )
            ordersSeeded = true
            return@LaunchedEffect
        }

        val currentIds = currentOrdersList.map { it.id }.toSet()
        knownOrderDigests.keys.retainAll(currentIds)

        currentOrdersList.forEach { order ->
            val currentDigest = OrderNotificationDigest(
                documentType = order.documentType,
                status = order.status,
                grandTotal = order.grandTotal,
                itemCount = order.items.size,
                deliveredItemCount = order.items.count { it.delivered }
            )
            val prev = knownOrderDigests[order.id]
            val docType = order.resolvedDocumentType()
            val category = when (docType) {
                OrderDocumentType.ESTIMATE -> NotificationCategory.ESTIMATE
                OrderDocumentType.PURCHASE_ORDER -> NotificationCategory.PI
                else -> NotificationCategory.ORDER
            }
            val bySuffix = order.createdByName.trim().takeIf { it.isNotEmpty() }?.let { " • $it" }.orEmpty()

            if (prev == null) {
                val title = when (docType) {
                    OrderDocumentType.ESTIMATE -> biText(lang, "New Sale Estimate: ${order.orderNumber}", "नया सेल एस्टीमेट: ${order.orderNumber}")
                    OrderDocumentType.PURCHASE_ORDER -> biText(lang, "New PI Created: ${order.orderNumber}", "नया PI बना: ${order.orderNumber}")
                    OrderDocumentType.DELIVERY_NOTE -> biText(lang, "New Delivery Note: ${order.orderNumber}", "नया डिलीवरी नोट: ${order.orderNumber}")
                    OrderDocumentType.ORDER -> biText(lang, "New Sale Order: ${order.orderNumber}", "नया सेल ऑर्डर: ${order.orderNumber}")
                }
                val body = "${order.partyName} • ${BdEntFormatter.formatInr(order.grandTotal)}$bySuffix"
                recordAndDispatchNotification(
                    id = "order_new_${order.id}_${System.currentTimeMillis()}",
                    category = category,
                    channelId = BdEntNotificationHelper.CHANNEL_ORDERS,
                    title = title,
                    body = body,
                    targetTab = BdEntNotificationHelper.TAB_ORDERS,
                    targetOrderId = order.id
                )
            } else if (prev != currentDigest) {
                val title = when {
                    prev.documentType != currentDigest.documentType ->
                        biText(lang, "PI Converted to Sale Order: ${order.orderNumber}", "PI सेल ऑर्डर में बदला गया: ${order.orderNumber}")
                    prev.status != currentDigest.status ->
                        biText(
                            lang,
                            "${docType.label} ${order.resolvedStatus().label}: ${order.orderNumber}",
                            "${docType.label} ${order.resolvedStatus().localizedLabel(lang)}: ${order.orderNumber}"
                        )
                    prev.deliveredItemCount != currentDigest.deliveredItemCount ->
                        biText(
                            lang,
                            "Delivery Updated (${currentDigest.deliveredItemCount}/${currentDigest.itemCount}): ${order.orderNumber}",
                            "डिलीवरी अपडेट (${currentDigest.deliveredItemCount}/${currentDigest.itemCount}): ${order.orderNumber}"
                        )
                    else ->
                        biText(lang, "${docType.label} Updated: ${order.orderNumber}", "${docType.label} अपडेट हुआ: ${order.orderNumber}")
                }
                val body = "${order.partyName} • ${BdEntFormatter.formatInr(order.grandTotal)}"
                recordAndDispatchNotification(
                    id = "order_upd_${order.id}_${System.currentTimeMillis()}",
                    category = category,
                    channelId = BdEntNotificationHelper.CHANNEL_ORDERS,
                    title = title,
                    body = body,
                    targetTab = BdEntNotificationHelper.TAB_ORDERS,
                    targetOrderId = order.id
                )
            }
            knownOrderDigests[order.id] = currentDigest
        }

        if (latestOrderTs > 0L) {
            BdEntNotificationHelper.saveLastSeenOrderMillis(context, user.uid, latestOrderTs)
        }
    }

    // 2. Live Team Chat Message Watcher
    val knownChatIds = remember(user.uid) { mutableSetOf<String>() }
    var chatSeeded by remember(user.uid) { mutableStateOf(false) }

    LaunchedEffect(chatUiState) {
        val readyChat = chatUiState as? ChatUiState.Ready ?: return@LaunchedEffect
        val latestMsgTs = readyChat.messages.maxOfOrNull { it.createdMillis() } ?: 0L

        if (!chatSeeded) {
            val prevSeenChatMs = BdEntNotificationHelper.getLastSeenChatMillis(context, user.uid)
            knownChatIds.addAll(readyChat.messages.map { it.id })
            if (prevSeenChatMs > 0L) {
                val unseenMessages = readyChat.messages.filter { msg ->
                    msg.senderUid != user.uid && msg.createdMillis() > prevSeenChatMs
                }.takeLast(5)
                unseenMessages.forEach { msg ->
                    val sender = msg.senderName.ifBlank { biText(lang, "Team Member", "टीम सदस्य") }
                    val msgPreview = when {
                        msg.text.isNotBlank() -> msg.text.take(120)
                        msg.hasPhoto() -> biText(lang, "Sent a photo", "एक फोटो भेजा")
                        msg.hasAudio() -> biText(lang, "Sent a voice message (${msg.audioDurationSec}s)", "वॉइस मैसेज भेजा (${msg.audioDurationSec}s)")
                        else -> biText(lang, "New team message", "नया टीम मैसेज")
                    }
                    val isOrderMsg = msg.isOrderChatMessage()
                    val orderTag = msg.orderNumber.ifBlank { biText(lang, "Order", "ऑर्डर") }
                    val notifTitle = if (isOrderMsg) {
                        biText(lang, "Order Chat ($orderTag): $sender", "ऑर्डर चैट ($orderTag): $sender")
                    } else {
                        biText(lang, "Message from $sender", "$sender का मैसेज")
                    }
                    val notifBody = if (isOrderMsg && msg.orderPartyName.isNotBlank()) {
                        "${msg.orderPartyName} • $msgPreview"
                    } else {
                        msgPreview
                    }
                    recordAndDispatchNotification(
                        id = "chat_missed_${msg.id}",
                        category = NotificationCategory.CHAT,
                        channelId = if (isOrderMsg) BdEntNotificationHelper.CHANNEL_ORDER_CHAT else BdEntNotificationHelper.CHANNEL_CHAT,
                        title = notifTitle,
                        body = notifBody,
                        targetTab = if (isOrderMsg) BdEntNotificationHelper.TAB_ORDER_CHAT else BdEntNotificationHelper.TAB_CHAT,
                        targetOrderId = if (isOrderMsg) msg.orderId else null,
                        timestampMillis = msg.createdMillis().takeIf { it > 0L } ?: System.currentTimeMillis(),
                        postSystemAlert = (msg == unseenMessages.last())
                    )
                }
            }
            BdEntNotificationHelper.saveLastSeenChatMillis(
                context,
                user.uid,
                maxOf(latestMsgTs, System.currentTimeMillis())
            )
            chatSeeded = true
            return@LaunchedEffect
        }

        val incoming = readyChat.messages.filter { it.id !in knownChatIds }
        incoming.forEach { msg ->
            knownChatIds.add(msg.id)
            val isOrderMsg = msg.isOrderChatMessage()
            val isViewingSameChat = if (isOrderMsg) {
                chattingOrderId == msg.orderId
            } else {
                showChatRoom
            }
            if (msg.senderUid != user.uid && !isViewingSameChat) {
                val sender = msg.senderName.ifBlank { biText(lang, "Team Member", "टीम सदस्य") }
                val msgPreview = when {
                    msg.text.isNotBlank() -> msg.text.take(120)
                    msg.hasPhoto() -> biText(lang, "Sent a photo", "एक फोटो भेजा")
                    msg.hasAudio() -> biText(lang, "Sent a voice message (${msg.audioDurationSec}s)", "वॉइस मैसेज भेजा (${msg.audioDurationSec}s)")
                    else -> biText(lang, "New team message", "नया टीम मैसेज")
                }
                val orderTag = msg.orderNumber.ifBlank { biText(lang, "Order", "ऑर्डर") }
                val notifTitle = if (isOrderMsg) {
                    biText(lang, "Order Chat ($orderTag): $sender", "ऑर्डर चैट ($orderTag): $sender")
                } else {
                    biText(lang, "Team Chat: $sender", "टीम चैट: $sender")
                }
                val notifBody = if (isOrderMsg && msg.orderPartyName.isNotBlank()) {
                    "${msg.orderPartyName} • $msgPreview"
                } else {
                    msgPreview
                }
                recordAndDispatchNotification(
                    id = "chat_${msg.id}",
                    category = NotificationCategory.CHAT,
                    channelId = if (isOrderMsg) BdEntNotificationHelper.CHANNEL_ORDER_CHAT else BdEntNotificationHelper.CHANNEL_CHAT,
                    title = notifTitle,
                    body = notifBody,
                    targetTab = if (isOrderMsg) BdEntNotificationHelper.TAB_ORDER_CHAT else BdEntNotificationHelper.TAB_CHAT,
                    targetOrderId = if (isOrderMsg) msg.orderId else null,
                    timestampMillis = msg.createdMillis().takeIf { it > 0L } ?: System.currentTimeMillis()
                )
            }
        }
        if (latestMsgTs > 0L) {
            BdEntNotificationHelper.saveLastSeenChatMillis(context, user.uid, latestMsgTs)
        }
    }

    // 3. Live Items & Party Updates Watcher
    val knownProducts = remember(user.uid) { mutableMapOf<String, CatalogItemDigest>() }
    val knownPartyIds = remember(user.uid) { mutableSetOf<String>() }
    var catalogSeeded by remember(user.uid) { mutableStateOf(false) }

    LaunchedEffect(readyState?.products, readyState?.parties) {
        val state = readyState ?: return@LaunchedEffect
        val latestCatalogTs = maxOf(
            state.products.maxOfOrNull { maxOf(it.updatedAt?.toDate()?.time ?: 0L, it.createdAt?.toDate()?.time ?: 0L) } ?: 0L,
            state.parties.maxOfOrNull { maxOf(it.updatedAt?.toDate()?.time ?: 0L, it.createdAt?.toDate()?.time ?: 0L) } ?: 0L
        )
        if (!catalogSeeded) {
            state.products.forEach { p ->
                knownProducts[p.id] = CatalogItemDigest(p.name, p.sellingRate, p.category, p.subGroup)
            }
            knownPartyIds.addAll(state.parties.map { it.id })
            BdEntNotificationHelper.saveLastSeenCatalogMillis(
                context,
                user.uid,
                maxOf(latestCatalogTs, System.currentTimeMillis())
            )
            catalogSeeded = true
            return@LaunchedEffect
        }

        // Products changes (guard against bulk import notification floods)
        val prodIds = state.products.map { it.id }.toSet()
        knownProducts.keys.retainAll(prodIds)
        val addedProducts = state.products.filter { it.id !in knownProducts }
        val isBulkAddition = masterImportProgress.isImporting || addedProducts.size > 5
        state.products.forEach { prod ->
            val curr = CatalogItemDigest(prod.name, prod.sellingRate, prod.category, prod.subGroup)
            val prev = knownProducts[prod.id]
            if (!isBulkAddition) {
                if (prev == null) {
                    recordAndDispatchNotification(
                        id = "prod_new_${prod.id}_${System.currentTimeMillis()}",
                        category = NotificationCategory.UPDATE,
                        channelId = BdEntNotificationHelper.CHANNEL_UPDATES,
                        title = biText(lang, "New Item Added: ${prod.name}", "नया आइटम जुड़ा: ${prod.name}"),
                        body = "${BdEntFormatter.formatInr(prod.sellingRate)} / ${prod.unit}${if (prod.category.isNotBlank()) " • ${prod.effectiveGroup()}" else ""}",
                        targetTab = BdEntNotificationHelper.TAB_STOCK
                    )
                } else if (prev != curr) {
                    recordAndDispatchNotification(
                        id = "prod_upd_${prod.id}_${System.currentTimeMillis()}",
                        category = NotificationCategory.UPDATE,
                        channelId = BdEntNotificationHelper.CHANNEL_UPDATES,
                        title = biText(lang, "Item Updated: ${prod.name}", "आइटम अपडेट हुआ: ${prod.name}"),
                        body = "${BdEntFormatter.formatInr(prod.sellingRate)} / ${prod.unit}",
                        targetTab = BdEntNotificationHelper.TAB_STOCK
                    )
                }
            }
            knownProducts[prod.id] = curr
        }
        if (addedProducts.size > 5 && !masterImportProgress.isImporting) {
            recordAndDispatchNotification(
                id = "prod_bulk_${System.currentTimeMillis()}",
                category = NotificationCategory.UPDATE,
                channelId = BdEntNotificationHelper.CHANNEL_UPDATES,
                title = biText(lang, "${addedProducts.size} Items Imported", "${addedProducts.size} आइटम इम्पोर्ट हुए"),
                body = biText(lang, "Catalog updated with ${state.products.size} total items", "कैटलॉग में कुल ${state.products.size} आइटम अपडेट हुए"),
                targetTab = BdEntNotificationHelper.TAB_STOCK,
                postSystemAlert = false
            )
        }

        // New Parties (guard against bulk party import notification floods)
        val addedParties = state.parties.filter { it.id !in knownPartyIds }
        val isBulkParties = partyImportProgress.isImporting || addedParties.size > 5
        addedParties.forEach { party ->
            knownPartyIds.add(party.id)
            if (!isBulkParties) {
                val cityTag = party.effectiveCity().takeIf { it != PartyCityResolver.OTHER_CITY }
                recordAndDispatchNotification(
                    id = "party_new_${party.id}_${System.currentTimeMillis()}",
                    category = NotificationCategory.UPDATE,
                    channelId = BdEntNotificationHelper.CHANNEL_UPDATES,
                    title = biText(lang, "New Party Added: ${party.name}", "नई पार्टी जुड़ी: ${party.name}"),
                    body = listOfNotNull(cityTag, party.mobile.takeIf { it.isNotBlank() })
                        .joinToString(" • ")
                        .ifBlank { party.gstOrAddress.ifBlank { party.resolvedType().label } },
                    targetTab = BdEntNotificationHelper.TAB_PARTIES
                )
            }
        }
        if (addedParties.size > 5 && !partyImportProgress.isImporting) {
            recordAndDispatchNotification(
                id = "party_bulk_${System.currentTimeMillis()}",
                category = NotificationCategory.UPDATE,
                channelId = BdEntNotificationHelper.CHANNEL_UPDATES,
                title = biText(lang, "${addedParties.size} Parties Imported", "${addedParties.size} पार्टियाँ इम्पोर्ट हुईं"),
                body = biText(lang, "Party directory updated with ${state.parties.size} total parties", "पार्टी डायरेक्टरी में कुल ${state.parties.size} पार्टियाँ अपडेट हुईं"),
                targetTab = BdEntNotificationHelper.TAB_PARTIES,
                postSystemAlert = false
            )
        }
        if (latestCatalogTs > 0L) {
            BdEntNotificationHelper.saveLastSeenCatalogMillis(context, user.uid, latestCatalogTs)
        }
    }

    val markAllNotificationsRead: () -> Unit = {
        val updated = notificationsList.map { it.copy(isRead = true) }
        notificationsList = updated
        BdEntNotificationHelper.saveNotificationHistory(context, user.uid, updated)
    }

    val handleNotificationClick: (AppNotificationItem) -> Unit = { item ->
        val updated = notificationsList.map {
            if (it.id == item.id) it.copy(isRead = true) else it
        }
        notificationsList = updated
        BdEntNotificationHelper.saveNotificationHistory(context, user.uid, updated)
        showNotificationsSheet = false
        when (item.targetTab) {
            BdEntNotificationHelper.TAB_CHAT -> {
                chattingOrderId = null
                showChatRoom = true
            }
            BdEntNotificationHelper.TAB_ORDER_CHAT -> {
                showChatRoom = false
                currentTab = BdEntTab.ORDERS
                if (!item.targetOrderId.isNullOrBlank()) {
                    chattingOrderId = item.targetOrderId
                } else {
                    showChatRoom = true
                }
            }
            BdEntNotificationHelper.TAB_ORDERS -> {
                chattingOrderId = null
                currentTab = BdEntTab.ORDERS
                if (!item.targetOrderId.isNullOrBlank()) {
                    invoiceStartPendingOnly = false
                    viewingInvoiceOrderId = item.targetOrderId
                }
            }
            BdEntNotificationHelper.TAB_STOCK -> {
                chattingOrderId = null
                currentTab = BdEntTab.STOCK
            }
            BdEntNotificationHelper.TAB_PARTIES -> {
                chattingOrderId = null
                currentTab = BdEntTab.PARTIES
            }
        }
    }

    if (showNotificationsSheet) {
        LaunchedEffect(showNotificationsSheet) {
            notificationsList = BdEntNotificationHelper.loadNotificationHistory(context, user.uid)
            lastBackgroundSyncMillis = BdEntNotificationHelper.getLastBackgroundSyncMillis(context, user.uid)
        }
        NotificationsCenterSheet(
            notifications = notificationsList,
            alertsEnabled = alertsEnabled,
            systemPermissionGranted = systemNotifPermissionGranted,
            lastBackgroundSyncMillis = lastBackgroundSyncMillis,
            onToggleAlerts = { enabled ->
                alertsEnabled = enabled
                BdEntNotificationHelper.setAlertsEnabled(context, enabled)
                if (enabled && !systemNotifPermissionGranted) {
                    requestNotificationPermissionIfNeeded()
                }
            },
            onRequestSystemPermission = { requestNotificationPermissionIfNeeded() },
            onCheckBackgroundNow = {
                BdEntNotificationHelper.triggerImmediateBackgroundCheck(context)
                viewModel.emitMessage(
                    biText(
                        lang,
                        "Checking cloud updates in background...",
                        "बैकग्राउंड में नए अपडेट चेक किए जा रहे हैं..."
                    )
                )
            },
            onMarkAllRead = markAllNotificationsRead,
            onClearAll = {
                notificationsList = emptyList()
                BdEntNotificationHelper.saveNotificationHistory(context, user.uid, emptyList())
            },
            onNotificationClick = handleNotificationClick,
            onDismiss = { showNotificationsSheet = false }
        )
    }

    // Global Dialogs (accessible from any tab or sub-screen)
    if (showPartyDialog) {
        val isPickingForOrder = showCreateOrder || editingOrderId != null
        PartyFormDialog(
            editingParty = editingParty,
            existingParties = readyState?.parties.orEmpty(),
            existingTransports = existingTransports,
            existingCities = existingPartyCities,
            initialCity = prefilledPartyCity,
            isBusy = isBusy,
            onDismiss = {
                showPartyDialog = false
                editingParty = null
                prefilledPartyCity = ""
            },
            onSelectExistingParty = if (isPickingForOrder) {
                { matchedParty ->
                    lastCreatedPartyId = matchedParty.id
                    showPartyDialog = false
                    editingParty = null
                    prefilledPartyCity = ""
                }
            } else {
                null
            },
            onSave = { existingId, name, mobile, gstOrAddress, city, transportName, partyType, openingBalance ->
                viewModel.saveParty(
                    existingId = existingId,
                    name = name,
                    mobile = mobile,
                    gstOrAddress = gstOrAddress,
                    city = city,
                    transportName = transportName,
                    partyType = partyType,
                    openingBalance = openingBalance,
                    onSuccess = { savedId ->
                        if (existingId.isNullOrBlank() && isPickingForOrder) {
                            lastCreatedPartyId = savedId
                        }
                        showPartyDialog = false
                        editingParty = null
                        prefilledPartyCity = ""
                    }
                )
            }
        )
    }

    if (showProductDialog && (editingProduct != null && isAdmin || editingProduct == null && canCreateItem)) {
        val existingItemGroups = remember(readyState?.products) {
            readyState?.products
                ?.map { raw ->
                    val trimmed = raw.category.trim()
                    if (isEmployeeNewItemFolder(trimmed)) EMPLOYEE_NEW_ITEMS_FOLDER else trimmed
                }
                ?.filter { it.isNotEmpty() }
                ?.distinctBy { it.lowercase() }
                ?.sortedBy { it.lowercase() }
                ?: emptyList()
        }
        val existingSubGroupsByGroup = remember(readyState?.products) {
            readyState?.products
                .orEmpty()
                .filter { it.subGroup.isNotBlank() }
                .groupBy { it.effectiveGroup().lowercase() }
                .mapValues { (_, list) ->
                    list.map { it.subGroup.trim() }
                        .filter { it.isNotEmpty() }
                        .distinctBy { it.lowercase() }
                        .sortedBy { it.lowercase() }
                }
        }
        val allExistingSubGroups = remember(readyState?.products) {
            readyState?.products
                ?.map { it.subGroup.trim() }
                ?.filter { it.isNotEmpty() }
                ?.distinctBy { it.lowercase() }
                ?.sortedBy { it.lowercase() }
                ?: emptyList()
        }
        ProductFormDialog(
            editingProduct = editingProduct,
            existingGroups = existingItemGroups,
            existingSubGroupsByGroup = existingSubGroupsByGroup,
            allExistingSubGroups = allExistingSubGroups,
            initialCategory = if (editingProduct == null) prefilledProductGroup else "",
            initialSubGroup = if (editingProduct == null) prefilledProductSubGroup else "",
            isAdmin = isAdmin,
            isBusy = isBusy,
            onDismiss = {
                showProductDialog = false
                editingProduct = null
                prefilledProductGroup = ""
                prefilledProductSubGroup = ""
            },
            onSave = { existingId, name, sku, unit, category, subGroup, location, purchaseRate, sellingRate, gstPercent, stockQty, minAlert, description, photoBase64 ->
                viewModel.saveProduct(
                    existingId = existingId,
                    name = name,
                    sku = sku,
                    unit = unit,
                    category = category,
                    subGroup = subGroup,
                    location = location,
                    purchaseRate = purchaseRate,
                    sellingRate = sellingRate,
                    gstPercent = gstPercent,
                    stockQty = stockQty,
                    minAlertLevel = minAlert,
                    description = description,
                    photoBase64 = photoBase64,
                    previousStockQty = editingProduct?.stockQty,
                    onSuccess = {
                        showProductDialog = false
                        editingProduct = null
                        prefilledProductGroup = ""
                        prefilledProductSubGroup = ""
                    }
                )
            }
        )
    }

    // Sub-screen 1: Create New OR Modify Existing Order / Sale Estimate (persisted via OrderViewModel -> Firestore)
    val editingOrder = editingOrderId?.let { id ->
        currentOrdersList.firstOrNull { it.id == id }
    }
    if ((showCreateOrder || editingOrder != null) && readyState != null) {
        val recentLocations = remember(currentOrdersList) {
            currentOrdersList.map { it.orderLocation.trim() }.filter { it.isNotEmpty() }.distinct()
        }
        var draftOrderFirm by remember(editingOrder?.id, editingOrder?.firmId, companyDetails.firmId) {
            mutableStateOf(
                if (editingOrder != null) {
                    CompanyDetailsStore.getOrderFirm(context, editingOrder)
                } else {
                    companyDetails.resolvedFirm()
                }
            )
        }
        CreateOrderScreen(
            editingOrder = editingOrder,
            isAdmin = isAdmin,
            isBootstrapOwner = isMainAdmin,
            canCreateOrder = canCreateOrder,
            canCreateEstimate = canCreateEstimate,
            canCreatePurchaseOrder = canCreatePurchaseOrder,
            canDeliverOrder = canDeliverOrder,
            canCreateItem = canCreateItem,
            canDelete = isMainAdmin,
            allowedLocationGroups = allowedLocationGroups,
            initialDocumentType = OrderDocumentType.fromRaw(createDocumentTypeRaw),
            suggestedOrderNumber = orderViewModel.nextSuggestedOrderNumber(currentOrdersList, OrderDocumentType.ORDER, draftOrderFirm),
            suggestedEstimateNumber = orderViewModel.nextSuggestedOrderNumber(currentOrdersList, OrderDocumentType.ESTIMATE, draftOrderFirm),
            suggestedPurchaseNumber = orderViewModel.nextSuggestedOrderNumber(currentOrdersList, OrderDocumentType.PURCHASE_ORDER, draftOrderFirm),
            suggestedDeliveryNoteNumber = orderViewModel.nextSuggestedOrderNumber(currentOrdersList, OrderDocumentType.DELIVERY_NOTE, draftOrderFirm),
            parties = readyState.parties,
            products = readyState.products,
            initialProducts = if (editingOrder == null) prefilledOrderProducts else emptyList(),
            existingLocations = recentLocations,
            existingTransports = existingTransports,
            initialLocation = prefilledOrderLocation,
            preselectedPartyId = lastCreatedPartyId,
            onConsumePreselectedParty = { lastCreatedPartyId = null },
            selectedFirm = draftOrderFirm,
            onSelectFirm = { chosen ->
                draftOrderFirm = chosen
                companyDetails = CompanyDetailsStore.setActiveFirm(context, chosen)
            },
            isBusy = isBusy,
            snackbarHostState = snackbarHostState,
            onBack = {
                showCreateOrder = false
                editingOrderId = null
                prefilledOrderLocation = ""
                prefilledOrderProducts = emptyList()
                lastCreatedPartyId = null
            },
            onQuickAddParty = {
                editingParty = null
                prefilledPartyCity = ""
                showPartyDialog = true
            },
            onQuickAddProduct = {
                if (canCreateItem) {
                    editingProduct = null
                    showProductDialog = true
                } else {
                    viewModel.emitMessage(
                        biText(
                            lang,
                            "Admin permission required to create new items.",
                            "नया आइटम बनाने के लिए एडमिन की अनुमति आवश्यक है।"
                        )
                    )
                }
            },
            onSubmitOrder = { orderNo, party, docType, orderLoc, transportName, dateMillis, status, items, taxPct, gstInclusive, discountAmt, advPaid, advMode, notes, photoBase64List ->
                val primaryPhoto = photoBase64List.firstOrNull().orEmpty()
                if (editingOrder != null) {
                    orderViewModel.updateOrder(
                        orderId = editingOrder.id,
                        orderNumber = orderNo,
                        party = party,
                        documentType = docType,
                        orderLocation = orderLoc,
                        transportName = transportName,
                        orderDateMillis = dateMillis,
                        status = status,
                        items = items,
                        taxPercent = taxPct,
                        gstInclusive = gstInclusive,
                        discountAmount = discountAmt,
                        notes = notes,
                        photoBase64 = primaryPhoto,
                        photoBase64List = photoBase64List,
                        firmId = draftOrderFirm.id,
                        onSuccess = { updatedOrderId ->
                            CompanyDetailsStore.saveOrderFirm(context, updatedOrderId, draftOrderFirm)
                            orderFirmTick++
                            editingOrderId = null
                            showCreateOrder = false
                            prefilledOrderProducts = emptyList()
                            lastCreatedPartyId = null
                            viewingInvoiceOrderId = updatedOrderId
                        }
                    )
                } else {
                    orderViewModel.createOrder(
                        orderNumber = orderNo,
                        party = party,
                        documentType = docType,
                        orderLocation = orderLoc,
                        transportName = transportName,
                        orderDateMillis = dateMillis,
                        status = status,
                        items = items,
                        taxPercent = taxPct,
                        gstInclusive = gstInclusive,
                        discountAmount = discountAmt,
                        advancePaid = advPaid,
                        advancePaymentMode = advMode,
                        notes = notes,
                        photoBase64 = primaryPhoto,
                        photoBase64List = photoBase64List,
                        existingOrders = readyState?.orders.orEmpty(),
                        firmId = draftOrderFirm.id,
                        onSuccess = { newOrderId ->
                            CompanyDetailsStore.saveOrderFirm(context, newOrderId, draftOrderFirm)
                            orderFirmTick++
                            showCreateOrder = false
                            prefilledOrderLocation = ""
                            prefilledOrderProducts = emptyList()
                            lastCreatedPartyId = null
                            viewingInvoiceOrderId = newOrderId
                        }
                    )
                }
            }
        )
        return
    }

    LaunchedEffect(chattingOrderId) {
        chatViewModel.setActiveOrderChat(chattingOrderId)
    }

    // Sub-screen 1B: Dedicated Order Chat Room (opens on top of Order Slip or Orders List)
    val activeChatOrder = chattingOrderId?.let { id ->
        currentOrdersList.firstOrNull { it.id == id }
    }
    if (activeChatOrder != null) {
        ChatRoomScreen(
            uiState = orderChatUiState,
            currentUid = user.uid,
            isAdmin = isAdmin,
            isSending = isChatSending,
            snackbarHostState = snackbarHostState,
            focusedOrder = activeChatOrder,
            onMarkRead = chatViewModel::markAllRead,
            onSetMessageSeen = { msg, seen ->
                chatViewModel.setMessageSeen(msg, seen)
            },
            onSetAllMessagesSeen = { msgs, seen ->
                chatViewModel.setOrderMessagesSeen(msgs, seen)
            },
            onSendMessage = { text, photoBase64, audioBase64, audioDurationSec, replyTo, onSent ->
                chatViewModel.sendMessage(
                    text = text,
                    photoBase64 = photoBase64,
                    audioBase64 = audioBase64,
                    audioDurationSec = audioDurationSec,
                    replyTo = replyTo,
                    orderId = activeChatOrder.id,
                    orderNumber = activeChatOrder.orderNumber,
                    orderPartyName = activeChatOrder.partyName,
                    onSent = onSent
                )
            },
            onDeleteMessage = chatViewModel::deleteMessage,
            onSnackbarMessage = viewModel::emitMessage,
            onBack = { chattingOrderId = null }
        )
        return
    }

    // Sub-screen 2: Invoice / Sale Estimate Slip View
    // Allow both Admins and Employees to inspect their own split & delivered child orders directly.
    val activeInvoiceOrder = viewingInvoiceOrderId?.let { id ->
        currentOrdersList.firstOrNull { it.id == id }
    }
    if (activeInvoiceOrder != null) {
        val invoiceCompanyDetails = remember(activeInvoiceOrder.id, activeInvoiceOrder.firmId, companyDetails, orderFirmTick) {
            CompanyDetailsStore.loadFirmForOrder(context, activeInvoiceOrder)
        }
        val invoicePartyGstFallback = remember(activeInvoiceOrder.partyId, activeInvoiceOrder.partyName, readyState?.parties) {
            readyState?.parties.orEmpty()
                .firstOrNull { p ->
                    (activeInvoiceOrder.partyId.isNotBlank() && p.id == activeInvoiceOrder.partyId) ||
                        p.name.equals(activeInvoiceOrder.partyName, ignoreCase = true)
                }
                ?.gstOrAddress
                .orEmpty()
        }
        val invoiceSplitFamilySummary = remember(currentOrdersList, activeInvoiceOrder.id, activeInvoiceOrder.orderNumber) {
            if (activeInvoiceOrder.isEstimate()) {
                null
            } else {
                buildOrderSplitFamilyMap(currentOrdersList.filterNot { it.isEstimate() })[activeInvoiceOrder.splitFamilyKey()]
            }
        }
        val invoiceEstimateStatusSummary = remember(currentOrdersList, activeInvoiceOrder) {
            if (activeInvoiceOrder.isEstimate()) {
                buildEstimateStatusSummary(activeInvoiceOrder, currentOrdersList)
            } else {
                null
            }
        }
        val invoicePartyAllOrders = remember(currentOrdersList, activeInvoiceOrder.partyId, activeInvoiceOrder.partyName) {
            val targetPartyId = activeInvoiceOrder.partyId.trim()
            val targetPartyName = activeInvoiceOrder.partyName.trim()
            currentOrdersList
                .filter { ord ->
                    !ord.isEstimate() && !ord.isPurchaseOrder() && (
                        (targetPartyId.isNotBlank() && ord.partyId.trim() == targetPartyId) ||
                            (targetPartyName.isNotBlank() && ord.partyName.trim().equals(targetPartyName, ignoreCase = true))
                    )
                }
                .sortedByDescending { ord ->
                    if (ord.orderDateMillis > 0L) ord.orderDateMillis else (ord.createdAt?.toDate()?.time ?: 0L)
                }
        }
        InvoiceSlipScreen(
            order = activeInvoiceOrder,
            splitFamilySummary = invoiceSplitFamilySummary,
            estimateStatusSummary = invoiceEstimateStatusSummary,
            onOpenRelatedOrder = { related ->
                invoiceStartPendingOnly = false
                viewingInvoiceOrderId = related.id
            },
            companyDetails = invoiceCompanyDetails,
            partyGstFallback = invoicePartyGstFallback,
            onSelectFirm = { chosen ->
                CompanyDetailsStore.saveOrderFirm(context, activeInvoiceOrder.id, chosen)
                orderViewModel.updateOrderFirm(activeInvoiceOrder.id, chosen.id)
                companyDetails = CompanyDetailsStore.setActiveFirm(context, chosen)
                orderFirmTick++
            },
            isAdmin = isAdmin,
            isMainAdmin = isMainAdmin,
            currentUserUid = user.uid,
            deliveryBoys = activeDeliveryBoys,
            onAssignDeliveryBoy = { selectedBoy ->
                orderViewModel.assignDeliveryBoy(
                    order = activeInvoiceOrder,
                    deliveryBoyEmail = selectedBoy?.email.orEmpty(),
                    deliveryBoyName = selectedBoy?.name.orEmpty()
                )
            },
            canCreateOrder = canCreateOrder,
            canCreateEstimate = canCreateEstimate,
            canCreatePurchaseOrder = canCreatePurchaseOrder,
            canDeliverOrder = canDeliverOrder,
            canDelete = isMainAdmin,
            initialShowPendingOnly = invoiceStartPendingOnly,
            isBusy = isBusy,
            snackbarHostState = snackbarHostState,
            onBack = {
                viewingInvoiceOrderId = null
                invoiceStartPendingOnly = false
            },
            onEditOrder = {
                editingOrderId = activeInvoiceOrder.id
            },
            onUpdateStatus = { newStatus ->
                orderViewModel.updateOrderStatus(
                    orderId = activeInvoiceOrder.id,
                    newStatus = newStatus,
                    currentItems = activeInvoiceOrder.items,
                    onDuplicateCreated = { dupOrder ->
                        val parentFirm = CompanyDetailsStore.getOrderFirm(context, activeInvoiceOrder)
                        CompanyDetailsStore.saveOrderFirm(context, dupOrder.id, parentFirm)
                        orderFirmTick++
                    }
                )
            },
            onToggleItemDelivered = { itemIndex, delivered ->
                orderViewModel.toggleOrderItemDelivered(activeInvoiceOrder, itemIndex, delivered)
            },
            onUpdateItemStatus = { itemIndex, targetStatus ->
                orderViewModel.updateOrderItemStatus(activeInvoiceOrder, itemIndex, targetStatus)
            },
            onUpdateItemQuantity = { itemIndex, newQty, newDeliveredQty ->
                orderViewModel.updateOrderItemQuantity(activeInvoiceOrder, itemIndex, newQty, newDeliveredQty)
            },
            onUpdateItemQuantityAndSplit = { itemIndex, newQty, newDeliveredQty ->
                orderViewModel.updateOrderItemQuantity(
                    order = activeInvoiceOrder,
                    itemIndex = itemIndex,
                    newQuantity = newQty,
                    newDeliveredQty = newDeliveredQty,
                    autoSplitAfterSave = true,
                    onDuplicateCreated = { dupOrder ->
                        val parentFirm = CompanyDetailsStore.getOrderFirm(context, activeInvoiceOrder)
                        CompanyDetailsStore.saveOrderFirm(context, dupOrder.id, parentFirm)
                        orderFirmTick++
                    }
                )
            },
            onDispatchAvailableAndDuplicate = {
                orderViewModel.dispatchAvailableAndDuplicatePending(
                    order = activeInvoiceOrder,
                    onDuplicateCreated = { dupOrder ->
                        val parentFirm = CompanyDetailsStore.getOrderFirm(context, activeInvoiceOrder)
                        CompanyDetailsStore.saveOrderFirm(context, dupOrder.id, parentFirm)
                        orderFirmTick++
                    }
                )
            },
            onSplitOrderAllItems = { selections ->
                orderViewModel.splitOrderAllItems(
                    order = activeInvoiceOrder,
                    selections = selections,
                    onDuplicateCreated = { dupOrder ->
                        val parentFirm = CompanyDetailsStore.getOrderFirm(context, activeInvoiceOrder)
                        CompanyDetailsStore.saveOrderFirm(context, dupOrder.id, parentFirm)
                        orderFirmTick++
                    }
                )
            },
            onMergeSplitEntries = { pin ->
                orderViewModel.mergeSplitOrderFamily(
                    order = activeInvoiceOrder,
                    password = pin,
                    onMerged = { mergedOrder ->
                        invoiceStartPendingOnly = false
                        viewingInvoiceOrderId = mergedOrder.id
                    }
                )
            },
            partyAllOrders = invoicePartyAllOrders,
            onTrashRemainingItems = {
                orderViewModel.trashRemainingOrderItems(activeInvoiceOrder)
            },
            onEditDeliveryBoyEntry = { outcomes, proofType, loc, note, extraRet, outMode, biltyNo, biltyLoc, busNo, busDrv, busLoc ->
                orderViewModel.updateDeliveryBoyEntryByAdmin(
                    order = activeInvoiceOrder,
                    itemOutcomes = outcomes,
                    proofType = proofType,
                    locationLabel = loc,
                    note = note,
                    extraReturnItems = extraRet,
                    outsideTransportMode = outMode,
                    biltyNumber = biltyNo,
                    biltyLocation = biltyLoc,
                    busNumber = busNo,
                    busDriverPhone = busDrv,
                    busLocation = busLoc
                )
            },
            onRemoveOrderItem = { itemIndex ->
                orderViewModel.removeOrderItem(activeInvoiceOrder, itemIndex)
            },
            onMarkAllItemsDelivered = {
                orderViewModel.markAllOrderItemsDelivered(activeInvoiceOrder)
            },
            onUpdatePhoto = { updatedPhoto ->
                orderViewModel.updateOrderPhoto(activeInvoiceOrder.id, updatedPhoto)
            },
            onUpdatePhotos = { updatedPhotos ->
                orderViewModel.updateOrderPhotos(activeInvoiceOrder.id, updatedPhotos)
            },
            onConvertToOrder = {
                val parentFirm = CompanyDetailsStore.getOrderFirm(context, activeInvoiceOrder)
                orderViewModel.convertEstimateToOrder(activeInvoiceOrder, currentOrdersList) { newOrderId ->
                    CompanyDetailsStore.saveOrderFirm(context, newOrderId, parentFirm)
                    orderFirmTick++
                    invoiceStartPendingOnly = false
                    viewingInvoiceOrderId = newOrderId
                }
            },
            onSplitEstimateToWarehouses = { selections, targetStatus ->
                val parentFirm = CompanyDetailsStore.getOrderFirm(context, activeInvoiceOrder)
                orderViewModel.splitEstimateToWarehouses(
                    estimate = activeInvoiceOrder,
                    selections = selections,
                    targetStatus = targetStatus,
                    existingOrders = currentOrdersList
                ) { splitResult ->
                    splitResult.createdOrders.forEach { created ->
                        CompanyDetailsStore.saveOrderFirm(context, created.id, parentFirm)
                    }
                    orderFirmTick++
                }
            },
            onConvertPiToOrder = {
                orderViewModel.convertPiToOrder(activeInvoiceOrder, currentOrdersList) { convertedOrderId ->
                    invoiceStartPendingOnly = false
                    viewingInvoiceOrderId = convertedOrderId
                }
            },
            onReturnToEstimate = {
                orderViewModel.returnOrderToDocumentType(
                    order = activeInvoiceOrder,
                    targetType = OrderDocumentType.ESTIMATE,
                    existingOrders = currentOrdersList
                ) { updatedOrderId ->
                    invoiceStartPendingOnly = false
                    viewingInvoiceOrderId = updatedOrderId
                }
            },
            onReturnToPi = {
                orderViewModel.returnOrderToDocumentType(
                    order = activeInvoiceOrder,
                    targetType = OrderDocumentType.PURCHASE_ORDER,
                    existingOrders = currentOrdersList
                ) { updatedOrderId ->
                    invoiceStartPendingOnly = false
                    viewingInvoiceOrderId = updatedOrderId
                }
            },
            orderChatCount = orderChatCounts[activeInvoiceOrder.id] ?: 0,
            orderChatUnseenCount = orderChatUnseenCounts[activeInvoiceOrder.id] ?: 0,
            onOpenOrderChat = { chattingOrderId = activeInvoiceOrder.id },
            onCancelOrder = {
                orderViewModel.cancelOrder(activeInvoiceOrder)
            },
            onCancelOrderItem = { itemIndex ->
                orderViewModel.cancelOrderItem(activeInvoiceOrder, itemIndex)
            },
            onRestoreCancelledOrder = {
                orderViewModel.restoreCancelledOrder(activeInvoiceOrder)
            },
            onRestoreCancelledOrderItem = { itemIndex ->
                orderViewModel.restoreCancelledOrderItem(activeInvoiceOrder, itemIndex)
            },
            onDeleteOrder = {
                orderViewModel.deleteOrder(activeInvoiceOrder.id) {
                    viewingInvoiceOrderId = null
                    invoiceStartPendingOnly = false
                }
            },
            onSnackbarMessage = viewModel::emitMessage
        )
        return
    }

    // Sub-screen 3: Month & Day-Wise Reports and Day Working
    if (showReportsScreen && readyState != null) {
        ReportsScreen(
            state = readyState,
            companyDetails = companyDetails,
            isAdmin = isAdmin,
            allowedLocationGroups = allowedLocationGroups,
            onBack = { showReportsScreen = false },
            onOpenOrderInvoice = { order ->
                invoiceStartPendingOnly = false
                viewingInvoiceOrderId = order.id
            },
            onOpenOrderPendingItems = { order ->
                invoiceStartPendingOnly = true
                viewingInvoiceOrderId = order.id
            },
            onSnackbarMessage = viewModel::emitMessage
        )
        return
    }

    // Sub-screen 4: Team Chat Room (All Authorized App Users)
    if (showChatRoom) {
        ChatRoomScreen(
            uiState = chatUiState,
            currentUid = user.uid,
            isAdmin = isAdmin,
            isSending = isChatSending,
            snackbarHostState = snackbarHostState,
            onMarkRead = chatViewModel::markAllRead,
            onSendMessage = { text, photoBase64, audioBase64, audioDurationSec, replyTo, onSent ->
                chatViewModel.sendMessage(
                    text = text,
                    photoBase64 = photoBase64,
                    audioBase64 = audioBase64,
                    audioDurationSec = audioDurationSec,
                    replyTo = replyTo,
                    onSent = onSent
                )
            },
            onDeleteMessage = chatViewModel::deleteMessage,
            onSnackbarMessage = viewModel::emitMessage,
            onBack = { showChatRoom = false }
        )
        return
    }

    // Main Adaptive Navigation Layout (NavigationBar on Compact, NavigationRail on Medium/Expanded)
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        val semantic = LocalBdEntColors.current
        val currentTheme = LocalAppThemePreset.current
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    val dockShape = RoundedCornerShape(32.dp)
                    val isPearlLight = !semantic.isDark && currentTheme == AppThemePreset.SOFT_PEARL
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(
                                    elevation = 10.dp,
                                    shape = dockShape,
                                    ambientColor = Color(0xFF64748B).copy(alpha = 0.24f),
                                    spotColor = Color(0xFF64748B).copy(alpha = 0.28f),
                                    clip = false
                                )
                                .clip(dockShape)
                                .background(Color.White)
                                .border(
                                    width = 1.dp,
                                    color = Color(0xFFE2E8F0),
                                    shape = dockShape
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                primaryNavTabs.forEach { tab ->
                                    val selected = if (tab == BdEntTab.MORE) {
                                        currentTab in MORE_MENU_TABS || showMoreMenuSheet
                                    } else {
                                        currentTab == tab
                                    }
                                    val labelText = stringResource(tab.labelRes)
                                    val tabAccent = when {
                                        tab == BdEntTab.DASHBOARD -> Color(0xFF2563EB)
                                        tab == BdEntTab.ORDERS -> Color(0xFFFF6B2B)
                                        else -> tab.accentColor
                                    }
                                    val pillShape = RoundedCornerShape(24.dp)
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(56.dp)
                                            .then(
                                                if (selected) {
                                                    Modifier
                                                        .shadow(
                                                            elevation = 4.dp,
                                                            shape = pillShape,
                                                            ambientColor = tabAccent.copy(alpha = 0.22f),
                                                            spotColor = tabAccent.copy(alpha = 0.26f),
                                                            clip = false
                                                        )
                                                        .clip(pillShape)
                                                        .background(tabAccent.copy(alpha = 0.10f))
                                                        .border(
                                                            width = 1.dp,
                                                            color = tabAccent.copy(alpha = 0.28f),
                                                            shape = pillShape
                                                        )
                                                } else {
                                                    Modifier.clip(pillShape)
                                                }
                                            )
                                            .clickable {
                                                if (tab == BdEntTab.MORE) {
                                                    showMoreMenuSheet = true
                                                } else {
                                                    currentTab = tab
                                                }
                                            }
                                            .testTag(tab.testTag)
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = labelText,
                                                tint = if (selected) {
                                                    tabAccent
                                                } else {
                                                    if (semantic.isDark) Color(0xFF8FA2BC) else Color(0xFF6B7C93)
                                                },
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Text(
                                                text = labelText,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) {
                                                    tabAccent
                                                } else {
                                                    if (semantic.isDark) Color(0xFF9FB1C8) else Color(0xFF5A6B82)
                                                },
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = semantic.glassFillStrong,
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        header = {
                            if (readyState != null && (canCreateOrder || canCreateEstimate || canCreatePurchaseOrder)) {
                                FloatingActionButton(
                                    onClick = {
                                        createDocumentTypeRaw = when {
                                            canCreateOrder -> OrderDocumentType.ORDER.name
                                            canCreateEstimate -> OrderDocumentType.ESTIMATE.name
                                            else -> OrderDocumentType.PURCHASE_ORDER.name
                                        }
                                        prefilledOrderLocation = ""
                                        prefilledOrderProducts = emptyList()
                                        showCreateOrder = true
                                    },
                                    elevation = FloatingActionButtonDefaults.bottomAppBarFabElevation(),
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = Color.White,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .padding(top = 8.dp, bottom = 12.dp)
                                        .testTag("rail_new_order_fab")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = stringResource(R.string.cd_orders_add_fab)
                                    )
                                }
                            }
                        }
                    ) {
                        primaryNavTabs.forEach { tab ->
                            val selected = if (tab == BdEntTab.MORE) {
                                currentTab in MORE_MENU_TABS || showMoreMenuSheet
                            } else {
                                currentTab == tab
                            }
                            val labelId = tab.labelRes
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab == BdEntTab.MORE) {
                                        showMoreMenuSheet = true
                                    } else {
                                        currentTab = tab
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(labelId)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(labelId),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 960.dp)
                            .fillMaxSize()
                    ) {
                        when (val state = uiState) {
                            BdEntUiState.Loading -> {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(36.dp))
                                    Text(
                                        text = bi("Loading BD Enterprises...", "BD Enterprises लोड हो रहा है..."),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 12.dp)
                                    )
                                }
                            }

                            is BdEntUiState.Error -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = if (state.isQuotaExceeded) {
                                            bi(
                                                "Temporarily Unavailable",
                                                "अस्थायी रूप से अनुपलब्ध"
                                            )
                                        } else {
                                            bi("Could not load BD Enterprises data", "BD Enterprises डेटा लोड नहीं हो सका")
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = if (state.isQuotaExceeded) {
                                            LocalBdEntColors.current.warning
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        },
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = if (state.isQuotaExceeded) {
                                            bi(
                                                "Daily service limit reached for today. Please try again later.",
                                                "आज के लिए दैनिक लिमिट पूरी हो गई है। कृपया बाद में पुनः प्रयास करें।"
                                            )
                                        } else {
                                            state.message
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                    if (state.isPermissionDenied) {
                                        Text(
                                            text = bi(
                                                "Your account (${access.email}) permissions may have been updated. Tap Retry to refresh access or switch account.",
                                                "आपके खाते (${access.email}) की अनुमतियाँ बदल सकती हैं। एक्सेस रिफ्रेश करने के लिए पुनः प्रयास करें या खाता बदलें।"
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(top = 8.dp)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.padding(top = 18.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Button(
                                            onClick = {
                                                viewModel.retrySync()
                                                if (!state.isQuotaExceeded) {
                                                    onRefreshAccess()
                                                }
                                            },
                                            modifier = Modifier.testTag("retry_cloud_sync_button")
                                        ) {
                                            Text(bi("Retry", "पुनः प्रयास करें"))
                                        }
                                        if (state.isPermissionDenied) {
                                            OutlinedButton(
                                                onClick = onSignOut,
                                                modifier = Modifier.testTag("error_sign_out_button")
                                            ) {
                                                Text(bi("Switch Account", "खाता बदलें"))
                                            }
                                        }
                                    }
                                }
                            }

                            is BdEntUiState.Ready -> {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        when (currentTab) {
                                    BdEntTab.DASHBOARD, BdEntTab.MORE -> DashboardScreen(
                                        state = state,
                                        access = access,
                                        companyDetails = companyDetails,
                                        firmProfilesVersion = firmProfilesVersion,
                                        onSelectFirm = { chosen ->
                                            companyDetails = CompanyDetailsStore.setActiveFirm(context, chosen)
                                            viewModel.emitMessage(
                                                biText(
                                                    lang,
                                                    "Active firm switched to ${companyDetails.companyName}",
                                                    "सक्रिय फर्म बदली गई: ${companyDetails.companyName}"
                                                )
                                            )
                                        },
                                        onNewOrder = {
                                            if (canCreateOrder) {
                                                createDocumentTypeRaw = OrderDocumentType.ORDER.name
                                                prefilledOrderLocation = ""
                                                prefilledOrderProducts = emptyList()
                                                showCreateOrder = true
                                            } else {
                                                viewModel.emitMessage(
                                                    biText(
                                                        lang,
                                                        "Admin permission required to create Sale Orders.",
                                                        "सेल ऑर्डर बनाने के लिए एडमिन की अनुमति आवश्यक है।"
                                                    )
                                                )
                                            }
                                        },
                                        onNewEstimate = {
                                            if (canCreateEstimate) {
                                                createDocumentTypeRaw = OrderDocumentType.ESTIMATE.name
                                                prefilledOrderLocation = ""
                                                prefilledOrderProducts = emptyList()
                                                showCreateOrder = true
                                            } else {
                                                viewModel.emitMessage(
                                                    biText(
                                                        lang,
                                                        "Admin permission required to create Sale Estimates.",
                                                        "सेल एस्टीमेट बनाने के लिए एडमिन की अनुमति आवश्यक है।"
                                                    )
                                                )
                                            }
                                        },
                                        onNewPurchaseOrder = {
                                            if (canCreatePurchaseOrder) {
                                                createDocumentTypeRaw = OrderDocumentType.PURCHASE_ORDER.name
                                                prefilledOrderLocation = ""
                                                prefilledOrderProducts = emptyList()
                                                showCreateOrder = true
                                            } else {
                                                viewModel.emitMessage(
                                                    biText(
                                                        lang,
                                                        "Admin permission required to create PI.",
                                                        "PI बनाने के लिए एडमिन की अनुमति आवश्यक है।"
                                                    )
                                                )
                                            }
                                        },
                                        onAddItem = {
                                            if (canCreateItem) {
                                                editingProduct = null
                                                showProductDialog = true
                                            } else {
                                                viewModel.emitMessage(
                                                    biText(
                                                        lang,
                                                        "Admin permission required to create new items.",
                                                        "नया आइटम बनाने के लिए एडमिन की अनुमति आवश्यक है।"
                                                    )
                                                )
                                            }
                                        },
                                        onOpenOrders = {
                                            ordersTypeFilterRaw = null
                                            ordersLocationGroupRaw = null
                                            ordersStatusFilterRaw = null
                                            ordersPendingItemsMode = false
                                            currentTab = BdEntTab.ORDERS
                                        },
                                        onOpenItems = {
                                            currentTab = BdEntTab.STOCK
                                        },
                                        onOpenPriceList = {
                                            if (isMainAdmin || canViewPriceList) {
                                                currentTab = BdEntTab.PRICE_LIST
                                            } else {
                                                viewModel.emitMessage(
                                                    biText(
                                                        lang,
                                                        "Admin permission required to view Price List.",
                                                        "प्राइस लिस्ट देखने के लिए एडमिन की अनुमति आवश्यक है।"
                                                    )
                                                )
                                            }
                                        },
                                        onOpenLocationGroup = { group ->
                                            ordersTypeFilterRaw = null
                                            ordersLocationGroupRaw = group.name
                                            ordersStatusFilterRaw = null
                                            ordersPendingItemsMode = false
                                            currentTab = BdEntTab.ORDERS
                                        },
                                        onNewOrderForLocationGroup = { group ->
                                            if (!access.canAccessLocation(group)) {
                                                viewModel.emitMessage(
                                                    biText(
                                                        lang,
                                                        "Admin has not enabled ${group.label} access for your account.",
                                                        "एडमिन ने आपके खाते के लिए ${group.localizedLabel(lang)} का एक्सेस चालू नहीं किया है।"
                                                    )
                                                )
                                            } else if (canCreateOrder) {
                                                createDocumentTypeRaw = OrderDocumentType.ORDER.name
                                                prefilledOrderLocation = group.label
                                                prefilledOrderProducts = emptyList()
                                                showCreateOrder = true
                                            } else {
                                                viewModel.emitMessage(
                                                    biText(
                                                        lang,
                                                        "Admin permission required to create Sale Orders.",
                                                        "सेल ऑर्डर बनाने के लिए एडमिन की अनुमति आवश्यक है।"
                                                    )
                                                )
                                            }
                                        },
                                        onOpenOrderInvoice = { order ->
                                            invoiceStartPendingOnly = false
                                            viewingInvoiceOrderId = order.id
                                        },
                                        onOpenPendingOrders = {
                                            ordersTypeFilterRaw = null
                                            ordersLocationGroupRaw = null
                                            ordersStatusFilterRaw = OrderStatus.PENDING.name
                                            ordersPendingItemsMode = false
                                            currentTab = BdEntTab.ORDERS
                                        },
                                        onOpenDispatchedOrders = {
                                            ordersTypeFilterRaw = null
                                            ordersLocationGroupRaw = null
                                            ordersStatusFilterRaw = OrderStatus.DISPATCHED.name
                                            ordersPendingItemsMode = false
                                            currentTab = BdEntTab.ORDERS
                                        },
                                        onOpenNotStockOrders = {
                                            ordersTypeFilterRaw = null
                                            ordersLocationGroupRaw = null
                                            ordersStatusFilterRaw = OrderStatus.NOT_STOCK.name
                                            ordersPendingItemsMode = false
                                            currentTab = BdEntTab.ORDERS
                                        },
                                        onOpenReports = {
                                            showReportsScreen = true
                                        },
                                        onOpenTeamSettings = {
                                            currentTab = BdEntTab.BACKUP
                                        },
                                        onOpenSettingsMenu = {
                                            showMoreMenuSheet = true
                                        },
                                        unreadNotificationCount = unreadNotificationCount,
                                        notifications = notificationsList,
                                        onMarkAllNotificationsRead = markAllNotificationsRead,
                                        onNotificationItemClick = handleNotificationClick,
                                        onOpenNotifications = {
                                            systemNotifPermissionGranted = BdEntNotificationHelper.hasSystemPermission(context)
                                            showNotificationsSheet = true
                                        },
                                        onSyncNow = viewModel::syncNow
                                    )

                                    BdEntTab.ORDERS -> OrdersScreen(
                                        state = state,
                                        isAdmin = isAdmin,
                                        isBootstrapOwner = isMainAdmin,
                                        isMainAdmin = isMainAdmin,
                                        deliveryBoys = activeDeliveryBoys,
                                        onAssignDeliveryBoy = { targetOrder, selectedBoy ->
                                            orderViewModel.assignDeliveryBoy(
                                                order = targetOrder,
                                                deliveryBoyEmail = selectedBoy?.email.orEmpty(),
                                                deliveryBoyName = selectedBoy?.name.orEmpty()
                                            )
                                        },
                                        canCreateOrder = canCreateOrder,
                                        canCreateEstimate = canCreateEstimate,
                                        canCreatePurchaseOrder = canCreatePurchaseOrder,
                                        canDeliverOrder = canDeliverOrder,
                                        canDelete = isMainAdmin,
                                        allowedLocationGroups = allowedLocationGroups,
                                        typeFilter = ordersTypeFilterRaw
                                            ?.let { OrderDocumentType.fromRaw(it) }
                                            ?.takeUnless { it == OrderDocumentType.DELIVERY_NOTE },
                                        onTypeFilterChanged = { ordersTypeFilterRaw = it?.name },
                                        locationGroupFilter = OrderLocationGroup.fromRaw(ordersLocationGroupRaw),
                                        onLocationGroupFilterChanged = { ordersLocationGroupRaw = it?.name },
                                        statusFilter = ordersStatusFilterRaw?.let { raw ->
                                            runCatching { OrderStatus.valueOf(raw) }.getOrNull()
                                        },
                                        onStatusFilterChanged = { ordersStatusFilterRaw = it?.name },
                                        showPendingItemsMode = ordersPendingItemsMode,
                                        onPendingItemsModeChanged = { ordersPendingItemsMode = it },
                                        onCreateOrder = {
                                            if (canCreateOrder) {
                                                createDocumentTypeRaw = OrderDocumentType.ORDER.name
                                                prefilledOrderLocation = ""
                                                prefilledOrderProducts = emptyList()
                                                showCreateOrder = true
                                            } else {
                                                viewModel.emitMessage(
                                                    biText(
                                                        lang,
                                                        "Admin permission required to create Sale Orders.",
                                                        "सेल ऑर्डर बनाने के लिए एडमिन की अनुमति आवश्यक है।"
                                                    )
                                                )
                                            }
                                        },
                                        onCreateEstimate = {
                                            if (canCreateEstimate) {
                                                createDocumentTypeRaw = OrderDocumentType.ESTIMATE.name
                                                prefilledOrderLocation = ""
                                                prefilledOrderProducts = emptyList()
                                                showCreateOrder = true
                                            } else {
                                                viewModel.emitMessage(
                                                    biText(
                                                        lang,
                                                        "Admin permission required to create Sale Estimates.",
                                                        "सेल एस्टीमेट बनाने के लिए एडमिन की अनुमति आवश्यक है।"
                                                    )
                                                )
                                            }
                                        },
                                        onCreatePurchaseOrder = {
                                            if (canCreatePurchaseOrder) {
                                                createDocumentTypeRaw = OrderDocumentType.PURCHASE_ORDER.name
                                                prefilledOrderLocation = ""
                                                prefilledOrderProducts = emptyList()
                                                showCreateOrder = true
                                            } else {
                                                viewModel.emitMessage(
                                                    biText(
                                                        lang,
                                                        "Admin permission required to create PI.",
                                                        "PI बनाने के लिए एडमिन की अनुमति आवश्यक है।"
                                                    )
                                                )
                                            }
                                        },
                                        onCreateOrderForLocation = { loc ->
                                            val targetGroup = OrderLocationGroup.fromLocationText(loc)
                                            if (targetGroup != null && !access.canAccessLocation(targetGroup)) {
                                                viewModel.emitMessage(
                                                    biText(
                                                        lang,
                                                        "Admin has not enabled ${targetGroup.label} access for your account.",
                                                        "एडमिन ने आपके खाते के लिए ${targetGroup.localizedLabel(lang)} का एक्सेस चालू नहीं किया है।"
                                                    )
                                                )
                                            } else if (canCreateOrder) {
                                                createDocumentTypeRaw = OrderDocumentType.ORDER.name
                                                prefilledOrderLocation = loc
                                                prefilledOrderProducts = emptyList()
                                                showCreateOrder = true
                                            } else {
                                                viewModel.emitMessage(
                                                    biText(
                                                        lang,
                                                        "Admin permission required to create Sale Orders.",
                                                        "सेल ऑर्डर बनाने के लिए एडमिन की अनुमति आवश्यक है।"
                                                    )
                                                )
                                            }
                                        },
                                        onOpenInvoice = { order ->
                                            invoiceStartPendingOnly = false
                                            viewingInvoiceOrderId = order.id
                                        },
                                        onOpenOrderPendingItems = { order ->
                                            invoiceStartPendingOnly = true
                                            viewingInvoiceOrderId = order.id
                                        },
                                        onEditOrder = { order -> editingOrderId = order.id },
                                        onDeleteOrder = { order -> orderViewModel.deleteOrder(order.id) },
                                        onCancelOrder = { order -> orderViewModel.cancelOrder(order) },
                                        onRestoreCancelledOrder = { order -> orderViewModel.restoreCancelledOrder(order) },
                                        onUpdateStatus = { order, nextStatus ->
                                            orderViewModel.updateOrderStatus(
                                                orderId = order.id,
                                                newStatus = nextStatus,
                                                currentItems = order.items,
                                                onDuplicateCreated = { dupOrder ->
                                                    val parentFirm = CompanyDetailsStore.getOrderFirm(context, order)
                                                    CompanyDetailsStore.saveOrderFirm(context, dupOrder.id, parentFirm)
                                                    orderFirmTick++
                                                }
                                            )
                                        },
                                        onToggleItemDelivered = orderViewModel::toggleOrderItemDelivered,
                                        onUpdateItemStatus = orderViewModel::updateOrderItemStatus,
                                        onUpdateItemQuantity = { order, itemIdx, newQty, newDeliveredQty ->
                                            orderViewModel.updateOrderItemQuantity(order, itemIdx, newQty, newDeliveredQty)
                                        },
                                        onUpdateItemQuantityAndSplit = { order, itemIdx, newQty, newDeliveredQty ->
                                            orderViewModel.updateOrderItemQuantity(
                                                order = order,
                                                itemIndex = itemIdx,
                                                newQuantity = newQty,
                                                newDeliveredQty = newDeliveredQty,
                                                autoSplitAfterSave = true,
                                                onDuplicateCreated = { dupOrder ->
                                                    val parentFirm = CompanyDetailsStore.getOrderFirm(context, order)
                                                    CompanyDetailsStore.saveOrderFirm(context, dupOrder.id, parentFirm)
                                                    orderFirmTick++
                                                }
                                            )
                                        },
                                        onDispatchAvailableAndDuplicate = { order ->
                                            orderViewModel.dispatchAvailableAndDuplicatePending(
                                                order = order,
                                                onDuplicateCreated = { dupOrder ->
                                                    val parentFirm = CompanyDetailsStore.getOrderFirm(context, order)
                                                    CompanyDetailsStore.saveOrderFirm(context, dupOrder.id, parentFirm)
                                                    orderFirmTick++
                                                }
                                            )
                                        },
                                        onSplitOrderAllItems = { order, selections ->
                                            orderViewModel.splitOrderAllItems(
                                                order = order,
                                                selections = selections,
                                                onDuplicateCreated = { dupOrder ->
                                                    val parentFirm = CompanyDetailsStore.getOrderFirm(context, order)
                                                    CompanyDetailsStore.saveOrderFirm(context, dupOrder.id, parentFirm)
                                                    orderFirmTick++
                                                }
                                            )
                                        },
                                        onMarkAllItemsDelivered = orderViewModel::markAllOrderItemsDelivered,
                                        onConvertPiToOrder = { piOrder ->
                                            orderViewModel.convertPiToOrder(piOrder, currentOrdersList)
                                        },
                                        unreadChatCount = unreadChatCount,
                                        onOpenChatRoom = { showChatRoom = true },
                                        orderChatCounts = orderChatCounts,
                                        orderChatUnseenCounts = orderChatUnseenCounts,
                                        onOpenOrderChat = { order -> chattingOrderId = order.id },
                                        companyDetails = companyDetails,
                                        onSelectFirm = { chosen ->
                                            companyDetails = CompanyDetailsStore.setActiveFirm(context, chosen)
                                        },
                                        onOpenDeliveredArchive = {
                                            currentTab = BdEntTab.DELIVERED_ARCHIVE
                                        },
                                        onSyncNow = viewModel::syncNow,
                                        onSnackbarMessage = viewModel::emitMessage
                                    )

                                    BdEntTab.ESTIMATES -> SaleEstimatesScreen(
                                        state = state,
                                        companyDetails = companyDetails,
                                        canCreateEstimate = canCreateEstimate,
                                        canDelete = isMainAdmin,
                                        allowedLocationGroups = if (isMainAdmin) {
                                            OrderLocationGroup.entries.toSet()
                                        } else {
                                            allowedLocationGroups
                                        },
                                        isBusy = isBusy,
                                        onCreateEstimate = {
                                            if (canCreateEstimate) {
                                                createDocumentTypeRaw = OrderDocumentType.ESTIMATE.name
                                                prefilledOrderLocation = ""
                                                prefilledOrderProducts = emptyList()
                                                showCreateOrder = true
                                            }
                                        },
                                        onOpenEstimateSlip = { est ->
                                            invoiceStartPendingOnly = false
                                            viewingInvoiceOrderId = est.id
                                        },
                                        onEditEstimate = { est -> editingOrderId = est.id },
                                        onDeleteEstimate = { est -> orderViewModel.deleteOrder(est.id) },
                                        onSplitEstimateToWarehouses = { est, selections, targetStatus ->
                                            val parentFirm = CompanyDetailsStore.getOrderFirm(context, est)
                                            orderViewModel.splitEstimateToWarehouses(
                                                estimate = est,
                                                selections = selections,
                                                targetStatus = targetStatus,
                                                existingOrders = currentOrdersList
                                            ) { splitResult ->
                                                splitResult.createdOrders.forEach { created ->
                                                    CompanyDetailsStore.saveOrderFirm(context, created.id, parentFirm)
                                                }
                                                orderFirmTick++
                                            }
                                        },
                                        onSyncNow = viewModel::syncNow
                                    )

                                    BdEntTab.DELIVERY -> DeliveryTrackerScreen(
                                        orders = currentOrdersList,
                                        staff = state.staff,
                                        isAdmin = isAdmin,
                                        isMainAdmin = isMainAdmin,
                                        onOpenOrder = { order ->
                                            invoiceStartPendingOnly = false
                                            viewingInvoiceOrderId = order.id
                                        },
                                        onAssignDeliveryBoy = { order, selectedBoy ->
                                            orderViewModel.assignDeliveryBoy(
                                                order = order,
                                                deliveryBoyEmail = selectedBoy?.email.orEmpty(),
                                                deliveryBoyName = selectedBoy?.name.orEmpty()
                                            )
                                        },
                                        onManageTeam = { currentTab = BdEntTab.BACKUP },
                                        onSyncNow = viewModel::syncNow,
                                        onSnackbarMessage = viewModel::emitMessage
                                    )

                                    BdEntTab.PARTIES -> PartiesScreen(
                                        state = state,
                                        companyDetails = companyDetails,
                                        isAdmin = isAdmin,
                                        canCreateParty = canCreateItem,
                                        currentUserUid = user.uid,
                                        canDelete = isMainAdmin,
                                        isBusy = isBusy,
                                        partyImportProgress = partyImportProgress,
                                        onImportBundledMasterParties = { viewModel.importBundledMasterParties(context) },
                                        onImportPartiesFromUri = { uri -> viewModel.importPartiesFromUri(context, uri) },
                                        onAddParty = { initialCity ->
                                            if (canCreateItem) {
                                                editingParty = null
                                                prefilledPartyCity = initialCity
                                                showPartyDialog = true
                                            } else {
                                                viewModel.emitMessage(
                                                    biText(
                                                        lang,
                                                        "Main Admin permission (Create Item) required to add new parties.",
                                                        "नई पार्टी जोड़ने के लिए मेन एडमिन की अनुमति (Create Item) आवश्यक है।"
                                                    )
                                                )
                                            }
                                        },
                                        onEditParty = { party ->
                                            if (isAdmin || party.createdByUid == user.uid) {
                                                editingParty = party
                                                prefilledPartyCity = ""
                                                showPartyDialog = true
                                            } else {
                                                viewModel.emitMessage(
                                                    biText(
                                                        lang,
                                                        "Admin permission required to edit this party.",
                                                        "इस पार्टी को संपादित करने के लिए एडमिन की अनुमति आवश्यक है।"
                                                    )
                                                )
                                            }
                                        },
                                        onDeleteParty = { party -> viewModel.deleteParty(party.id) },
                                        onAutoDefineMissingCities = viewModel::autoDefineMissingPartyCities,
                                        onOpenOrderInvoice = { order -> viewingInvoiceOrderId = order.id },
                                        onSyncNow = viewModel::syncNow,
                                        onSnackbarMessage = viewModel::emitMessage
                                    )

                                    BdEntTab.STOCK -> StockScreen(
                                        state = state,
                                        companyDetails = companyDetails,
                                        isAdmin = isAdmin,
                                        canCreateItem = canCreateItem,
                                        canDelete = isMainAdmin,
                                        canCreateOrder = canCreateAnyOrderDoc,
                                        isBusy = isBusy,
                                        masterImportProgress = masterImportProgress,
                                        onImportBundledMasterList = { viewModel.importBundledMasterItems(context) },
                                        onImportItemsFromUri = { uri -> viewModel.importItemsFromUri(context, uri) },
                                        onFillMissingDescriptions = { viewModel.fillMissingProductDescriptions(context) },
                                        onAddProduct = { initGroup, initSubGroup ->
                                            if (canCreateItem) {
                                                editingProduct = null
                                                prefilledProductGroup = initGroup
                                                prefilledProductSubGroup = initSubGroup
                                                showProductDialog = true
                                            } else {
                                                viewModel.emitMessage(
                                                    biText(
                                                        lang,
                                                        "Admin permission required to create new items.",
                                                        "नया आइटम बनाने के लिए एडमिन की अनुमति आवश्यक है।"
                                                    )
                                                )
                                            }
                                        },
                                        onEditProduct = { prod ->
                                            if (isMainAdmin || canCreateItem) {
                                                editingProduct = prod
                                                prefilledProductGroup = ""
                                                prefilledProductSubGroup = ""
                                                showProductDialog = true
                                            } else {
                                                viewModel.emitMessage(
                                                    biText(
                                                        lang,
                                                        "Main Admin permission (Create Item) required to edit items.",
                                                        "आइटम संपादित करने के लिए मेन एडमिन की अनुमति (Create Item) आवश्यक है।"
                                                    )
                                                )
                                            }
                                        },
                                        onDeleteProduct = { prod -> viewModel.deleteProduct(prod.id) },
                                        onDeleteProductsPermanently = { ids, onDone ->
                                            viewModel.deleteProductsPermanently(ids, onDone)
                                        },
                                        onCreateCatalogFolder = { parentPath, folderName, onDone ->
                                            viewModel.createCatalogFolder(parentPath, folderName, onDone)
                                        },
                                        onMoveProductsToFolder = { products, targetPath, onDone ->
                                            viewModel.moveProductsToFolder(products, targetPath, onDone)
                                        },
                                        onRenameItemGroup = { oldName, newName, onDone ->
                                            viewModel.renameItemGroup(oldName, newName, onDone)
                                        },
                                        onRenameItemSubGroup = { groupName, oldSub, newSub, onDone ->
                                            viewModel.renameItemSubGroup(groupName, oldSub, newSub, onDone)
                                        },
                                        onChangeProductGroup = { prod, newGroup, newSub, onDone ->
                                            viewModel.updateProductGroup(prod, newGroup, newSub, onDone)
                                        },
                                        onSaveGroupPhoto = { groupName, photoB64, onDone ->
                                            viewModel.saveItemGroupPhoto(groupName, photoB64, onDone)
                                        },
                                        onDeleteGroupPhoto = { groupName, onDone ->
                                            viewModel.deleteItemGroupPhoto(groupName, onDone)
                                        },
                                        onCreateOrderWithProducts = ::openCreateOrderWithProducts,
                                        onSyncNow = viewModel::syncNow,
                                        onSnackbarMessage = viewModel::emitMessage
                                    )

                                    BdEntTab.PRICE_LIST -> PriceListScreen(
                                        state = state,
                                        companyDetails = companyDetails,
                                        isAdmin = isAdmin,
                                        canCreateItem = canCreateItem,
                                        canDelete = isMainAdmin,
                                        canCreateOrder = canCreateAnyOrderDoc,
                                        isBusy = isBusy,
                                        onSavePriceListItem = { existingId, name, category, subGroup, unit, rate, gstPercent, mrp, minOrderQty, description, photoBase64, onDone ->
                                            viewModel.savePriceListItem(
                                                existingId = existingId,
                                                name = name,
                                                category = category,
                                                subGroup = subGroup,
                                                unit = unit,
                                                rate = rate,
                                                gstPercent = gstPercent,
                                                mrp = mrp,
                                                minOrderQty = minOrderQty,
                                                description = description,
                                                photoBase64 = photoBase64,
                                                onSuccess = onDone
                                            )
                                        },
                                        onDeletePriceListItem = { item -> viewModel.deletePriceListItem(item.id) },
                                        onSaveGroupPhoto = { groupName, photoB64, onDone ->
                                            viewModel.saveItemGroupPhoto(groupName, photoB64, onDone)
                                        },
                                        onDeleteGroupPhoto = { groupName, onDone ->
                                            viewModel.deleteItemGroupPhoto(groupName, onDone)
                                        },
                                        onCreateOrderWithProducts = ::openCreateOrderWithProducts,
                                        onSyncNow = viewModel::syncNow,
                                        onSnackbarMessage = viewModel::emitMessage
                                    )

                                    BdEntTab.DAY_ANALYST -> DayAnalystScreen(
                                        state = state,
                                        companyDetails = companyDetails,
                                        isAdmin = isAdmin,
                                        deletedEntries = if (isMainAdmin) deletedEntries else emptyList(),
                                        onOpenOrderInvoice = { order ->
                                            invoiceStartPendingOnly = false
                                            viewingInvoiceOrderId = order.id
                                        },
                                        onOpenOrderPendingItems = { order ->
                                            invoiceStartPendingOnly = true
                                            viewingInvoiceOrderId = order.id
                                        },
                                        onOpenFullMonthReport = {
                                            showReportsScreen = true
                                        },
                                        onSnackbarMessage = viewModel::emitMessage
                                    )

                                    BdEntTab.PI -> PiOrdersScreen(
                                        state = state,
                                        companyDetails = companyDetails,
                                        canCreatePi = canCreatePurchaseOrder,
                                        canConvertPiToOrder = canCreateOrder,
                                        canDelete = isMainAdmin,
                                        isMainAdmin = isMainAdmin,
                                        currentUserUid = user.uid,
                                        onCreatePi = {
                                            if (canCreatePurchaseOrder) {
                                                createDocumentTypeRaw = OrderDocumentType.PURCHASE_ORDER.name
                                                editingOrderId = null
                                                prefilledOrderLocation = ""
                                                prefilledOrderProducts = emptyList()
                                                showCreateOrder = true
                                            }
                                        },
                                        onOpenPiSlip = { pi ->
                                            invoiceStartPendingOnly = false
                                            viewingInvoiceOrderId = pi.id
                                        },
                                        onEditPi = { pi ->
                                            createDocumentTypeRaw = OrderDocumentType.PURCHASE_ORDER.name
                                            editingOrderId = pi.id
                                            prefilledOrderLocation = ""
                                            prefilledOrderProducts = emptyList()
                                            showCreateOrder = true
                                        },
                                        onDeletePi = { pi ->
                                            orderViewModel.deleteOrder(pi.id)
                                        },
                                        onConvertPiToOrder = { pi ->
                                            orderViewModel.convertPiToOrder(pi, currentOrdersList) { convertedOrderId ->
                                                invoiceStartPendingOnly = false
                                                viewingInvoiceOrderId = convertedOrderId
                                            }
                                        }
                                    )

                                    BdEntTab.DELIVERED_ARCHIVE -> DeliveredOrdersArchiveScreen(
                                        state = state,
                                        isAdmin = isAdmin,
                                        isMainAdmin = isMainAdmin,
                                        currentUserUid = user.uid,
                                        allowedLocationGroups = allowedLocationGroups,
                                        companyDetails = companyDetails,
                                        onSelectFirm = { chosen ->
                                            companyDetails = CompanyDetailsStore.setActiveFirm(context, chosen)
                                            orderFirmTick++
                                        },
                                        onOpenInvoice = { order ->
                                            invoiceStartPendingOnly = false
                                            viewingInvoiceOrderId = order.id
                                        },
                                        onBack = { currentTab = BdEntTab.ORDERS }
                                    )

                                    BdEntTab.BACKUP -> BackupScreen(
                                        state = state,
                                        access = access,
                                        companyDetails = companyDetails,
                                        onSelectFirm = { chosen ->
                                            companyDetails = CompanyDetailsStore.setActiveFirm(context, chosen)
                                        },
                                        onSaveCompanyDetails = { updated ->
                                            if (isMainAdmin) {
                                                val isCurrentActive = updated.resolvedFirm() == companyDetails.resolvedFirm()
                                                val saved = CompanyDetailsStore.saveFirmDetails(
                                                    context = context,
                                                    details = updated,
                                                    setAsActive = isCurrentActive
                                                )
                                                if (isCurrentActive) {
                                                    companyDetails = saved
                                                }
                                                orderFirmTick++
                                                workspaceScope.launch {
                                                    FirestoreDualBridge.upsertFirmProfile(saved)
                                                }
                                            }
                                        },
                                        isBusy = isBusy,
                                        onSaveStaff = { email, name, role, active, allowOrder, allowEstimate, allowPurchase, allowDeliver, allowCreateItem, allowPriceList, allowDelete, allowLocal, allowOut, allowShop, allowCounterOutside, isUpdate, onDone ->
                                            viewModel.saveStaffMember(
                                                email = email,
                                                name = name,
                                                role = role,
                                                active = active,
                                                canCreateOrder = allowOrder,
                                                canCreateEstimate = allowEstimate,
                                                canCreatePurchaseOrder = allowPurchase,
                                                canDeliverOrder = allowDeliver,
                                                canCreateItem = allowCreateItem,
                                                canViewPriceList = allowPriceList,
                                                canDelete = allowDelete,
                                                canAccessLocalIndore = allowLocal,
                                                canAccessOutOfIndore = allowOut,
                                                canAccessShopOrder = allowShop,
                                                canAccessCounterOutside = allowCounterOutside,
                                                isUpdate = isUpdate,
                                                onSuccess = onDone
                                            )
                                        },
                                        onUpdateStaffPermissions = viewModel::updateStaffPermissions,
                                        onToggleStaffActive = viewModel::toggleStaffActive,
                                        onDeleteStaff = viewModel::deleteStaffMember,
                                        onRestoreBackup = { payload -> viewModel.restoreBackup(payload) },
                                        onSignOut = onSignOut,
                                        onSnackbarMessage = viewModel::emitMessage,
                                        unreadChatCount = 0,
                                        onOpenChatRoom = {},
                                        deletedEntries = emptyList(),
                                        onPermanentlyDeleteEntry = viewModel::permanentlyDeleteDeletedEntry,
                                        onPermanentlyClearAllDeletedEntries = viewModel::permanentlyClearAllDeletedEntries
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

        if (showMoreMenuSheet) {
            val readyOrders = readyState?.orders.orEmpty()
            val estimatesCount = readyOrders.count { it.isEstimate() }
            val piCount = readyOrders.count { it.isPurchaseOrder() }
            val archivedDeliveredCount = remember(readyOrders, isAdmin, isMainAdmin, user.uid) {
                val confirmed = readyOrders.filterNot { it.isEstimate() || it.isPurchaseOrder() }
                if (isAdmin || isMainAdmin) {
                    confirmed.count { it.hasDeliveredPortion() }
                } else {
                    val ownedFamilyKeys = confirmed
                        .asSequence()
                        .filter { it.createdByUid == user.uid }
                        .map { it.splitFamilyKey() }
                        .toSet()
                    confirmed
                        .filter { order ->
                            user.uid.isBlank() ||
                                order.createdByUid == user.uid ||
                                (order.isSplitChildOrder() && order.splitFamilyKey() in ownedFamilyKeys)
                        }
                        .count { it.hasDeliveredPortion() }
                }
            }
            val partiesCount = readyState?.parties?.size ?: 0
            val itemsCount = readyState?.products?.size ?: 0
            val priceListCount = readyState?.priceListItems?.size ?: 0

            MoreMenuBottomSheet(
                activeTab = currentTab,
                isAdmin = isAdmin,
                canViewPriceList = isAdmin || canViewPriceList,
                estimatesCount = estimatesCount,
                partiesCount = partiesCount,
                itemsCount = itemsCount,
                priceListCount = priceListCount,
                piCount = piCount,
                deliveredArchiveCount = archivedDeliveredCount,
                onDismiss = { showMoreMenuSheet = false },
                onSelectTab = { chosen ->
                    showMoreMenuSheet = false
                    currentTab = chosen
                }
            )
        }
    }
}

private data class MoreMenuOption(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accentColor: Color,
    val badgeCount: Int? = null,
    val isActive: Boolean = false,
    val testTag: String,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoreMenuBottomSheet(
    activeTab: BdEntTab,
    isAdmin: Boolean,
    canViewPriceList: Boolean,
    estimatesCount: Int,
    partiesCount: Int,
    itemsCount: Int,
    priceListCount: Int,
    piCount: Int,
    deliveredArchiveCount: Int = 0,
    onDismiss: () -> Unit,
    onSelectTab: (BdEntTab) -> Unit
) {
    val isDark = false
    val sheetBg = Color.White
    val cardBg = Color.White
    val cardBorder = Color(0xFFE2E8F0)

    val options = buildList {
        if (isAdmin) {
            add(
                MoreMenuOption(
                    title = bi("Estimate", "एस्टीमेट"),
                    subtitle = bi("Sale Estimates", "सेल एस्टीमेट"),
                    icon = Icons.Rounded.Description,
                    accentColor = Color(0xFFF26522),
                    badgeCount = estimatesCount,
                    isActive = activeTab == BdEntTab.ESTIMATES,
                    testTag = "more_option_estimates",
                    onClick = { onSelectTab(BdEntTab.ESTIMATES) }
                )
            )
        }
        add(
            MoreMenuOption(
                title = bi("Parties", "पार्टी"),
                subtitle = bi("Party Ledger", "पार्टी खाता"),
                icon = Icons.Rounded.Groups,
                accentColor = Color(0xFF2563EB),
                badgeCount = partiesCount,
                isActive = activeTab == BdEntTab.PARTIES,
                testTag = "more_option_parties",
                onClick = { onSelectTab(BdEntTab.PARTIES) }
            )
        )
        add(
            MoreMenuOption(
                title = bi("Items", "आइटम"),
                subtitle = bi("Items Catalog", "आइटम सूची"),
                icon = Icons.Rounded.Inventory2,
                accentColor = Color(0xFFEA580C),
                badgeCount = itemsCount,
                isActive = activeTab == BdEntTab.STOCK,
                testTag = "more_option_items",
                onClick = { onSelectTab(BdEntTab.STOCK) }
            )
        )
        if (canViewPriceList) {
            add(
                MoreMenuOption(
                    title = bi("Price List", "प्राइस लिस्ट"),
                    subtitle = bi("Rates & MRP", "रेट और MRP"),
                    icon = Icons.Rounded.RequestQuote,
                    accentColor = Color(0xFFD97706),
                    badgeCount = priceListCount,
                    isActive = activeTab == BdEntTab.PRICE_LIST,
                    testTag = "more_option_price_list",
                    onClick = { onSelectTab(BdEntTab.PRICE_LIST) }
                )
            )
        }
        add(
            MoreMenuOption(
                title = bi("Team", "टीम"),
                subtitle = bi("Staff & Firms", "स्टाफ व फर्म"),
                icon = Icons.Rounded.AdminPanelSettings,
                accentColor = Color(0xFF7C3AED),
                badgeCount = null,
                isActive = activeTab == BdEntTab.BACKUP,
                testTag = "more_option_team",
                onClick = { onSelectTab(BdEntTab.BACKUP) }
            )
        )
        add(
            MoreMenuOption(
                title = bi("PI", "PI"),
                subtitle = bi("Proforma Invoice", "प्रोफॉर्मा इनवॉइस"),
                icon = Icons.Rounded.ShoppingBag,
                accentColor = Color(0xFF0D9488),
                badgeCount = piCount,
                isActive = activeTab == BdEntTab.PI,
                testTag = "more_option_pi",
                onClick = { onSelectTab(BdEntTab.PI) }
            )
        )
        add(
            MoreMenuOption(
                title = bi("Order Delivered", "ऑर्डर डिलीवर"),
                subtitle = bi("Date • Month • Year", "तारीख • महीना • साल"),
                icon = Icons.Rounded.TaskAlt,
                accentColor = Color(0xFF16A34A),
                badgeCount = deliveredArchiveCount,
                isActive = activeTab == BdEntTab.DELIVERED_ARCHIVE,
                testTag = "more_option_delivered_archive",
                onClick = { onSelectTab(BdEntTab.DELIVERED_ARCHIVE) }
            )
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = sheetBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = bi("More Options", "अन्य विकल्प"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = bi("Choose where you want to go", "जिस सेक्शन में जाना है उस पर टैप करें"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LanguageSwitcherPill(onDarkBackground = false)
            }

            options.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowItems.forEach { item ->
                        Surface(
                            onClick = item.onClick,
                            shape = RoundedCornerShape(18.dp),
                            color = if (item.isActive) item.accentColor.copy(alpha = if (isDark) 0.24f else 0.12f) else cardBg,
                            border = BorderStroke(
                                width = if (item.isActive) 1.6.dp else 1.dp,
                                color = if (item.isActive) item.accentColor else cardBorder
                            ),
                            shadowElevation = if (item.isActive) 0.dp else 2.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag(item.testTag)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    item.accentColor.copy(alpha = 0.84f),
                                                    item.accentColor
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.title,
                                        tint = Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (item.badgeCount != null) {
                                            Surface(
                                                shape = CircleShape,
                                                color = item.accentColor.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = item.badgeCount.toString(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = item.accentColor,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
