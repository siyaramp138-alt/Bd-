package com.example.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCartCheckout
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppLanguage
import com.example.data.BdEntFormatter
import com.example.data.BusinessFirm
import com.example.data.CatalogPdfShareHelper
import com.example.data.CompanyDetails
import com.example.data.CompanyDetailsStore
import com.example.data.DeliveryProofRecord
import com.example.data.DeliveryProofType
import com.example.data.ExportImportUtils
import com.example.data.LocalAppLanguage
import com.example.data.Order
import com.example.data.OrderDocumentType
import com.example.data.OrderLocationGroup
import com.example.data.OrderPhotoHelper
import com.example.data.OrderSplitFamilySummary
import com.example.data.OrderStatus
import com.example.data.PendingOrderItem
import com.example.data.StaffMember
import com.example.data.bi
import com.example.data.biText
import com.example.data.buildOrderSplitFamilyMap
import com.example.data.localizedLabel
import androidx.compose.ui.draw.shadow
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalBdEntColors
import com.example.ui.theme.MonoCodeSmall
import com.example.ui.theme.MonoCurrencyLarge
import com.example.ui.theme.MonoCurrencyMedium
import com.example.viewmodel.BdEntUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale


private enum class OrderSortOption(val label: String) {
    NEWEST_FIRST("Newest First"),
    HIGHEST_VALUE("Highest Value"),
    ORDER_NUMBER("Number #")
}

private fun OrderSortOption.localized(lang: AppLanguage): String = when (this) {
    OrderSortOption.NEWEST_FIRST -> biText(lang, "Newest First", "नवीनतम पहले")
    OrderSortOption.HIGHEST_VALUE -> biText(lang, "Highest Value", "अधिकतम राशि")
    OrderSortOption.ORDER_NUMBER -> biText(lang, "Number #", "क्रम संख्या #")
}

private enum class OrdersViewMode {
    LIST,
    BY_LOCATION
}

private data class LocationOrderGroup(
    val locationLabel: String,
    val rawLocation: String,
    val group: OrderLocationGroup?,
    val orders: List<Order>,
    val estimateValue: Double,
    val pendingCount: Int,
    val estimateCount: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersScreen(
    state: BdEntUiState.Ready,
    isAdmin: Boolean,
    isBootstrapOwner: Boolean = isAdmin,
    isMainAdmin: Boolean = isBootstrapOwner,
    deliveryBoys: List<StaffMember> = emptyList(),
    onAssignDeliveryBoy: (Order, StaffMember?) -> Unit = { _, _ -> },
    canCreateOrder: Boolean = isAdmin,
    canCreateEstimate: Boolean = isAdmin,
    canCreatePurchaseOrder: Boolean = isAdmin,
    canDeliverOrder: Boolean = isAdmin,
    canDelete: Boolean = isAdmin,
    allowedLocationGroups: Set<OrderLocationGroup> = OrderLocationGroup.entries.toSet(),
    typeFilter: OrderDocumentType?,
    onTypeFilterChanged: (OrderDocumentType?) -> Unit,
    locationGroupFilter: OrderLocationGroup? = null,
    onLocationGroupFilterChanged: (OrderLocationGroup?) -> Unit = {},
    statusFilter: OrderStatus? = null,
    onStatusFilterChanged: (OrderStatus?) -> Unit = {},
    showPendingItemsMode: Boolean = false,
    onPendingItemsModeChanged: (Boolean) -> Unit = {},
    onCreateOrder: () -> Unit,
    onCreateEstimate: () -> Unit,
    onCreatePurchaseOrder: () -> Unit = {},
    onCreateDeliveryNote: () -> Unit = {},
    onCreateOrderForLocation: (String) -> Unit = { onCreateOrder() },
    onOpenInvoice: (Order) -> Unit,
    onOpenOrderPendingItems: (Order) -> Unit = onOpenInvoice,
    onEditOrder: (Order) -> Unit = {},
    onDeleteOrder: (Order) -> Unit = {},
    onCancelOrder: (Order) -> Unit = {},
    onRestoreCancelledOrder: (Order) -> Unit = {},
    onUpdateStatus: (order: Order, newStatus: OrderStatus) -> Unit,
    onConvertPiToOrder: (Order) -> Unit = {},
    onToggleItemDelivered: (order: Order, itemIndex: Int, delivered: Boolean) -> Unit = { _, _, _ -> },
    onUpdateItemStatus: (order: Order, itemIndex: Int, targetStatus: OrderStatus) -> Unit = { order, idx, st ->
        when (st) {
            OrderStatus.DELIVERED -> onToggleItemDelivered(order, idx, true)
            OrderStatus.PENDING -> onToggleItemDelivered(order, idx, false)
            else -> Unit
        }
    },
    onUpdateItemQuantity: (order: Order, itemIndex: Int, newQuantity: Double, newDeliveredQty: Double) -> Unit = { _, _, _, _ -> },
    onUpdateItemQuantityAndSplit: (order: Order, itemIndex: Int, newQuantity: Double, newDeliveredQty: Double) -> Unit = { o, i, q, d ->
        onUpdateItemQuantity(o, i, q, d)
    },
    onDispatchAvailableAndDuplicate: (Order) -> Unit = {},
    onSplitOrderAllItems: (order: Order, selections: List<com.example.data.OrderItemSplitSelection>) -> Unit = { _, _ -> },
    onMarkAllItemsDelivered: (Order) -> Unit = {},
    unreadChatCount: Int = 0,
    onOpenChatRoom: () -> Unit = {},
    orderChatCounts: Map<String, Int> = emptyMap(),
    orderChatUnseenCounts: Map<String, Int> = emptyMap(),
    onOpenOrderChat: (Order) -> Unit = {},
    companyDetails: CompanyDetails = CompanyDetails(),
    onSelectFirm: (BusinessFirm) -> Unit = {},
    onOpenDeliveredArchive: () -> Unit = {},
    onSyncNow: () -> Unit = {},
    onSnackbarMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val semantic = LocalBdEntColors.current
    val lang = LocalAppLanguage.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val isFullAdmin = isMainAdmin || isBootstrapOwner || isAdmin
    val hasUnrestrictedLocations = isMainAdmin || isBootstrapOwner
    val visibleLocationGroups = remember(hasUnrestrictedLocations, allowedLocationGroups) {
        if (hasUnrestrictedLocations) OrderLocationGroup.entries else OrderLocationGroup.entries.filter { it in allowedLocationGroups }
    }
    val hasLocationAccess = hasUnrestrictedLocations || visibleLocationGroups.isNotEmpty()
    val effectiveCanCreateOrder = canCreateOrder && hasLocationAccess
    val effectiveCanCreateEstimate = canCreateEstimate && hasLocationAccess
    val effectiveCanCreatePurchaseOrder = canCreatePurchaseOrder && hasLocationAccess

    var searchQuery by remember { mutableStateOf("") }
    var selectedFirmFilter by remember(isFullAdmin) {
        mutableStateOf<BusinessFirm?>(if (isFullAdmin) null else companyDetails.resolvedFirm())
    }
    LaunchedEffect(companyDetails.firmId, isFullAdmin) {
        if (!isFullAdmin) {
            selectedFirmFilter = companyDetails.resolvedFirm()
        }
    }
    var viewMode by remember { mutableStateOf(OrdersViewMode.BY_LOCATION) }
    var sortOption by remember { mutableStateOf(OrderSortOption.NEWEST_FIRST) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var exportMenuExpanded by remember { mutableStateOf(false) }
    var pendingCsvContent by remember { mutableStateOf<String?>(null) }
    var lastSavedCsv by remember { mutableStateOf<ExportImportUtils.SavedCsvResult?>(null) }
    var isExportingCsv by remember { mutableStateOf(false) }
    var pendingSheetOrderId by remember { mutableStateOf<String?>(null) }
    var piToConvert by remember { mutableStateOf<Order?>(null) }
    var orderToDelete by remember { mutableStateOf<Order?>(null) }
    var orderToCancel by remember { mutableStateOf<Order?>(null) }
    var orderToRestore by remember { mutableStateOf<Order?>(null) }
    var showReturnedOnly by remember { mutableStateOf(false) }
    var orderToAssignDelivery by remember { mutableStateOf<Order?>(null) }
    var orderToDirectDeliver by remember { mutableStateOf<Order?>(null) }
    var wholeSplitTarget by remember { mutableStateOf<Triple<String, Int?, Double?>?>(null) }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        val content = pendingCsvContent
        pendingCsvContent = null
        if (uri != null && content != null) {
            coroutineScope.launch {
                val writeResult = withContext(Dispatchers.IO) {
                    ExportImportUtils.writeTextToUri(context, uri, content)
                }
                writeResult
                    .onSuccess {
                        onSnackbarMessage(biText(lang, "Orders CSV exported to device storage", "ऑर्डर CSV डिवाइस स्टोरेज में सेव हो गई"))
                    }
                    .onFailure {
                        onSnackbarMessage(biText(lang, "Failed to export CSV: ${it.message}", "CSV एक्सपोर्ट नहीं हो सकी: ${it.message}"))
                    }
            }
        }
    }

    fun exportCsvToDownloads(fileName: String, content: String, label: String) {
        if (isExportingCsv) return
        isExportingCsv = true
        coroutineScope.launch {
            val result = withContext(Dispatchers.IO) {
                ExportImportUtils.saveCsvToDownloads(context, fileName, content)
            }
            isExportingCsv = false
            result.onSuccess { saved ->
                lastSavedCsv = saved
                onSnackbarMessage(
                    biText(
                        lang,
                        "$label saved to ${saved.locationLabel}",
                        "$label सेव हो गई: ${saved.locationLabel}"
                    )
                )
            }.onFailure { err ->
                onSnackbarMessage(
                    biText(
                        lang,
                        "Failed to save CSV: ${err.message}",
                        "CSV सेव नहीं हो सकी: ${err.message}"
                    )
                )
            }
        }
    }

    val isFabExpanded by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 60
        }
    }
    val showScrollToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 1 }
    }

    val allConfirmedOrders = remember(state.orders, hasUnrestrictedLocations, isAdmin, allowedLocationGroups) {
        val base = state.orders.filterNot { it.isEstimate() || it.isPurchaseOrder() }
        if (isAdmin && !hasUnrestrictedLocations) {
            base.filter { order ->
                val group = order.resolvedLocationGroup()
                if (group != null) {
                    group in allowedLocationGroups
                } else {
                    allowedLocationGroups.size >= OrderLocationGroup.entries.size
                }
            }
        } else {
            base
        }
    }
    val splitFamilyMap = remember(allConfirmedOrders) { buildOrderSplitFamilyMap(allConfirmedOrders) }
    // OrderRepository already scopes Employee strictly to their own placed orders + split parts,
    // so both Admin and Employee see active Pending/Dispatched/Not Stock parts while delivered parts
    // move immediately to More -> Order Delivered.
    val roleScopedAllConfirmed = allConfirmedOrders
    val confirmedOrders = remember(roleScopedAllConfirmed) {
        // Move delivered orders immediately into More -> Order Delivered, and keep cancelled
        // orders inside the Cancelled notch so the default active feed stays clean.
        roleScopedAllConfirmed.filterNot { order ->
            order.isArchivedDeliveredOrder() || order.effectiveOrderStatus() == OrderStatus.CANCELLED
        }
    }
    val ordersTotalValue = remember(confirmedOrders) { confirmedOrders.sumOf { it.grandTotal } }
    val deliveredCount = remember(confirmedOrders) {
        confirmedOrders.count { it.effectiveOrderStatus() == OrderStatus.DELIVERED }
    }
    val notStockCount = remember(confirmedOrders) {
        confirmedOrders.count { it.effectiveOrderStatus() == OrderStatus.NOT_STOCK }
    }
    val returnedOrdersCount = remember(confirmedOrders) {
        confirmedOrders.count { it.hasReturnedItems() }
    }
    val allPendingItems = remember(confirmedOrders) {
        confirmedOrders.flatMap { order ->
            order.pendingItemsWithIndex().map { (idx, item) ->
                PendingOrderItem(order = order, itemIndex = idx, item = item)
            }
        }
    }
    val filteredPendingItems = remember(allPendingItems, searchQuery, locationGroupFilter, selectedFirmFilter) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        allPendingItems.filter { entry ->
            val matchesFirm = selectedFirmFilter == null ||
                CompanyDetailsStore.getOrderFirm(context, entry.order) == selectedFirmFilter
            val matchesLocationGroup = locationGroupFilter == null ||
                entry.order.resolvedLocationGroup() == locationGroupFilter
            val matchesQuery = q.isEmpty() ||
                entry.item.productName.lowercase(Locale.ROOT).contains(q) ||
                entry.order.orderNumber.lowercase(Locale.ROOT).contains(q) ||
                entry.order.partyName.lowercase(Locale.ROOT).contains(q) ||
                entry.order.transportName.lowercase(Locale.ROOT).contains(q) ||
                entry.order.orderLocation.lowercase(Locale.ROOT).contains(q)
            matchesFirm && matchesLocationGroup && matchesQuery
        }
    }

    piToConvert?.let { pendingPi ->
        AlertDialog(
            onDismissRequest = { piToConvert = null },
            title = { Text(bi("Convert Pending PI to Sale Order?", "पेंडिंग PI को सेल ऑर्डर में बदलें?")) },
            text = {
                Text(
                    bi(
                        "Convert Pending PI ${pendingPi.orderNumber} (${pendingPi.partyName}) into a confirmed Sale Order?",
                        "क्या आप पेंडिंग PI ${pendingPi.orderNumber} (${pendingPi.partyName}) को पक्के सेल ऑर्डर में बदलना चाहते हैं?"
                    )
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.purchase),
                    onClick = {
                        val target = pendingPi
                        piToConvert = null
                        onConvertPiToOrder(target)
                    },
                    modifier = Modifier.testTag("orders_confirm_convert_pi_btn")
                ) { Text(bi("Convert to Sale Order", "सेल ऑर्डर में बदलें")) }
            },
            dismissButton = {
                TextButton(onClick = { piToConvert = null }) { Text(bi("Cancel", "रद्द करें")) }
            }
        )
    }

    orderToDelete?.let { targetOrder ->
        val isTargetEst = targetOrder.isEstimate()
        val isTargetPi = targetOrder.isPurchaseOrder()
        val isTargetDn = targetOrder.isDeliveryNote()
        AlertDialog(
            onDismissRequest = { orderToDelete = null },
            title = {
                Text(
                    when {
                        isTargetEst -> bi("Delete Sale Estimate?", "सेल एस्टीमेट हटाएं?")
                        isTargetPi -> bi("Delete PI?", "PI हटाएं?")
                        isTargetDn -> bi("Delete Delivery Note?", "डिलीवरी नोट हटाएं?")
                        else -> bi("Delete Order?", "ऑर्डर हटाएं?")
                    }
                )
            },
            text = {
                Text(
                    bi(
                        "Permanently delete ${targetOrder.orderNumber} (${targetOrder.partyName})? This will remove it from all devices.",
                        "क्या आप ${targetOrder.orderNumber} (${targetOrder.partyName}) को हमेशा के लिए हटाना चाहते हैं? यह सभी डिवाइस से हट जाएगा।"
                    )
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        val toRemove = targetOrder
                        orderToDelete = null
                        onDeleteOrder(toRemove)
                    },
                    modifier = Modifier.testTag("orders_confirm_delete_btn")
                ) { Text(bi("Delete", "हटाएं")) }
            },
            dismissButton = {
                TextButton(onClick = { orderToDelete = null }) { Text(bi("Cancel", "रद्द करें")) }
            }
        )
    }

    orderToCancel?.let { targetOrder ->
        AlertDialog(
            onDismissRequest = { orderToCancel = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Cancel,
                    contentDescription = null,
                    tint = Color(0xFFDC2626)
                )
            },
            title = {
                Text(
                    text = bi("Cancel Order?", "ऑर्डर कैंसल करें?"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    bi(
                        "Mark ${targetOrder.orderNumber} (${targetOrder.partyName}) as CANCELLED? All non-delivered items in this order will show CANCELLED.",
                        "क्या ${targetOrder.orderNumber} (${targetOrder.partyName}) को CANCELLED मार्क करना है? इस ऑर्डर के सभी आइटम पर CANCELLED लिखा आ जाएगा।"
                    )
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFDC2626),
                        contentColor = Color.White
                    ),
                    onClick = {
                        val toCancel = targetOrder
                        orderToCancel = null
                        onCancelOrder(toCancel)
                    },
                    modifier = Modifier.testTag("orders_confirm_cancel_btn")
                ) { Text(bi("Cancel Order", "ऑर्डर कैंसल करें")) }
            },
            dismissButton = {
                TextButton(onClick = { orderToCancel = null }) { Text(bi("Back", "वापस")) }
            }
        )
    }

    orderToRestore?.let { targetOrder ->
        AlertDialog(
            onDismissRequest = { orderToRestore = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Restore,
                    contentDescription = null,
                    tint = Color(0xFF059669)
                )
            },
            title = {
                Text(
                    text = bi("Convert Back to Order?", "वापस ऑर्डर में बदलें?"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    bi(
                        "Restore cancelled ${targetOrder.orderNumber} (${targetOrder.partyName}) back into an active Pending order?",
                        "क्या कैंसल हुए ${targetOrder.orderNumber} (${targetOrder.partyName}) को वापस एक्टिव पेंडिंग ऑर्डर में बदलना है?"
                    )
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF059669),
                        contentColor = Color.White
                    ),
                    onClick = {
                        val toRestore = targetOrder
                        orderToRestore = null
                        onRestoreCancelledOrder(toRestore)
                    },
                    modifier = Modifier.testTag("orders_confirm_restore_btn")
                ) { Text(bi("Convert to Order", "ऑर्डर में बदलें")) }
            },
            dismissButton = {
                TextButton(onClick = { orderToRestore = null }) { Text(bi("Back", "वापस")) }
            }
        )
    }

    orderToAssignDelivery?.let { targetOrder ->
        AssignDeliveryBoyDialog(
            order = targetOrder,
            deliveryBoys = deliveryBoys,
            onDismiss = { orderToAssignDelivery = null },
            onAssign = { selectedBoy ->
                val target = targetOrder
                orderToAssignDelivery = null
                onAssignDeliveryBoy(target, selectedBoy)
            }
        )
    }

    orderToDirectDeliver?.let { targetOrder ->
        AlertDialog(
            onDismissRequest = { orderToDirectDeliver = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = semantic.success
                )
            },
            title = {
                Text(
                    text = bi("Mark Order Delivered?", "ऑर्डर को डायरेक्ट डिलीवर करें?"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    bi(
                        "Directly mark all ${targetOrder.items.size} item(s) for ${targetOrder.partyName} as Delivered?",
                        "${targetOrder.partyName} के सभी ${targetOrder.items.size} आइटम को डायरेक्ट डिलीवर मार्क करें?"
                    )
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = semantic.success,
                        contentColor = Color.White
                    ),
                    onClick = {
                        val target = targetOrder
                        orderToDirectDeliver = null
                        onMarkAllItemsDelivered(target)
                    },
                    modifier = Modifier.testTag("orders_confirm_direct_deliver_btn")
                ) {
                    Text(bi("Mark Delivered", "डिलीवर करें"))
                }
            },
            dismissButton = {
                TextButton(onClick = { orderToDirectDeliver = null }) {
                    Text(bi("Cancel", "रद्द करें"))
                }
            }
        )
    }

    var editingQtyTarget by remember { mutableStateOf<Pair<String, Int>?>(null) }
    val partyGstFallbackById = remember(state.parties) {
        state.parties.associate { it.id to it.gstOrAddress }
    }
    val partyGstFallbackByName = remember(state.parties) {
        state.parties.associate { it.name.trim().lowercase(Locale.ROOT) to it.gstOrAddress }
    }
    fun resolvePartyGstFallback(order: Order): String {
        if (order.partyId.isNotBlank()) {
            partyGstFallbackById[order.partyId]?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return partyGstFallbackByName[order.partyName.trim().lowercase(Locale.ROOT)].orEmpty()
    }

    wholeSplitTarget?.let { (targetOrderId, overrideIdx, overrideDispatchQty) ->
        val targetOrder = state.orders.firstOrNull { it.id == targetOrderId }
        if (targetOrder != null) {
            OrderWholeSplitSheet(
                order = targetOrder,
                initialOverrideIndex = overrideIdx,
                initialOverrideDispatchQty = overrideDispatchQty,
                onDismiss = { wholeSplitTarget = null },
                onConfirmSplit = { selections ->
                    wholeSplitTarget = null
                    onSplitOrderAllItems(targetOrder, selections)
                }
            )
        } else {
            wholeSplitTarget = null
        }
    }

    editingQtyTarget?.let { (targetOrderId, targetIdx) ->
        val targetOrder = state.orders.firstOrNull { it.id == targetOrderId }
        val targetItem = targetOrder?.items?.getOrNull(targetIdx)
        if (targetOrder != null && targetItem != null) {
            OrderItemQtyEditDialog(
                itemName = targetItem.productName,
                unit = targetItem.unit,
                initialOrderedQty = targetItem.quantity,
                initialDeliveredQty = targetOrder.itemDeliveredQty(targetItem),
                canAutoSplit = !targetOrder.isEstimate() && (isMainAdmin || canDeliverOrder) && targetOrder.items.size == 1,
                defaultAutoSplit = targetOrder.items.size == 1,
                onDismiss = { editingQtyTarget = null },
                onSave = { newQty, newDeliveredQty ->
                    editingQtyTarget = null
                    onUpdateItemQuantity(targetOrder, targetIdx, newQty, newDeliveredQty)
                },
                onSaveAndAutoSplit = { newQty, newDeliveredQty ->
                    editingQtyTarget = null
                    onUpdateItemQuantityAndSplit(targetOrder, targetIdx, newQty, newDeliveredQty)
                },
                onOpenWholeOrderSplit = if (!targetOrder.isEstimate() && (isMainAdmin || canDeliverOrder) && targetOrder.items.size > 1) {
                    { enteredDispatchQty ->
                        editingQtyTarget = null
                        wholeSplitTarget = Triple(targetOrder.id, targetIdx, enteredDispatchQty)
                    }
                } else {
                    null
                }
            )
        } else {
            editingQtyTarget = null
        }
    }

    val activePendingSheetOrder = pendingSheetOrderId?.let { id ->
        state.orders.firstOrNull { it.id == id }
    }
    if (activePendingSheetOrder != null) {
        ModalBottomSheet(
            onDismissRequest = { pendingSheetOrderId = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            val sheetFinalLocked = !activePendingSheetOrder.isEstimate() &&
                activePendingSheetOrder.isFinalDeliveryLocked() &&
                !isMainAdmin
            OrderPendingItemsSheet(
                order = activePendingSheetOrder,
                canMarkDelivered = !sheetFinalLocked && (isMainAdmin || canDeliverOrder),
                canManageStatuses = !sheetFinalLocked && (isMainAdmin || canDeliverOrder),
                onUpdateItemStatus = { idx, targetStatus ->
                    onUpdateItemStatus(activePendingSheetOrder, idx, targetStatus)
                },
                onEditItemQty = { idx ->
                    editingQtyTarget = activePendingSheetOrder.id to idx
                },
                onDispatchAvailableAndDuplicate = {
                    val target = activePendingSheetOrder
                    pendingSheetOrderId = null
                    onDispatchAvailableAndDuplicate(target)
                },
                onMarkAllDelivered = {
                    onMarkAllItemsDelivered(activePendingSheetOrder)
                    pendingSheetOrderId = null
                },
                onOpenOrder = {
                    val target = activePendingSheetOrder
                    pendingSheetOrderId = null
                    onOpenOrderPendingItems(target)
                }
            )
        }
    }

    val firmOrderCounts = remember(roleScopedAllConfirmed) {
        BusinessFirm.entries.associateWith { firm ->
            roleScopedAllConfirmed.count { CompanyDetailsStore.getOrderFirm(context, it) == firm }
        }
    }

    val firmFilteredOrders = remember(confirmedOrders, selectedFirmFilter) {
        if (selectedFirmFilter == null) {
            confirmedOrders
        } else {
            confirmedOrders.filter { order ->
                CompanyDetailsStore.getOrderFirm(context, order) == selectedFirmFilter
            }
        }
    }

    val allFirmFilteredOrders = remember(roleScopedAllConfirmed, selectedFirmFilter) {
        if (selectedFirmFilter == null) {
            roleScopedAllConfirmed
        } else {
            roleScopedAllConfirmed.filter { order ->
                CompanyDetailsStore.getOrderFirm(context, order) == selectedFirmFilter
            }
        }
    }

    val groupCounts = remember(allFirmFilteredOrders) {
        OrderLocationGroup.entries.associateWith { grp ->
            allFirmFilteredOrders.count { it.resolvedLocationGroup() == grp }
        }
    }

    val locationScopedOrders = remember(firmFilteredOrders, locationGroupFilter) {
        if (locationGroupFilter == null) {
            firmFilteredOrders
        } else {
            firmFilteredOrders.filter { it.resolvedLocationGroup() == locationGroupFilter }
        }
    }

    val allLocationScopedOrders = remember(allFirmFilteredOrders, locationGroupFilter) {
        if (locationGroupFilter == null) {
            allFirmFilteredOrders
        } else {
            allFirmFilteredOrders.filter { it.resolvedLocationGroup() == locationGroupFilter }
        }
    }

    val archivedLocationScopedCount = remember(allLocationScopedOrders) {
        allLocationScopedOrders.count { order -> order.hasDeliveredPortion() }
    }

    val statusPendingCount = remember(locationScopedOrders) {
        locationScopedOrders.count { order ->
            !order.isCancelled() &&
                !order.isDeliveredOrderRecord() &&
                (order.effectiveOrderStatus() == OrderStatus.PENDING || order.strictPendingItemCount() > 0)
        }
    }
    val statusDispatchedCount = remember(locationScopedOrders) {
        locationScopedOrders.count { order ->
            !order.isCancelled() &&
                (order.effectiveOrderStatus() == OrderStatus.DISPATCHED || order.dispatchedItemCount() > 0)
        }
    }
    val statusCancelledCount = remember(allLocationScopedOrders) {
        allLocationScopedOrders.count { order -> order.isCancelled() || order.hasCancelledItems() }
    }
    val statusNotStockCount = remember(locationScopedOrders) {
        locationScopedOrders.count { order ->
            !order.isCancelled() &&
                (order.effectiveOrderStatus() == OrderStatus.NOT_STOCK || order.notStockItemCount() > 0)
        }
    }

    val filtered = remember(
        locationScopedOrders,
        allLocationScopedOrders,
        typeFilter,
        searchQuery,
        statusFilter,
        sortOption,
        showReturnedOnly
    ) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        // Include cancelled/delivered entries when searching OR tapping the Cancelled status card,
        // while keeping the default active feed focused on Pending / Dispatched / Not Stock.
        val sourcePool = if (q.isNotEmpty() || statusFilter == OrderStatus.CANCELLED || statusFilter == OrderStatus.DELIVERED) {
            allLocationScopedOrders
        } else {
            locationScopedOrders
        }
        val matching = sourcePool.filter { order ->
            val matchesReturned = !showReturnedOnly || order.hasReturnedItems()
            val matchesType = typeFilter == null || typeFilter == OrderDocumentType.ESTIMATE || order.resolvedDocumentType() == typeFilter
            val matchesStatus = when (statusFilter) {
                null -> true
                OrderStatus.PENDING -> !order.isCancelled() &&
                    !order.isDeliveredOrderRecord() &&
                    (order.effectiveOrderStatus() == OrderStatus.PENDING || order.strictPendingItemCount() > 0)
                OrderStatus.DISPATCHED -> !order.isCancelled() &&
                    (order.effectiveOrderStatus() == OrderStatus.DISPATCHED || order.dispatchedItemCount() > 0)
                OrderStatus.NOT_STOCK -> !order.isCancelled() &&
                    (order.effectiveOrderStatus() == OrderStatus.NOT_STOCK || order.notStockItemCount() > 0)
                OrderStatus.CANCELLED -> order.isCancelled() || order.hasCancelledItems()
                OrderStatus.DELIVERED -> order.hasDeliveredPortion()
            }
            val matchesQuery = q.isEmpty() ||
                order.orderNumber.lowercase(Locale.ROOT).contains(q) ||
                order.partyName.lowercase(Locale.ROOT).contains(q) ||
                order.transportName.lowercase(Locale.ROOT).contains(q) ||
                order.orderLocation.lowercase(Locale.ROOT).contains(q) ||
                order.createdByName.lowercase(Locale.ROOT).contains(q) ||
                order.deliveryBoyName.lowercase(Locale.ROOT).contains(q) ||
                order.items.any {
                    it.productName.lowercase(Locale.ROOT).contains(q) ||
                        it.description.lowercase(Locale.ROOT).contains(q)
                }
            matchesReturned && matchesType && matchesStatus && matchesQuery
        }

        when (sortOption) {
            OrderSortOption.NEWEST_FIRST -> matching
            OrderSortOption.HIGHEST_VALUE -> matching.sortedByDescending { it.grandTotal }
            OrderSortOption.ORDER_NUMBER -> matching.sortedByDescending { it.orderNumber.lowercase(Locale.ROOT) }
        }
    }

    val locationGroups = remember(filtered, lang) {
        filtered
            .groupBy { it.resolvedLocationGroup() }
            .entries
            .map { (grp, groupOrders) ->
                LocationOrderGroup(
                    locationLabel = grp?.localizedLabel(lang) ?: biText(lang, "Other / Unassigned", "अन्य / असाइन नहीं"),
                    rawLocation = grp?.label ?: "",
                    group = grp,
                    orders = groupOrders,
                    estimateValue = groupOrders.filter { it.isEstimate() }.sumOf { it.grandTotal },
                    pendingCount = groupOrders.count { !it.isEstimate() && it.effectiveOrderStatus() == OrderStatus.PENDING },
                    estimateCount = groupOrders.count { it.isEstimate() }
                )
            }
            .sortedWith(
                compareBy<LocationOrderGroup> { it.group == null }
                    .thenBy { it.group?.ordinal ?: Int.MAX_VALUE }
            )
    }

    val addOrderContentDesc = stringResource(R.string.cd_orders_add_fab)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedVisibility(
                    visible = showScrollToTop,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut()
                ) {
                    SmallFloatingActionButton(
                        onClick = {
                            coroutineScope.launch { listState.animateScrollToItem(0) }
                        },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.testTag("orders_scroll_top_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowUp,
                            contentDescription = stringResource(R.string.cd_scroll_to_top)
                        )
                    }
                }

                if (effectiveCanCreateOrder) {
                    val fabIsPearlLight = !semantic.isDark && LocalAppThemePreset.current == AppThemePreset.SOFT_PEARL
                    if (fabIsPearlLight) {
                        NeumorphicGlowPill(
                            startColor = Color(0xFFFF7A38),
                            endColor = Color(0xFFFF4A3D),
                            shape = RoundedCornerShape(22.dp),
                            elevation = 14.dp,
                            onClick = {
                                if (locationGroupFilter != null) {
                                    onCreateOrderForLocation(locationGroupFilter.label)
                                } else {
                                    onCreateOrder()
                                }
                            },
                            modifier = Modifier
                                .height(54.dp)
                                .semantics { contentDescription = addOrderContentDesc }
                                .testTag("orders_add_fab")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = if (isFabExpanded) 20.dp else 16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                                if (isFabExpanded) {
                                    Text(
                                        text = stringResource(R.string.orders_fab_new_order),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    } else {
                        ExtendedFloatingActionButton(
                            onClick = {
                                if (locationGroupFilter != null) {
                                    onCreateOrderForLocation(locationGroupFilter.label)
                                } else {
                                    onCreateOrder()
                                }
                            },
                            expanded = isFabExpanded,
                            icon = {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null
                                )
                            },
                            text = {
                                Text(
                                    text = stringResource(R.string.orders_fab_new_order),
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .semantics { contentDescription = addOrderContentDesc }
                                .testTag("orders_add_fab")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val isDark = semantic.isDark
        val theme = LocalAppThemePreset.current
        val isPearlLight = !isDark && theme == AppThemePreset.SOFT_PEARL
        val pillSelectedBg = if (isDark) theme.darkPrimaryContainer else theme.softAccent
        val pillSelectedText = if (isDark) theme.darkInk else theme.lightInk
        val pillUnselectedBg = if (isDark) theme.darkCardTop else Color.White
        val pillUnselectedBorder = if (isDark) theme.darkCardBorder else theme.lightCardBorder
        val pillUnselectedText = if (isDark) theme.darkSubInk else theme.lightSubInk
        val accentBlue = if (isDark) theme.darkPrimary else theme.primary
        val fixedIconBlue = if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(
                    if (isDark) {
                        Brush.verticalGradient(listOf(theme.darkCanvas, theme.darkSurface))
                    } else if (isPearlLight) {
                        Brush.verticalGradient(
                            0f to theme.lightBgTop,
                            0.48f to theme.lightBgMid,
                            1f to theme.lightBgBottom
                        )
                    } else {
                        Brush.verticalGradient(
                            0f to theme.lightBgTop,
                            0.32f to theme.lightSheetTop,
                            1f to theme.lightSheetBottom
                        )
                    }
                )
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("orders_lazy_column"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Top Pure-White Single-Row Status Strip (Pending | Dispatched | Delivered | Not Stock)
                item(key = "orders_top_status_card") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isDark) theme.darkCardTop else Color.White,
                        shadowElevation = if (isDark) 4.dp else 6.dp,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isDark) theme.darkCardBorder else Color(0xFFE5ECF6)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("orders_status_filter_row")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OrderStatusSummaryChip(
                                label = OrderStatus.PENDING.localizedLabel(lang),
                                count = statusPendingCount,
                                indicatorColor = Color(0xFFEF4444),
                                gradientEndColor = Color(0xFFFF6B57),
                                selected = statusFilter == OrderStatus.PENDING && !showPendingItemsMode,
                                isDark = isDark,
                                onClick = {
                                    showReturnedOnly = false
                                    onPendingItemsModeChanged(false)
                                    onStatusFilterChanged(
                                        if (statusFilter == OrderStatus.PENDING) null else OrderStatus.PENDING
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("orders_status_pending")
                            )
                            OrderStatusSummaryChip(
                                label = bi("Dispatch", "डिस्पैच"),
                                count = statusDispatchedCount,
                                indicatorColor = Color(0xFFF59E0B),
                                gradientEndColor = Color(0xFFFFB52E),
                                selected = statusFilter == OrderStatus.DISPATCHED && !showPendingItemsMode,
                                isDark = isDark,
                                onClick = {
                                    showReturnedOnly = false
                                    onPendingItemsModeChanged(false)
                                    onStatusFilterChanged(
                                        if (statusFilter == OrderStatus.DISPATCHED) null else OrderStatus.DISPATCHED
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("orders_status_dispatched")
                            )
                            OrderStatusSummaryChip(
                                label = OrderStatus.CANCELLED.localizedLabel(lang),
                                count = statusCancelledCount,
                                indicatorColor = Color(0xFF475569),
                                gradientEndColor = Color(0xFF64748B),
                                selected = statusFilter == OrderStatus.CANCELLED && !showPendingItemsMode,
                                isDark = isDark,
                                onClick = {
                                    showReturnedOnly = false
                                    onPendingItemsModeChanged(false)
                                    onStatusFilterChanged(
                                        if (statusFilter == OrderStatus.CANCELLED) null else OrderStatus.CANCELLED
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("orders_status_cancelled")
                            )
                            OrderStatusSummaryChip(
                                label = OrderStatus.NOT_STOCK.localizedLabel(lang),
                                count = statusNotStockCount,
                                indicatorColor = Color(0xFF8B5CF6),
                                gradientEndColor = Color(0xFFA855F7),
                                selected = statusFilter == OrderStatus.NOT_STOCK && !showPendingItemsMode,
                                isDark = isDark,
                                onClick = {
                                    showReturnedOnly = false
                                    onPendingItemsModeChanged(false)
                                    onStatusFilterChanged(
                                        if (statusFilter == OrderStatus.NOT_STOCK) null else OrderStatus.NOT_STOCK
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("orders_status_not_stock")
                            )
                        }
                    }
                }

                // 2. Dashboard-Style Compact Firm Row + Row-Wise Warehouse Strip + Search Bar
                item(key = "orders_clean_top_controls") {
                    val allFirmDetails = remember(companyDetails.firmId) {
                        CompanyDetailsStore.loadAllFirms(context)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Dashboard-style Row-Wise Firm Cards at Compact Orders Block Size
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("orders_firm_filter_bar"),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            allFirmDetails.forEach { details ->
                                val firm = details.resolvedFirm()
                                val selected = selectedFirmFilter == firm
                                val countForFirm = firmOrderCounts[firm] ?: 0
                                val accent = when (firm) {
                                    BusinessFirm.BD_ENTERPRISES -> Color(0xFF1B8A3D)
                                    BusinessFirm.SHARDA_SALES_CORPORATION -> Color(0xFFEA580C)
                                    BusinessFirm.SHREE_NARAYAN_GROUP -> Color(0xFF1565C0)
                                }
                                Surface(
                                    onClick = {
                                        if (selectedFirmFilter == firm) {
                                            selectedFirmFilter = null
                                        } else {
                                            selectedFirmFilter = firm
                                            onSelectFirm(firm)
                                        }
                                    },
                                    shape = RoundedCornerShape(15.dp),
                                    color = if (isDark) {
                                        if (selected) accent.copy(alpha = 0.22f) else theme.darkCardTop
                                    } else {
                                        Color.White
                                    },
                                    shadowElevation = if (selected) 7.dp else 3.dp,
                                    border = BorderStroke(
                                        width = if (selected) 1.6.dp else 1.dp,
                                        color = if (selected) accent else if (isDark) theme.darkCardBorder else Color(0xFFE3EAF4)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                        .testTag("orders_firm_${firm.id}")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
                                        ) {
                                            FirmLogoAvatar(
                                                firm = firm,
                                                logoBase64 = details.logoBase64,
                                                size = 30.dp
                                            )
                                            Column(
                                                horizontalAlignment = Alignment.Start,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = firm.shortLabel,
                                                    fontSize = 11.sp,
                                                    lineHeight = 13.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (selected) accent else if (isDark) Color.White else Color(0xFF1A2538),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "$countForFirm",
                                                    fontSize = 11.sp,
                                                    lineHeight = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (selected) accent else if (isDark) Color(0xFFA0B0C8) else Color(0xFF5A6B82),
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .height(3.dp)
                                                .width(if (selected) 26.dp else 0.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(accent)
                                        )
                                    }
                                }
                            }

                            // Compact All Firms toggle in the same row
                            val allSelected = selectedFirmFilter == null
                            val allAccent = Color(0xFF2563EB)
                            Surface(
                                onClick = { selectedFirmFilter = null },
                                shape = RoundedCornerShape(15.dp),
                                color = if (isDark) {
                                    if (allSelected) allAccent.copy(alpha = 0.24f) else theme.darkCardTop
                                } else {
                                    if (allSelected) Color(0xFFEFF6FF) else Color.White
                                },
                                shadowElevation = if (allSelected) 6.dp else 3.dp,
                                border = BorderStroke(
                                    width = if (allSelected) 1.6.dp else 1.dp,
                                    color = if (allSelected) allAccent else if (isDark) theme.darkCardBorder else Color(0xFFE3EAF4)
                                ),
                                modifier = Modifier
                                    .width(58.dp)
                                    .height(54.dp)
                                    .testTag("orders_firm_all")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = bi("All", "सभी"),
                                            fontSize = 11.sp,
                                            lineHeight = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (allSelected) allAccent else if (isDark) Color.White else Color(0xFF1A2538),
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "${roleScopedAllConfirmed.size}",
                                            fontSize = 12.sp,
                                            lineHeight = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (allSelected) allAccent else if (isDark) Color(0xFFA0B0C8) else Color(0xFF5A6B82),
                                            maxLines = 1
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .height(3.dp)
                                            .width(if (allSelected) 22.dp else 0.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(allAccent)
                                    )
                                }
                            }
                        }

                        // 3. Warehouse / Location Groups — Single Clean Row-Wise White Strip
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isDark) theme.darkCardTop else Color.White,
                            shadowElevation = if (isDark) 3.dp else 4.dp,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isDark) theme.darkCardBorder else Color(0xFFE5ECF6)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("orders_location_filter_row")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val allLocSelected = locationGroupFilter == null
                                val allLocTint = if (isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8)
                                Surface(
                                    onClick = { onLocationGroupFilterChanged(null) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (allLocSelected) allLocTint.copy(alpha = if (isDark) 0.24f else 0.12f) else Color.Transparent,
                                    border = if (allLocSelected) {
                                        BorderStroke(1.2.dp, allLocTint.copy(alpha = 0.65f))
                                    } else {
                                        BorderStroke(1.dp, if (isDark) theme.darkCardBorder.copy(alpha = 0.5f) else Color(0xFFEEF2F8))
                                    },
                                    modifier = Modifier
                                        .weight(0.75f)
                                        .height(50.dp)
                                        .testTag("orders_location_filter_all")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 3.dp, vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = "${allFirmFilteredOrders.size}",
                                            fontSize = 13.sp,
                                            lineHeight = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (allLocSelected) allLocTint else if (isDark) Color.White else Color(0xFF1F2D42),
                                            maxLines = 1
                                        )
                                        Text(
                                            text = bi("All", "सभी"),
                                            fontSize = 9.5.sp,
                                            lineHeight = 11.sp,
                                            fontWeight = if (allLocSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (allLocSelected) allLocTint else if (isDark) Color(0xFFA0B0C8) else Color(0xFF5A6B82),
                                            maxLines = 1,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }

                                visibleLocationGroups.forEach { group ->
                                    val selected = locationGroupFilter == group
                                    val count = groupCounts[group] ?: 0
                                    val groupIcon = when (group) {
                                        OrderLocationGroup.LOCAL_INDORE -> Icons.Filled.Warehouse
                                        OrderLocationGroup.OUT_OF_INDORE -> Icons.Filled.LocalShipping
                                        OrderLocationGroup.SHOP_ORDER -> Icons.Filled.Storefront
                                        OrderLocationGroup.COUNTER_OUTSIDE -> Icons.Filled.Public
                                    }
                                    val groupTint = when (group) {
                                        OrderLocationGroup.LOCAL_INDORE -> if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
                                        OrderLocationGroup.OUT_OF_INDORE -> if (isDark) Color(0xFFFB923C) else Color(0xFFEA580C)
                                        OrderLocationGroup.SHOP_ORDER -> if (isDark) Color(0xFF34D399) else Color(0xFF059669)
                                        OrderLocationGroup.COUNTER_OUTSIDE -> if (isDark) Color(0xFFA78BFA) else Color(0xFF7C3AED)
                                    }
                                    val shortTwoLineLabel = when (group) {
                                        OrderLocationGroup.LOCAL_INDORE -> bi("Warehouse\nLocal", "वेयरहाउस\nलोकल")
                                        OrderLocationGroup.OUT_OF_INDORE -> bi("Warehouse\nOutstation", "वेयरहाउस\nआउटस्टेशन")
                                        OrderLocationGroup.SHOP_ORDER -> bi("Counter\nLocal", "काउंटर\nलोकल")
                                        OrderLocationGroup.COUNTER_OUTSIDE -> bi("Counter\nOutside", "काउंटर\nबाहर")
                                    }
                                    Surface(
                                        onClick = {
                                            onLocationGroupFilterChanged(if (selected) null else group)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) {
                                            groupTint.copy(alpha = if (isDark) 0.26f else 0.13f)
                                        } else {
                                            Color.Transparent
                                        },
                                        border = BorderStroke(
                                            width = if (selected) 1.3.dp else 1.dp,
                                            color = if (selected) groupTint else if (isDark) theme.darkCardBorder.copy(alpha = 0.5f) else Color(0xFFEEF2F8)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .testTag("orders_loc_group_filter_${group.name.lowercase(Locale.ROOT)}")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 3.dp, vertical = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = groupIcon,
                                                    contentDescription = null,
                                                    tint = groupTint,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = "$count",
                                                    fontSize = 12.sp,
                                                    lineHeight = 13.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (selected) groupTint else if (isDark) Color.White else Color(0xFF1F2D42),
                                                    maxLines = 1
                                                )
                                            }
                                            Text(
                                                text = shortTwoLineLabel,
                                                fontSize = 9.sp,
                                                lineHeight = 10.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) groupTint else if (isDark) Color(0xFFA0B0C8) else Color(0xFF5A6B82),
                                                maxLines = 2,
                                                textAlign = TextAlign.Center,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 4. Search Bar
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    text = bi("Search party, order #, city, item...", "पार्टी, ऑर्डर #, शहर, आइटम खोजें..."),
                                    color = if (isDark) Color(0xFFBBA896) else Color(0xFF7B8CA3)
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = if (isPearlLight) Color(0xFF4B6D9B) else fixedIconBlue,
                                    modifier = Modifier.size(22.dp)
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = bi("Clear", "साफ़ करें"),
                                            tint = if (isPearlLight) Color(0xFF4B6D9B) else fixedIconBlue
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(28.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentBlue,
                                unfocusedBorderColor = if (isPearlLight) Color(0xFFD2DDEB) else pillUnselectedBorder,
                                focusedContainerColor = if (isDark) pillUnselectedBg else Color.White,
                                unfocusedContainerColor = if (isDark) pillUnselectedBg else Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("orders_search_input")
                        )

                        // Sync retries automatically in the background without exposing sync/Firebase banners.
                    }
                }

            if (showPendingItemsMode) {
                if (filteredPendingItems.isEmpty()) {
                    item(key = "pending_items_empty") {
                        EmptyStateCard(
                            icon = Icons.Filled.CheckCircle,
                            title = if (allPendingItems.isEmpty()) bi("All items delivered!", "सभी आइटम डिलीवर हो चुके हैं!") else bi("No matching pending items", "कोई मिलते-जुलते पेंडिंग आइटम नहीं"),
                            subtitle = if (allPendingItems.isEmpty()) {
                                bi("Every item across your sale orders has been delivered.", "आपके सभी ऑर्डर के हर आइटम डिलीवर हो चुके हैं।")
                            } else {
                                bi("No pending items match your current search or location filter.", "आपकी खोज या लोकेशन फ़िल्टर से कोई पेंडिंग आइटम मेल नहीं खाता।")
                            },
                            ctaLabel = if (allPendingItems.isEmpty()) bi("Back to Orders", "ऑर्डर पर वापस जाएं") else bi("Clear Filters", "फ़िल्टर हटाएं"),
                            onCtaClick = {
                                if (allPendingItems.isEmpty()) {
                                    onPendingItemsModeChanged(false)
                                } else {
                                    searchQuery = ""
                                    selectedFirmFilter = null
                                    onLocationGroupFilterChanged(null)
                                }
                            },
                            ctaTag = "pending_items_empty_cta"
                        )
                    }
                } else {
                    item(key = "pending_items_banner") {
                        val orderCount = filteredPendingItems.map { it.order.id }.distinct().size
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = semantic.dangerContainer.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, semantic.danger.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PendingActions,
                                    contentDescription = null,
                                    tint = semantic.danger,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bi(
                                            "${filteredPendingItems.size} Pending Item${if (filteredPendingItems.size == 1) "" else "s"}",
                                            "${filteredPendingItems.size} पेंडिंग आइटम"
                                        ),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.danger
                                    )
                                    Text(
                                        text = if (canDeliverOrder) {
                                            bi(
                                                "Across $orderCount order${if (orderCount == 1) "" else "s"} — Tap Deliver Item once delivered.",
                                                "$orderCount ऑर्डर में — डिलीवर होने पर 'डिलीवर करें' पर टैप करें।"
                                            )
                                        } else {
                                            bi(
                                                "Across $orderCount order${if (orderCount == 1) "" else "s"} — Delivery permission is required to mark items delivered.",
                                                "$orderCount ऑर्डर में — आइटम डिलीवर करने के लिए डिलीवरी अनुमति आवश्यक है।"
                                            )
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    items(
                        filteredPendingItems,
                        key = { "pending_${it.order.id}_${it.itemIndex}" }
                    ) { entry ->
                        val entryFinalLocked = !entry.order.isEstimate() &&
                            entry.order.isFinalDeliveryLocked() &&
                            !isMainAdmin
                        PendingOrderItemCard(
                            entry = entry,
                            canMarkDelivered = !entryFinalLocked && (isMainAdmin || canDeliverOrder),
                            canManageStatuses = !entryFinalLocked && (isMainAdmin || canDeliverOrder),
                            onOpenOrder = { onOpenOrderPendingItems(entry.order) },
                            onUpdateItemStatus = { targetStatus ->
                                onUpdateItemStatus(entry.order, entry.itemIndex, targetStatus)
                            },
                            onEditItemQty = {
                                editingQtyTarget = entry.order.id to entry.itemIndex
                            }
                        )
                    }
                }
            } else {
                if (archivedLocationScopedCount > 0 && (statusFilter == null || statusFilter == OrderStatus.DELIVERED)) {
                    item(key = "orders_delivered_archive_shortcut") {
                        Surface(
                            onClick = onOpenDeliveredArchive,
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF16A34A).copy(alpha = if (isDark) 0.16f else 0.08f),
                            border = BorderStroke(1.dp, Color(0xFF16A34A).copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("orders_open_delivered_archive_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF16A34A),
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (statusFilter == OrderStatus.DELIVERED) {
                                            bi(
                                                "Showing all ${filtered.size} Delivered Orders",
                                                "सभी ${filtered.size} डिलीवर ऑर्डर दिख रहे हैं"
                                            )
                                        } else {
                                            bi(
                                                "Order Delivered ($archivedLocationScopedCount orders)",
                                                "ऑर्डर डिलीवर फोल्डर ($archivedLocationScopedCount ऑर्डर)"
                                            )
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDark) Color(0xFF86EFAC) else Color(0xFF15803D)
                                    )
                                    Text(
                                        text = bi(
                                            "Tap to open Date → Month → Year folders",
                                            "तारीख → महीना → साल के फोल्डर देखने के लिए टैप करें"
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = Color(0xFF16A34A),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
                if (filtered.isEmpty()) {
                item(key = "orders_empty_state") {
                    val hasActiveFilters = searchQuery.isNotBlank() || statusFilter != null || locationGroupFilter != null || selectedFirmFilter != null || showReturnedOnly
                    EmptyStateCard(
                        icon = Icons.Filled.ReceiptLong,
                        title = when {
                            confirmedOrders.isEmpty() -> if (isAdmin) bi("No orders yet", "अभी कोई ऑर्डर नहीं है") else bi("No orders created by you yet", "आपने अभी कोई ऑर्डर नहीं बनाया है")
                            else -> bi("No matching orders", "कोई मिलते-जुलते ऑर्डर नहीं")
                        },
                        subtitle = when {
                            !hasLocationAccess && confirmedOrders.isEmpty() -> bi(
                                "No order locations assigned by Admin yet. Ask Admin to enable location access.",
                                "एडमिन द्वारा अभी कोई ऑर्डर लोकेशन नहीं दी गई है। कृपया एडमिन से लोकेशन एक्सेस चालू करवाएँ।"
                            )
                            confirmedOrders.isEmpty() -> if (effectiveCanCreateOrder) {
                                bi("Tap + New Order below to get started.", "शुरू करने के लिए नीचे + नया ऑर्डर पर टैप करें।")
                            } else {
                                stringResource(R.string.perm_disabled_notice)
                            }
                            else -> bi("No orders match your current filter or search.", "आपके फ़िल्टर या खोज से कोई ऑर्डर मेल नहीं खाता।")
                        },
                        ctaLabel = when {
                            confirmedOrders.isEmpty() && effectiveCanCreateOrder -> stringResource(R.string.action_new_order)
                            hasActiveFilters -> bi("Clear Filters", "फ़िल्टर हटाएं")
                            else -> null
                        },
                        onCtaClick = when {
                            confirmedOrders.isEmpty() && effectiveCanCreateOrder -> onCreateOrder
                            hasActiveFilters -> {
                                {
                                    searchQuery = ""
                                    selectedFirmFilter = null
                                    showReturnedOnly = false
                                    onStatusFilterChanged(null)
                                    onLocationGroupFilterChanged(null)
                                    onTypeFilterChanged(null)
                                }
                            }
                            else -> null
                        },
                        ctaTag = "orders_empty_cta"
                    )
                }
            } else {
                items(filtered, key = { it.id }) { order ->
                    OrderCard(
                        order = order,
                        splitFamilySummary = if (order.isEstimate()) null else splitFamilyMap[order.splitFamilyKey()],
                        partyGstFallback = resolvePartyGstFallback(order),
                        isAdmin = isAdmin,
                        isMainAdmin = isMainAdmin,
                        canDeliverOrder = canDeliverOrder,
                        canDelete = canDelete,
                        canConvertPendingPi = effectiveCanCreateOrder,
                        chatCount = orderChatCounts[order.id] ?: 0,
                        unseenChatCount = orderChatUnseenCounts[order.id] ?: 0,
                        onOpenInvoice = { onOpenInvoice(order) },
                        onOpenRelatedOrder = { related -> onOpenInvoice(related) },
                        onOpenChat = { onOpenOrderChat(order) },
                        onViewPendingItems = { pendingSheetOrderId = order.id },
                        onEditOrder = { onEditOrder(order) },
                        onDeleteOrder = { orderToDelete = order },
                        onCancelOrder = { orderToCancel = order },
                        onRestoreCancelledOrder = { orderToRestore = order },
                        onUpdateStatus = { nextStatus -> onUpdateStatus(order, nextStatus) },
                        onDispatchAvailableAndDuplicate = { onDispatchAvailableAndDuplicate(order) },
                        onOpenWholeSplit = { wholeSplitTarget = Triple(order.id, null, null) },
                        onAssignDeliveryBoy = { orderToAssignDelivery = order },
                        onDirectDeliver = { orderToDirectDeliver = order },
                        onConvertPiToOrder = { piToConvert = order }
                    )
                }
                }
            }

            // Extra clearance so the last order card scrolls above the floating action buttons
            item(key = "orders_bottom_spacer") {
                Spacer(modifier = Modifier.height(128.dp))
            }
        }
        }
    }
}

@Composable
private fun LocationGroupHeaderCard(
    group: LocationOrderGroup,
    canCreateOrder: Boolean = true,
    onAddOrderHere: () -> Unit
) {
    val semantic = LocalBdEntColors.current
    val lang = LocalAppLanguage.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF2563EB).copy(alpha = 0.12f),
        border = BorderStroke(1.dp, Color(0xFF2563EB).copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .testTag("location_group_${group.locationLabel}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF2563EB),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.locationLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val summaryMeta = buildString {
                        val orderCount = group.orders.size - group.estimateCount
                        append(biText(lang, "$orderCount order${if (orderCount == 1) "" else "s"}", "$orderCount ऑर्डर"))
                        if (group.pendingCount > 0) append(biText(lang, " • ${group.pendingCount} pending", " • ${group.pendingCount} पेंडिंग"))
                        if (group.estimateCount > 0) {
                            append(
                                biText(
                                    lang,
                                    " • ${group.estimateCount} est (${BdEntFormatter.formatInr(group.estimateValue, showDecimals = false)})",
                                    " • ${group.estimateCount} एस्टीमेट (${BdEntFormatter.formatInr(group.estimateValue, showDecimals = false)})"
                                )
                            )
                        }
                    }
                    Text(
                        text = summaryMeta,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (group.pendingCount > 0) semantic.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (canCreateOrder && group.rawLocation.isNotEmpty()) {
                FilledTonalButton(
                    onClick = onAddOrderHere,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("add_order_location_${group.locationLabel}")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(bi("Order", "ऑर्डर"), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun OrderStatusSummaryChip(
    label: String,
    count: Int,
    indicatorColor: Color,
    gradientEndColor: Color = indicatorColor,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDark: Boolean = false
) {
    val pillShape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .height(56.dp)
            .shadow(
                elevation = if (selected) 9.dp else 4.dp,
                shape = pillShape,
                ambientColor = indicatorColor.copy(alpha = if (selected) 0.55f else 0.30f),
                spotColor = indicatorColor.copy(alpha = if (selected) 0.65f else 0.38f),
                clip = false
            )
            .clip(pillShape)
            .background(
                Brush.linearGradient(
                    colors = if (selected) {
                        listOf(indicatorColor, gradientEndColor)
                    } else if (isDark) {
                        listOf(indicatorColor.copy(alpha = 0.24f), gradientEndColor.copy(alpha = 0.16f))
                    } else {
                        listOf(indicatorColor.copy(alpha = 0.90f), gradientEndColor.copy(alpha = 0.84f))
                    }
                )
            )
            .then(
                if (selected) {
                    Modifier.padding(1.dp)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = pillShape,
            color = Color.Transparent,
            border = BorderStroke(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) {
                    if (isDark) Color.White else Color(0xFF111827).copy(alpha = 0.22f)
                } else {
                    Color.White.copy(alpha = if (isDark) 0.14f else 0.35f)
                }
            ),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = count.toString(),
                    fontSize = 17.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1
                )
                Text(
                    text = label,
                    fontSize = 10.5.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.96f),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun OrderCard(
    order: Order,
    splitFamilySummary: OrderSplitFamilySummary? = null,
    partyGstFallback: String = "",
    isAdmin: Boolean,
    isMainAdmin: Boolean = isAdmin,
    canDeliverOrder: Boolean = isAdmin,
    canDelete: Boolean = isAdmin,
    canConvertPendingPi: Boolean = false,
    chatCount: Int = 0,
    unseenChatCount: Int = 0,
    onOpenInvoice: () -> Unit,
    onOpenRelatedOrder: (Order) -> Unit = {},
    onOpenChat: () -> Unit = {},
    onViewPendingItems: () -> Unit = onOpenInvoice,
    onEditOrder: () -> Unit,
    onDeleteOrder: () -> Unit = {},
    onCancelOrder: () -> Unit = {},
    onRestoreCancelledOrder: () -> Unit = {},
    onUpdateStatus: (OrderStatus) -> Unit,
    onDispatchAvailableAndDuplicate: () -> Unit = {},
    onOpenWholeSplit: () -> Unit = {},
    onAssignDeliveryBoy: () -> Unit = {},
    onDirectDeliver: () -> Unit = {},
    onConvertPiToOrder: () -> Unit = {}
) {
    val semantic = LocalBdEntColors.current
    val lang = LocalAppLanguage.current
    val showCreator = isAdmin
    val isEst = order.isEstimate()
    val isPurchase = order.isPurchaseOrder()
    val isDeliveryNote = order.isDeliveryNote()
    val status = order.effectiveOrderStatus()
    val isCancelledOrder = status == OrderStatus.CANCELLED || order.isCancelled()
    val pendingItems = remember(order.items, order.status) { order.pendingItemsWithIndex() }
    val pendingCount = pendingItems.size
    val isFinalLocked = !isEst && order.isFinalDeliveryLocked() && !isMainAdmin
    val canEdit = !isFinalLocked && !isCancelledOrder && (isMainAdmin || isAdmin || isEst || status != OrderStatus.DELIVERED)
    val effectiveCanDelete = isMainAdmin
    val canCancelThisOrder = !isEst && !isFinalLocked && !order.isDeliveredOrderRecord() && !isCancelledOrder
    val canRestoreThisOrder = !isEst && !isPurchase && !isFinalLocked && !order.isDeliveredOrderRecord() && isCancelledOrder
    val effectiveCanDeliver = !isFinalLocked && !isCancelledOrder && (isMainAdmin || canDeliverOrder)
    val canManageStatuses = !isFinalLocked && !isCancelledOrder && (isMainAdmin || canDeliverOrder)
    val canAssignDelivery = !isEst && !isFinalLocked && !isCancelledOrder && (isMainAdmin || canDeliverOrder)
    val canDirectDeliverOrder = !isEst && !isFinalLocked && !isCancelledOrder && (isMainAdmin || (isAdmin && canDeliverOrder)) && status != OrderStatus.DELIVERED && order.items.isNotEmpty()
    val accentColor = orderRecordAccentColor(isEst, status)
    val primaryPhoto = remember(order.photoBase64, order.photoBase64List) {
        order.primaryPhotoBase64()
    }
    val photoCount = remember(order.photoBase64, order.photoBase64List) {
        order.photoCount()
    }
    val thumbBitmap = remember(primaryPhoto) {
        if (primaryPhoto.isNotBlank()) OrderPhotoHelper.decodeBase64ToBitmap(primaryPhoto) else null
    }
    val cleanedPartyAddress = remember(order.partyGstOrAddress, partyGstFallback) {
        val raw = order.partyGstOrAddress.trim().ifBlank { partyGstFallback.trim() }
        if (raw.isEmpty()) {
            ""
        } else {
            val gst = order.extractedPartyGst(partyGstFallback)
            var cleaned = raw
            if (gst.isNotEmpty()) {
                cleaned = cleaned.replace(gst, "", ignoreCase = true)
            }
            cleaned = cleaned
                .replace(Regex("(?i)\\bGST(?:IN| NO\\.?| NUMBER)?\\s*[:\\-]?\\s*"), "")
                .replace(Regex("\\s*[|•,\\-]\\s*[|•,\\-]+"), ", ")
                .trim(' ', ',', '|', '-', '•', ':')
            val matchedWarehouse = OrderLocationGroup.fromLocationText(cleaned)
            if (matchedWarehouse != null) {
                OrderLocationGroup.extractAreaDetail(cleaned, matchedWarehouse).trim()
            } else {
                cleaned
            }
        }
    }

    val isPearlLight = !semantic.isDark && LocalAppThemePreset.current == AppThemePreset.SOFT_PEARL
    IosGlassCard(
        shape = RoundedCornerShape(22.dp),
        strong = true,
        accentBorderColor = if (isPearlLight) null else accentColor,
        elevation = if (isPearlLight) 10.dp else 9.dp,
        onClick = onOpenInvoice,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("order_card_${order.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (!isPearlLight) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(accentColor)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Top Row: Small Company Logo + Live Status on Left | Compact Assign Delivery Boy Pill on Right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        val orderFirm = order.resolvedFirm()
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            shadowElevation = if (isPearlLight) 3.dp else 1.dp,
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("order_firm_logo_${order.id}")
                        ) {
                            FirmLogoAvatar(
                                firm = orderFirm,
                                size = 34.dp,
                                circular = false
                            )
                        }
                        if (isPurchase) {
                            StatusPill(
                                text = "PI",
                                containerColor = semantic.purchaseContainer,
                                contentColor = semantic.purchase
                            )
                        }
                        if (isDeliveryNote) {
                            StatusPill(
                                text = bi("DN", "DN"),
                                containerColor = semantic.deliveryNoteContainer,
                                contentColor = semantic.deliveryNote
                            )
                        }
                        if (isEst) {
                            StatusPill(
                                text = bi("ESTIMATE", "एस्टीमेट"),
                                containerColor = semantic.estimateContainer,
                                contentColor = semantic.estimate
                            )
                        }
                        if (!isEst && order.isSplitChildOrder()) {
                            val partNo = order.splitPartNumber() ?: 1
                            val totalSplits = splitFamilySummary?.splitCount ?: partNo
                            StatusPill(
                                text = if (totalSplits > 1) {
                                    bi("SPLIT #$partNo/$totalSplits", "स्प्लिट #$partNo/$totalSplits")
                                } else {
                                    bi("SPLIT #$partNo", "स्प्लिट #$partNo")
                                },
                                containerColor = Color(0xFFEDE9FE),
                                contentColor = Color(0xFF5B21B6)
                            )
                        } else if (!isEst && (splitFamilySummary?.splitCount ?: 0) > 0) {
                            val sc = splitFamilySummary!!.splitCount
                            StatusPill(
                                text = bi(
                                    "$sc Split${if (sc == 1) "" else "s"}",
                                    "$sc स्प्लिट"
                                ),
                                containerColor = Color(0xFFFFEDD5),
                                contentColor = Color(0xFFC2410C)
                            )
                        }
                        if (!isEst && order.isFinalDeliveryDone()) {
                            StatusPill(
                                text = bi("FINAL", "फाइनल"),
                                containerColor = Color(0xFFDCFCE7),
                                contentColor = Color(0xFF15803D)
                            )
                        } else {
                            OrderStatusPill(status = status)
                        }
                        if (!isEst && order.hasReturnedItems()) {
                            StatusPill(
                                text = bi("RET (${order.returnedItemCount()})", "रिटर्न (${order.returnedItemCount()})"),
                                containerColor = Color(0xFFFFE4E6),
                                contentColor = Color(0xFFBE123C)
                            )
                        }
                    }

                    // Compact Assign Delivery Boy Pill in top-right (replaces old Date & Time slot)
                    if (canAssignDelivery) {
                        Spacer(Modifier.width(6.dp))
                        val hasBoy = order.hasAssignedDeliveryBoy()
                        val boyColor = if (hasBoy) Color(0xFF15803D) else Color(0xFF0369A1)
                        val boyLabel = if (hasBoy) {
                            order.deliveryBoyName.ifBlank { order.deliveryBoyId }
                        } else {
                            bi("Delivery Boy", "डिलीवरी बॉय")
                        }
                        Surface(
                            onClick = onAssignDeliveryBoy,
                            shape = RoundedCornerShape(999.dp),
                            color = if (isPearlLight && !hasBoy) Color(0xFFFAFBFD) else boyColor.copy(alpha = 0.12f),
                            shadowElevation = if (isPearlLight) 4.dp else 0.dp,
                            border = BorderStroke(
                                1.dp,
                                if (isPearlLight && !hasBoy) Color.White else boyColor.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .widthIn(max = 132.dp)
                                .testTag("order_assign_delivery_btn_${order.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = if (hasBoy) Icons.Filled.LocalShipping else Icons.Filled.PersonAdd,
                                    contentDescription = bi("Assign Delivery Boy", "डिलीवरी बॉय असाइन करें"),
                                    tint = boyColor,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = boyLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = boyColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Party Name & Address (Total amount hidden on outer card)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    if (thumbBitmap != null) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                        ) {
                            Image(
                                bitmap = thumbBitmap.asImageBitmap(),
                                contentDescription = "Attached order photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (photoCount > 1) {
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = Color.Black.copy(alpha = 0.72f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(3.dp)
                                ) {
                                    Text(
                                        text = "+${photoCount - 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = order.partyName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (cleanedPartyAddress.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(13.dp)
                                )
                                Text(
                                    text = cleanedPartyAddress,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (order.partyMobile.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Phone,
                                    contentDescription = null,
                                    tint = Color(0xFF0F766E),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = order.partyMobile,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (order.hasPhoto() && thumbBitmap == null) {
                        Spacer(Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(13.dp))
                            Text(
                                text = if (photoCount > 1) bi("$photoCount Photos", "$photoCount फोटो") else bi("Photo", "फोटो"),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                // Pure Warehouse badge + Creator Name together in one row (separate from Party Address)
                val pureWarehouseLabel = order.resolvedLocationGroup()?.localizedLabel(lang)
                    ?: order.orderLocation.trim()
                val hasLoc = pureWarehouseLabel.isNotBlank()
                val hasCreator = showCreator && order.createdByName.isNotBlank()
                if (hasLoc || hasCreator) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasLoc) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF2563EB).copy(alpha = 0.09f),
                                border = BorderStroke(0.8.dp, Color(0xFF2563EB).copy(alpha = 0.25f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        tint = Color(0xFF2563EB),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = pureWarehouseLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF2563EB),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (hasCreator) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = Color(0xFF475569),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = bi("By ${order.createdByName}", "द्वारा: ${order.createdByName}"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (order.transportName.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalShipping,
                            contentDescription = null,
                            tint = Color(0xFF0D9488),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = bi("Transport: ${order.transportName}", "ट्रांसपोर्ट: ${order.transportName}"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Live Multi-Color Blinking Item Status Block (replaces outer item list & pending strip)
                if (isEst) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.estimateContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, semantic.estimate.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("order_live_status_block_${order.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = bi(
                                    "${order.items.size} ${if (order.items.size == 1) "Item" else "Items"} • Estimate",
                                    "${order.items.size} आइटम • एस्टीमेट"
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = semantic.estimate
                            )
                        }
                    }
                } else {
                    val deliveredCount = remember(order.items, order.status) { order.deliveredItemCount() }
                    val dispatchedCount = remember(order.items, order.status) { order.dispatchedItemCount() }
                    val strictPendingCount = remember(order.items, order.status) { order.strictPendingItemCount() }
                    val notStockItemCount = remember(order.items, order.status) { order.notStockItemCount() }
                    val cancelledItemCount = remember(order.items, order.status) { order.cancelledItemCount() }
                    val activeRemainingCount = dispatchedCount + strictPendingCount + notStockItemCount
                    val statusSegments = remember(
                        deliveredCount,
                        dispatchedCount,
                        strictPendingCount,
                        notStockItemCount,
                        cancelledItemCount,
                        activeRemainingCount,
                        isCancelledOrder,
                        status,
                        order.items.size,
                        lang
                    ) {
                        buildList {
                            if (isCancelledOrder) {
                                add(
                                    OrderStatusSegment(
                                        status = OrderStatus.CANCELLED,
                                        count = order.items.size.coerceAtLeast(1),
                                        label = biText(lang, "Cancelled", "कैंसल")
                                    )
                                )
                            } else {
                                // On active orders that still have Pending / Not Stock / Dispatched items,
                                // show ONLY the active remaining status on the outer card — delivered entries
                                // go straight to More -> Order Delivered while full history stays in Order Status.
                                if (activeRemainingCount == 0 && deliveredCount > 0) {
                                    add(
                                        OrderStatusSegment(
                                            status = OrderStatus.DELIVERED,
                                            count = deliveredCount,
                                            label = biText(lang, "Delivered", "डिलीवर")
                                        )
                                    )
                                }
                                if (dispatchedCount > 0) {
                                    add(
                                        OrderStatusSegment(
                                            status = OrderStatus.DISPATCHED,
                                            count = dispatchedCount,
                                            label = biText(lang, "Dispatch", "डिस्पैच")
                                        )
                                    )
                                }
                                if (strictPendingCount > 0) {
                                    add(
                                        OrderStatusSegment(
                                            status = OrderStatus.PENDING,
                                            count = strictPendingCount,
                                            label = biText(lang, "Pending", "पेंडिंग")
                                        )
                                    )
                                }
                                if (notStockItemCount > 0) {
                                    add(
                                        OrderStatusSegment(
                                            status = OrderStatus.NOT_STOCK,
                                            count = notStockItemCount,
                                            label = biText(lang, "Not Stock", "स्टॉक नहीं")
                                        )
                                    )
                                }
                                if (cancelledItemCount > 0) {
                                    add(
                                        OrderStatusSegment(
                                            status = OrderStatus.CANCELLED,
                                            count = cancelledItemCount,
                                            label = biText(lang, "Cancelled", "कैंसल")
                                        )
                                    )
                                }
                                if (isEmpty()) {
                                    val fallbackLabel = when (status) {
                                        OrderStatus.DELIVERED -> biText(lang, "Delivered", "डिलीवर")
                                        OrderStatus.DISPATCHED -> biText(lang, "Dispatch", "डिस्पैच")
                                        OrderStatus.NOT_STOCK -> biText(lang, "Not Stock", "स्टॉक नहीं")
                                        OrderStatus.CANCELLED -> biText(lang, "Cancelled", "कैंसल")
                                        OrderStatus.PENDING -> biText(lang, "Pending", "पेंडिंग")
                                    }
                                    add(
                                        OrderStatusSegment(
                                            status = status,
                                            count = order.items.size,
                                            label = fallbackLabel
                                        )
                                    )
                                }
                            }
                        }
                    }
                    OrderLiveStatusProgressBlock(
                        segments = statusSegments,
                        totalItems = if (activeRemainingCount > 0) {
                            (activeRemainingCount + cancelledItemCount).coerceAtLeast(1)
                        } else {
                            order.items.size
                        },
                        onClick = onOpenInvoice,
                        modifier = Modifier.testTag("order_live_status_block_${order.id}")
                    )
                }

                // Outer Card Summary:
                // - For Pending / Not Stock active orders (including remaining split / partial parts),
                //   show ONLY the remaining Pending / Not Stock items on the outside card (never Delivered history);
                //   full Order Status history remains maintained inside Order Status on tap.
                // - For Dispatched or fully Delivered orders (when viewed in Delivered filter), show Dispatch/Split detail.
                // - Cancelled items ALWAYS appear clearly in their own separate strip.
                if (!isEst) {
                    val isPendingOrNotStockActive = !isCancelledOrder &&
                        !order.isDeliveredOrderRecord() &&
                        status != OrderStatus.DISPATCHED &&
                        order.dispatchedItemCount() == 0
                    var renderedTrackerBox = false
                    if (isPendingOrNotStockActive) {
                        val remPreview = remember(order.items, order.status) { order.activeRemainingItemsPreview() }
                        val remQtyLbl = remember(order.items, order.status) { order.activeRemainingQtyLabel() }
                        val showRemainingBox = remPreview.isNotEmpty() && (
                            order.isSplitChildOrder() ||
                                order.hasDeliveredPortion() ||
                                (splitFamilySummary?.hasSplits == true)
                            )
                        if (showRemainingBox) {
                            val isNotStockOnly = order.strictPendingItemCount() == 0 && order.notStockItemCount() > 0
                            val boxAccent = if (isNotStockOnly) IosPalette.SystemPurple else semantic.danger
                            val previewText = remember(remPreview) {
                                val head = remPreview.take(3).joinToString(", ")
                                if (remPreview.size > 3) "$head +${remPreview.size - 3}" else head
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = boxAccent.copy(alpha = 0.08f),
                                border = BorderStroke(0.8.dp, boxAccent.copy(alpha = 0.30f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("order_active_remaining_box_${order.id}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    val qtyPart = if (remQtyLbl.isNotBlank()) " • $remQtyLbl" else ""
                                    Text(
                                        text = if (isNotStockOnly) {
                                            bi("Not Stock Remaining$qtyPart", "स्टॉक नहीं बाकी$qtyPart")
                                        } else {
                                            bi("Pending Remaining$qtyPart", "पेंडिंग बाकी$qtyPart")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = boxAccent
                                    )
                                    Text(
                                        text = previewText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    } else if (splitFamilySummary != null) {
                        val shouldShowTracker = splitFamilySummary.hasSplits ||
                            splitFamilySummary.hasDispatches ||
                            splitFamilySummary.hasTrashed ||
                            splitFamilySummary.hasCancelled ||
                            order.isSplitChildOrder()
                        if (shouldShowTracker) {
                            renderedTrackerBox = true
                            OrderSplitDispatchSummaryBox(
                                order = order,
                                summary = splitFamilySummary,
                                showSplitOrderLinks = true,
                                onOpenRelatedOrder = onOpenRelatedOrder
                            )
                        }
                    }
                    if (!renderedTrackerBox && order.hasCancelledItems()) {
                        val cancelledLines = remember(order.items, order.status) {
                            order.cancelledItemsWithIndex().map { (_, item) ->
                                val unitLbl = item.unit.trim().ifBlank { "Pcs" }
                                "${item.productName.trim()} ×${BdEntFormatter.formatQty(item.quantity)} $unitLbl"
                            }
                        }
                        if (cancelledLines.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFE2E8F0).copy(alpha = 0.65f),
                                border = BorderStroke(0.8.dp, Color(0xFF94A3B8).copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("order_cancelled_items_box_${order.id}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = bi(
                                            "Cancelled Items (${cancelledLines.size})",
                                            "कैंसल आइटम (${cancelledLines.size})"
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFDC2626)
                                    )
                                    Text(
                                        text = cancelledLines.joinToString(", "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF334155),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Placed Date & Time Row (positioned above Delivery Boy section)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = BdEntFormatter.formatFullDateTime(order.placedDateTimeMillis()),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Assigned Delivery Boy, Final Delivery Proof (Cash/Bill Sign + GPS Location) & Separate Return Box
                if (!isEst && (order.hasAssignedDeliveryBoy() || order.isFinalDeliveryDone() || order.hasReturnedItems() || isFinalLocked)) {
                    OrderDeliveryProofAndReturnBox(
                        order = order,
                        isFinalLocked = isFinalLocked
                    )
                }

                if (isPurchase && status == OrderStatus.PENDING && canConvertPendingPi && !isFinalLocked) {
                    FilledTonalButton(
                        onClick = onConvertPiToOrder,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = semantic.purchaseContainer,
                            contentColor = semantic.purchase
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("order_convert_pi_btn_${order.id}")
                    ) {
                        Icon(Icons.Filled.ShoppingCartCheckout, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = bi("Convert Pending PI to Sale Order", "पेंडिंग PI को सेल ऑर्डर में बदलें"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                // Bottom Footer Row: Action buttons (Deliver, Edit, Cancel, Delete, Chat)
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val chatBg = if (unseenChatCount > 0) {
                        IosPalette.SystemOrange.copy(alpha = 0.16f)
                    } else {
                        IosPalette.SystemGreen.copy(alpha = 0.13f)
                    }
                    val chatFg = if (unseenChatCount > 0) {
                        IosPalette.SystemOrangeDark
                    } else {
                        IosPalette.SystemGreenDark
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (canDirectDeliverOrder) {
                            Surface(
                                onClick = onDirectDeliver,
                                shape = RoundedCornerShape(10.dp),
                                color = semantic.success.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, semantic.success.copy(alpha = 0.40f)),
                                modifier = Modifier.testTag("order_direct_deliver_btn_${order.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = bi("Direct Deliver Order", "डायरेक्ट डिलीवर करें"),
                                        tint = semantic.success,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = bi("Deliver", "डिलीवर"),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.success,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        if (canEdit) {
                            Surface(
                                onClick = onEditOrder,
                                shape = RoundedCornerShape(10.dp),
                                color = IosPalette.SystemBlue.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, IosPalette.SystemBlue.copy(alpha = 0.30f)),
                                modifier = Modifier.testTag("order_edit_btn_${order.id}")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = bi("Edit Order", "ऑर्डर संपादित करें"),
                                        tint = IosPalette.SystemBlueDark,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                        if (canCancelThisOrder) {
                            Surface(
                                onClick = onCancelOrder,
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF475569).copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, Color(0xFF475569).copy(alpha = 0.35f)),
                                modifier = Modifier.testTag("order_cancel_btn_${order.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Cancel,
                                        contentDescription = bi("Cancel Order", "ऑर्डर कैंसल करें"),
                                        tint = Color(0xFF475569),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = bi("Cancel", "कैंसल"),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF475569),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        if (canRestoreThisOrder) {
                            Surface(
                                onClick = onRestoreCancelledOrder,
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF059669).copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Color(0xFF059669).copy(alpha = 0.40f)),
                                modifier = Modifier.testTag("order_restore_btn_${order.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Restore,
                                        contentDescription = bi("Convert to Order", "ऑर्डर में बदलें"),
                                        tint = Color(0xFF059669),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = bi("Restore", "वापस ऑर्डर"),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF059669),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        if (effectiveCanDelete) {
                            Surface(
                                onClick = onDeleteOrder,
                                shape = RoundedCornerShape(10.dp),
                                color = semantic.danger.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, semantic.danger.copy(alpha = 0.30f)),
                                modifier = Modifier.testTag("order_delete_btn_${order.id}")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = bi("Delete Order", "ऑर्डर हटाएँ"),
                                        tint = semantic.danger,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                        Surface(
                            onClick = onOpenChat,
                            shape = RoundedCornerShape(10.dp),
                            color = chatBg,
                            border = BorderStroke(1.dp, chatFg.copy(alpha = 0.32f)),
                            modifier = Modifier.testTag("order_chat_btn_${order.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Forum,
                                    contentDescription = bi("Order Chat", "ऑर्डर चैट"),
                                    tint = chatFg,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = when {
                                        unseenChatCount > 0 -> bi("Unseen ($unseenChatCount)", "अनसीन ($unseenChatCount)")
                                        chatCount > 0 -> bi("Seen ($chatCount)", "सीन ($chatCount)")
                                        else -> bi("Chat", "चैट")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = chatFg,
                                    maxLines = 1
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
private fun PendingOrderItemCard(
    entry: PendingOrderItem,
    canMarkDelivered: Boolean,
    canManageStatuses: Boolean = canMarkDelivered,
    onOpenOrder: () -> Unit,
    onUpdateItemStatus: (OrderStatus) -> Unit,
    onEditItemQty: () -> Unit = {}
) {
    val semantic = LocalBdEntColors.current
    val item = entry.item
    val order = entry.order
    val itemStatus = order.itemResolvedStatus(item)
    val isNotStock = itemStatus == OrderStatus.NOT_STOCK
    val isPartial = order.isItemPartiallyDelivered(item)
    val sentQty = order.itemDeliveredQty(item)
    val pendQty = order.itemPendingQty(item)
    val cardAccent = if (isNotStock) IosPalette.SystemPurple else semantic.danger

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, cardAccent.copy(alpha = 0.42f)),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenOrder)
            .testTag("pending_item_card_${order.id}_${entry.itemIndex}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(cardAccent)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = item.productName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.description.isNotBlank()) {
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = bi(
                                "Ordered: ${BdEntFormatter.formatQty(item.quantity)} ${item.unit} • Rate ${BdEntFormatter.formatInr(item.unitPrice, showDecimals = false)}",
                                "ऑर्डर: ${BdEntFormatter.formatQty(item.quantity)} ${item.unit} • दर ${BdEntFormatter.formatInr(item.unitPrice, showDecimals = false)}"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isPartial) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFFFFF3E0),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.50f))
                            ) {
                                Text(
                                    text = bi(
                                        "Sent: ${BdEntFormatter.formatQty(sentQty)} ${item.unit} • Remaining Pending: ${BdEntFormatter.formatQty(pendQty)} ${item.unit}",
                                        "गया: ${BdEntFormatter.formatQty(sentQty)} ${item.unit} • बाकी पेंडिंग: ${BdEntFormatter.formatQty(pendQty)} ${item.unit}"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFB45309),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        } else if (!isNotStock && pendQty > 0.0) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = semantic.danger.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, semantic.danger.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = bi(
                                        "Remaining Pending: ${BdEntFormatter.formatQty(pendQty)} ${item.unit}",
                                        "बाकी पेंडिंग: ${BdEntFormatter.formatQty(pendQty)} ${item.unit}"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.danger,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusPill(
                            text = when {
                                isNotStock -> bi("NOT STOCK", "स्टॉक नहीं")
                                isPartial -> bi("PARTIAL", "आंशिक")
                                else -> bi("PENDING", "पेंडिंग")
                            },
                            containerColor = cardAccent.copy(alpha = 0.14f),
                            contentColor = cardAccent
                        )
                        Text(
                            text = BdEntFormatter.formatInr(item.lineTotal),
                            style = MonoCurrencyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = buildString {
                            append(order.orderNumber)
                            append(" • ")
                            append(order.partyName)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = cardAccent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = BdEntFormatter.formatFullDateTime(order.placedDateTimeMillis()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                            tint = Color(0xFF2563EB),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = order.orderLocation,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF2563EB),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (canManageStatuses) {
                    val itemChoices = buildList {
                        add(Triple(OrderStatus.PENDING, bi("Pending", "पेंडिंग"), semantic.danger))
                        add(Triple(OrderStatus.DISPATCHED, bi("Dispatch", "डिस्पैच"), semantic.warning))
                        if (canMarkDelivered) {
                            add(Triple(OrderStatus.DELIVERED, bi("Delivered", "डिलीवर"), semantic.success))
                        }
                        add(Triple(OrderStatus.NOT_STOCK, bi("Not Stock", "स्टॉक नहीं"), IosPalette.SystemPurple))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        itemChoices.forEach { (st, lbl, _) ->
                            val selected = itemStatus == st
                            BlinkingStatusPillButton(
                                status = st,
                                label = lbl,
                                selected = selected,
                                shape = RoundedCornerShape(10.dp),
                                onClick = if (!selected) {
                                    { onUpdateItemStatus(st) }
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .testTag("pending_item_status_${order.id}_${entry.itemIndex}_${st.name.lowercase()}")
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canManageStatuses) {
                        Surface(
                            onClick = onEditItemQty,
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFFFF3E0),
                            border = BorderStroke(1.dp, Color(0xFFE66A12).copy(alpha = 0.55f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .testTag("pending_item_edit_qty_${order.id}_${entry.itemIndex}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = bi("Dispatch or less qty", "डिस्पैच / कम मात्रा"),
                                    tint = Color(0xFFE66A12),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (canMarkDelivered) bi("Deliver / Less Qty", "डिलीवर / कम मात्रा") else bi("Dispatch / Less Qty", "डिस्पैच / कम मात्रा"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFE66A12),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenOrder,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(bi("Open Order", "ऑर्डर खोलें"), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderPendingItemsSheet(
    order: Order,
    canMarkDelivered: Boolean,
    canManageStatuses: Boolean = canMarkDelivered,
    onUpdateItemStatus: (itemIndex: Int, targetStatus: OrderStatus) -> Unit,
    onEditItemQty: (itemIndex: Int) -> Unit = {},
    onDispatchAvailableAndDuplicate: () -> Unit = {},
    onMarkAllDelivered: () -> Unit,
    onOpenOrder: () -> Unit
) {
    val semantic = LocalBdEntColors.current
    val openItems = order.pendingItemsWithIndex()
    val strictPendingCount = order.strictPendingItemCount()
    val notStockCount = order.notStockItemCount()
    val canToggle = canMarkDelivered

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (notStockCount > 0) {
                        bi("Pending ($strictPendingCount) • Not Stock ($notStockCount)", "पेंडिंग ($strictPendingCount) • स्टॉक नहीं ($notStockCount)")
                    } else {
                        bi("Pending Items ($strictPendingCount)", "पेंडिंग आइटम ($strictPendingCount)")
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (strictPendingCount == 0 && notStockCount > 0) IosPalette.SystemPurple else semantic.danger
                )
                Text(
                    text = "${order.orderNumber} • ${order.partyName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (order.effectiveOrderStatus() != OrderStatus.DELIVERED && order.items.isNotEmpty() && canToggle) {
                FilledTonalButton(
                    onClick = onMarkAllDelivered,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = semantic.successContainer,
                        contentColor = semantic.success
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("sheet_deliver_all_btn")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_deliver_all_items), style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        HorizontalDivider()

        if (openItems.isEmpty()) {
            Text(
                text = bi("All items in this order have been delivered.", "इस ऑर्डर के सभी आइटम डिलीवर हो चुके हैं।"),
                style = MaterialTheme.typography.bodyMedium,
                color = semantic.success,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
            ) {
                items(openItems, key = { "sheet_pending_${it.first}" }) { (idx, item) ->
                    val itemStatus = order.itemResolvedStatus(item)
                    val isNotStock = itemStatus == OrderStatus.NOT_STOCK
                    val accent = if (isNotStock) IosPalette.SystemPurple else semantic.danger
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.productName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (item.description.isNotBlank()) {
                                        Text(
                                            text = item.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    val isPartialItem = order.isItemPartiallyDelivered(item)
                                    val sentQty = order.itemDeliveredQty(item)
                                    val pendQty = order.itemPendingQty(item)
                                    Text(
                                        text = "${BdEntFormatter.formatQty(item.quantity)} ${item.unit} • ${BdEntFormatter.formatInr(item.lineTotal)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (isPartialItem) {
                                        Text(
                                            text = bi(
                                                "Sent: ${BdEntFormatter.formatQty(sentQty)} ${item.unit} • Remaining Pending: ${BdEntFormatter.formatQty(pendQty)} ${item.unit}",
                                                "गया: ${BdEntFormatter.formatQty(sentQty)} ${item.unit} • बाकी पेंडिंग: ${BdEntFormatter.formatQty(pendQty)} ${item.unit}"
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFB45309)
                                        )
                                    } else if (!isNotStock && pendQty > 0.0) {
                                        Text(
                                            text = bi(
                                                "Remaining Pending: ${BdEntFormatter.formatQty(pendQty)} ${item.unit}",
                                                "बाकी पेंडिंग: ${BdEntFormatter.formatQty(pendQty)} ${item.unit}"
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = semantic.danger
                                        )
                                    }
                                }
                                StatusPill(
                                    text = when {
                                        isNotStock -> bi("NOT STOCK", "स्टॉक नहीं")
                                        order.isItemPartiallyDelivered(item) -> bi("PARTIAL", "आंशिक")
                                        else -> bi("PENDING", "पेंडिंग")
                                    },
                                    containerColor = accent.copy(alpha = 0.14f),
                                    contentColor = accent
                                )
                            }
                            if (canManageStatuses) {
                                val choices = buildList {
                                    add(Triple(OrderStatus.PENDING, bi("Pending", "पेंडिंग"), semantic.danger))
                                    add(Triple(OrderStatus.DISPATCHED, bi("Dispatch", "डिस्पैच"), semantic.warning))
                                    if (canToggle) {
                                        add(Triple(OrderStatus.DELIVERED, bi("Deliver", "डिलीवर"), semantic.success))
                                    }
                                    add(Triple(OrderStatus.NOT_STOCK, bi("Not Stock", "स्टॉक नहीं"), IosPalette.SystemPurple))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    choices.forEach { (st, lbl, _) ->
                                        val selected = itemStatus == st
                                        BlinkingStatusPillButton(
                                            status = st,
                                            label = lbl,
                                            selected = selected,
                                            shape = RoundedCornerShape(10.dp),
                                            onClick = if (!selected) {
                                                { onUpdateItemStatus(idx, st) }
                                            } else {
                                                null
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(36.dp)
                                                .testTag("sheet_item_status_${idx}_${st.name.lowercase()}")
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { onEditItemQty(idx) },
                                    shape = RoundedCornerShape(9.dp),
                                    color = Color(0xFFFFF3E0),
                                    border = BorderStroke(1.dp, Color(0xFFE66A12).copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(34.dp)
                                        .testTag("sheet_item_edit_qty_$idx")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = bi("Dispatch or less qty", "डिस्पैच / कम मात्रा"),
                                            tint = Color(0xFFE66A12),
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (canToggle) bi("Deliver / Less Qty", "डिलीवर / कम मात्रा") else bi("Dispatch / Less Qty", "डिस्पैच / कम मात्रा"),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFE66A12),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val sheetSplitPlan = remember(order.items, order.status) { order.buildAutoSplitPlan() }
        if (sheetSplitPlan != null && canManageStatuses) {
            Button(
                onClick = onDispatchAvailableAndDuplicate,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFE66A12),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sheet_dispatch_and_duplicate_btn")
            ) {
                Icon(Icons.Filled.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = bi(
                        "Dispatch Available (${sheetSplitPlan.availableDispatchItems.size}) & Duplicate Pending (${sheetSplitPlan.duplicatePendingItems.size})",
                        "उपलब्ध डिस्पैच (${sheetSplitPlan.availableDispatchItems.size}) + बाकी डुप्लीकेट (${sheetSplitPlan.duplicatePendingItems.size})"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2
                )
            }
        }

        OutlinedButton(
            onClick = onOpenOrder,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        ) {
            Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(bi("Open Full Order Invoice", "पूरा ऑर्डर इनवॉइस खोलें"))
        }
    }
}

/**
 * Displays date-wise dispatch history, remaining quantity/items, and exact split count
 * directly on the outside of the main order card (and inside the invoice slip).
 */
@Composable
internal fun OrderSplitDispatchSummaryBox(
    order: Order,
    summary: OrderSplitFamilySummary,
    showSplitOrderLinks: Boolean = true,
    onOpenRelatedOrder: (Order) -> Unit = {}
) {
    val semantic = LocalBdEntColors.current
    val lang = LocalAppLanguage.current
    val isChild = order.isSplitChildOrder()
    val partNo = order.splitPartNumber() ?: 1
    val resolvedStatus = order.effectiveOrderStatus()
    val isDelivered = resolvedStatus == OrderStatus.DELIVERED || order.isFinalDeliveryDone()
    val isCancelled = resolvedStatus == OrderStatus.CANCELLED
    val isSettledDispatch = !summary.hasRemaining && summary.hasDispatches && !isDelivered && !isCancelled
    val accentColor = when {
        isDelivered -> semantic.success
        isCancelled -> Color(0xFF475569)
        resolvedStatus == OrderStatus.DISPATCHED || isSettledDispatch -> semantic.warning
        resolvedStatus == OrderStatus.NOT_STOCK -> IosPalette.SystemPurple
        else -> semantic.danger
    }
    val containerColor = when {
        isDelivered -> semantic.successContainer.copy(alpha = 0.45f)
        isCancelled -> Color(0xFFF1F5F9)
        resolvedStatus == OrderStatus.DISPATCHED || isSettledDispatch -> semantic.warningContainer.copy(alpha = 0.48f)
        resolvedStatus == OrderStatus.NOT_STOCK -> IosPalette.SystemPurple.copy(alpha = 0.14f)
        else -> semantic.dangerContainer.copy(alpha = 0.45f)
    }
    val dispatchedValueColor = if (isDelivered) semantic.success else semantic.warning
    val remainingValueColor = when {
        summary.hasRemaining -> semantic.danger
        isDelivered -> semantic.success
        else -> accentColor
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.42f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("order_split_dispatch_summary_${order.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Header row: title + split count badge (or View Main button on split child)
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
                        imageVector = Icons.Filled.LocalShipping,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isChild) {
                            bi(
                                "Split #$partNo of ${summary.rootOrderNumber}",
                                "मेन ${summary.rootOrderNumber} का स्प्लिट #$partNo"
                            )
                        } else {
                            bi("Dispatch & Split Detail", "डिस्पैच व स्प्लिट विवरण")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(6.dp))
                if (isChild && summary.mainOrder != null && summary.mainOrder.id != order.id) {
                    Surface(
                        onClick = { onOpenRelatedOrder(summary.mainOrder) },
                        shape = RoundedCornerShape(7.dp),
                        color = Color(0xFF2563EB),
                        modifier = Modifier.testTag("open_main_order_from_split_${order.id}")
                    ) {
                        Text(
                            text = bi("Main Order", "मेन ऑर्डर"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = if (summary.splitCount > 0) accentColor else accentColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = bi(
                                "Splits: ${summary.splitCount}",
                                "स्प्लिट: ${summary.splitCount}"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (summary.splitCount > 0) Color.White else accentColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // 3-Column KPI Strip: Total Ordered | Dispatched (Gaya) | Remaining (Baki)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (summary.totalOrderedQtyLabel.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                        modifier = Modifier.weight(0.95f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = bi("Total Order", "कुल ऑर्डर"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Text(
                                text = summary.totalOrderedQtyLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    border = BorderStroke(0.7.dp, dispatchedValueColor.copy(alpha = 0.32f)),
                    modifier = Modifier.weight(1.05f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = bi("Dispatched (Gaya)", "इतना गया"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = summary.totalDispatchedQtyLabel.ifBlank { "0" },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = dispatchedValueColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    border = BorderStroke(
                        0.7.dp,
                        remainingValueColor.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.weight(1.05f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = bi("Remaining (Baki)", "इतना बाकी"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = if (summary.hasRemaining) {
                                summary.remainingQtyLabel
                            } else if (summary.hasCancelled && !summary.hasDispatches) {
                                bi("0 (Cancelled)", "0 (कैंसल)")
                            } else {
                                bi("0 (Done)", "0 (पूरा)")
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = remainingValueColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Date-wise Dispatch Log ("is date ko itna dispatch hua h")
            if (summary.dispatchHistory.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = bi("Date-wise Dispatch:", "तारीख अनुसार डिस्पैच:"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    summary.dispatchHistory.forEach { entry ->
                        val itemsLine = remember(entry.itemsPreview, lang) {
                            val head = entry.itemsPreview.take(2).joinToString(", ")
                            if (entry.itemsPreview.size > 2) {
                                "$head +${entry.itemsPreview.size - 2}"
                            } else {
                                head
                            }
                        }
                        val sourceTag = entry.orderNumbers.joinToString(", ")
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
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
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(dispatchedValueColor)
                                        )
                                        Text(
                                            text = entry.dateLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "• ${entry.qtySummary}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = dispatchedValueColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (sourceTag.isNotBlank() && summary.splitCount > 0) {
                                        Text(
                                            text = sourceTag,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF5B21B6),
                                            maxLines = 1
                                        )
                                    }
                                }
                                if (itemsLine.isNotBlank()) {
                                    Text(
                                        text = itemsLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Remaining items breakdown ("jo itna remaining h")
            if (summary.hasRemaining && summary.remainingItemsPreview.isNotEmpty()) {
                val remLine = remember(summary.remainingItemsPreview) {
                    val head = summary.remainingItemsPreview.take(3).joinToString(", ")
                    if (summary.remainingItemsPreview.size > 3) {
                        "$head +${summary.remainingItemsPreview.size - 3}"
                    } else {
                        head
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = semantic.danger.copy(alpha = 0.09f),
                    border = BorderStroke(0.7.dp, semantic.danger.copy(alpha = 0.32f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = bi(
                            "Remaining (${summary.remainingItemCount}): $remLine",
                            "बाकी (${summary.remainingItemCount}): $remLine"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = semantic.danger,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }

            // Remaining Item Trash strip (shown when Main Admin trashed old pending remaining items)
            if (summary.hasTrashed) {
                val trashInk = if (semantic.isDark) Color(0xFFFB7185) else Color(0xFFBE123C)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = trashInk.copy(alpha = 0.10f),
                    border = BorderStroke(0.7.dp, trashInk.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = bi(
                            "Remaining Item Trash: ${summary.trashedQtyLabel}",
                            "बचे आइटम ट्रैश: ${summary.trashedQtyLabel}"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = trashInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }

            // Cancelled items breakdown (separate from Pending/Dispatched/Trashed)
            if (summary.hasCancelled) {
                val cancelPreview = remember(summary.cancelledItemsPreview) {
                    val head = summary.cancelledItemsPreview.take(3).joinToString(", ")
                    if (summary.cancelledItemsPreview.size > 3) {
                        "$head +${summary.cancelledItemsPreview.size - 3}"
                    } else {
                        head
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFE2E8F0).copy(alpha = 0.72f),
                    border = BorderStroke(0.7.dp, Color(0xFF94A3B8).copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = buildString {
                            append(
                                bi(
                                    "Cancelled (${summary.cancelledItemCount}): ${summary.cancelledQtyLabel}",
                                    "कैंसल (${summary.cancelledItemCount}): ${summary.cancelledQtyLabel}"
                                )
                            )
                            if (cancelPreview.isNotBlank()) {
                                append(" • ")
                                append(cancelPreview)
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFDC2626),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }

            // Split order quick-open chips (visible to Main Admin & Admin only; Employees track splits inside Main Order)
            if (showSplitOrderLinks && summary.splitOrders.isNotEmpty() && !isChild) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(summary.splitOrders, key = { "split_chip_${it.id}" }) { splitOrd ->
                        val sPart = splitOrd.splitPartNumber() ?: 1
                        val sStatus = splitOrd.effectiveOrderStatus()
                        val chipColor = when (sStatus) {
                            OrderStatus.DELIVERED -> semantic.success
                            OrderStatus.DISPATCHED -> semantic.warning
                            OrderStatus.NOT_STOCK -> IosPalette.SystemPurple
                            OrderStatus.CANCELLED -> Color(0xFF64748B)
                            OrderStatus.PENDING -> semantic.danger
                        }
                        Surface(
                            onClick = { onOpenRelatedOrder(splitOrd) },
                            shape = RoundedCornerShape(7.dp),
                            color = chipColor.copy(alpha = 0.13f),
                            border = BorderStroke(0.8.dp, chipColor.copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("open_split_chip_${splitOrd.id}")
                        ) {
                            Text(
                                text = "Split #$sPart • ${sStatus.localizedLabel(lang)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = chipColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun OrderDeliveryProofAndReturnBox(
    order: Order,
    isFinalLocked: Boolean = false,
    canEditDeliveryEntry: Boolean = false,
    onEditDeliveryEntry: (() -> Unit)? = null
) {
    val lang = LocalAppLanguage.current
    val proof = remember(order.deliveryNotes) { order.deliveryProof() }
    val returnedItems = remember(order.items) { order.returnedItemsWithIndex() }
    val isFinal = order.isFinalDeliveryDone()
    val hasExtraReturn = proof?.hasExtraReturnItems() == true

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (order.hasAssignedDeliveryBoy() || isFinal) {
            val boxBg = if (isFinal) Color(0xFFECFDF5) else Color(0xFFE0F2FE)
            val boxBorder = if (isFinal) Color(0xFF15803D) else Color(0xFF0369A1)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = boxBg,
                border = BorderStroke(1.dp, boxBorder.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("order_delivery_proof_box_${order.id}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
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
                                imageVector = if (isFinal) Icons.Filled.CheckCircle else Icons.Filled.LocalShipping,
                                contentDescription = null,
                                tint = boxBorder,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isFinal) {
                                    bi(
                                        "FINAL DELIVERY • ${order.deliveryBoyName.ifBlank { order.deliveryBoyId }}",
                                        "फाइनल डिलीवरी • ${order.deliveryBoyName.ifBlank { order.deliveryBoyId }}"
                                    )
                                } else {
                                    bi(
                                        "Assigned Delivery Boy: ${order.deliveryBoyName.ifBlank { order.deliveryBoyId }}",
                                        "असाइन डिलीवरी बॉय: ${order.deliveryBoyName.ifBlank { order.deliveryBoyId }}"
                                    )
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = boxBorder,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (proof != null) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = boxBorder.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = when (proof.proofType) {
                                        DeliveryProofType.CASH_AND_LOCATION -> bi("Cash + Loc", "कैश + लोकेशन")
                                        DeliveryProofType.BILL_SIGN_AND_LOCATION -> bi("Bill Sign + Loc", "बिल साइन + लोकेशन")
                                        DeliveryProofType.RETURN_AND_LOCATION -> bi("Return + Loc", "वापसी + लोकेशन")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = boxBorder,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (proof != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MyLocation,
                                contentDescription = null,
                                tint = Color(0xFF0F766E),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = proof.location,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF134E4A),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Outside Order Bilty / Bus Transport Details
                        if (proof.hasOutsideTransportDetails()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFEFF6FF),
                                border = BorderStroke(0.8.dp, Color(0xFF1D4ED8).copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    when (proof.resolvedOutsideMode()) {
                                        com.example.data.OutsideTransportMode.BILTY -> {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Description,
                                                    contentDescription = null,
                                                    tint = Color(0xFF1D4ED8),
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = bi(
                                                        "Bilty No: ${proof.biltyNumber}",
                                                        "बिल्टी नंबर: ${proof.biltyNumber}"
                                                    ),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF1E3A8A)
                                                )
                                            }
                                            if (proof.biltyLocation.isNotBlank()) {
                                                Text(
                                                    text = bi(
                                                        "Bilty Location: ${proof.biltyLocation}",
                                                        "बिल्टी लोकेशन: ${proof.biltyLocation}"
                                                    ),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFF1E40AF)
                                                )
                                            }
                                        }
                                        com.example.data.OutsideTransportMode.BUS -> {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.DirectionsBus,
                                                    contentDescription = null,
                                                    tint = Color(0xFF1D4ED8),
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = bi(
                                                        "Bus No: ${proof.busNumber}",
                                                        "बस नंबर: ${proof.busNumber}"
                                                    ),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF1E3A8A)
                                                )
                                            }
                                            if (proof.busDriverPhone.isNotBlank()) {
                                                Text(
                                                    text = bi(
                                                        "Driver No: ${proof.busDriverPhone}",
                                                        "ड्राइवर नंबर: ${proof.busDriverPhone}"
                                                    ),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color(0xFF1E40AF)
                                                )
                                            }
                                            if (proof.busLocation.isNotBlank()) {
                                                Text(
                                                    text = bi(
                                                        "Bus Location: ${proof.busLocation}",
                                                        "बस लोकेशन: ${proof.busLocation}"
                                                    ),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFF1E40AF)
                                                )
                                            }
                                        }
                                        null -> Unit
                                    }
                                }
                            }
                        }

                        if (proof.completedAtMillis > 0L) {
                            Text(
                                text = bi(
                                    "Completed: ${BdEntFormatter.formatFullDateTime(proof.completedAtMillis)}",
                                    "पूर्ण समय: ${BdEntFormatter.formatFullDateTime(proof.completedAtMillis)}"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (proof.note.isNotBlank()) {
                            Text(
                                text = bi("Note: ${proof.note}", "नोट: ${proof.note}"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (proof.editedByName.isNotBlank()) {
                            Text(
                                text = bi(
                                    "Edited by Admin: ${proof.editedByName}",
                                    "एडमिन द्वारा एडिट: ${proof.editedByName}"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF1D4ED8)
                            )
                        }
                    }

                    // Main Admin & Admin ONLY: Edit Delivery Boy Entry button
                    if (canEditDeliveryEntry && onEditDeliveryEntry != null && isFinal) {
                        OutlinedButton(
                            onClick = onEditDeliveryEntry,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, boxBorder.copy(alpha = 0.7f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 40.dp)
                                .testTag("admin_edit_delivery_entry_btn_${order.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = bi("Edit Delivery Entry", "डिलीवरी एंट्री एडिट करें"),
                                tint = boxBorder,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = bi("Edit Delivery Boy Entry (Admin)", "डिलीवरी बॉय एंट्री एडिट करें (एडमिन)"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = boxBorder
                            )
                        }
                    }
                }
            }
        }

        if (returnedItems.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFFFF1F2),
                border = BorderStroke(1.dp, Color(0xFFBE123C).copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("order_returned_items_box_${order.id}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.AssignmentReturn,
                            contentDescription = null,
                            tint = Color(0xFFBE123C),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = bi(
                                "RETURNED ITEMS (${returnedItems.size})",
                                "वापस आए आइटम (${returnedItems.size})"
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFBE123C)
                        )
                    }
                    returnedItems.forEach { (_, item) ->
                        val retQty = order.itemReturnedQty(item)
                        val reasonPart = if (item.returnReason.isNotBlank()) "\n   Note: ${item.returnReason}" else ""
                        Text(
                            text = "• ${item.productName}: ${BdEntFormatter.formatQty(retQty)}/${BdEntFormatter.formatQty(item.quantity)} ${item.unit}$reasonPart",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF881337),
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (hasExtraReturn && proof != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFFFF1F2),
                border = BorderStroke(1.dp, Color(0xFFBE123C).copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("order_extra_return_box_${order.id}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.AssignmentReturn,
                            contentDescription = null,
                            tint = Color(0xFFBE123C),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = bi("EXTRA RETURN ITEM", "अलग से वापस आया माल"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFBE123C)
                        )
                    }
                    Text(
                        text = proof.extraReturnItems,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF881337)
                    )
                }
            }
        }

        if (isFinalLocked) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFFEF3C7),
                border = BorderStroke(1.dp, Color(0xFFD97706).copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("order_final_locked_banner_${order.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = Color(0xFFB45309),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = biText(
                            lang,
                            "FINAL DELIVERY — View Only. Only Main Admin & Admin can edit.",
                            "फाइनल डिलीवरी — केवल देखने के लिए (सिर्फ मेन एडमिन और एडमिन एडिट कर सकते हैं)।"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF92400E)
                    )
                }
            }
        }
    }
}

@Composable
internal fun AssignDeliveryBoyDialog(
    order: Order,
    deliveryBoys: List<StaffMember>,
    onDismiss: () -> Unit,
    onAssign: (StaffMember?) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = bi("Assign Delivery Boy", "डिलीवरी बॉय असाइन करें"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${order.orderNumber} • ${order.partyName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (deliveryBoys.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFFF7ED),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = bi(
                                "No active Delivery Boys added yet. Go to Admin / Team tab and tap '+ Add Delivery Boy (Gmail Login)' first.",
                                "अभी कोई सक्रिय डिलीवरी बॉय नहीं जोड़ा गया है। पहले Admin / Team टैब में जाकर '+ डिलीवरी बॉय जोड़ें (Gmail लॉगिन)' से जोड़ें।"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF9A3412),
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    deliveryBoys.forEach { boy ->
                        val isAssigned = order.deliveryBoyId.trim().equals(boy.email.trim(), ignoreCase = true)
                        Surface(
                            onClick = { onAssign(boy) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isAssigned) Color(0xFFDCFCE7) else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = if (isAssigned) 1.5.dp else 1.dp,
                                color = if (isAssigned) Color(0xFF15803D) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("assign_delivery_boy_opt_${boy.email}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = boy.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = boy.email,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isAssigned) {
                                    StatusPill(
                                        text = bi("ASSIGNED", "असाइन"),
                                        containerColor = Color(0xFF15803D),
                                        contentColor = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
                if (order.hasAssignedDeliveryBoy()) {
                    OutlinedButton(
                        onClick = { onAssign(null) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("unassign_delivery_boy_btn")
                    ) {
                        Text(bi("Remove Assigned Delivery Boy", "असाइन डिलीवरी बॉय हटाएं"))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(bi("Close", "बंद करें"))
            }
        }
    )
}


