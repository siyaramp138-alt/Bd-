package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCartCheckout
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BdEntFormatter
import com.example.data.BusinessFirm
import com.example.data.CompanyDetails
import com.example.data.CompanyDetailsStore
import com.example.data.DeliveryItemOutcome
import com.example.data.DeliveryProofType
import com.example.data.EstimateStatusSummary
import com.example.data.ExportImportUtils
import com.example.data.LocalAppLanguage
import com.example.data.Order
import com.example.data.OrderDocumentType
import com.example.data.OrderLocationGroup
import com.example.data.OrderPhotoHelper
import com.example.data.OrderSplitFamilySummary
import com.example.data.OrderStatus
import com.example.data.OrderStatusProductSummary
import com.example.data.OrderStatusSplitEntry
import com.example.data.OutsideTransportMode
import com.example.data.StaffMember
import com.example.data.bi
import com.example.data.biText
import com.example.data.buildOrderSplitFamilyMap
import com.example.data.cleanDisplayNotes
import com.example.data.freightExtraAmount
import com.example.data.isEstimateFullyConverted
import com.example.data.localizedLabel
import androidx.compose.ui.draw.shadow
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.BdDeepNavy
import com.example.ui.theme.BdInkPrimaryLight
import com.example.ui.theme.BdInkSecondaryLight
import com.example.ui.theme.BdRoyalBlue
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalBdEntColors
import com.example.ui.theme.MonoCodeSmall
import com.example.ui.theme.MonoCurrencyLarge
import com.example.ui.theme.MonoCurrencyMedium
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceSlipScreen(
    order: Order,
    splitFamilySummary: OrderSplitFamilySummary? = null,
    estimateStatusSummary: EstimateStatusSummary? = null,
    onOpenRelatedOrder: (Order) -> Unit = {},
    companyDetails: CompanyDetails = CompanyDetails(),
    partyGstFallback: String = "",
    onSelectFirm: (BusinessFirm) -> Unit = {},
    isAdmin: Boolean,
    isMainAdmin: Boolean = isAdmin,
    currentUserUid: String = "",
    deliveryBoys: List<StaffMember> = emptyList(),
    onAssignDeliveryBoy: (StaffMember?) -> Unit = {},
    canCreateOrder: Boolean = isAdmin,
    canCreateEstimate: Boolean = isAdmin,
    canCreatePurchaseOrder: Boolean = isAdmin,
    canDeliverOrder: Boolean = isAdmin,
    canDelete: Boolean = isAdmin,
    initialShowPendingOnly: Boolean = false,
    isBusy: Boolean = false,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onBack: () -> Unit,
    onEditOrder: () -> Unit = {},
    onUpdateStatus: (OrderStatus) -> Unit,
    onToggleItemDelivered: (itemIndex: Int, delivered: Boolean) -> Unit = { _, _ -> },
    onUpdateItemStatus: (itemIndex: Int, targetStatus: OrderStatus) -> Unit = { idx, st ->
        when (st) {
            OrderStatus.DELIVERED -> onToggleItemDelivered(idx, true)
            OrderStatus.PENDING -> onToggleItemDelivered(idx, false)
            else -> Unit
        }
    },
    onUpdateItemQuantity: (itemIndex: Int, newQuantity: Double, newDeliveredQty: Double) -> Unit = { _, _, _ -> },
    onUpdateItemQuantityAndSplit: (itemIndex: Int, newQuantity: Double, newDeliveredQty: Double) -> Unit = { idx, q, d ->
        onUpdateItemQuantity(idx, q, d)
    },
    onDispatchAvailableAndDuplicate: () -> Unit = {},
    onSplitOrderAllItems: (List<com.example.data.OrderItemSplitSelection>) -> Unit = {},
    onMergeSplitEntries: (password: String) -> Unit = {},
    partyAllOrders: List<Order> = emptyList(),
    onTrashRemainingItems: () -> Unit = {},
    onEditDeliveryBoyEntry: (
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
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _ -> },
    onRemoveOrderItem: (itemIndex: Int) -> Unit = {},
    onMarkAllItemsDelivered: () -> Unit = {},
    onUpdatePhoto: (String) -> Unit = {},
    onUpdatePhotos: (List<String>) -> Unit = { list -> onUpdatePhoto(list.firstOrNull().orEmpty()) },
    onConvertToOrder: () -> Unit = {},
    onSplitEstimateToWarehouses: (
        selections: List<com.example.data.EstimateWarehouseItemSelection>,
        targetStatus: OrderStatus
    ) -> Unit = { _, _ -> },
    onConvertPiToOrder: () -> Unit = {},
    onReturnToEstimate: () -> Unit = {},
    onReturnToPi: () -> Unit = {},
    orderChatCount: Int = 0,
    orderChatUnseenCount: Int = 0,
    onOpenOrderChat: () -> Unit = {},
    onCancelOrder: () -> Unit = {},
    onCancelOrderItem: (itemIndex: Int) -> Unit = {},
    onRestoreCancelledOrder: () -> Unit = {},
    onRestoreCancelledOrderItem: (itemIndex: Int) -> Unit = {},
    onDeleteOrder: () -> Unit,
    onSnackbarMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val coroutineScope = rememberCoroutineScope()
    val semantic = LocalBdEntColors.current
    val isEst = order.isEstimate()
    val isPurchase = order.isPurchaseOrder()
    val isDeliveryNote = order.isDeliveryNote()
    val isSaleOrder = order.isSaleOrder()
    val headerBrandColor = when {
        isEst -> semantic.estimate
        isPurchase -> semantic.purchase
        isDeliveryNote -> semantic.deliveryNote
        else -> BdRoyalBlue
    }
    var itemIndexToDelete by remember(order.id) { mutableStateOf<Int?>(null) }
    var itemIndexToCancel by remember(order.id) { mutableStateOf<Int?>(null) }
    var itemIndexToRestore by remember(order.id) { mutableStateOf<Int?>(null) }
    var itemIndexToEditQty by remember(order.id) { mutableStateOf<Int?>(null) }
    var showDeleteOrderConfirm by remember(order.id) { mutableStateOf(false) }
    var showCancelOrderConfirm by remember(order.id) { mutableStateOf(false) }
    var showRestoreOrderConfirm by remember(order.id) { mutableStateOf(false) }
    var showConvertConfirm by remember { mutableStateOf(false) }
    var showConvertPiConfirm by remember { mutableStateOf(false) }
    var pendingReturnTarget by remember { mutableStateOf<OrderDocumentType?>(null) }
    var previewPhotoIndex by remember { mutableStateOf<Int?>(null) }
    var showPaymentQrDialog by remember { mutableStateOf(false) }
    var showCameraXCapture by remember { mutableStateOf(false) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var isDownloadingPdf by remember { mutableStateOf(false) }
    var lastDownloadedPdf by remember(order.id) { mutableStateOf<ExportImportUtils.DownloadedPdfResult?>(null) }
    var isDownloadingStatusPdf by remember(order.id) { mutableStateOf(false) }
    var lastDownloadedStatusPdf by remember(order.id) { mutableStateOf<ExportImportUtils.DownloadedPdfResult?>(null) }
    val effectiveStatusSummary = remember(order, splitFamilySummary) {
        splitFamilySummary ?: buildOrderSplitFamilyMap(listOf(order))[order.splitFamilyKey()]
    }
    var pendingPhotosBase64 by remember(order.id) { mutableStateOf<List<String>?>(null) }
    var showAssignDeliveryDialog by remember(order.id) { mutableStateOf(false) }
    var showDirectDeliverConfirm by remember(order.id) { mutableStateOf(false) }
    var showTrashRemainingConfirm by remember(order.id) { mutableStateOf(false) }
    var showEditDeliveryEntryDialog by remember(order.id) { mutableStateOf(false) }
    var wholeSplitOverride by remember(order.id) { mutableStateOf<Pair<Int?, Double?>?>(null) }
    var showEstimateWarehouseSplit by remember(order.id) { mutableStateOf(false) }
    val status = order.effectiveOrderStatus()
    val isCancelledOrder = status == OrderStatus.CANCELLED || order.isCancelled()
    val isFinalLocked = !isEst && order.isFinalDeliveryLocked() && !isMainAdmin
    val canEditDeliveryEntry = !isEst && (isMainAdmin || (isAdmin && canDeliverOrder)) && (order.isFinalDeliveryDone() || order.deliveryProof() != null || order.hasReturnedItems())
    val canEditDetails = !isFinalLocked && !isCancelledOrder && (isAdmin || isEst || status != OrderStatus.DELIVERED)
    val canMarkDelivered = !isFinalLocked && !isCancelledOrder && (isMainAdmin || (isAdmin && canDeliverOrder))
    val canToggleItemDelivery = canMarkDelivered
    val canManageItemStatuses = !isFinalLocked && !isCancelledOrder && (isMainAdmin || canDeliverOrder)
    val effectiveCanDelete = isMainAdmin || (isPurchase && currentUserUid.isNotBlank() && order.createdByUid == currentUserUid)
    val canCancelOrder = !isEst && !isPurchase && !isFinalLocked && !order.isDeliveredOrderRecord() && !isCancelledOrder
    val canRestoreOrder = !isEst && !isPurchase && !isFinalLocked && !order.isDeliveredOrderRecord() && isCancelledOrder
    val canTrashRemaining = !isEst && !isCancelledOrder && isMainAdmin && (effectiveStatusSummary?.hasRemaining == true || order.hasPendingItems())
    val canAssignDelivery = !isEst && !isFinalLocked && !isCancelledOrder && (isMainAdmin || canDeliverOrder)
    val canConvertPendingPi = !isFinalLocked && isPurchase && status == OrderStatus.PENDING && canCreateOrder
    val canReturnSaleOrder = !isFinalLocked && !isCancelledOrder && isSaleOrder && canEditDetails && (canDeliverOrder || status == OrderStatus.PENDING)
    val canReturnToEst = canReturnSaleOrder && canCreateEstimate && order.wasConvertedFromEstimate()
    val canReturnToPi = canReturnSaleOrder && canCreatePurchaseOrder && order.wasConvertedFromPi()
    val pendingItemCount = order.pendingItemCount()
    val strictPendingItemCount = order.strictPendingItemCount()
    val dispatchedItemCount = order.dispatchedItemCount()
    val notStockItemCount = order.notStockItemCount()
    val deliveredItemCount = order.deliveredItemCount()
    val cancelledItemCount = order.cancelledItemCount()
    val activeItemCount = (order.items.size - cancelledItemCount).coerceAtLeast(0)
    val splitPlan = remember(order.items, order.status) { order.buildAutoSplitPlan() }
    var itemFilterMode by remember(order.id, initialShowPendingOnly) {
        mutableStateOf(
            if (initialShowPendingOnly && strictPendingItemCount > 0) "PENDING" else "ALL"
        )
    }
    val canEditPhoto = !isFinalLocked

    LaunchedEffect(strictPendingItemCount, dispatchedItemCount, notStockItemCount, cancelledItemCount, itemFilterMode) {
        if (itemFilterMode == "PENDING" && strictPendingItemCount == 0) {
            itemFilterMode = "ALL"
        } else if (itemFilterMode == "DISPATCHED" && dispatchedItemCount == 0) {
            itemFilterMode = "ALL"
        } else if (itemFilterMode == "NOT_STOCK" && notStockItemCount == 0) {
            itemFilterMode = "ALL"
        } else if (itemFilterMode == "CANCELLED" && cancelledItemCount == 0) {
            itemFilterMode = "ALL"
        }
    }

    val orderStoredPhotos = remember(order.photoBase64, order.photoBase64List) {
        order.allPhotosBase64()
    }

    LaunchedEffect(orderStoredPhotos) {
        if (pendingPhotosBase64 != null && pendingPhotosBase64 == orderStoredPhotos) {
            pendingPhotosBase64 = null
        }
    }

    val displayedPhotos = pendingPhotosBase64 ?: orderStoredPhotos
    val attachedBitmaps = remember(displayedPhotos) {
        displayedPhotos.map { OrderPhotoHelper.decodeBase64ToBitmap(it) }
    }
    val remainingPhotoSlots = (OrderPhotoHelper.MAX_ORDER_PHOTOS - displayedPhotos.size).coerceAtLeast(0)

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(OrderPhotoHelper.MAX_ORDER_PHOTOS)
    ) { uris ->
        if (uris.isNotEmpty()) {
            coroutineScope.launch {
                val slotsLeft = (OrderPhotoHelper.MAX_ORDER_PHOTOS - displayedPhotos.size).coerceAtLeast(0)
                if (slotsLeft <= 0) {
                    onSnackbarMessage(
                        biText(
                            lang,
                            "Maximum ${OrderPhotoHelper.MAX_ORDER_PHOTOS} photos allowed per order.",
                            "एक ऑर्डर में अधिकतम ${OrderPhotoHelper.MAX_ORDER_PHOTOS} फोटो ही जोड़ सकते हैं।"
                        )
                    )
                    return@launch
                }
                isProcessingPhoto = true
                val newlyEncoded = mutableListOf<String>()
                var failedCount = 0
                uris.take(slotsLeft).forEach { uri ->
                    OrderPhotoHelper.encodeUriToCompressedBase64(
                        context = context,
                        uri = uri,
                        maxBase64Chars = OrderPhotoHelper.MULTI_PHOTO_TARGET_BASE64_CHARS
                    ).onSuccess { encoded ->
                        newlyEncoded.add(encoded)
                    }.onFailure {
                        failedCount++
                    }
                }
                if (newlyEncoded.isNotEmpty()) {
                    val updated = (displayedPhotos + newlyEncoded).take(OrderPhotoHelper.MAX_ORDER_PHOTOS)
                    pendingPhotosBase64 = updated
                    onUpdatePhotos(updated)
                    if (uris.size > slotsLeft) {
                        onSnackbarMessage(
                            biText(
                                lang,
                                "Added ${newlyEncoded.size} photo(s). Max ${OrderPhotoHelper.MAX_ORDER_PHOTOS} photos allowed.",
                                "${newlyEncoded.size} फोटो जोड़ी गईं। अधिकतम ${OrderPhotoHelper.MAX_ORDER_PHOTOS} फोटो की सीमा है।"
                            )
                        )
                    }
                } else if (failedCount > 0) {
                    onSnackbarMessage(biText(lang, "Unable to process selected photo(s).", "चुनी गई फोटो प्रोसेस नहीं हो सकी।"))
                }
                isProcessingPhoto = false
            }
        }
    }

    if (showCameraXCapture) {
        CameraXCaptureScreen(
            title = stringResource(
                when {
                    isEst -> R.string.camerax_title_estimate
                    isPurchase -> R.string.camerax_title_purchase
                    isDeliveryNote -> R.string.camerax_title_delivery_note
                    else -> R.string.camerax_title_order
                }
            ),
            onPhotoCaptured = { file ->
                showCameraXCapture = false
                coroutineScope.launch {
                    if (displayedPhotos.size >= OrderPhotoHelper.MAX_ORDER_PHOTOS) {
                        onSnackbarMessage(
                            biText(
                                lang,
                                "Maximum ${OrderPhotoHelper.MAX_ORDER_PHOTOS} photos allowed per order.",
                                "एक ऑर्डर में अधिकतम ${OrderPhotoHelper.MAX_ORDER_PHOTOS} फोटो ही जोड़ सकते हैं।"
                            )
                        )
                        return@launch
                    }
                    isProcessingPhoto = true
                    OrderPhotoHelper.encodeFileToCompressedBase64(
                        context = context,
                        file = file,
                        maxBase64Chars = OrderPhotoHelper.MULTI_PHOTO_TARGET_BASE64_CHARS
                    ).onSuccess { encoded ->
                        val updated = (displayedPhotos + encoded).take(OrderPhotoHelper.MAX_ORDER_PHOTOS)
                        pendingPhotosBase64 = updated
                        onUpdatePhotos(updated)
                    }.onFailure { err ->
                        onSnackbarMessage(err.message ?: biText(lang, "Unable to process captured photo", "कैमरा फोटो प्रोसेस नहीं हो सकी"))
                    }
                    isProcessingPhoto = false
                }
            },
            onPickFromGallery = {
                showCameraXCapture = false
                galleryPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDismiss = { showCameraXCapture = false }
        )
        return
    }

    previewPhotoIndex?.let { activeIdx ->
        val safeIdx = activeIdx.coerceIn(0, (attachedBitmaps.size - 1).coerceAtLeast(0))
        val previewBmp = attachedBitmaps.getOrNull(safeIdx)
        if (previewBmp != null) {
            AlertDialog(
                onDismissRequest = { previewPhotoIndex = null },
                title = {
                    Text(
                        bi(
                            "Photo ${safeIdx + 1} of ${attachedBitmaps.size} — ${order.orderNumber}",
                            "फोटो ${safeIdx + 1} / ${attachedBitmaps.size} — ${order.orderNumber}"
                        )
                    )
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            bitmap = previewBmp.asImageBitmap(),
                            contentDescription = bi("Full size attached photo", "पूरी फोटो"),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(340.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        if (attachedBitmaps.size > 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    enabled = safeIdx > 0,
                                    onClick = { previewPhotoIndex = safeIdx - 1 },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Filled.ChevronLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text(bi("Prev", "पिछली"))
                                }
                                Text(
                                    text = "${safeIdx + 1} / ${attachedBitmaps.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedButton(
                                    enabled = safeIdx < attachedBitmaps.lastIndex,
                                    onClick = { previewPhotoIndex = safeIdx + 1 },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(bi("Next", "अगली"))
                                    Icon(Icons.Filled.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { previewPhotoIndex = null }) { Text(bi("Close", "बंद करें")) }
                }
            )
        } else {
            previewPhotoIndex = null
        }
    }

    if (showDirectDeliverConfirm) {
        AlertDialog(
            onDismissRequest = { showDirectDeliverConfirm = false },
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
                        "Directly mark all ${order.items.size} item(s) for ${order.partyName} as Delivered?",
                        "${order.partyName} के सभी ${order.items.size} आइटम को डायरेक्ट डिलीवर मार्क करें?"
                    )
                )
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = semantic.success,
                        contentColor = Color.White
                    ),
                    onClick = {
                        showDirectDeliverConfirm = false
                        onMarkAllItemsDelivered()
                    },
                    modifier = Modifier.testTag("invoice_confirm_direct_deliver_btn")
                ) {
                    Text(bi("Mark Delivered", "डिलीवर करें"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDirectDeliverConfirm = false }) {
                    Text(bi("Cancel", "रद्द करें"))
                }
            }
        )
    }

    if (showPaymentQrDialog) {
        AlertDialog(
            onDismissRequest = { showPaymentQrDialog = false },
            title = {
                Text(
                    text = bi("Scan & Pay — ${companyDetails.bankAccountName.ifBlank { companyDetails.companyName }}", "स्कैन करें और पेमेंट करें"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.bd_payment_qr),
                            contentDescription = bi("Payment QR Code", "पेमेंट QR कोड"),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(250.dp)
                                .padding(8.dp)
                        )
                    }
                    if (companyDetails.hasBankDetails()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (companyDetails.bankAccountName.isNotBlank()) {
                                    Text(
                                        text = companyDetails.bankAccountName,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (companyDetails.bankName.isNotBlank()) {
                                    Text(
                                        text = "${bi("Bank", "बैंक")}: ${companyDetails.bankName}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                if (companyDetails.bankAccountNumber.isNotBlank()) {
                                    Text(
                                        text = "${bi("A/C No.", "खाता क्र.")}: ${companyDetails.bankAccountNumber}",
                                        style = MonoCodeSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                if (companyDetails.bankIfsc.isNotBlank()) {
                                    Text(
                                        text = "IFSC: ${companyDetails.bankIfsc}",
                                        style = MonoCodeSmall
                                    )
                                }
                                if (companyDetails.bankBranch.isNotBlank()) {
                                    Text(
                                        text = "${bi("Branch", "शाखा")}: ${companyDetails.bankBranch}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPaymentQrDialog = false }) {
                    Text(bi("Close", "बंद करें"))
                }
            }
        )
    }

    if (showConvertConfirm) {
        AlertDialog(
            onDismissRequest = { showConvertConfirm = false },
            title = { Text(bi("Convert to Sale Order?", "सेल ऑर्डर में बदलें?")) },
            text = {
                Text(
                    bi(
                        "This will create a new confirmed Sale Order from Estimate ${order.orderNumber}, preserving all items, location, and attached photo.",
                        "इससे एस्टीमेट ${order.orderNumber} के सभी आइटम, लोकेशन और फोटो के साथ नया पक्का सेल ऑर्डर बन जाएगा।"
                    )
                )
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    onClick = {
                        showConvertConfirm = false
                        onConvertToOrder()
                    }
                ) { Text(bi("Convert to Order", "ऑर्डर में बदलें")) }
            },
            dismissButton = {
                TextButton(onClick = { showConvertConfirm = false }) { Text(bi("Cancel", "रद्द करें")) }
            }
        )
    }

    if (showEstimateWarehouseSplit && isEst && (isAdmin || canCreateOrder)) {
        EstimateWarehouseSplitSheet(
            estimate = order,
            statusSummary = estimateStatusSummary,
            isBusy = isBusy,
            onDismiss = { showEstimateWarehouseSplit = false },
            onConfirmSplit = { selections, targetStatus ->
                showEstimateWarehouseSplit = false
                onSplitEstimateToWarehouses(selections, targetStatus)
            }
        )
    }

    if (showConvertPiConfirm) {
        AlertDialog(
            onDismissRequest = { showConvertPiConfirm = false },
            title = { Text(bi("Convert Pending PI to Sale Order?", "पेंडिंग PI को सेल ऑर्डर में बदलें?")) },
            text = {
                Text(
                    bi(
                        "This will create a new Sale Order (BD number) from PI ${order.orderNumber}, keeping all items, pricing, party, and photos. The PI stays separate and can be deleted anytime without deleting the order.",
                        "इससे PI ${order.orderNumber} से एक नया सेल ऑर्डर (BD नंबर) बनेगा (सभी आइटम, रेट, पार्टी और फोटो के साथ)। PI अलग से सुरक्षित रहेगा और बाद में ऑर्डर हटाए बिना केवल PI डिलीट किया जा सकेगा।"
                    )
                )
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.purchase),
                    onClick = {
                        showConvertPiConfirm = false
                        onConvertPiToOrder()
                    },
                    modifier = Modifier.testTag("confirm_convert_pi_to_order_button")
                ) { Text(bi("Convert to Sale Order", "सेल ऑर्डर में बदलें")) }
            },
            dismissButton = {
                TextButton(onClick = { showConvertPiConfirm = false }) { Text(bi("Cancel", "रद्द करें")) }
            }
        )
    }

    pendingReturnTarget?.let { targetType ->
        val isTargetEstimate = targetType == OrderDocumentType.ESTIMATE
        val targetAccent = if (isTargetEstimate) semantic.estimate else semantic.purchase
        AlertDialog(
            onDismissRequest = { pendingReturnTarget = null },
            title = {
                Text(
                    if (isTargetEstimate) {
                        bi("Return Order to Sale Estimate?", "ऑर्डर को वापस सेल एस्टीमेट बनाएं?")
                    } else {
                        bi("Return Order to PI?", "ऑर्डर को वापस PI बनाएं?")
                    }
                )
            },
            text = {
                Text(
                    if (isTargetEstimate) {
                        bi(
                            "This will return Order ${order.orderNumber} back into a Sale Estimate (EST number), keeping all items, GST, party, location, and photo.",
                            "इससे ऑर्डर ${order.orderNumber} सभी आइटम, GST, पार्टी, लोकेशन और फोटो के साथ वापस सेल एस्टीमेट (EST नंबर) में बदल जाएगा।"
                        )
                    } else {
                        bi(
                            "This will return Order ${order.orderNumber} back into a Pending PI (PI number), keeping all items, GST, party, location, and photo.",
                            "इससे ऑर्डर ${order.orderNumber} सभी आइटम, GST, पार्टी, लोकेशन और फोटो के साथ वापस पेंडिंग PI (PI नंबर) में बदल जाएगा।"
                        )
                    }
                )
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = targetAccent),
                    onClick = {
                        pendingReturnTarget = null
                        if (isTargetEstimate) onReturnToEstimate() else onReturnToPi()
                    },
                    modifier = Modifier.testTag(
                        if (isTargetEstimate) "confirm_return_to_estimate_button" else "confirm_return_to_pi_button"
                    )
                ) {
                    Text(
                        if (isTargetEstimate) {
                            bi("Return to Estimate", "एस्टीमेट बनाएं")
                        } else {
                            bi("Return to PI", "PI बनाएं")
                        }
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingReturnTarget = null }) { Text(bi("Cancel", "रद्द करें")) }
            }
        )
    }

    wholeSplitOverride?.let { (overrideIdx, overrideDispatchQty) ->
        OrderWholeSplitSheet(
            order = order,
            isBusy = isBusy,
            initialOverrideIndex = overrideIdx,
            initialOverrideDispatchQty = overrideDispatchQty,
            onDismiss = { wholeSplitOverride = null },
            onConfirmSplit = { selections ->
                wholeSplitOverride = null
                onSplitOrderAllItems(selections)
            }
        )
    }

    itemIndexToEditQty?.let { editIdx ->
        val targetItem = order.items.getOrNull(editIdx)
        if (targetItem != null) {
            OrderItemQtyEditDialog(
                itemName = targetItem.productName,
                unit = targetItem.unit,
                initialOrderedQty = targetItem.quantity,
                initialDeliveredQty = order.itemDeliveredQty(targetItem),
                isBusy = isBusy,
                canAutoSplit = !isEst && canManageItemStatuses && order.items.size == 1,
                defaultAutoSplit = order.items.size == 1,
                onDismiss = { itemIndexToEditQty = null },
                onSave = { newOrderedQty, newDeliveredQty ->
                    itemIndexToEditQty = null
                    onUpdateItemQuantity(editIdx, newOrderedQty, newDeliveredQty)
                },
                onSaveAndAutoSplit = { newOrderedQty, newDeliveredQty ->
                    itemIndexToEditQty = null
                    onUpdateItemQuantityAndSplit(editIdx, newOrderedQty, newDeliveredQty)
                },
                onOpenWholeOrderSplit = if (!isEst && canManageItemStatuses && order.items.size > 1) {
                    { enteredDispatchQty ->
                        itemIndexToEditQty = null
                        wholeSplitOverride = editIdx to enteredDispatchQty
                    }
                } else {
                    null
                }
            )
        } else {
            itemIndexToEditQty = null
        }
    }

    itemIndexToDelete?.let { delIdx ->
        val targetItem = order.items.getOrNull(delIdx)
        val isOnlyItem = order.items.size <= 1
        if (targetItem != null) {
            AlertDialog(
                onDismissRequest = { itemIndexToDelete = null },
                title = {
                    Text(
                        if (isOnlyItem) {
                            when {
                                isEst -> bi("Delete Last Item & Sale Estimate?", "आखिरी आइटम और सेल एस्टीमेट हटाएं?")
                                isPurchase -> bi("Delete Last Item & PI?", "आखिरी आइटम और PI हटाएं?")
                                else -> bi("Delete Last Item & Order?", "आखिरी आइटम और ऑर्डर हटाएं?")
                            }
                        } else {
                            bi("Permanently Delete Item?", "आइटम हमेशा के लिए हटाएं?")
                        }
                    )
                },
                text = {
                    Text(
                        if (isOnlyItem) {
                            bi(
                                "\"${targetItem.productName}\" is the only item in ${order.orderNumber}. Deleting it will permanently delete ${order.orderNumber} from all devices.",
                                "\"${targetItem.productName}\" ${order.orderNumber} का एकमात्र आइटम है। इसे हटाने से पूरा ${order.orderNumber} सभी डिवाइस से हमेशा के लिए हट जाएगा।"
                            )
                        } else {
                            bi(
                                "Permanently remove \"${targetItem.productName}\" from ${order.orderNumber}? Updated totals will sync across all devices.",
                                "\"${targetItem.productName}\" को ${order.orderNumber} से हमेशा के लिए हटाएं? अपडेटेड टोटल सभी डिवाइस पर सिंक हो जाएगा।"
                            )
                        }
                    )
                },
                confirmButton = {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        onClick = {
                            itemIndexToDelete = null
                            if (isOnlyItem) {
                                onDeleteOrder()
                            } else {
                                onRemoveOrderItem(delIdx)
                            }
                        },
                        modifier = Modifier.testTag("confirm_delete_order_item_btn")
                    ) { Text(bi("Delete Permanently", "हमेशा के लिए हटाएं")) }
                },
                dismissButton = {
                    TextButton(onClick = { itemIndexToDelete = null }) { Text(bi("Cancel", "रद्द करें")) }
                }
            )
        } else {
            itemIndexToDelete = null
        }
    }

    if (showDeleteOrderConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteOrderConfirm = false },
            title = {
                Text(
                    when {
                        isEst -> bi("Delete Sale Estimate?", "सेल एस्टीमेट हटाएं?")
                        isPurchase -> bi("Delete PI?", "PI हटाएं?")
                        isDeliveryNote -> bi("Delete Delivery Note?", "डिलीवरी नोट हटाएं?")
                        else -> bi("Delete Order?", "ऑर्डर हटाएं?")
                    }
                )
            },
            text = {
                Text(
                    if (isPurchase) {
                        bi(
                            "Permanently delete ${order.orderNumber} (${order.partyName})? Only this PI will be deleted from all devices — any Sale Order created from it will NOT be deleted.",
                            "क्या आप ${order.orderNumber} (${order.partyName}) को हमेशा के लिए हटाना चाहते हैं? केवल यही PI सभी डिवाइस से हटेगा — इससे बना हुआ ऑर्डर डिलीट नहीं होगा।"
                        )
                    } else {
                        bi(
                            "Delete ${order.orderNumber} (${order.partyName})? This will remove it from all devices.",
                            "क्या आप ${order.orderNumber} (${order.partyName}) को हटाना चाहते हैं? यह सभी डिवाइस से हट जाएगा।"
                        )
                    }
                )
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteOrderConfirm = false
                        onDeleteOrder()
                    },
                    modifier = Modifier.testTag("confirm_delete_order_button")
                ) { Text(bi("Delete", "हटाएं")) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteOrderConfirm = false }) { Text(bi("Cancel", "रद्द करें")) }
            }
        )
    }

    if (showCancelOrderConfirm && canCancelOrder) {
        AlertDialog(
            onDismissRequest = { showCancelOrderConfirm = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Cancel,
                    contentDescription = null,
                    tint = Color(0xFFDC2626)
                )
            },
            title = { Text(bi("Cancel Order?", "ऑर्डर कैंसल करें?"), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    bi(
                        "Mark ${order.orderNumber} (${order.partyName}) as CANCELLED? All non-delivered items in this order will show CANCELLED.",
                        "क्या ${order.orderNumber} (${order.partyName}) को CANCELLED मार्क करना है? इस ऑर्डर के सभी आइटम पर CANCELLED लिखा आ जाएगा।"
                    )
                )
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                    onClick = {
                        showCancelOrderConfirm = false
                        onCancelOrder()
                    },
                    modifier = Modifier.testTag("confirm_cancel_order_button")
                ) { Text(bi("Cancel Order", "ऑर्डर कैंसल करें")) }
            },
            dismissButton = {
                TextButton(onClick = { showCancelOrderConfirm = false }) { Text(bi("Back", "वापस")) }
            }
        )
    }

    itemIndexToCancel?.let { cancelIdx ->
        val targetItem = order.items.getOrNull(cancelIdx)
        if (targetItem != null && !order.isItemCancelled(targetItem) && !order.isItemDelivered(targetItem)) {
            AlertDialog(
                onDismissRequest = { itemIndexToCancel = null },
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Cancel,
                        contentDescription = null,
                        tint = Color(0xFFDC2626)
                    )
                },
                title = { Text(bi("Cancel Item?", "आइटम कैंसल करें?"), fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        bi(
                            "Mark \"${targetItem.productName}\" (${BdEntFormatter.formatQty(targetItem.quantity)} ${targetItem.unit}) as CANCELLED?",
                            "क्या \"${targetItem.productName}\" (${BdEntFormatter.formatQty(targetItem.quantity)} ${targetItem.unit}) पर CANCELLED मार्क करना है?"
                        )
                    )
                },
                confirmButton = {
                    Button(
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                        onClick = {
                            itemIndexToCancel = null
                            onCancelOrderItem(cancelIdx)
                        },
                        modifier = Modifier.testTag("confirm_cancel_order_item_btn")
                    ) { Text(bi("Cancel Item", "आइटम कैंसल करें")) }
                },
                dismissButton = {
                    TextButton(onClick = { itemIndexToCancel = null }) { Text(bi("Back", "वापस")) }
                }
            )
        } else {
            itemIndexToCancel = null
        }
    }

    if (showRestoreOrderConfirm && canRestoreOrder) {
        AlertDialog(
            onDismissRequest = { showRestoreOrderConfirm = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Restore,
                    contentDescription = null,
                    tint = Color(0xFF059669)
                )
            },
            title = { Text(bi("Convert Back to Order?", "वापस ऑर्डर में बदलें?"), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    bi(
                        "Restore cancelled ${order.orderNumber} (${order.partyName}) back into an active Pending order?",
                        "क्या कैंसल हुए ${order.orderNumber} (${order.partyName}) को वापस एक्टिव पेंडिंग ऑर्डर में बदलना है?"
                    )
                )
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669), contentColor = Color.White),
                    onClick = {
                        showRestoreOrderConfirm = false
                        onRestoreCancelledOrder()
                    },
                    modifier = Modifier.testTag("confirm_restore_order_button")
                ) { Text(bi("Convert to Order", "ऑर्डर में बदलें")) }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreOrderConfirm = false }) { Text(bi("Back", "वापस")) }
            }
        )
    }

    itemIndexToRestore?.let { restoreIdx ->
        val targetItem = order.items.getOrNull(restoreIdx)
        if (targetItem != null && order.isItemCancelled(targetItem)) {
            AlertDialog(
                onDismissRequest = { itemIndexToRestore = null },
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Restore,
                        contentDescription = null,
                        tint = Color(0xFF059669)
                    )
                },
                title = { Text(bi("Restore Cancelled Item?", "कैंसल आइटम वापस जोड़ें?"), fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        bi(
                            "Convert \"${targetItem.productName}\" (${BdEntFormatter.formatQty(targetItem.quantity)} ${targetItem.unit}) back into active order?",
                            "क्या \"${targetItem.productName}\" (${BdEntFormatter.formatQty(targetItem.quantity)} ${targetItem.unit}) को वापस ऑर्डर में जोड़ना है?"
                        )
                    )
                },
                confirmButton = {
                    Button(
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669), contentColor = Color.White),
                        onClick = {
                            itemIndexToRestore = null
                            onRestoreCancelledOrderItem(restoreIdx)
                        },
                        modifier = Modifier.testTag("confirm_restore_order_item_btn")
                    ) { Text(bi("Restore Item", "आइटम वापस जोड़ें")) }
                },
                dismissButton = {
                    TextButton(onClick = { itemIndexToRestore = null }) { Text(bi("Back", "वापस")) }
                }
            )
        } else {
            itemIndexToRestore = null
        }
    }

    if (showTrashRemainingConfirm && canTrashRemaining) {
        val remQtyLabel = effectiveStatusSummary?.remainingQtyLabel?.takeIf { it.isNotBlank() }
            ?: bi("${order.pendingItemCount()} item(s)", "${order.pendingItemCount()} आइटम")
        val remPreviewLines = effectiveStatusSummary?.remainingItemsPreview?.takeIf { it.isNotEmpty() }
            ?: order.pendingItemsWithIndex().map { (_, it) ->
                val remQ = order.itemPendingQty(it)
                "${it.productName} ×${BdEntFormatter.formatQty(remQ)} ${it.unit.ifBlank { "Pcs" }}"
            }
        AlertDialog(
            onDismissRequest = { showTrashRemainingConfirm = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.DeleteSweep,
                    contentDescription = null,
                    tint = Color(0xFFEA580C),
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(bi("Trash Remaining Items?", "बचे हुए आइटम ट्रैश करें?"))
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        bi(
                            "Trash remaining pending items ($remQtyLabel) for ${order.rootOrderNumber()}? The order will automatically move to Delivered and record \"Remaining Item Trash\" in Order Status.",
                            "${order.rootOrderNumber()} के बचे हुए पेंडिंग आइटम ($remQtyLabel) ट्रैश करें? ऑर्डर अपने आप Delivered में चला जाएगा और Order Status में \"Remaining Item Trash\" एंट्री सेव हो जाएगी।"
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (remPreviewLines.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFFFF1F2),
                            border = BorderStroke(1.dp, Color(0xFFFDA4AF)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = bi("Items to Trash:", "ट्रैश होने वाले आइटम:"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFBE123C)
                                )
                                remPreviewLines.take(6).forEach { line ->
                                    Text(
                                        text = "• $line",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF881337)
                                    )
                                }
                                if (remPreviewLines.size > 6) {
                                    Text(
                                        text = bi(
                                            "+${remPreviewLines.size - 6} more item(s)",
                                            "+${remPreviewLines.size - 6} और आइटम"
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFBE123C)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEA580C)),
                    onClick = {
                        showTrashRemainingConfirm = false
                        onTrashRemainingItems()
                    },
                    modifier = Modifier.testTag("confirm_trash_remaining_items_button")
                ) {
                    Text(bi("Trash & Deliver", "ट्रैश और डिलीवर करें"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTrashRemainingConfirm = false }) {
                    Text(bi("Cancel", "रद्द करें"))
                }
            }
        )
    }

    if (showAssignDeliveryDialog) {
        AssignDeliveryBoyDialog(
            order = order,
            deliveryBoys = deliveryBoys,
            onDismiss = { showAssignDeliveryDialog = false },
            onAssign = { selectedBoy ->
                showAssignDeliveryDialog = false
                onAssignDeliveryBoy(selectedBoy)
            }
        )
    }

    if (showEditDeliveryEntryDialog && canEditDeliveryEntry) {
        AdminEditDeliveryEntryDialog(
            order = order,
            isBusy = isBusy,
            onDismiss = { showEditDeliveryEntryDialog = false },
            onSave = { outcomes, proofType, loc, note, extraRet, outMode, biltyNo, biltyLoc, busNo, busDrv, busLoc ->
                showEditDeliveryEntryDialog = false
                onEditDeliveryBoyEntry(
                    outcomes,
                    proofType,
                    loc,
                    note,
                    extraRet,
                    outMode,
                    biltyNo,
                    biltyLoc,
                    busNo,
                    busDrv,
                    busLoc
                )
            }
        )
    }

    val isPearlLight = !semantic.isDark && LocalAppThemePreset.current == AppThemePreset.SOFT_PEARL

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = if (isPearlLight) Color.Transparent else semantic.glassFillStrong
                ),
                title = {
                    val firmShort = companyDetails.resolvedFirm().shortCode
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isPearlLight) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFFFAFBFD),
                                shadowElevation = 4.dp,
                                border = BorderStroke(1.dp, Color.White)
                            ) {
                                Text(
                                    text = firmShort,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF334155),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            StatusPill(
                                text = firmShort,
                                containerColor = when (companyDetails.resolvedFirm()) {
                                    BusinessFirm.BD_ENTERPRISES -> Color(0xFFDBEAFE)
                                    BusinessFirm.SHARDA_SALES_CORPORATION -> Color(0xFFEDE9FE)
                                    BusinessFirm.SHREE_NARAYAN_GROUP -> Color(0xFFCCFBF1)
                                },
                                contentColor = when (companyDetails.resolvedFirm()) {
                                    BusinessFirm.BD_ENTERPRISES -> Color(0xFF1D4ED8)
                                    BusinessFirm.SHARDA_SALES_CORPORATION -> Color(0xFF6D28D9)
                                    BusinessFirm.SHREE_NARAYAN_GROUP -> Color(0xFF0F766E)
                                }
                            )
                        }
                        Text(
                            text = when {
                                isEst -> bi("Estimate ${order.orderNumber}", "एस्टीमेट ${order.orderNumber}")
                                isPurchase -> bi("PI ${order.orderNumber}", "PI ${order.orderNumber}")
                                isDeliveryNote -> bi("DN ${order.orderNumber}", "DN ${order.orderNumber}")
                                else -> bi("Order ${order.orderNumber}", "ऑर्डर ${order.orderNumber}")
                            },
                            fontWeight = if (isPearlLight) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (isPearlLight) Color(0xFF182235) else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    if (isPearlLight) {
                        Box(modifier = Modifier.padding(start = 10.dp, end = 4.dp)) {
                            NeumorphicCircleButton(
                                onClick = onBack,
                                size = 40.dp,
                                modifier = Modifier.testTag("invoice_back_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = bi("Back", "वापस"),
                                    tint = Color(0xFF1E293B),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    } else {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("invoice_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = bi("Back", "वापस"))
                        }
                    }
                },
                actions = {
                    val triggerDownloadPdf: () -> Unit = {
                        coroutineScope.launch {
                            isDownloadingPdf = true
                            val result = withContext(Dispatchers.IO) {
                                ExportImportUtils.downloadInvoicePdf(context, order, companyDetails)
                            }
                            isDownloadingPdf = false
                            result.onSuccess { saved ->
                                lastDownloadedPdf = saved
                                onSnackbarMessage(
                                    biText(
                                        lang,
                                        "PDF downloaded: ${saved.locationLabel}",
                                        "PDF डाउनलोड हो गई: ${saved.locationLabel}"
                                    )
                                )
                            }.onFailure { err ->
                                onSnackbarMessage(
                                    err.message ?: biText(lang, "Unable to download PDF", "PDF डाउनलोड नहीं हो सकी")
                                )
                            }
                        }
                    }
                    if (isPearlLight) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(end = 10.dp)
                        ) {
                            NeumorphicCircleButton(
                                onClick = triggerDownloadPdf,
                                enabled = !isDownloadingPdf,
                                size = 40.dp,
                                modifier = Modifier.testTag("download_invoice_pdf_button")
                            ) {
                                if (isDownloadingPdf) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = Color(0xFF2563EB),
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Download,
                                        contentDescription = stringResource(R.string.action_download_pdf),
                                        tint = Color(0xFF2563EB),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (canEditDetails) {
                                NeumorphicCircleButton(
                                    onClick = onEditOrder,
                                    enabled = !isBusy,
                                    size = 40.dp,
                                    modifier = Modifier.testTag("edit_invoice_notes_button")
                                ) {
                                    Icon(
                                        Icons.Filled.Edit,
                                        contentDescription = when {
                                            isEst -> bi("Modify estimate", "एस्टीमेट संपादित करें")
                                            isPurchase -> bi("Modify PI", "PI संपादित करें")
                                            isDeliveryNote -> bi("Modify delivery note", "डिलीवरी नोट संपादित करें")
                                            else -> bi("Modify order", "ऑर्डर संपादित करें")
                                        },
                                        tint = Color(0xFFFF6E24),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            if (canTrashRemaining) {
                                NeumorphicCircleButton(
                                    onClick = { showTrashRemainingConfirm = true },
                                    enabled = !isBusy,
                                    size = 40.dp,
                                    modifier = Modifier.testTag("invoice_trash_remaining_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteSweep,
                                        contentDescription = bi("Trash remaining items", "बचे आइटम ट्रैश करें"),
                                        tint = Color(0xFFEA580C),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (canCancelOrder) {
                                NeumorphicCircleButton(
                                    onClick = { showCancelOrderConfirm = true },
                                    enabled = !isBusy,
                                    size = 40.dp,
                                    modifier = Modifier.testTag("invoice_cancel_order_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Cancel,
                                        contentDescription = bi("Cancel order", "ऑर्डर कैंसल करें"),
                                        tint = Color(0xFF475569),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (effectiveCanDelete) {
                                NeumorphicCircleButton(
                                    onClick = { showDeleteOrderConfirm = true },
                                    enabled = !isBusy,
                                    size = 40.dp,
                                    modifier = Modifier.testTag("invoice_delete_order_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = bi("Delete order", "ऑर्डर हटाएं"),
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        IconButton(
                            enabled = !isDownloadingPdf,
                            onClick = triggerDownloadPdf,
                            modifier = Modifier.testTag("download_invoice_pdf_button")
                        ) {
                            if (isDownloadingPdf) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = headerBrandColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = stringResource(R.string.action_download_pdf),
                                    tint = IosPalette.SystemBlue
                                )
                            }
                        }
                        if (canEditDetails) {
                            IconButton(
                                onClick = onEditOrder,
                                enabled = !isBusy,
                                modifier = Modifier.testTag("edit_invoice_notes_button")
                            ) {
                                Icon(
                                    Icons.Filled.Edit,
                                    contentDescription = when {
                                        isEst -> bi("Modify estimate", "एस्टीमेट संपादित करें")
                                        isPurchase -> bi("Modify PI", "PI संपादित करें")
                                        isDeliveryNote -> bi("Modify delivery note", "डिलीवरी नोट संपादित करें")
                                        else -> bi("Modify order", "ऑर्डर संपादित करें")
                                    },
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (canTrashRemaining) {
                            IconButton(
                                onClick = { showTrashRemainingConfirm = true },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("invoice_trash_remaining_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteSweep,
                                    contentDescription = bi("Trash remaining items", "बचे आइटम ट्रैश करें"),
                                    tint = Color(0xFFEA580C)
                                )
                            }
                        }
                        if (canCancelOrder) {
                            IconButton(
                                onClick = { showCancelOrderConfirm = true },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("invoice_cancel_order_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Cancel,
                                    contentDescription = bi("Cancel order", "ऑर्डर कैंसल करें"),
                                    tint = Color(0xFF475569)
                                )
                            }
                        }
                        if (effectiveCanDelete) {
                            IconButton(
                                onClick = { showDeleteOrderConfirm = true },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("invoice_delete_order_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = bi("Delete order", "ऑर्डर हटाएं"),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Downloaded PDF Saved Banner (shown right after top-bar PDF download)
            lastDownloadedPdf?.let { saved ->
                item(key = "downloaded_pdf_banner_item") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.successContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, semantic.success.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("downloaded_pdf_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = semantic.success,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bi("PDF Saved to Downloads", "PDF डाउनलोड्स में सेव हो गई"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.success
                                    )
                                    Text(
                                        text = saved.fileName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BdInkSecondaryLight
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    ExportImportUtils.openPdfUri(context, saved.uri)
                                        .onFailure {
                                            onSnackbarMessage(
                                                biText(lang, "No PDF viewer installed", "कोई PDF व्यूअर ऐप उपलब्ध नहीं है")
                                            )
                                        }
                                },
                                modifier = Modifier.testTag("open_downloaded_pdf_button")
                            ) {
                                Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.action_open_pdf))
                            }
                        }
                    }
                }
            }

            // Estimate -> Select Items & Upload to Warehouse Order Banner
            if (isEst) {
                item {
                    val isEstConverted = order.isEstimateFullyConverted()
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isEstConverted) semantic.successContainer.copy(alpha = 0.65f) else semantic.estimateContainer.copy(alpha = 0.65f),
                        border = BorderStroke(
                            1.dp,
                            if (isEstConverted) semantic.success.copy(alpha = 0.38f) else semantic.estimate.copy(alpha = 0.38f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isEstConverted) {
                                        bi("Sale Estimate Converted", "सेल एस्टीमेट ऑर्डर में अपलोड हो गया")
                                    } else {
                                        bi("Sale Estimate", "सेल एस्टीमेट")
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isEstConverted) semantic.success else semantic.estimate
                                )
                                Text(
                                    text = when {
                                        isEstConverted -> bi(
                                            "All items uploaded to Warehouse Orders. Check Estimate Status below.",
                                            "सभी आइटम वेयरहाउस ऑर्डर में अपलोड हो चुके हैं। नीचे एस्टीमेट स्टेटस देखें।"
                                        )
                                        isMainAdmin || canCreateOrder -> bi(
                                            "Select items, choose warehouse & optional less qty to upload as Sale Order.",
                                            "आइटम चुनें, वेयरहाउस सेलेक्ट करें और ज़रूरत हो तो कम मात्रा डालकर सेल ऑर्डर अपलोड करें।"
                                        )
                                        else -> bi(
                                            "Order creation permission is required to convert to Sale Order.",
                                            "सेल ऑर्डर में बदलने के लिए ऑर्डर बनाने की अनुमति आवश्यक है।"
                                        )
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BdInkSecondaryLight
                                )
                            }
                            if (!isEstConverted && (isMainAdmin || canCreateOrder)) {
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    enabled = !isBusy && order.items.isNotEmpty(),
                                    onClick = { showEstimateWarehouseSplit = true },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = semantic.estimate),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("slip_split_estimate_warehouse_button")
                                ) {
                                    Icon(Icons.Filled.Warehouse, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(bi("Upload to Order", "ऑर्डर में अपलोड"), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            // Pending PI -> Convert to Sale Order Banner
            if (isPurchase && status == OrderStatus.PENDING) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = semantic.purchaseContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, semantic.purchase.copy(alpha = 0.38f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bi("Pending PI Order", "पेंडिंग PI ऑर्डर"),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.purchase
                                )
                                Text(
                                    text = if (canConvertPendingPi) {
                                        bi("Convert this Pending PI directly into a Sale Order.", "इस पेंडिंग PI को सीधे सेल ऑर्डर में बदलें।")
                                    } else {
                                        bi("Sale Order permission is required to convert PI.", "PI को सेल ऑर्डर में बदलने के लिए सेल ऑर्डर अनुमति आवश्यक है।")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BdInkSecondaryLight
                                )
                            }
                            if (canConvertPendingPi) {
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    enabled = !isBusy,
                                    onClick = { showConvertPiConfirm = true },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = semantic.purchase),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("convert_pi_to_order_button")
                                ) {
                                    Icon(Icons.Filled.ShoppingCartCheckout, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(bi("To Sale Order", "सेल ऑर्डर बनाएं"), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            // Cancelled Order Status Banner
            if (isCancelledOrder) {
                item(key = "order_cancelled_banner") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFF1F5F9),
                        border = BorderStroke(1.2.dp, Color(0xFF475569).copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("invoice_order_cancelled_banner")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Cancel,
                                    contentDescription = null,
                                    tint = Color(0xFFDC2626),
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bi("ORDER CANCELLED", "ऑर्डर कैंसल हो गया है"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFDC2626)
                                    )
                                    Text(
                                        text = bi(
                                            "You can convert this cancelled order back into an active order anytime. Only Main Admin can permanently delete it.",
                                            "आप इस कैंसल ऑर्डर को वापस एक्टिव ऑर्डर में बदल सकते हैं। इसे हमेशा के लिए केवल मेन एडमिन ही हटा सकते हैं।"
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF475569)
                                    )
                                }
                            }
                            if (canRestoreOrder) {
                                Button(
                                    enabled = !isBusy,
                                    onClick = { showRestoreOrderConfirm = true },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF059669),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("invoice_restore_order_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Restore,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = bi("Convert Back to Active Order", "वापस ऑर्डर में बदलें"),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Crisp White Paper / Soft Neumorphic Pearl Invoice Slip (Shown First)
            item {
                Surface(
                    shape = RoundedCornerShape(if (isPearlLight) 0.dp else 16.dp),
                    color = if (isPearlLight) Color.Transparent else Color.White,
                    border = if (isPearlLight) null else BorderStroke(1.dp, Color(0xFFCBD5E1)),
                    shadowElevation = if (isPearlLight) 0.dp else 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = if (isPearlLight) Arrangement.spacedBy(14.dp) else Arrangement.Top
                    ) {
                        // Brand Header with BD Enterprises Logo
                        val brandHeaderContent: @Composable () -> Unit = {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (isPearlLight) Modifier else Modifier.background(headerBrandColor))
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    val slipFirm = companyDetails.resolvedFirm()
                                    val useLetterheadLogo = (isEst || isPurchase) &&
                                        (slipFirm == BusinessFirm.BD_ENTERPRISES || slipFirm == BusinessFirm.SHARDA_SALES_CORPORATION)
                                    val firmLogoBitmap = remember(companyDetails.firmId, companyDetails.logoBase64, useLetterheadLogo) {
                                        if (useLetterheadLogo) {
                                            com.example.data.EstimatePiPdfGenerator.loadLetterheadLogoBitmap(context, slipFirm)
                                        } else if (companyDetails.logoBase64.isNotBlank()) {
                                            CompanyDetailsStore.decodeLogoBase64(companyDetails.logoBase64, targetSizePx = 180)
                                        } else {
                                            CompanyDetailsStore.loadLogoBitmap(context, targetSizePx = 180, firm = slipFirm)
                                        }
                                    }
                                    val isSscLetterheadBadge = useLetterheadLogo && slipFirm == BusinessFirm.SHARDA_SALES_CORPORATION
                                    Surface(
                                        shape = RoundedCornerShape(if (isPearlLight) 14.dp else 10.dp),
                                        color = if (isSscLetterheadBadge) Color(0xFFDE4B57) else Color.White,
                                        shadowElevation = if (isPearlLight) 5.dp else 0.dp,
                                        border = if (isPearlLight && !isSscLetterheadBadge) BorderStroke(1.dp, Color(0xFFE5EDF8)) else null,
                                        modifier = if (isSscLetterheadBadge) Modifier.width(86.dp).height(50.dp) else Modifier.size(54.dp)
                                    ) {
                                        if (firmLogoBitmap != null) {
                                            Image(
                                                bitmap = firmLogoBitmap.asImageBitmap(),
                                                contentDescription = "${companyDetails.companyName} Logo",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(if (isSscLetterheadBadge) 5.dp else 3.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                            )
                                        } else {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(headerBrandColor.copy(alpha = 0.14f))
                                            ) {
                                                Text(
                                                    text = slipFirm.shortCode,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = headerBrandColor
                                                )
                                            }
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = companyDetails.companyName,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isPearlLight) Color(0xFF182235) else Color.White
                                        )
                                        Text(
                                            text = when {
                                                isEst -> bi("SALE ESTIMATE / QUOTATION", "सेल एस्टीमेट / कोटेशन")
                                                isPurchase -> bi("PROFORMA INVOICE (PI)", "प्रोफॉर्मा इनवॉइस (PI)")
                                                isDeliveryNote -> bi("DELIVERY NOTE / CHALLAN", "डिलीवरी नोट / चालान")
                                                else -> bi("SALE ORDER / ORDER SLIP", "सेल ऑर्डर / ऑर्डर स्लिप")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isPearlLight) Color(0xFF5A6B82) else Color(0xFFDBEAFE)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        StatusPill(
                                            text = companyDetails.resolvedFirm().shortCode,
                                            containerColor = if (isPearlLight) Color(0xFFEDF2F8) else Color.White,
                                            contentColor = if (isPearlLight) Color(0xFF334155) else headerBrandColor
                                        )
                                        Text(
                                            text = order.orderNumber,
                                            style = MonoCodeSmall,
                                            color = if (isPearlLight) Color(0xFF182235) else Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = BdEntFormatter.formatFullDateTime(order.placedDateTimeMillis()),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isPearlLight) Color(0xFF64748B) else Color(0xFFDBEAFE)
                                    )
                                    Spacer(Modifier.height(5.dp))
                                    if (isEst) {
                                        StatusPill(
                                            text = bi("ESTIMATE", "एस्टीमेट"),
                                            containerColor = if (isPearlLight) semantic.estimateContainer else Color.White,
                                            contentColor = semantic.estimate
                                        )
                                    } else {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (isPurchase) {
                                                StatusPill(
                                                    text = "PI",
                                                    containerColor = if (isPearlLight) semantic.purchaseContainer else Color.White,
                                                    contentColor = semantic.purchase
                                                )
                                            }
                                            if (isDeliveryNote) {
                                                StatusPill(
                                                    text = "DN",
                                                    containerColor = if (isPearlLight) semantic.deliveryNoteContainer else Color.White,
                                                    contentColor = semantic.deliveryNote
                                                )
                                            }
                                            OrderStatusPill(status = status)
                                        }
                                    }
                                }
                            }
                        }

                        if (isPearlLight) {
                            IosGlassCard(
                                shape = RoundedCornerShape(22.dp),
                                strong = true,
                                elevation = 10.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                brandHeaderContent()
                            }
                        } else {
                            brandHeaderContent()
                        }

                        // Bill To / Party Details Section (Own firm address hidden on screen; Party details prominently highlighted)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(if (isPearlLight) 0.dp else 16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                color = if (isPearlLight) Color(0xFFFAFBFD) else Color(0xFFF3F7FD),
                                shape = RoundedCornerShape(if (isPearlLight) 22.dp else 14.dp),
                                shadowElevation = if (isPearlLight) 8.dp else 0.dp,
                                border = BorderStroke(
                                    1.2.dp,
                                    if (isPearlLight) Color.White else headerBrandColor.copy(alpha = 0.22f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("invoice_party_details_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val resolvedPartyGst = order.extractedPartyGst(partyGstFallback)
                                    val hasPartyGst = resolvedPartyGst.isNotEmpty()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = when {
                                                isEst -> bi("ESTIMATE FOR", "एस्टीमेट पार्टी")
                                                isPurchase -> bi("SUPPLIER / VENDOR", "सप्लायर / विक्रेता")
                                                isDeliveryNote -> bi("DELIVER TO", "डिलीवरी पार्टी")
                                                else -> bi("PARTY DETAILS", "पार्टी विवरण")
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = headerBrandColor
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(7.dp),
                                            color = if (hasPartyGst) semantic.success.copy(alpha = 0.14f) else Color(0xFFFFF3E0),
                                            border = BorderStroke(
                                                1.dp,
                                                if (hasPartyGst) semantic.success.copy(alpha = 0.35f) else Color(0xFFF59E0B).copy(alpha = 0.45f)
                                            ),
                                            modifier = Modifier.testTag("invoice_party_gst_badge")
                                        ) {
                                            Text(
                                                text = if (hasPartyGst) {
                                                    "GSTIN: $resolvedPartyGst"
                                                } else {
                                                    bi("No GSTIN", "GST नहीं है")
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (hasPartyGst) semantic.success else Color(0xFFB45309),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    // Prominent Party Name
                                    Text(
                                        text = order.partyName,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = BdInkPrimaryLight,
                                        modifier = Modifier.testTag("invoice_party_name_text")
                                    )

                                    // Pure Party Address (never mixed with Warehouse)
                                    val cleanInvoicePartyAddress = remember(order.partyGstOrAddress) {
                                        val raw = order.partyGstOrAddress.trim()
                                        val matchedWh = OrderLocationGroup.fromLocationText(raw)
                                        if (matchedWh != null) {
                                            OrderLocationGroup.extractAreaDetail(raw, matchedWh).trim()
                                        } else {
                                            raw
                                        }
                                    }
                                    if (cleanInvoicePartyAddress.isNotBlank()) {
                                        Row(
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Home,
                                                contentDescription = bi("Party address", "पार्टी का पता"),
                                                tint = IosPalette.SystemBlue,
                                                modifier = Modifier
                                                    .padding(top = 2.dp)
                                                    .size(17.dp)
                                            )
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = bi("Party Address", "पार्टी का पता"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = BdInkSecondaryLight
                                                )
                                                Text(
                                                    text = cleanInvoicePartyAddress,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    color = BdInkPrimaryLight
                                                )
                                            }
                                        }
                                    }

                                    // Contact, Warehouse, Transport & Prepared By Details
                                    val pureInvoiceWarehouse = order.resolvedLocationGroup()?.localizedLabel(lang)
                                        ?: order.orderLocation.trim()
                                    val hasLogisticsDetails = order.partyMobile.isNotBlank() ||
                                        pureInvoiceWarehouse.isNotBlank() ||
                                        order.transportName.isNotBlank() ||
                                        order.createdByName.isNotBlank()
                                    if (hasLogisticsDetails) {
                                        HorizontalDivider(color = headerBrandColor.copy(alpha = 0.14f))
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (order.partyMobile.isNotBlank()) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Phone,
                                                        contentDescription = bi("Mobile", "मोबाइल"),
                                                        tint = IosPalette.SystemGreen,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = bi("Mobile: ${order.partyMobile}", "मोबाइल: ${order.partyMobile}"),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = BdInkPrimaryLight
                                                    )
                                                }
                                            }
                                            if (pureInvoiceWarehouse.isNotBlank()) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.LocationOn,
                                                        contentDescription = bi("Warehouse", "वेअरहाउस"),
                                                        tint = IosPalette.SystemIndigo,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = bi("Warehouse: $pureInvoiceWarehouse", "वेअरहाउस: $pureInvoiceWarehouse"),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = headerBrandColor
                                                    )
                                                }
                                            }
                                            if (order.transportName.isNotBlank()) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.LocalShipping,
                                                        contentDescription = bi("Transport", "ट्रांसपोर्ट"),
                                                        tint = IosPalette.SystemOrange,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = bi("Transport: ${order.transportName}", "ट्रांसपोर्ट: ${order.transportName}"),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = BdInkPrimaryLight
                                                    )
                                                }
                                            }
                                            if (order.createdByName.isNotBlank()) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Person,
                                                        contentDescription = bi("Prepared by", "तैयारकर्ता"),
                                                        tint = BdInkSecondaryLight,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Text(
                                                        text = bi("Prepared by: ${order.createdByName}", "तैयारकर्ता: ${order.createdByName}"),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = BdInkSecondaryLight
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Items Section Header
                            val itemsHeaderRow: @Composable () -> Unit = {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (isPearlLight) Modifier
                                            else Modifier.background(Color(0xFFEAF1FB), RoundedCornerShape(10.dp))
                                        )
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = bi("ORDER ITEMS", "ऑर्डर आइटम"),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isPearlLight) Color(0xFF334155) else BdDeepNavy
                                        )
                                        Surface(
                                            shape = if (isPearlLight) CircleShape else RoundedCornerShape(6.dp),
                                            color = if (isPearlLight) Color(0xFFEDF2F8) else headerBrandColor.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = "${order.items.size}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isPearlLight) Color(0xFF182235) else headerBrandColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = bi("TOTAL", "कुल राशि"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPearlLight) Color(0xFF334155) else BdDeepNavy
                                    )
                                }
                            }
                            if (isPearlLight) {
                                IosGlassCard(
                                    shape = RoundedCornerShape(16.dp),
                                    strong = true,
                                    elevation = 7.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    itemsHeaderRow()
                                }
                            } else {
                                itemsHeaderRow()
                            }

                            // Items Rows (never render empty list when order has items)
                            val displayedItems = remember(order.items, order.status, itemFilterMode) {
                                val allEntries = order.items.mapIndexed { idx, item ->
                                    Triple(idx, item, order.itemResolvedStatus(item))
                                }
                                val filteredEntries = when (itemFilterMode) {
                                    "PENDING" -> allEntries.filter { it.third == OrderStatus.PENDING }
                                    "DISPATCHED" -> allEntries.filter { it.third == OrderStatus.DISPATCHED }
                                    "DELIVERED" -> allEntries.filter {
                                        !order.isItemCancelled(it.second) &&
                                            (it.third == OrderStatus.DELIVERED || order.itemDeliveredQty(it.second) > 0.0001)
                                    }
                                    "NOT_STOCK" -> allEntries.filter { it.third == OrderStatus.NOT_STOCK }
                                    "CANCELLED" -> allEntries.filter { it.third == OrderStatus.CANCELLED }
                                    else -> allEntries
                                }
                                if (filteredEntries.isEmpty() && allEntries.isNotEmpty()) allEntries else filteredEntries
                            }
                            if (itemFilterMode != "ALL" && displayedItems.size < order.items.size) {
                                Surface(
                                    onClick = { itemFilterMode = "ALL" },
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFFFF3E0),
                                    border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = bi(
                                            "Showing ${displayedItems.size} of ${order.items.size} items (Filtered). Tap here to view all items.",
                                            "${order.items.size} में से ${displayedItems.size} आइटम दिख रहे हैं। सभी आइटम देखने के लिए यहाँ टैप करें।"
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFB45309),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }
                            displayedItems.forEach { (itemIndex, item, itemStatus) ->
                                val itemGstPct = order.effectiveItemGstPercent(item)
                                val itemGstAmt = order.effectiveItemGstAmount(item)
                                val sentQty = order.itemDeliveredQty(item)
                                val pendQty = order.itemPendingQty(item)
                                val isPartial = !isEst && order.isItemPartiallyDelivered(item)
                                val isItemCancelled = order.isItemCancelled(item)
                                val itemAccent = when (itemStatus) {
                                    OrderStatus.PENDING -> semantic.danger
                                    OrderStatus.DISPATCHED -> semantic.warning
                                    OrderStatus.DELIVERED -> semantic.success
                                    OrderStatus.NOT_STOCK -> IosPalette.SystemPurple
                                    OrderStatus.CANCELLED -> Color(0xFF475569)
                                }
                                Surface(
                                    shape = RoundedCornerShape(if (isPearlLight) 22.dp else 14.dp),
                                    color = if (isItemCancelled) Color(0xFFF8FAFC) else if (isPearlLight) Color(0xFFFAFBFD) else Color(0xFFFCFDFE),
                                    shadowElevation = if (isPearlLight) 9.dp else 0.dp,
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (isItemCancelled) Color(0xFFDC2626).copy(alpha = 0.35f) else if (isPearlLight) Color.White else Color(0xFFDCE5F0)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("invoice_item_card_$itemIndex")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(if (isPearlLight) 14.dp else 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(11.dp)
                                    ) {
                                        // 1. Item Title + Serial Badge + Line Total
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = if (isPearlLight) CircleShape else RoundedCornerShape(7.dp),
                                                color = if (isPearlLight) Color(0xFFEDF2F8) else headerBrandColor.copy(alpha = 0.12f),
                                                modifier = Modifier.padding(top = 1.dp)
                                            ) {
                                                Text(
                                                    text = "${itemIndex + 1}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isPearlLight) Color(0xFF475569) else headerBrandColor,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Text(
                                                    text = item.productName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isItemCancelled) Color(0xFF64748B) else BdInkPrimaryLight,
                                                    textDecoration = if (isItemCancelled) androidx.compose.ui.text.style.TextDecoration.LineThrough else null
                                                )
                                                if (item.description.isNotBlank()) {
                                                    Text(
                                                        text = item.description,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = BdInkSecondaryLight
                                                    )
                                                }
                                            }
                                            Text(
                                                text = BdEntFormatter.formatInr(item.lineTotal),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = BdDeepNavy,
                                                textAlign = TextAlign.End
                                            )
                                        }

                                        // 2. Clean Qty / Rate / GST Metadata Strip
                                        Surface(
                                            shape = RoundedCornerShape(if (isPearlLight) 14.dp else 10.dp),
                                            color = if (isPearlLight) Color(0xFFEDF2F8) else Color(0xFFF3F6FB),
                                            border = if (isPearlLight) BorderStroke(1.dp, Color(0xFFD6E0EE)) else null,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1.1f)) {
                                                    Text(
                                                        text = bi("QTY", "मात्रा"),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = BdInkSecondaryLight
                                                    )
                                                    Text(
                                                        text = "${BdEntFormatter.formatQty(item.quantity)} ${item.unit}",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = BdInkPrimaryLight,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (isPartial) {
                                                        Text(
                                                            text = "${BdEntFormatter.formatQty(pendQty)} pend",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color(0xFFB45309),
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                                Column(
                                                    modifier = Modifier.weight(0.95f),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Text(
                                                        text = bi("RATE", "दर"),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = BdInkSecondaryLight
                                                    )
                                                    Text(
                                                        text = BdEntFormatter.formatInr(item.unitPrice, showDecimals = false),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = BdInkPrimaryLight,
                                                        maxLines = 1
                                                    )
                                                }
                                                Column(
                                                    modifier = Modifier.weight(0.95f),
                                                    horizontalAlignment = Alignment.End
                                                ) {
                                                    Text(
                                                        text = "GST",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = BdInkSecondaryLight
                                                    )
                                                    Text(
                                                        text = if (itemGstPct > 0.0) {
                                                            "${BdEntFormatter.formatQty(itemGstPct)}%"
                                                        } else {
                                                            "0%"
                                                        },
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (itemGstPct > 0.0) headerBrandColor else BdInkSecondaryLight,
                                                        maxLines = 1
                                                    )
                                                    if (itemGstAmt > 0.0) {
                                                        Text(
                                                            text = "+${BdEntFormatter.formatInr(itemGstAmt, showDecimals = false)}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color(0xFF1E4E5F)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        // 3. Full-Width Status / Discount / Return Pills (No cramped wrapping)
                                        // For Sale Estimates, show per-item Warehouse allocation tags + live Order Status right below each item!
                                        val estItemTracking = if (isEst) estimateStatusSummary?.trackingForItem(itemIndex) else null
                                        if (isEst && estItemTracking != null) {
                                            EstimateItemWarehouseTagsRow(
                                                tracking = estItemTracking,
                                                unit = item.unit,
                                                compact = false,
                                                onOpenLinkedOrder = onOpenRelatedOrder
                                            )
                                        }
                                        val statusBadgeText = if (isEst) {
                                            ""
                                        } else {
                                            when {
                                                isItemCancelled -> bi("CANCELLED", "कैंसल")
                                                isPartial -> bi(
                                                    "Sent: ${BdEntFormatter.formatQty(sentQty)} ${item.unit} • Remaining: ${BdEntFormatter.formatQty(pendQty)} ${item.unit}",
                                                    "गया: ${BdEntFormatter.formatQty(sentQty)} ${item.unit} • बाकी: ${BdEntFormatter.formatQty(pendQty)} ${item.unit}"
                                                )
                                                itemStatus == OrderStatus.PENDING && pendQty > 0.0 -> bi(
                                                    "Remaining Pending: ${BdEntFormatter.formatQty(pendQty)} ${item.unit}",
                                                    "बाकी पेंडिंग: ${BdEntFormatter.formatQty(pendQty)} ${item.unit}"
                                                )
                                                itemStatus == OrderStatus.DISPATCHED -> bi(
                                                    "Dispatched: ${BdEntFormatter.formatQty(item.quantity)} ${item.unit}",
                                                    "डिस्पैच: ${BdEntFormatter.formatQty(item.quantity)} ${item.unit}"
                                                )
                                                itemStatus == OrderStatus.DELIVERED && sentQty > 0.0 -> bi(
                                                    "Delivered: ${BdEntFormatter.formatQty(sentQty)} ${item.unit}",
                                                    "डिलीवर: ${BdEntFormatter.formatQty(sentQty)} ${item.unit}"
                                                )
                                                itemStatus == OrderStatus.NOT_STOCK -> bi(
                                                    "Not in Stock: ${BdEntFormatter.formatQty(item.quantity)} ${item.unit}",
                                                    "स्टॉक नहीं: ${BdEntFormatter.formatQty(item.quantity)} ${item.unit}"
                                                )
                                                else -> ""
                                            }
                                        }
                                        if (statusBadgeText.isNotBlank() || (!isEst && order.isItemReturned(item)) || item.hasDiscount()) {
                                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                                if (statusBadgeText.isNotBlank()) {
                                                    val badgeBg = when {
                                                        isItemCancelled -> Color(0xFFFEE2E2)
                                                        isPartial -> Color(0xFFFFF3E0)
                                                        itemStatus == OrderStatus.DISPATCHED -> semantic.warning.copy(alpha = 0.14f)
                                                        else -> itemAccent.copy(alpha = 0.10f)
                                                    }
                                                    val badgeTextColor = when {
                                                        isItemCancelled -> Color(0xFFDC2626)
                                                        isPartial || itemStatus == OrderStatus.DISPATCHED -> Color(0xFFB45309)
                                                        else -> itemAccent
                                                    }
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = badgeBg,
                                                        border = BorderStroke(1.dp, itemAccent.copy(alpha = 0.38f))
                                                    ) {
                                                        Text(
                                                            text = statusBadgeText,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = badgeTextColor,
                                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }
                                                if (order.isItemReturned(item)) {
                                                    val retQty = order.itemReturnedQty(item)
                                                    val reasonSuffix = if (item.returnReason.isNotBlank()) " (${item.returnReason})" else ""
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = Color(0xFFFFE4E6),
                                                        border = BorderStroke(1.dp, Color(0xFFBE123C).copy(alpha = 0.50f))
                                                    ) {
                                                        Text(
                                                            text = bi(
                                                                "RETURNED: ${BdEntFormatter.formatQty(retQty)} ${item.unit}$reasonSuffix",
                                                                "रिटर्न: ${BdEntFormatter.formatQty(retQty)} ${item.unit}$reasonSuffix"
                                                            ),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(0xFFBE123C),
                                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }
                                                if (item.hasDiscount()) {
                                                    val discPct = item.resolvedDiscountPercent()
                                                    val discAmt = item.resolvedDiscountAmount()
                                                    val discLabel = if (discPct > 0.0) {
                                                        bi(
                                                            "Discount ${BdEntFormatter.formatQty(discPct)}% (-${BdEntFormatter.formatInr(discAmt)})",
                                                            "छूट ${BdEntFormatter.formatQty(discPct)}% (-${BdEntFormatter.formatInr(discAmt)})"
                                                        )
                                                    } else {
                                                        bi(
                                                            "Discount -${BdEntFormatter.formatInr(discAmt)}",
                                                            "छूट -${BdEntFormatter.formatInr(discAmt)}"
                                                        )
                                                    }
                                                    Text(
                                                        text = discLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = semantic.success,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                        }

                                        // 4. Item-Wise Status Selector + Deliver/Less Qty + Cancel/Restore Item + Delete (Main Admin only)
                                        val canDeleteThisItem = !isFinalLocked && !(isEst && order.isEstimateFullyConverted()) && effectiveCanDelete
                                        val canCancelThisItem = !isEst && !isPurchase && !isFinalLocked && !isCancelledOrder && !isItemCancelled && !order.isItemDelivered(item)
                                        val canRestoreThisItem = !isEst && !isPurchase && !isFinalLocked && !order.isDeliveredOrderRecord() && isItemCancelled
                                        val canEditItemQty = !isEst && !isFinalLocked && !isCancelledOrder && !isItemCancelled && (isMainAdmin || canDeliverOrder || canEditDetails)
                                        if ((!isEst && !isItemCancelled && !isCancelledOrder) || canCancelThisItem || canRestoreThisItem || canDeleteThisItem) {
                                            HorizontalDivider(color = Color(0xFFE9EFF6))
                                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                if (!isEst && !isItemCancelled && !isCancelledOrder) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(if (isPearlLight) 7.dp else 5.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        val itemChoices = buildList {
                                                            add(Triple(OrderStatus.PENDING, bi("Pending", "पेंडिंग"), semantic.danger))
                                                            add(Triple(OrderStatus.DISPATCHED, bi("Dispatch", "डिस्पैच"), semantic.warning))
                                                            if (canMarkDelivered) {
                                                                add(Triple(OrderStatus.DELIVERED, bi("Delivered", "डिलीवर"), semantic.success))
                                                            }
                                                            add(Triple(OrderStatus.NOT_STOCK, bi("Not Stock", "स्टॉक नहीं"), IosPalette.SystemPurple))
                                                        }
                                                        itemChoices.forEach { (choiceStatus, choiceLabel, _) ->
                                                            val selected = itemStatus == choiceStatus
                                                            val canClickChoice = canManageItemStatuses &&
                                                                !isBusy &&
                                                                !selected
                                                            BlinkingStatusPillButton(
                                                                status = choiceStatus,
                                                                label = choiceLabel,
                                                                selected = selected,
                                                                enabled = canClickChoice || selected,
                                                                shape = RoundedCornerShape(if (isPearlLight) 12.dp else 9.dp),
                                                                onClick = if (canClickChoice) {
                                                                    { onUpdateItemStatus(itemIndex, choiceStatus) }
                                                                } else {
                                                                    null
                                                                },
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .height(if (isPearlLight) 38.dp else 36.dp)
                                                                    .testTag("invoice_item_status_${itemIndex}_${choiceStatus.name.lowercase()}")
                                                            )
                                                        }
                                                    }
                                                }
                                                if (canEditItemQty || canCancelThisItem || canRestoreThisItem || canDeleteThisItem) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = if (canEditItemQty || canCancelThisItem || canRestoreThisItem) Arrangement.spacedBy(8.dp) else Arrangement.End,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        if (canEditItemQty) {
                                                            Surface(
                                                                onClick = { itemIndexToEditQty = itemIndex },
                                                                enabled = !isBusy,
                                                                shape = RoundedCornerShape(if (isPearlLight) 14.dp else 9.dp),
                                                                color = if (isPearlLight) Color(0xFFFAFBFD) else Color(0xFFFFF5EA),
                                                                shadowElevation = if (isPearlLight) 5.dp else 0.dp,
                                                                border = BorderStroke(
                                                                    1.dp,
                                                                    if (isPearlLight) Color.White else Color(0xFFE66A12).copy(alpha = 0.50f)
                                                                ),
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .height(if (isPearlLight) 42.dp else 36.dp)
                                                                    .testTag("invoice_edit_qty_item_$itemIndex")
                                                            ) {
                                                                Row(
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.Center,
                                                                    modifier = Modifier.padding(horizontal = 8.dp)
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Filled.Edit,
                                                                        contentDescription = bi("Deliver or less qty", "डिलीवर / कम मात्रा"),
                                                                        tint = Color(0xFFEA660C),
                                                                        modifier = Modifier.size(15.dp)
                                                                    )
                                                                    Spacer(Modifier.width(5.dp))
                                                                    Text(
                                                                        text = bi("Deliver / Less Qty", "डिलीवर / कम मात्रा"),
                                                                        style = MaterialTheme.typography.labelMedium,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = Color(0xFFEA660C),
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        if (canCancelThisItem) {
                                                            Surface(
                                                                onClick = { itemIndexToCancel = itemIndex },
                                                                enabled = !isBusy,
                                                                shape = RoundedCornerShape(if (isPearlLight) 14.dp else 9.dp),
                                                                color = Color(0xFF475569).copy(alpha = 0.10f),
                                                                shadowElevation = if (isPearlLight) 3.dp else 0.dp,
                                                                border = BorderStroke(1.dp, Color(0xFF475569).copy(alpha = 0.40f)),
                                                                modifier = Modifier
                                                                    .then(if (!canEditItemQty) Modifier.weight(1f) else Modifier)
                                                                    .height(if (isPearlLight) 42.dp else 36.dp)
                                                                    .testTag("invoice_cancel_item_$itemIndex")
                                                            ) {
                                                                Row(
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.Center,
                                                                    modifier = Modifier.padding(horizontal = 10.dp)
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Filled.Cancel,
                                                                        contentDescription = bi("Cancel item", "आइटम कैंसल करें"),
                                                                        tint = Color(0xFF475569),
                                                                        modifier = Modifier.size(15.dp)
                                                                    )
                                                                    Spacer(Modifier.width(4.dp))
                                                                    Text(
                                                                        text = bi("Cancel Item", "कैंसल"),
                                                                        style = MaterialTheme.typography.labelMedium,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = Color(0xFF475569),
                                                                        maxLines = 1
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        if (canRestoreThisItem) {
                                                            Surface(
                                                                onClick = { itemIndexToRestore = itemIndex },
                                                                enabled = !isBusy,
                                                                shape = RoundedCornerShape(if (isPearlLight) 14.dp else 9.dp),
                                                                color = Color(0xFF059669).copy(alpha = 0.12f),
                                                                shadowElevation = if (isPearlLight) 3.dp else 0.dp,
                                                                border = BorderStroke(1.dp, Color(0xFF059669).copy(alpha = 0.45f)),
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .height(if (isPearlLight) 42.dp else 36.dp)
                                                                    .testTag("invoice_restore_item_$itemIndex")
                                                            ) {
                                                                Row(
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.Center,
                                                                    modifier = Modifier.padding(horizontal = 10.dp)
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Filled.Restore,
                                                                        contentDescription = bi("Restore Item", "आइटम वापस जोड़ें"),
                                                                        tint = Color(0xFF059669),
                                                                        modifier = Modifier.size(15.dp)
                                                                    )
                                                                    Spacer(Modifier.width(5.dp))
                                                                    Text(
                                                                        text = bi("Restore to Order", "वापस ऑर्डर में जोड़ें"),
                                                                        style = MaterialTheme.typography.labelMedium,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = Color(0xFF059669),
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        if (canDeleteThisItem) {
                                                            Surface(
                                                                onClick = { itemIndexToDelete = itemIndex },
                                                                enabled = !isBusy,
                                                                shape = RoundedCornerShape(if (isPearlLight) 14.dp else 9.dp),
                                                                color = if (isPearlLight) Color(0xFFFAFBFD) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                                                shadowElevation = if (isPearlLight) 5.dp else 0.dp,
                                                                border = BorderStroke(
                                                                    1.dp,
                                                                    if (isPearlLight) Color.White else MaterialTheme.colorScheme.error.copy(alpha = 0.40f)
                                                                ),
                                                                modifier = Modifier
                                                                    .height(if (isPearlLight) 42.dp else 36.dp)
                                                                    .testTag("invoice_delete_item_$itemIndex")
                                                            ) {
                                                                Box(
                                                                    contentAlignment = Alignment.Center,
                                                                    modifier = Modifier.padding(horizontal = 14.dp)
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Filled.DeleteOutline,
                                                                        contentDescription = bi("Delete item", "आइटम हटाएं"),
                                                                        tint = Color(0xFFEF4444),
                                                                        modifier = Modifier.size(19.dp)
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
                            }

                            // GST Totals Breakdown (Warm Saffron/Peach GST Summary Box)
                            val gstSlabBreakdown = remember(order) { order.gstSlabBreakdown() }
                            val hasItemDiscounts = remember(order) { order.hasItemWiseDiscount() }
                            val taxableVal = order.taxableAmount()
                            val effectiveGstRate = when {
                                gstSlabBreakdown.size == 1 -> gstSlabBreakdown.first().first
                                order.taxPercent > 0.0 -> order.taxPercent
                                taxableVal > 0.0 && order.taxAmount > 0.0 -> (kotlin.math.round((order.taxAmount / taxableVal) * 10000.0) / 100.0)
                                else -> 0.0
                            }
                            val halfGstPctLabel = BdEntFormatter.formatQty(effectiveGstRate / 2.0)
                            val cgstAmt = order.taxAmount / 2.0
                            val sgstAmt = order.taxAmount - cgstAmt

                            Surface(
                                shape = RoundedCornerShape(if (isPearlLight) 22.dp else 16.dp),
                                color = if (isPearlLight) Color(0xFFFAFBFD) else Color(0xFFFFF3E6),
                                shadowElevation = if (isPearlLight) 9.dp else 0.dp,
                                border = BorderStroke(
                                    if (isPearlLight) 1.2.dp else 1.5.dp,
                                    if (isPearlLight) Color.White else Color(0xFFF6C296)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("invoice_gst_summary_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (hasItemDiscounts) {
                                        InvoiceTotalLine(bi("Gross Amount", "कुल राशि (छूट से पहले)"), BdEntFormatter.formatInr(order.grossSubtotal()))
                                        InvoiceTotalLine(
                                            label = bi("Item Discounts", "आइटम छूट"),
                                            value = "-${BdEntFormatter.formatInr(order.totalItemDiscountAmount())}",
                                            valueColor = semantic.success
                                        )
                                    }
                                    InvoiceTotalLine(
                                        bi("Items Subtotal", "आइटम उप-योग (Items Subtotal)"),
                                        BdEntFormatter.formatInr(order.subtotal)
                                    )
                                    if (order.discountAmount > 0.0) {
                                        InvoiceTotalLine(
                                            if (hasItemDiscounts) bi("Extra Discount", "अतिरिक्त छूट") else bi("Discount", "छूट"),
                                            "-${BdEntFormatter.formatInr(order.discountAmount)}",
                                            valueColor = semantic.success
                                        )
                                    }
                                    InvoiceTotalLine(
                                        bi("Taxable Value", "कर योग्य मूल्य (Taxable Value)"),
                                        BdEntFormatter.formatInr(taxableVal)
                                    )
                                    if (gstSlabBreakdown.isEmpty()) {
                                        InvoiceTotalLine(
                                            label = "CGST ($halfGstPctLabel%)",
                                            value = "+${BdEntFormatter.formatInr(cgstAmt)}",
                                            valueColor = Color(0xFF1E4E5F)
                                        )
                                        InvoiceTotalLine(
                                            label = "SGST ($halfGstPctLabel%)",
                                            value = "+${BdEntFormatter.formatInr(sgstAmt)}",
                                            valueColor = Color(0xFF1E4E5F)
                                        )
                                    } else {
                                        gstSlabBreakdown.forEach { (slabRate, slabTaxAmt) ->
                                            val slabHalfLabel = BdEntFormatter.formatQty(slabRate / 2.0)
                                            val slabCgst = slabTaxAmt / 2.0
                                            val slabSgst = slabTaxAmt - slabCgst
                                            InvoiceTotalLine(
                                                label = "CGST ($slabHalfLabel%)",
                                                value = "+${BdEntFormatter.formatInr(slabCgst)}",
                                                valueColor = Color(0xFF1E4E5F)
                                            )
                                            InvoiceTotalLine(
                                                label = "SGST ($slabHalfLabel%)",
                                                value = "+${BdEntFormatter.formatInr(slabSgst)}",
                                                valueColor = Color(0xFF1E4E5F)
                                            )
                                        }
                                    }
                                    val freightExtra = order.freightExtraAmount()
                                    if (freightExtra > 0.004) {
                                        InvoiceTotalLine(
                                            label = bi("Freight / Extra", "भाड़ा / अतिरिक्त शुल्क"),
                                            value = "+${BdEntFormatter.formatInr(freightExtra)}",
                                            valueColor = Color(0xFF1E4E5F)
                                        )
                                    }
                                    HorizontalDivider(color = Color(0xFFD6CFC7), thickness = 1.dp)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val totalTitle = when {
                                            isEst -> bi("Net GST Estimate Total", "नेट GST एस्टीमेट कुल")
                                            order.isPurchaseOrder() -> bi("Net GST PI Total", "नेट GST PI कुल")
                                            isDeliveryNote -> bi("Net GST Delivery Total", "नेट GST डिलीवरी कुल")
                                            else -> bi("Net GST Order Total", "नेट GST ऑर्डर कुल")
                                        }
                                        Text(
                                            text = totalTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color(0xFF1C1917),
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = BdEntFormatter.formatInr(order.grandTotal),
                                            style = MonoCurrencyLarge,
                                            color = Color(0xFFE66A12)
                                        )
                                    }
                                    if (!isEst && order.advancePaid > 0.0) {
                                        InvoiceTotalLine(bi("Advance Paid", "एडवांस भुगतान"), BdEntFormatter.formatInr(order.advancePaid), valueColor = semantic.success)
                                        InvoiceTotalLine(
                                            label = bi("Balance Due", "शेष राशि"),
                                            value = BdEntFormatter.formatInr(order.balanceAfterAdvance()),
                                            valueColor = if (order.balanceAfterAdvance() > 0.01) semantic.danger else semantic.success,
                                            bold = true
                                        )
                                    }
                                }
                            }

                            val cleanNotes = order.cleanDisplayNotes()
                            if (cleanNotes.isNotBlank()) {
                                Surface(
                                    color = Color(0xFFF8FAFC),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = bi("Notes: $cleanNotes", "नोट्स: $cleanNotes"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BdInkSecondaryLight,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            if (isEst || isPurchase) {
                                Spacer(Modifier.height(6.dp))
                                Surface(
                                    color = Color(0xFFF8FAFC),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("invoice_bank_signatory_section")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Text(
                                                    text = bi("BANK DETAILS", "बैंक विवरण"),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = headerBrandColor
                                                )
                                                if (companyDetails.bankAccountName.isNotBlank()) {
                                                    Text(
                                                        text = companyDetails.bankAccountName,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = BdInkPrimaryLight
                                                    )
                                                }
                                                if (companyDetails.bankName.isNotBlank()) {
                                                    Text(
                                                        text = companyDetails.bankName,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = BdInkPrimaryLight
                                                    )
                                                }
                                                if (companyDetails.bankAccountNumber.isNotBlank()) {
                                                    Text(
                                                        text = "A/C: ${companyDetails.bankAccountNumber}",
                                                        style = MonoCodeSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = BdInkPrimaryLight
                                                    )
                                                }
                                                if (companyDetails.bankIfsc.isNotBlank()) {
                                                    Text(
                                                        text = "IFSC: ${companyDetails.bankIfsc}",
                                                        style = MonoCodeSmall,
                                                        color = BdInkSecondaryLight
                                                    )
                                                }
                                                if (companyDetails.bankBranch.isNotBlank()) {
                                                    Text(
                                                        text = "${bi("Branch", "शाखा")}: ${companyDetails.bankBranch}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = BdInkSecondaryLight
                                                    )
                                                }
                                            }
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = Color.White,
                                                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                                    modifier = Modifier
                                                        .size(92.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .clickable { showPaymentQrDialog = true }
                                                        .testTag("invoice_payment_qr_image")
                                                ) {
                                                    Image(
                                                        painter = painterResource(id = R.drawable.bd_payment_qr),
                                                        contentDescription = bi("Payment QR code — tap to enlarge", "पेमेंट QR कोड — बड़ा देखने के लिए टैप करें"),
                                                        contentScale = ContentScale.Fit,
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .padding(4.dp)
                                                    )
                                                }
                                                Text(
                                                    text = bi("Tap QR to Pay", "पेमेंट के लिए QR"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = headerBrandColor,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }

                                        HorizontalDivider(color = Color(0xFFE2E8F0))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.End,
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.width(190.dp)
                                            ) {
                                                Text(
                                                    text = "For ${companyDetails.companyName}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = BdInkPrimaryLight,
                                                    textAlign = TextAlign.End
                                                )
                                                Spacer(Modifier.height(26.dp))
                                                HorizontalDivider(color = Color(0xFF94A3B8))
                                                Text(
                                                    text = bi("Authorised Signatory", "अधिकृत हस्ताक्षरकर्ता"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = BdInkSecondaryLight,
                                                    textAlign = TextAlign.End
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (isDeliveryNote) {
                                Spacer(Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        HorizontalDivider(color = Color(0xFF94A3B8))
                                        Text(
                                            text = bi("Receiver's Signature", "प्राप्तकर्ता के हस्ताक्षर"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BdInkSecondaryLight
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.End,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        HorizontalDivider(color = Color(0xFF94A3B8))
                                        Text(
                                            text = bi("Authorized Signatory", "अधिकृत हस्ताक्षरकर्ता"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BdInkSecondaryLight,
                                            textAlign = TextAlign.End
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Single-Row Quick Actions Below Order: Share PDF | Order Chat | Assign Delivery Boy
            item(key = "invoice_bottom_actions_single_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invoice_bottom_actions_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Share PDF
                    Surface(
                        onClick = {
                            ExportImportUtils.generateAndShareInvoicePdf(context, order, companyDetails)
                                .onFailure { onSnackbarMessage("Unable to share PDF") }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = IosPalette.SystemBlue.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, IosPalette.SystemBlue.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .testTag("share_invoice_pdf_button")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = stringResource(R.string.action_share_pdf),
                                tint = IosPalette.SystemBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = bi("Share PDF", "शेयर PDF"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = IosPalette.SystemBlue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Print Out (uses exact multi-page letterhead PDF for Sale Estimate & PI)
                    if (isEst || isPurchase) {
                        val printAccent = Color(0xFFB84A24)
                        Surface(
                            onClick = {
                                ExportImportUtils.printInvoiceHtml(context, order, companyDetails)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = printAccent.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, printAccent.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(60.dp)
                                .testTag("print_invoice_pdf_button")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Print,
                                    contentDescription = bi("Print", "प्रिंट"),
                                    tint = printAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = bi("Print", "प्रिंट"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = printAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Order Chat
                    val hasUnseenChat = orderChatUnseenCount > 0
                    val chatAccent = if (hasUnseenChat) IosPalette.SystemOrangeDark else IosPalette.SystemGreenDark
                    val chatBg = if (hasUnseenChat) {
                        IosPalette.SystemOrange.copy(alpha = 0.15f)
                    } else {
                        IosPalette.SystemGreen.copy(alpha = 0.14f)
                    }
                    val chatBadgeCount = if (hasUnseenChat) orderChatUnseenCount else orderChatCount
                    Surface(
                        onClick = onOpenOrderChat,
                        shape = RoundedCornerShape(14.dp),
                        color = chatBg,
                        border = BorderStroke(1.dp, chatAccent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .testTag("invoice_order_chat_button")
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Forum,
                                    contentDescription = bi("Order Chat", "ऑर्डर चैट"),
                                    tint = chatAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = bi("Order Chat", "ऑर्डर चैट"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = chatAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (chatBadgeCount > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (hasUnseenChat) IosPalette.SystemPink else IosPalette.SystemGreen,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 4.dp, end = 6.dp)
                                        .size(18.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (chatBadgeCount > 9) "9+" else "$chatBadgeCount",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Assign Delivery Boy (shown in same row when permitted)
                    if (canAssignDelivery) {
                        val hasBoy = order.hasAssignedDeliveryBoy()
                        val boyAccent = if (hasBoy) Color(0xFF15803D) else Color(0xFF0369A1)
                        val boyLabel = if (hasBoy) {
                            order.deliveryBoyName.ifBlank { order.deliveryBoyId }
                        } else {
                            bi("Delivery Boy", "डिलीवरी बॉय")
                        }
                        Surface(
                            onClick = { if (!isBusy) showAssignDeliveryDialog = true },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            color = boyAccent.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, boyAccent.copy(alpha = 0.38f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(60.dp)
                                .testTag("invoice_assign_delivery_btn")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (hasBoy) Icons.Filled.LocalShipping else Icons.Filled.PersonAdd,
                                    contentDescription = bi("Assign Delivery Boy", "डिलीवरी बॉय असाइन करें"),
                                    tint = boyAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = boyLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = boyAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Per-Item Delivery Summary, Filter & Split Whole Order (Orders only — hidden for Estimates)
            if (!isEst && order.items.isNotEmpty()) {
                item(key = "invoice_item_delivery_summary_bottom") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (pendingItemCount > 0) {
                            semantic.dangerContainer.copy(alpha = 0.5f)
                        } else {
                            semantic.successContainer.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (pendingItemCount > 0) semantic.danger.copy(alpha = 0.35f) else semantic.success.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("invoice_item_delivery_summary")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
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
                                        imageVector = when {
                                            isCancelledOrder -> Icons.Filled.Close
                                            pendingItemCount > 0 -> Icons.Filled.PendingActions
                                            else -> Icons.Filled.CheckCircle
                                        },
                                        contentDescription = null,
                                        tint = when {
                                            isCancelledOrder -> Color(0xFF475569)
                                            pendingItemCount > 0 -> semantic.danger
                                            dispatchedItemCount > 0 -> semantic.warning
                                            else -> semantic.success
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    val partialItemCount = order.items.count { order.isItemPartiallyDelivered(it) }
                                    Text(
                                        text = when {
                                            activeItemCount == 0 && cancelledItemCount > 0 -> bi(
                                                "All $cancelledItemCount items cancelled",
                                                "सभी $cancelledItemCount आइटम कैंसल"
                                            )
                                            pendingItemCount == 0 && dispatchedItemCount == 0 -> buildString {
                                                append(
                                                    bi(
                                                        "All $activeItemCount items delivered",
                                                        "सभी $activeItemCount आइटम डिलीवर हो चुके हैं"
                                                    )
                                                )
                                                if (cancelledItemCount > 0) {
                                                    append(bi(" • $cancelledItemCount Cancelled", " • $cancelledItemCount कैंसल"))
                                                }
                                            }
                                            pendingItemCount == 0 && dispatchedItemCount > 0 -> buildString {
                                                append(
                                                    bi(
                                                        "$dispatchedItemCount Dispatched • $deliveredItemCount/$activeItemCount Delivered",
                                                        "$dispatchedItemCount डिस्पैच • $deliveredItemCount/$activeItemCount डिलीवर"
                                                    )
                                                )
                                                if (cancelledItemCount > 0) {
                                                    append(bi(" • $cancelledItemCount Cancelled", " • $cancelledItemCount कैंसल"))
                                                }
                                            }
                                            else -> buildString {
                                                if (strictPendingItemCount > 0) {
                                                    append(bi("$strictPendingItemCount Pending", "$strictPendingItemCount पेंडिंग"))
                                                    if (partialItemCount > 0) {
                                                        append(bi(" ($partialItemCount Less)", " ($partialItemCount कम)"))
                                                    }
                                                }
                                                if (dispatchedItemCount > 0) {
                                                    if (isNotEmpty()) append(" • ")
                                                    append(bi("$dispatchedItemCount Dispatch", "$dispatchedItemCount डिस्पैच"))
                                                }
                                                if (notStockItemCount > 0) {
                                                    if (isNotEmpty()) append(" • ")
                                                    append(bi("$notStockItemCount Not Stock", "$notStockItemCount स्टॉक नहीं"))
                                                }
                                                if (cancelledItemCount > 0) {
                                                    if (isNotEmpty()) append(" • ")
                                                    append(bi("$cancelledItemCount Cancelled", "$cancelledItemCount कैंसल"))
                                                }
                                                if (isNotEmpty()) append(" • ")
                                                append(bi("$deliveredItemCount/$activeItemCount Delivered", "$deliveredItemCount/$activeItemCount डिलीवर"))
                                            }
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            isCancelledOrder -> Color(0xFF475569)
                                            pendingItemCount > 0 -> semantic.danger
                                            dispatchedItemCount > 0 -> semantic.warning
                                            else -> semantic.success
                                        }
                                    )
                                }
                                if (status != OrderStatus.DELIVERED && !isCancelledOrder && activeItemCount > 0 && canToggleItemDelivery) {
                                    TextButton(
                                        enabled = !isBusy,
                                        onClick = { showDirectDeliverConfirm = true },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("invoice_deliver_all_items_btn")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.action_deliver_all_items),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = semantic.success
                                        )
                                    }
                                }
                            }
                            val deliveredFilterCount = order.items.count { item ->
                                !order.isItemCancelled(item) && (
                                    order.isItemDelivered(item) || order.itemDeliveredQty(item) > 0.0001
                                )
                            }
                            if (pendingItemCount > 0 || dispatchedItemCount > 0 || deliveredFilterCount > 0 || notStockItemCount > 0 || cancelledItemCount > 0) {
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    item {
                                        Surface(
                                            onClick = { itemFilterMode = "ALL" },
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (itemFilterMode == "ALL") BdDeepNavy else Color.White,
                                            border = BorderStroke(1.dp, if (itemFilterMode == "ALL") BdDeepNavy else Color(0xFFCBD5E1)),
                                            modifier = Modifier.testTag("invoice_filter_all_items")
                                        ) {
                                            Text(
                                                text = bi("All (${order.items.size})", "सभी (${order.items.size})"),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (itemFilterMode == "ALL") Color.White else BdInkPrimaryLight,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                    if (strictPendingItemCount > 0) {
                                        item {
                                            Surface(
                                                onClick = { itemFilterMode = "PENDING" },
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (itemFilterMode == "PENDING") semantic.danger else Color.White,
                                                border = BorderStroke(1.dp, semantic.danger),
                                                modifier = Modifier.testTag("invoice_filter_pending_items")
                                            ) {
                                                Text(
                                                    text = bi("Pending ($strictPendingItemCount)", "पेंडिंग ($strictPendingItemCount)"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (itemFilterMode == "PENDING") Color.White else semantic.danger,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (dispatchedItemCount > 0) {
                                        item {
                                            Surface(
                                                onClick = { itemFilterMode = "DISPATCHED" },
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (itemFilterMode == "DISPATCHED") semantic.warning else Color.White,
                                                border = BorderStroke(1.dp, semantic.warning),
                                                modifier = Modifier.testTag("invoice_filter_dispatched_items")
                                            ) {
                                                Text(
                                                    text = bi("Dispatch ($dispatchedItemCount)", "डिस्पैच ($dispatchedItemCount)"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (itemFilterMode == "DISPATCHED") Color.White else semantic.warning,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (deliveredFilterCount > 0) {
                                        item {
                                            Surface(
                                                onClick = { itemFilterMode = "DELIVERED" },
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (itemFilterMode == "DELIVERED") semantic.success else Color.White,
                                                border = BorderStroke(1.dp, semantic.success),
                                                modifier = Modifier.testTag("invoice_filter_delivered_items")
                                            ) {
                                                Text(
                                                    text = bi("Delivered ($deliveredFilterCount)", "डिलीवर ($deliveredFilterCount)"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (itemFilterMode == "DELIVERED") Color.White else semantic.success,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (notStockItemCount > 0) {
                                        item {
                                            Surface(
                                                onClick = { itemFilterMode = "NOT_STOCK" },
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (itemFilterMode == "NOT_STOCK") IosPalette.SystemPurple else Color.White,
                                                border = BorderStroke(1.dp, IosPalette.SystemPurple),
                                                modifier = Modifier.testTag("invoice_filter_not_stock_items")
                                            ) {
                                                Text(
                                                    text = bi("Not Stock ($notStockItemCount)", "स्टॉक नहीं ($notStockItemCount)"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (itemFilterMode == "NOT_STOCK") Color.White else IosPalette.SystemPurple,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (cancelledItemCount > 0) {
                                        item {
                                            val cancelChipAccent = Color(0xFF475569)
                                            Surface(
                                                onClick = { itemFilterMode = "CANCELLED" },
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (itemFilterMode == "CANCELLED") cancelChipAccent else Color.White,
                                                border = BorderStroke(1.dp, cancelChipAccent),
                                                modifier = Modifier.testTag("invoice_filter_cancelled_items")
                                            ) {
                                                Text(
                                                    text = bi("Cancelled ($cancelledItemCount)", "कैंसल ($cancelledItemCount)"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (itemFilterMode == "CANCELLED") Color.White else cancelChipAccent,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (!isEst && (isAdmin || isMainAdmin) && order.items.isNotEmpty()) {
                                SplitEntryMergeActionSection(
                                    order = order,
                                    splitFamilySummary = effectiveStatusSummary,
                                    isBusy = isBusy,
                                    onMergeSplitEntries = onMergeSplitEntries,
                                    onShowNotice = onSnackbarMessage
                                )
                            }
                            if (splitPlan != null && canManageItemStatuses) {
                                Button(
                                    enabled = !isBusy,
                                    onClick = onDispatchAvailableAndDuplicate,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFE66A12),
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("invoice_dispatch_and_duplicate_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocalShipping,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = bi(
                                            "Dispatch Available (${splitPlan.availableDispatchItems.size}) & Duplicate Pending (${splitPlan.duplicatePendingItems.size})",
                                            "उपलब्ध डिस्पैच (${splitPlan.availableDispatchItems.size}) + बाकी डुप्लीकेट ऑर्डर (${splitPlan.duplicatePendingItems.size})"
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2
                                    )
                                }
                            }
                            if (canManageItemStatuses) {
                                Text(
                                    text = bi(
                                        "Set each item to Pending / Dispatch / Delivered / Not Stock or less qty. Tap Dispatch to auto-create a duplicate order for Pending, Less & Not Stock items.",
                                        "हर आइटम पर पेंडिंग / डिस्पैच / डिलीवर / स्टॉक नहीं या कम मात्रा सेट करें। डिस्पैच दबाते ही पेंडिंग, कम व स्टॉक नहीं आइटम का डुप्लीकेट ऑर्डर अपने आप बन जाएगा।"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BdInkSecondaryLight
                                )
                            }
                        }
                    }
                }
            }

            // Delivery Proof & Return Summary Below Order
            if (!isEst && (order.hasAssignedDeliveryBoy() || order.isFinalDeliveryDone() || order.hasReturnedItems() || isFinalLocked)) {
                item(key = "invoice_delivery_proof_summary") {
                    OrderDeliveryProofAndReturnBox(
                        order = order,
                        isFinalLocked = isFinalLocked && !isAdmin,
                        canEditDeliveryEntry = canEditDeliveryEntry,
                        onEditDeliveryEntry = if (canEditDeliveryEntry) {
                            { showEditDeliveryEntryDialog = true }
                        } else {
                            null
                        }
                    )
                }
            }

            // Return Sale Order back to Sale Estimate or PI (ONLY when converted from Estimate or PI)
            if (canReturnToEst || canReturnToPi) {
                item(key = "invoice_return_to_est_pi_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (canReturnToEst) {
                            OutlinedButton(
                                enabled = !isBusy,
                                onClick = { pendingReturnTarget = OrderDocumentType.ESTIMATE },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, semantic.estimate.copy(alpha = 0.65f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.estimate),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("return_order_to_estimate_button")
                            ) {
                                Icon(Icons.Filled.RequestQuote, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = bi("Return to Estimate", "वापस एस्टीमेट"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                        if (canReturnToPi) {
                            OutlinedButton(
                                enabled = !isBusy,
                                onClick = { pendingReturnTarget = OrderDocumentType.PURCHASE_ORDER },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, semantic.purchase.copy(alpha = 0.65f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.purchase),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("return_order_to_pi_button")
                            ) {
                                Icon(Icons.Filled.ShoppingBag, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = bi("Return to PI", "वापस PI"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Attached Photos Gallery (only shown if order already has photos attached)
            if (displayedPhotos.isNotEmpty()) {
                item {
                    val isSyncingPhoto = isProcessingPhoto || (pendingPhotosBase64 != null && isBusy)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("invoice_attached_photo_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PhotoCamera,
                                        contentDescription = null,
                                        tint = headerBrandColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (displayedPhotos.isNotEmpty()) {
                                            bi(
                                                "Attached Photos (${displayedPhotos.size}/${OrderPhotoHelper.MAX_ORDER_PHOTOS})",
                                                "अटैच फोटो (${displayedPhotos.size}/${OrderPhotoHelper.MAX_ORDER_PHOTOS})"
                                            )
                                        } else {
                                            stringResource(R.string.photo_attachment_title)
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (displayedPhotos.isNotEmpty() && !isSyncingPhoto && order.hasPhoto()) {
                                    StatusPill(
                                        text = bi("SAVED", "सेव है"),
                                        containerColor = semantic.successContainer,
                                        contentColor = semantic.success
                                    )
                                }
                            }

                            if (isSyncingPhoto) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(vertical = 6.dp)
                                ) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                    Text(bi("Saving photos to cloud...", "फोटो क्लाउड में सेव हो रही हैं..."), style = MaterialTheme.typography.bodySmall)
                                }
                            }

                            if (displayedPhotos.isNotEmpty()) {
                                Text(
                                    text = bi(
                                        "Tap any image to view full size. You can attach up to ${OrderPhotoHelper.MAX_ORDER_PHOTOS} photos.",
                                        "बड़ा देखने के लिए किसी भी फोटो पर टैप करें। आप अधिकतम ${OrderPhotoHelper.MAX_ORDER_PHOTOS} फोटो जोड़ सकते हैं।"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    itemsIndexed(attachedBitmaps) { idx, bmp ->
                                        Box(
                                            modifier = Modifier
                                                .size(136.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                                .clickable { previewPhotoIndex = idx }
                                                .testTag("invoice_attached_photo_image_$idx")
                                        ) {
                                            if (bmp != null) {
                                                Image(
                                                    bitmap = bmp.asImageBitmap(),
                                                    contentDescription = "Attached photo ${idx + 1} for ${order.orderNumber}",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Color.Black.copy(alpha = 0.65f),
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(6.dp)
                                            ) {
                                                Text(
                                                    text = "${idx + 1}/${attachedBitmaps.size}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (canEditPhoto && remainingPhotoSlots > 0) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilledTonalButton(
                                            enabled = !isBusy && !isProcessingPhoto,
                                            onClick = { showCameraXCapture = true },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("invoice_update_photo_button")
                                        ) {
                                            Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text(bi("+ Camera", "+ कैमरा"))
                                        }
                                        OutlinedButton(
                                            enabled = !isBusy && !isProcessingPhoto,
                                            onClick = {
                                                galleryPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("invoice_add_more_images_button")
                                        ) {
                                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text(bi("More Images", "और फोटो जोड़ें"))
                                        }
                                    }
                                } else if (canEditPhoto && remainingPhotoSlots == 0) {
                                    Text(
                                        text = bi(
                                            "Maximum ${OrderPhotoHelper.MAX_ORDER_PHOTOS} photos attached. Added photos are locked and cannot be deleted.",
                                            "अधिकतम ${OrderPhotoHelper.MAX_ORDER_PHOTOS} फोटो जुड़ चुकी हैं। एक बार डाली गई फोटो सुरक्षित हैं और डिलीट नहीं होंगी।"
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else if (canEditPhoto) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalButton(
                                        enabled = !isBusy && !isProcessingPhoto,
                                        onClick = { showCameraXCapture = true },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("invoice_attach_camera_button")
                                    ) {
                                        Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.action_attach_photo))
                                    }
                                    OutlinedButton(
                                        enabled = !isBusy && !isProcessingPhoto,
                                        onClick = {
                                            galleryPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("invoice_attach_gallery_button")
                                    ) {
                                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(bi("Add Images", "फोटो जोड़ें"))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Estimate Status & Split History (Always below Sale Estimate, just like Order Status)
            if (isEst && estimateStatusSummary != null) {
                item(key = "invoice_estimate_status_bottom") {
                    EstimateStatusSummaryBox(
                        summary = estimateStatusSummary,
                        onOpenLinkedOrder = onOpenRelatedOrder
                    )
                }
            }

            // Brand-New Full Order Status & Split History Ledger (Always at the VERY BOTTOM with PDF Download)
            if (!isEst && effectiveStatusSummary != null) {
                item(key = "invoice_order_status_ledger_bottom") {
                    OrderStatusLedgerCard(
                        order = order,
                        summary = effectiveStatusSummary,
                        canOpenSplitOrders = true,
                        canEditCurrentDeliveryEntry = canEditDeliveryEntry,
                        onEditCurrentDeliveryEntry = if (canEditDeliveryEntry) {
                            { showEditDeliveryEntryDialog = true }
                        } else {
                            null
                        },
                        isDownloadingPdf = isDownloadingStatusPdf,
                        downloadedPdf = lastDownloadedStatusPdf,
                        onDownloadPdf = {
                            if (!isDownloadingStatusPdf) {
                                isDownloadingStatusPdf = true
                                coroutineScope.launch {
                                    val res = withContext(Dispatchers.IO) {
                                        ExportImportUtils.downloadOrderStatusPdf(
                                            context = context,
                                            order = order,
                                            summary = effectiveStatusSummary,
                                            company = companyDetails
                                        )
                                    }
                                    isDownloadingStatusPdf = false
                                    res.onSuccess { saved ->
                                        lastDownloadedStatusPdf = saved
                                        onSnackbarMessage(
                                            biText(
                                                lang,
                                                "Order Status PDF saved: ${saved.fileName}",
                                                "ऑर्डर स्टेटस PDF सेव हुई: ${saved.fileName}"
                                            )
                                        )
                                    }.onFailure { err ->
                                        onSnackbarMessage(
                                            err.localizedMessage ?: biText(
                                                lang,
                                                "Failed to download Order Status PDF",
                                                "ऑर्डर स्टेटस PDF डाउनलोड नहीं हुई"
                                            )
                                        )
                                    }
                                }
                            }
                        },
                        onOpenDownloadedPdf = { saved ->
                            ExportImportUtils.openPdfUri(context, saved.uri).onFailure { err ->
                                onSnackbarMessage(
                                    err.localizedMessage ?: biText(
                                        lang,
                                        "No PDF viewer found on device.",
                                        "डिवाइस पर PDF व्यूअर नहीं मिला।"
                                    )
                                )
                            }
                        },
                        onOpenRelatedOrder = onOpenRelatedOrder
                    )
                }
            }

            // Party All Orders — Compact Shortform History at the VERY BOTTOM of the Order screen
            if (partyAllOrders.isNotEmpty()) {
                item(key = "invoice_party_all_orders_short_bottom") {
                    PartyAllOrdersShortCard(
                        currentOrderId = order.id,
                        partyName = order.partyName,
                        partyOrders = partyAllOrders,
                        onOpenOrder = onOpenRelatedOrder
                    )
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun InvoiceTotalLine(
    label: String,
    value: String,
    valueColor: Color = BdInkPrimaryLight,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (bold) BdInkPrimaryLight else BdInkSecondaryLight
        )
        Text(
            text = value,
            style = MonoCurrencyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = valueColor
        )
    }
}

@Composable
internal fun OrderItemQtyEditDialog(
    itemName: String,
    unit: String,
    initialOrderedQty: Double,
    initialDeliveredQty: Double,
    isBusy: Boolean = false,
    canAutoSplit: Boolean = false,
    defaultAutoSplit: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (newOrderedQty: Double, newDeliveredQty: Double) -> Unit,
    onSaveAndAutoSplit: ((newOrderedQty: Double, newDeliveredQty: Double) -> Unit)? = null,
    onOpenWholeOrderSplit: ((enteredDispatchQty: Double) -> Unit)? = null
) {
    val semantic = LocalBdEntColors.current
    val unitLabel = unit.ifBlank { "Pcs" }
    var editOrderedQtyExpanded by remember(itemName, initialOrderedQty) { mutableStateOf(false) }
    var autoSplitOnSave by remember(itemName, defaultAutoSplit) { mutableStateOf(defaultAutoSplit) }
    var orderedQtyText by remember(itemName, initialOrderedQty) {
        mutableStateOf(BdEntFormatter.formatQty(initialOrderedQty))
    }
    var deliveredQtyText by remember(itemName, initialDeliveredQty) {
        mutableStateOf(BdEntFormatter.formatQty(initialDeliveredQty.coerceIn(0.0, initialOrderedQty)))
    }
    var pendingQtyText by remember(itemName, initialOrderedQty, initialDeliveredQty) {
        mutableStateOf(BdEntFormatter.formatQty(maxOf(0.0, initialOrderedQty - initialDeliveredQty.coerceIn(0.0, initialOrderedQty))))
    }

    val orderedVal = orderedQtyText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val rawDeliveredVal = deliveredQtyText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val clampedDeliveredVal = rawDeliveredVal.coerceIn(0.0, orderedVal)
    val pendingVal = maxOf(0.0, orderedVal - clampedDeliveredVal)
    val canSubmit = !isBusy && orderedVal > 0.0 && rawDeliveredVal <= orderedVal + 0.0001
    val showAutoSplitOption = canAutoSplit && onSaveAndAutoSplit != null && clampedDeliveredVal > 0.0001 && pendingVal > 0.0001

    fun syncFromDelivered(newOrdered: Double, newDelivered: Double) {
        val safeDeliv = newDelivered.coerceIn(0.0, newOrdered)
        deliveredQtyText = BdEntFormatter.formatQty(safeDeliv)
        pendingQtyText = BdEntFormatter.formatQty(maxOf(0.0, newOrdered - safeDeliv))
    }

    fun syncFromPending(newOrdered: Double, newPending: Double) {
        val safePend = newPending.coerceIn(0.0, newOrdered)
        pendingQtyText = BdEntFormatter.formatQty(safePend)
        deliveredQtyText = BdEntFormatter.formatQty(maxOf(0.0, newOrdered - safePend))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = bi("Item-Wise Delivery & Qty", "आइटम-वाइज़ डिलीवरी और मात्रा"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$itemName ($unitLabel)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Locked Ordered Qty Summary Bar (prevents accidentally shrinking Order Qty instead of leaving Remaining Pending)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bi("Total Ordered Qty", "कुल ऑर्डर मात्रा"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${BdEntFormatter.formatQty(orderedVal)} $unitLabel",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Surface(
                            onClick = { editOrderedQtyExpanded = !editOrderedQtyExpanded },
                            shape = RoundedCornerShape(8.dp),
                            color = if (editOrderedQtyExpanded) Color(0xFFE66A12) else Color(0xFFFFF3E0),
                            border = BorderStroke(1.dp, Color(0xFFE66A12).copy(alpha = 0.55f)),
                            modifier = Modifier.testTag("toggle_edit_ordered_qty_btn")
                        ) {
                            Text(
                                text = if (editOrderedQtyExpanded) {
                                    bi("Done", "बंद करें")
                                } else {
                                    bi("Edit Order Qty", "ऑर्डर बदलें")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (editOrderedQtyExpanded) Color.White else Color(0xFFE66A12),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Optional Ordered Qty Editor (only when explicitly toggled; auto-clamps Delivered Qty so Save is never blocked)
                if (editOrderedQtyExpanded) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = orderedQtyText,
                            onValueChange = { raw ->
                                val filtered = raw.filter { it.isDigit() || it == '.' }
                                if (filtered.count { it == '.' } <= 1) {
                                    orderedQtyText = filtered.take(8)
                                    val nextOrd = filtered.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                    val curDeliv = (deliveredQtyText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                                    val safeDeliv = curDeliv.coerceIn(0.0, nextOrd)
                                    if (curDeliv > nextOrd + 0.0001) {
                                        deliveredQtyText = BdEntFormatter.formatQty(safeDeliv)
                                    }
                                    pendingQtyText = BdEntFormatter.formatQty(maxOf(0.0, nextOrd - safeDeliv))
                                }
                            },
                            label = { Text(bi("Ordered Qty ($unitLabel)", "ऑर्डर मात्रा ($unitLabel)")) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("edit_item_ordered_qty_input")
                        )
                        OutlinedButton(
                            onClick = {
                                val next = maxOf(1.0, orderedVal - 1.0)
                                orderedQtyText = BdEntFormatter.formatQty(next)
                                syncFromDelivered(next, minOf(rawDeliveredVal, next))
                            },
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(44.dp)
                        ) { Text("-", fontWeight = FontWeight.Bold) }
                        OutlinedButton(
                            onClick = {
                                val next = orderedVal + 1.0
                                orderedQtyText = BdEntFormatter.formatQty(next)
                                syncFromDelivered(next, clampedDeliveredVal)
                            },
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(44.dp)
                        ) { Text("+", fontWeight = FontWeight.Bold) }
                    }
                }

                // Primary Input 1: Delivered / Sent Qty (reducing this keeps Remaining Qty as Pending!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = deliveredQtyText,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() || it == '.' }
                            if (filtered.count { it == '.' } <= 1) {
                                deliveredQtyText = filtered.take(8)
                                val parsed = filtered.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                pendingQtyText = BdEntFormatter.formatQty(maxOf(0.0, orderedVal - parsed.coerceIn(0.0, orderedVal)))
                            }
                        },
                        label = { Text(bi("Available / Sent ($unitLabel)", "उपलब्ध / गया ($unitLabel)")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = rawDeliveredVal > orderedVal + 0.0001,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_item_delivered_qty_input")
                    )
                    OutlinedButton(
                        onClick = { syncFromDelivered(orderedVal, maxOf(0.0, clampedDeliveredVal - 1.0)) },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(44.dp)
                    ) { Text("-", fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = { syncFromDelivered(orderedVal, minOf(orderedVal, clampedDeliveredVal + 1.0)) },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(44.dp)
                    ) { Text("+", fontWeight = FontWeight.Bold) }
                }

                // Primary Input 2: Remaining Pending / Less Qty (directly synchronized with Sent Qty!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = pendingQtyText,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() || it == '.' }
                            if (filtered.count { it == '.' } <= 1) {
                                pendingQtyText = filtered.take(8)
                                val parsedPend = (filtered.toDoubleOrNull() ?: 0.0).coerceIn(0.0, orderedVal)
                                deliveredQtyText = BdEntFormatter.formatQty(maxOf(0.0, orderedVal - parsedPend))
                            }
                        },
                        label = { Text(bi("Less / Pending ($unitLabel)", "कम / बाकी पेंडिंग ($unitLabel)")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_item_pending_qty_input")
                    )
                    OutlinedButton(
                        onClick = { syncFromPending(orderedVal, maxOf(0.0, pendingVal - 1.0)) },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(44.dp)
                    ) { Text("-", fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = { syncFromPending(orderedVal, minOf(orderedVal, pendingVal + 1.0)) },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(44.dp)
                    ) { Text("+", fontWeight = FontWeight.Bold) }
                }

                // Quick shortcuts: All Pending / 1 Pending / Full Deliver
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = { syncFromDelivered(orderedVal, 0.0) },
                        shape = RoundedCornerShape(8.dp),
                        color = semantic.danger.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, semantic.danger.copy(alpha = 0.35f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = bi("All Pending", "पूरा पेंडिंग"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = semantic.danger,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                    if (orderedVal >= 2.0) {
                        Surface(
                            onClick = { syncFromPending(orderedVal, 1.0) },
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFFFF3E0),
                            border = BorderStroke(1.dp, Color(0xFFE66A12).copy(alpha = 0.45f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = bi("1 $unitLabel Pend", "1 $unitLabel पेंडिंग"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFB45309),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = { syncFromDelivered(orderedVal, orderedVal) },
                        shape = RoundedCornerShape(8.dp),
                        color = semantic.success.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, semantic.success.copy(alpha = 0.40f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = bi("Full Deliver", "पूरा डिलीवर"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = semantic.success,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                }

                // Live Ordered / Sent / Remaining Pending Summary Preview
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFF3E6),
                    border = BorderStroke(1.dp, Color(0xFFF6C296)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Text(bi("Ordered", "ऑर्डर"), style = MaterialTheme.typography.labelSmall, color = BdInkSecondaryLight)
                            Text(
                                "${BdEntFormatter.formatQty(orderedVal)} $unitLabel",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = BdInkPrimaryLight
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Text(bi("Available", "उपलब्ध"), style = MaterialTheme.typography.labelSmall, color = semantic.success)
                            Text(
                                "${BdEntFormatter.formatQty(clampedDeliveredVal)} $unitLabel",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = semantic.success
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Text(
                                bi("Less / Pend", "बाकी पेंडिंग"),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (pendingVal > 0.0) Color(0xFFB45309) else semantic.success
                            )
                            Text(
                                "${BdEntFormatter.formatQty(pendingVal)} $unitLabel",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (pendingVal > 0.0) Color(0xFFB45309) else semantic.success
                            )
                        }
                    }
                }

                // Automatic Duplicate Order + Dispatch Available option when qty is less / partial
                if (showAutoSplitOption) {
                    Surface(
                        onClick = { autoSplitOnSave = !autoSplitOnSave },
                        shape = RoundedCornerShape(10.dp),
                        color = if (autoSplitOnSave) Color(0xFFE66A12).copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            1.dp,
                            if (autoSplitOnSave) Color(0xFFE66A12) else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("toggle_auto_split_duplicate_order")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Checkbox(
                                checked = autoSplitOnSave,
                                onCheckedChange = { autoSplitOnSave = it }
                            )
                            Text(
                                text = bi(
                                    "Dispatch available (${BdEntFormatter.formatQty(clampedDeliveredVal)} $unitLabel) & auto-create duplicate order for remaining ${BdEntFormatter.formatQty(pendingVal)} $unitLabel",
                                    "उपलब्ध (${BdEntFormatter.formatQty(clampedDeliveredVal)} $unitLabel) डिस्पैच करें व बाकी ${BdEntFormatter.formatQty(pendingVal)} $unitLabel का डुप्लीकेट ऑर्डर बनाएं"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = BdInkPrimaryLight,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (onOpenWholeOrderSplit != null) {
                    Surface(
                        onClick = { onOpenWholeOrderSplit(clampedDeliveredVal) },
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFE66A12).copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Color(0xFFE66A12).copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_whole_order_split_from_item_btn")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocalShipping,
                                contentDescription = null,
                                tint = Color(0xFFE66A12),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = bi(
                                    "Split All Order Items Together (Dispatch available items together + Pending separate)",
                                    "पूरे ऑर्डर के सभी आइटम एक साथ स्प्लिट करें (डिस्पैच एक साथ + पेंडिंग अलग)"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFB45309),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (rawDeliveredVal > orderedVal + 0.0001) {
                    Text(
                        text = bi(
                            "Available qty cannot be more than Ordered qty.",
                            "उपलब्ध मात्रा ऑर्डर मात्रा से अधिक नहीं हो सकती।"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canSubmit,
                onClick = {
                    if (showAutoSplitOption && autoSplitOnSave && onSaveAndAutoSplit != null) {
                        onSaveAndAutoSplit(orderedVal, clampedDeliveredVal)
                    } else {
                        onSave(orderedVal, clampedDeliveredVal)
                    }
                },
                modifier = Modifier.testTag("confirm_edit_item_qty_button")
            ) {
                Text(
                    if (showAutoSplitOption && autoSplitOnSave) {
                        bi("Dispatch & Duplicate", "डिस्पैच + डुप्लीकेट")
                    } else {
                        bi("Save Delivery", "डिलीवरी सेव करें")
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(bi("Cancel", "रद्द करें"))
            }
        }
    )
}

@Composable
private fun OrderStatusLedgerCard(
    order: Order,
    summary: OrderSplitFamilySummary,
    canOpenSplitOrders: Boolean = true,
    canEditCurrentDeliveryEntry: Boolean = false,
    onEditCurrentDeliveryEntry: (() -> Unit)? = null,
    isDownloadingPdf: Boolean,
    downloadedPdf: ExportImportUtils.DownloadedPdfResult?,
    onDownloadPdf: () -> Unit,
    onOpenDownloadedPdf: (ExportImportUtils.DownloadedPdfResult) -> Unit,
    onOpenRelatedOrder: (Order) -> Unit
) {
    val semantic = LocalBdEntColors.current
    val relatedOrdersById = remember(summary.mainOrder, summary.splitOrders) {
        buildMap {
            summary.mainOrder?.let { put(it.id, it) }
            summary.splitOrders.forEach { put(it.id, it) }
        }
    }

    val resolvedStatus = order.effectiveOrderStatus()
    val hasActiveDeliveredFamily = !summary.hasRemaining &&
        summary.statusEntries.any { !it.isTrashed && !it.isCancelled && it.status == OrderStatus.DELIVERED } &&
        summary.statusEntries.none { !it.isTrashed && !it.isCancelled && (it.status == OrderStatus.DISPATCHED || it.status == OrderStatus.PENDING || it.status == OrderStatus.NOT_STOCK) }
    val isDelivered = resolvedStatus == OrderStatus.DELIVERED || order.isFinalDeliveryDone() || hasActiveDeliveredFamily
    val isCancelled = resolvedStatus == OrderStatus.CANCELLED
    val isSettledDispatchFamily = !summary.hasRemaining && summary.hasDispatches && !isDelivered && !isCancelled
    val headerAccent = when {
        isDelivered -> semantic.success
        isCancelled -> Color(0xFF475569)
        resolvedStatus == OrderStatus.DISPATCHED || isSettledDispatchFamily -> semantic.warning
        resolvedStatus == OrderStatus.NOT_STOCK -> IosPalette.SystemPurple
        else -> semantic.danger
    }
    val cardContainerColor = when {
        isDelivered -> semantic.successContainer.copy(alpha = 0.22f)
        isCancelled -> Color(0xFFF1F5F9)
        resolvedStatus == OrderStatus.DISPATCHED || isSettledDispatchFamily -> semantic.warningContainer.copy(alpha = 0.24f)
        resolvedStatus == OrderStatus.NOT_STOCK -> IosPalette.SystemPurple.copy(alpha = 0.08f)
        else -> semantic.dangerContainer.copy(alpha = 0.22f)
    }
    val dispatchedAccent = if (isDelivered) semantic.success else semantic.warning
    val remainingAccent = when {
        summary.hasRemaining -> semantic.danger
        isDelivered -> semantic.success
        else -> headerAccent
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardContainerColor,
        border = BorderStroke(1.2.dp, headerAccent.copy(alpha = 0.45f)),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("order_status_ledger_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header Row: Order Status + Split Count + PDF Download button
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
                        shape = RoundedCornerShape(12.dp),
                        color = headerAccent.copy(alpha = 0.12f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.ReceiptLong,
                                contentDescription = bi("Order Status", "ऑर्डर स्टेटस"),
                                tint = headerAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = bi("Order Status", "ऑर्डर स्टेटस"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = bi(
                                "Full Record • ${summary.rootOrderNumber} • Splits: ${summary.splitCount}",
                                "पूरा रिकॉर्ड • ${summary.rootOrderNumber} • स्प्लिट: ${summary.splitCount}"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                Button(
                    enabled = !isDownloadingPdf,
                    onClick = onDownloadPdf,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = headerAccent,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("order_status_download_pdf_btn")
                ) {
                    if (isDownloadingPdf) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = bi("Download Order Status PDF", "ऑर्डर स्टेटस PDF डाउनलोड करें"),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (isDownloadingPdf) bi("Saving...", "सेव...") else bi("PDF", "PDF"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Inline confirmation strip after Order Status PDF is downloaded
            if (downloadedPdf != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.successContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, semantic.success.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = semantic.success,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = downloadedPdf.fileName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = { onOpenDownloadedPdf(downloadedPdf) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("order_status_open_pdf_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.OpenInNew,
                                contentDescription = null,
                                tint = semantic.success,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = bi("Open PDF", "PDF खोलें"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.success
                            )
                        }
                    }
                }
            }

            // 3-Column KPI Strip: Full Order | Dispatched (Gaya) | Remaining (Baki)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OrderStatusKpiBox(
                    label = bi("Full Order", "पूरा ऑर्डर"),
                    value = summary.totalOrderedQtyLabel.ifBlank { "0" },
                    accent = headerAccent,
                    modifier = Modifier.weight(1f)
                )
                OrderStatusKpiBox(
                    label = bi("Gaya / Sent", "गया / डिस्पैच"),
                    value = summary.totalDispatchedQtyLabel.ifBlank { "0" },
                    accent = dispatchedAccent,
                    modifier = Modifier.weight(1f)
                )
                OrderStatusKpiBox(
                    label = bi("Baki / Left", "बाकी / पेंडिंग"),
                    value = if (summary.hasRemaining) {
                        summary.remainingQtyLabel
                    } else if (summary.hasCancelled && !summary.hasDispatches) {
                        bi("0 (Cancelled)", "0 (कैंसल)")
                    } else {
                        bi("0 (Done)", "0 (पूरा)")
                    },
                    accent = remainingAccent,
                    modifier = Modifier.weight(1f)
                )
            }

            // Separate Cancelled Items Strip inside Order Status (never mixed into Pending)
            if (summary.hasCancelled) {
                val cancelInk = Color(0xFF475569)
                val cancelPreviewText = remember(summary.cancelledItemsPreview) {
                    summary.cancelledItemsPreview.joinToString(", ")
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFE2E8F0).copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, Color(0xFF94A3B8).copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_status_cancelled_summary_box")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = bi("Cancelled Items", "कैंसल आइटम"),
                                    tint = Color(0xFFDC2626),
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = bi(
                                        "Cancelled Items (${summary.cancelledItemCount})",
                                        "कैंसल आइटम (${summary.cancelledItemCount})"
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF1E293B)
                                )
                            }
                            Text(
                                text = summary.cancelledQtyLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFDC2626)
                            )
                        }
                        if (cancelPreviewText.isNotBlank()) {
                            Text(
                                text = cancelPreviewText,
                                style = MaterialTheme.typography.labelSmall,
                                color = cancelInk
                            )
                        }
                    }
                }
            }

            // Item-Wise Full Order Summary (ALL products, zero truncation)
            if (summary.productSummaries.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = bi(
                                "Item-Wise Full Order Record (${summary.productSummaries.size})",
                                "आइटम के अनुसार पूरा ऑर्डर रिकॉर्ड (${summary.productSummaries.size})"
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        summary.productSummaries.forEachIndexed { idx, prod ->
                            OrderStatusProductSummaryRow(
                                index = idx + 1,
                                product = prod,
                                dispatchedAccent = dispatchedAccent,
                                remainingAccent = Color(0xFFC2410C)
                            )
                            if (idx < summary.productSummaries.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )
                            }
                        }
                    }
                }
            }

            // Complete Chronological Split & Dispatch History (Date & Time Wise — ALL entries, ZERO truncation)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bi(
                            "Split & Dispatch Entries (${summary.statusEntries.size})",
                            "स्प्लिट व डिस्पैच एंट्री (${summary.statusEntries.size})"
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = bi("Date & Time Wise", "तारीख व समय अनुसार"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                summary.statusEntries.forEach { entry ->
                    val targetOrder = if (entry.orderId != order.id) {
                        relatedOrdersById[entry.orderId]?.takeIf { canOpenSplitOrders || !it.isSplitChildOrder() }
                    } else {
                        null
                    }
                    OrderStatusSplitEntryCard(
                        entry = entry,
                        isCurrentOrder = entry.orderId == order.id,
                        onOpenOrder = targetOrder?.let { target -> { onOpenRelatedOrder(target) } }
                    )
                }
            }

            // Separate Split Delivery Entries inside Order Status (Admin Direct Deliveries + Delivery Boy Proofs + Return Records)
            val familyDeliveryOrders = remember(order, summary.mainOrder, summary.splitOrders) {
                buildList {
                    summary.mainOrder?.let { add(it) }
                    addAll(summary.splitOrders)
                    if (isEmpty()) add(order)
                }.distinctBy { it.id }
                    .filter {
                        !it.isCancelled() && (
                            it.isDeliveredOrderRecord() ||
                                it.hasDeliveredPortion() ||
                                it.deliveryProof() != null ||
                                it.hasReturnedItems() ||
                                it.isFinalDeliveryDone()
                            )
                    }
            }
            if (familyDeliveryOrders.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_status_delivery_entries_section"),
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
                                imageVector = Icons.Filled.LocalShipping,
                                contentDescription = bi("Split Deliveries", "स्प्लिट डिलीवरी"),
                                tint = semantic.success,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (summary.hasSplits || familyDeliveryOrders.size > 1) {
                                    bi(
                                        "Split Deliveries (${familyDeliveryOrders.size})",
                                        "अलग-अलग स्प्लिट डिलीवरी (${familyDeliveryOrders.size})"
                                    )
                                } else {
                                    bi(
                                        "Delivery Entry (${familyDeliveryOrders.size})",
                                        "डिलीवरी एंट्री (${familyDeliveryOrders.size})"
                                    )
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    familyDeliveryOrders.forEach { delOrd ->
                        val proof = delOrd.deliveryProof()
                        val retItems = delOrd.returnedItemsWithIndex()
                        val hasExtra = proof?.hasExtraReturnItems() == true
                        val partNo = delOrd.splitPartNumber()
                        val splitRoleTag = when {
                            partNo != null -> bi("Split #$partNo", "स्प्लिट #$partNo")
                            summary.hasSplits || familyDeliveryOrders.size > 1 -> bi("Main Order", "मेन ऑर्डर")
                            else -> ""
                        }
                        val boyLabel = delOrd.deliveryBoyName.ifBlank {
                            delOrd.deliveryBoyId.ifBlank { bi("Direct Delivered", "सीधे डिलीवर") }
                        }
                        val delivItemsPreview = remember(delOrd.items, delOrd.status) {
                            delOrd.deliveredPortionItemsPreview()
                        }
                        val delivQtyLabel = remember(delOrd.items, delOrd.status) {
                            delOrd.deliveredPortionQtyLabel()
                        }
                        val canOpenThisSplitDelivery = delOrd.id != order.id &&
                            (canOpenSplitOrders || !delOrd.isSplitChildOrder())
                        Surface(
                            onClick = { if (canOpenThisSplitDelivery) onOpenRelatedOrder(delOrd) },
                            enabled = canOpenThisSplitDelivery,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (retItems.isNotEmpty() || hasExtra) {
                                    semantic.danger.copy(alpha = 0.48f)
                                } else {
                                    semantic.success.copy(alpha = 0.48f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("order_status_delivery_entry_${delOrd.id}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                        if (splitRoleTag.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = if (partNo != null) Color(0xFFEDE9FE) else Color(0xFFDBEAFE)
                                            ) {
                                                Text(
                                                    text = splitRoleTag,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (partNo != null) Color(0xFF5B21B6) else Color(0xFF1D4ED8),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${delOrd.orderNumber} • $boyLabel",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                    }
                                    if (proof != null) {
                                        Surface(
                                            shape = RoundedCornerShape(7.dp),
                                            color = semantic.successContainer
                                        ) {
                                            Text(
                                                text = bi(proof.proofType.labelEn, proof.proofType.labelHi),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = semantic.success,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    } else if (delOrd.isDeliveredOrderRecord()) {
                                        Surface(
                                            shape = RoundedCornerShape(7.dp),
                                            color = semantic.successContainer
                                        ) {
                                            Text(
                                                text = bi("DELIVERED", "डिलीवर"),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = semantic.success,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                if (delivItemsPreview.isNotEmpty() || delivQtyLabel.isNotBlank()) {
                                    Text(
                                        text = buildString {
                                            if (delivQtyLabel.isNotBlank()) {
                                                append(delivQtyLabel)
                                                if (delivItemsPreview.isNotEmpty()) append(" • ")
                                            }
                                            append(delivItemsPreview.joinToString(", "))
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = semantic.success
                                    )
                                }
                                if (proof == null && delOrd.isDeliveredOrderRecord()) {
                                    Text(
                                        text = BdEntFormatter.formatFullDateTime(delOrd.deliveredPortionTimestampMillis()),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (proof != null) {
                                    if (proof.location.isNotBlank()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.LocationOn,
                                                contentDescription = null,
                                                tint = semantic.success,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = proof.location,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                    if (proof.completedAtMillis > 0L) {
                                        Text(
                                            text = BdEntFormatter.formatFullDateTime(proof.completedAtMillis),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (proof.hasOutsideTransportDetails()) {
                                        Surface(
                                            shape = RoundedCornerShape(9.dp),
                                            color = Color(0xFFEFF6FF),
                                            border = BorderStroke(0.8.dp, Color(0xFF1D4ED8).copy(alpha = 0.35f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                when (proof.resolvedOutsideMode()) {
                                                    OutsideTransportMode.BILTY -> {
                                                        Text(
                                                            text = bi("Bilty No: ${proof.biltyNumber}", "बिल्टी नंबर: ${proof.biltyNumber}"),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(0xFF1E3A8A)
                                                        )
                                                        if (proof.biltyLocation.isNotBlank()) {
                                                            Text(
                                                                text = bi("Bilty Location: ${proof.biltyLocation}", "बिल्टी लोकेशन: ${proof.biltyLocation}"),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = Color(0xFF1E40AF)
                                                            )
                                                        }
                                                    }
                                                    OutsideTransportMode.BUS -> {
                                                        Text(
                                                            text = bi("Bus No: ${proof.busNumber}", "बस नंबर: ${proof.busNumber}"),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(0xFF1E3A8A)
                                                        )
                                                        if (proof.busDriverPhone.isNotBlank()) {
                                                            Text(
                                                                text = bi("Driver No: ${proof.busDriverPhone}", "ड्राइवर नंबर: ${proof.busDriverPhone}"),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = Color(0xFF1E40AF)
                                                            )
                                                        }
                                                        if (proof.busLocation.isNotBlank()) {
                                                            Text(
                                                                text = bi("Bus Location: ${proof.busLocation}", "बस लोकेशन: ${proof.busLocation}"),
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
                                    if (proof.note.isNotBlank()) {
                                        Text(
                                            text = bi("Note: ${proof.note}", "नोट: ${proof.note}"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (proof.editedByName.isNotBlank()) {
                                        Text(
                                            text = bi("Edited by Admin: ${proof.editedByName}", "एडमिन द्वारा एडिट: ${proof.editedByName}"),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF1D4ED8)
                                        )
                                    }
                                }

                                if (retItems.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = semantic.dangerContainer.copy(alpha = 0.5f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = bi("Returned Items (${retItems.size})", "वापस आए आइटम (${retItems.size})"),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = semantic.danger
                                            )
                                            retItems.forEach { (_, item) ->
                                                val rQty = delOrd.itemReturnedQty(item)
                                                Text(
                                                    text = "• ${item.productName}: ${BdEntFormatter.formatQty(rQty)}/${BdEntFormatter.formatQty(item.quantity)} ${item.unit}" +
                                                        if (item.returnReason.isNotBlank()) "\n   ${item.returnReason}" else "",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }

                                if (hasExtra && proof != null) {
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = semantic.dangerContainer.copy(alpha = 0.42f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = bi("Extra Return Item", "अलग से वापस आया माल"),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = semantic.danger
                                            )
                                            Text(
                                                text = proof.extraReturnItems,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }

                                if (delOrd.id == order.id && canEditCurrentDeliveryEntry && onEditCurrentDeliveryEntry != null) {
                                    OutlinedButton(
                                        onClick = onEditCurrentDeliveryEntry,
                                        shape = RoundedCornerShape(9.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 38.dp)
                                            .testTag("order_status_admin_edit_delivery_${delOrd.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = bi("Edit Delivery Entry (Admin)", "डिलीवरी एंट्री एडिट करें (एडमिन)"),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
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
}

@Composable
private fun OrderStatusKpiBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun OrderStatusProductSummaryRow(
    index: Int,
    product: OrderStatusProductSummary,
    dispatchedAccent: Color,
    remainingAccent: Color
) {
    val unit = product.unit.ifBlank { "Pcs" }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "$index. ${product.productName}",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = bi(
                    "Full: ${BdEntFormatter.formatQty(product.fullOrderQty)} $unit",
                    "पूरा: ${BdEntFormatter.formatQty(product.fullOrderQty)} $unit"
                ),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1D4ED8)
            )
            Text(
                text = "•",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = bi(
                    "Gaya: ${BdEntFormatter.formatQty(product.sentQty)} $unit",
                    "गया: ${BdEntFormatter.formatQty(product.sentQty)} $unit"
                ),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = dispatchedAccent
            )
            Text(
                text = "•",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = bi(
                    "Baki: ${BdEntFormatter.formatQty(product.remainingQty)} $unit",
                    "बाकी: ${BdEntFormatter.formatQty(product.remainingQty)} $unit"
                ),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (product.remainingQty > 0.0001) remainingAccent else dispatchedAccent
            )
        }
        if (product.trashedQty > 0.0001) {
            Text(
                text = bi(
                    "Remaining Item Trash: ${BdEntFormatter.formatQty(product.trashedQty)} $unit",
                    "बचे आइटम ट्रैश: ${BdEntFormatter.formatQty(product.trashedQty)} $unit"
                ),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFBE123C)
            )
        }
        if (product.cancelledQty > 0.0001) {
            Text(
                text = bi(
                    "Cancelled: ${BdEntFormatter.formatQty(product.cancelledQty)} $unit",
                    "कैंसल: ${BdEntFormatter.formatQty(product.cancelledQty)} $unit"
                ),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFDC2626)
            )
        }
        if (product.notStockQty > 0.0001) {
            Text(
                text = bi(
                    "Not Stock: ${BdEntFormatter.formatQty(product.notStockQty)} $unit",
                    "स्टॉक नहीं: ${BdEntFormatter.formatQty(product.notStockQty)} $unit"
                ),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = IosPalette.SystemPurple
            )
        }
    }
}

@Composable
private fun OrderStatusSplitEntryCard(
    entry: OrderStatusSplitEntry,
    isCurrentOrder: Boolean,
    onOpenOrder: (() -> Unit)?
) {
    val semantic = LocalBdEntColors.current
    val trashAccent = if (semantic.isDark) Color(0xFFFB7185) else Color(0xFFBE123C)
    val trashBg = if (semantic.isDark) Color(0xFF881337).copy(alpha = 0.28f) else Color(0xFFFFE4E6).copy(alpha = 0.60f)
    val (accent, containerColor) = if (entry.isTrashed) {
        trashAccent to trashBg
    } else {
        when (entry.status) {
            OrderStatus.DELIVERED -> semantic.success to semantic.successContainer.copy(alpha = 0.36f)
            OrderStatus.DISPATCHED -> semantic.warning to semantic.warningContainer.copy(alpha = 0.36f)
            OrderStatus.NOT_STOCK -> IosPalette.SystemPurple to IosPalette.SystemPurple.copy(alpha = 0.10f)
            OrderStatus.CANCELLED -> Color(0xFF475569) to Color(0xFFF1F5F9)
            OrderStatus.PENDING -> semantic.danger to semantic.dangerContainer.copy(alpha = 0.34f)
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(
            width = if (isCurrentOrder) 1.4.dp else 1.dp,
            color = accent.copy(alpha = if (isCurrentOrder) 0.65f else 0.34f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("order_status_entry_${entry.entryIndex}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Entry header: #1 Main Order / Split #1 / Remaining Item Trash + Order # + Status pill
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
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = accent,
                        modifier = Modifier.padding(end = 2.dp)
                    ) {
                        Text(
                            text = "#${entry.entryIndex}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = if (entry.isTrashed) {
                            bi("Remaining Item Trash (${entry.orderNumber})", "बचे आइटम ट्रैश (${entry.orderNumber})")
                        } else {
                            "${entry.splitTag} (${entry.orderNumber})"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(6.dp))
                if (entry.isTrashed) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accent.copy(alpha = 0.16f),
                        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = bi("TRASHED", "ट्रैश"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = accent
                            )
                        }
                    }
                } else {
                    OrderStatusPill(status = entry.status)
                }
            }

            // Date & Time + Qty + Amount strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = entry.dateTimeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                val qtyPrefix = when {
                    entry.isTrashed -> bi("Trashed: ", "ट्रैश: ")
                    entry.isCancelled -> bi("Cancelled: ", "कैंसल: ")
                    entry.isDispatchedOrDelivered -> bi("Gaya: ", "गया: ")
                    else -> bi("Baki: ", "बाकी: ")
                }
                Text(
                    text = "$qtyPrefix${entry.qtySummary.ifBlank { "0" }}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent
                )
            }

            // All items in this entry (NO truncation)
            if (entry.items.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        entry.items.forEachIndexed { itemIdx, item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "• ${item.productName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${BdEntFormatter.formatQty(item.quantity)} ${item.unit.ifBlank { "Pcs" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                            }
                            if (itemIdx < entry.items.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                )
                            }
                        }
                    }
                }
            }

            // Footer: Entry Amount + optional jump button to open that split/main order
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bi(
                        "Amount: ${BdEntFormatter.formatInr(entry.amount)}",
                        "राशि: ${BdEntFormatter.formatInr(entry.amount)}"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (onOpenOrder != null) {
                    Surface(
                        onClick = onOpenOrder,
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                        modifier = Modifier.testTag("order_status_open_entry_${entry.entryIndex}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = bi("Open ${entry.splitTag}", "${entry.splitTag} खोलें"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                            Icon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                } else if (isCurrentOrder) {
                    Text(
                        text = bi("Current View", "वर्तमान ऑर्डर"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = accent
                    )
                }
            }
        }
    }
}

private data class AdminEditItemDraft(
    val returned: Boolean,
    val returnQtyText: String,
    val returnReason: String
)

/**
 * Main Admin & Admin ONLY dialog to edit a Delivery Boy's submitted Final Delivery entry
 * (item delivered/return status, return qty, spoken/typed return note, extra return item,
 * outside Bilty/Bus details, proof mode, location, and receiver note).
 */
@Composable
private fun AdminEditDeliveryEntryDialog(
    order: Order,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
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
    val semantic = LocalBdEntColors.current
    val existingProof = remember(order.deliveryNotes) { order.deliveryProof() }
    val isOutside = remember(order.orderLocation, existingProof) {
        order.isOutsideOrder() || existingProof?.hasOutsideTransportDetails() == true
    }

    val itemDrafts = remember(order.id, order.items) {
        mutableStateMapOf<Int, AdminEditItemDraft>().apply {
            order.items.forEachIndexed { idx, item ->
                val isRet = order.isItemReturned(item)
                val rQty = if (isRet) order.itemReturnedQty(item) else item.quantity
                put(
                    idx,
                    AdminEditItemDraft(
                        returned = isRet,
                        returnQtyText = BdEntFormatter.formatQty(rQty),
                        returnReason = item.returnReason
                    )
                )
            }
        }
    }

    var proofType by remember(order.id, existingProof) {
        mutableStateOf(existingProof?.proofType ?: DeliveryProofType.BILL_SIGN_AND_LOCATION)
    }
    var locationLabel by remember(order.id, existingProof) {
        mutableStateOf(existingProof?.location.orEmpty())
    }
    var note by remember(order.id, existingProof) {
        mutableStateOf(existingProof?.note.orEmpty())
    }
    var extraReturnItems by remember(order.id, existingProof) {
        mutableStateOf(existingProof?.extraReturnItems.orEmpty())
    }
    var outsideMode by remember(order.id, existingProof) {
        mutableStateOf(existingProof?.resolvedOutsideMode() ?: OutsideTransportMode.BILTY)
    }
    var biltyNumber by remember(order.id, existingProof) {
        mutableStateOf(existingProof?.biltyNumber.orEmpty())
    }
    var biltyLocation by remember(order.id, existingProof) {
        mutableStateOf(existingProof?.biltyLocation.orEmpty())
    }
    var busNumber by remember(order.id, existingProof) {
        mutableStateOf(existingProof?.busNumber.orEmpty())
    }
    var busDriverPhone by remember(order.id, existingProof) {
        mutableStateOf(existingProof?.busDriverPhone.orEmpty())
    }
    var busLocation by remember(order.id, existingProof) {
        mutableStateOf(existingProof?.busLocation.orEmpty())
    }

    val scrollState = rememberScrollState()
    val effectiveLocation = locationLabel.trim().ifBlank {
        if (isOutside) {
            if (outsideMode == OutsideTransportMode.BILTY) biltyLocation.trim() else busLocation.trim()
        } else {
            ""
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = bi(
                    "Edit Delivery Boy Entry (${order.orderNumber})",
                    "डिलीवरी बॉय एंट्री एडिट करें (${order.orderNumber})"
                ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = bi("Items — Delivered or Return", "आइटम — माल दिया या वापस आया"),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                order.items.forEachIndexed { idx, item ->
                    val draft = itemDrafts[idx] ?: AdminEditItemDraft(
                        returned = order.isItemReturned(item),
                        returnQtyText = BdEntFormatter.formatQty(item.quantity),
                        returnReason = item.returnReason
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (draft.returned) semantic.dangerContainer.copy(alpha = 0.35f) else semantic.successContainer.copy(alpha = 0.28f),
                        border = BorderStroke(
                            1.dp,
                            if (draft.returned) semantic.danger.copy(alpha = 0.45f) else semantic.success.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${item.productName} (${BdEntFormatter.formatQty(item.quantity)} ${item.unit})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = !draft.returned,
                                    onClick = { itemDrafts[idx] = draft.copy(returned = false) },
                                    label = { Text(bi("Delivered", "डिलीवर")) },
                                    modifier = Modifier.weight(1f)
                                )
                                FilterChip(
                                    selected = draft.returned,
                                    onClick = {
                                        itemDrafts[idx] = draft.copy(
                                            returned = true,
                                            returnQtyText = draft.returnQtyText.ifBlank { BdEntFormatter.formatQty(item.quantity) }
                                        )
                                    },
                                    label = { Text(bi("Return", "वापसी")) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (draft.returned) {
                                OutlinedTextField(
                                    value = draft.returnQtyText,
                                    onValueChange = { raw ->
                                        itemDrafts[idx] = draft.copy(returnQtyText = raw.filter { it.isDigit() || it == '.' })
                                    },
                                    label = { Text(bi("Return Qty (${item.unit})", "वापसी मात्रा (${item.unit})")) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = draft.returnReason,
                                    onValueChange = { itemDrafts[idx] = draft.copy(returnReason = it.take(300)) },
                                    label = { Text(bi("Return Note / Voice Text", "वापसी नोट")) },
                                    minLines = 2,
                                    maxLines = 3,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Handover Proof Type
                Text(
                    text = bi("Handover Mode", "हैंडओवर विकल्प"),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DeliveryProofType.entries.forEach { mode ->
                        FilterChip(
                            selected = proofType == mode,
                            onClick = { proofType = mode },
                            label = {
                                Text(
                                    text = when (mode) {
                                        DeliveryProofType.CASH_AND_LOCATION -> bi("Cash", "कैश")
                                        DeliveryProofType.BILL_SIGN_AND_LOCATION -> bi("Bill Sign", "बिल साइन")
                                        DeliveryProofType.RETURN_AND_LOCATION -> bi("Return", "वापसी")
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedTextField(
                    value = locationLabel,
                    onValueChange = { locationLabel = it.take(120) },
                    label = { Text(bi("Delivery Location *", "डिलीवरी लोकेशन *")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(100) },
                    label = { Text(bi("Receiver Name / Note", "प्राप्तकर्ता नाम / नोट")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (isOutside) {
                    HorizontalDivider()
                    Text(
                        text = bi("Outside Order Details", "बाहर के ऑर्डर की जानकारी"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = outsideMode == OutsideTransportMode.BILTY,
                            onClick = { outsideMode = OutsideTransportMode.BILTY },
                            label = { Text(bi("Bilty", "बिल्टी")) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = outsideMode == OutsideTransportMode.BUS,
                            onClick = { outsideMode = OutsideTransportMode.BUS },
                            label = { Text(bi("Bus Details", "बस जानकारी")) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (outsideMode == OutsideTransportMode.BILTY) {
                        OutlinedTextField(
                            value = biltyNumber,
                            onValueChange = { biltyNumber = it.take(60) },
                            label = { Text(bi("Bilty Number", "बिल्टी नंबर")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = biltyLocation,
                            onValueChange = { biltyLocation = it.take(120) },
                            label = { Text(bi("Bilty Location", "बिल्टी लोकेशन")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        OutlinedTextField(
                            value = busNumber,
                            onValueChange = { busNumber = it.take(60) },
                            label = { Text(bi("Bus Number", "बस नंबर")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = busDriverPhone,
                            onValueChange = { busDriverPhone = it.take(40) },
                            label = { Text(bi("Driver Mobile Number", "ड्राइवर नंबर")) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = busLocation,
                            onValueChange = { busLocation = it.take(120) },
                            label = { Text(bi("Bus Location", "बस लोकेशन")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                HorizontalDivider()

                OutlinedTextField(
                    value = extraReturnItems,
                    onValueChange = { extraReturnItems = it.take(360) },
                    label = { Text(bi("Extra Return Item (Optional)", "अलग से वापस आया माल")) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy && effectiveLocation.isNotBlank(),
                onClick = {
                    val outcomes = order.items.mapIndexed { idx, item ->
                        val draft = itemDrafts[idx] ?: AdminEditItemDraft(false, "", "")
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
                    val activeOutMode = if (isOutside) outsideMode.code else ""
                    onSave(
                        outcomes,
                        proofType,
                        effectiveLocation,
                        note.trim(),
                        extraReturnItems.trim(),
                        activeOutMode,
                        if (isOutside && outsideMode == OutsideTransportMode.BILTY) biltyNumber.trim() else "",
                        if (isOutside && outsideMode == OutsideTransportMode.BILTY) biltyLocation.trim() else "",
                        if (isOutside && outsideMode == OutsideTransportMode.BUS) busNumber.trim() else "",
                        if (isOutside && outsideMode == OutsideTransportMode.BUS) busDriverPhone.trim() else "",
                        if (isOutside && outsideMode == OutsideTransportMode.BUS) busLocation.trim() else ""
                    )
                },
                modifier = Modifier.testTag("admin_save_delivery_entry_btn")
            ) {
                Text(bi("Save Changes", "बदलाव सेव करें"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(bi("Cancel", "रद्द करें"))
            }
        }
    )
}


