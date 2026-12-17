package com.example.ui

import android.Manifest
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.BdEntFormatter
import com.example.data.BusinessFirm
import com.example.data.DeviceLocationHelper
import com.example.data.ITEM_UNIT_PRESETS
import com.example.data.LocalAppLanguage
import com.example.data.Order
import com.example.data.OrderDocumentType
import com.example.data.OrderLineItem
import com.example.data.OrderLocationGroup
import com.example.data.OrderPhotoHelper
import com.example.data.OrderStatus
import com.example.data.Party
import com.example.data.PaymentMode
import com.example.data.Product
import com.example.data.bi
import com.example.data.biText
import com.example.data.cleanDisplayNotes
import com.example.data.encodeOrderSystemTags
import com.example.data.freightExtraAmount
import com.example.data.localizedLabel
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalBdEntColors
import com.example.ui.theme.MonoCurrencyLarge
import com.example.ui.theme.MonoCurrencyMedium
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale


private data class DraftLineItem(
    val uid: Long,
    val product: Product,
    val descriptionText: String = "",
    val unit: String = product.unit.ifBlank { "Pcs" },
    val quantityText: String,
    val unitPriceText: String,
    val discountPercentText: String = "",
    val discountAmountText: String = "",
    val discountByAmount: Boolean = true,
    val gstPercentText: String = "",
    val delivered: Boolean = false,
    val deliveredQty: Double = 0.0,
    val dispatched: Boolean = false,
    val notStock: Boolean = false,
    val isSavedLine: Boolean = false
) {
    val qty: Double get() = quantityText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val rate: Double get() = unitPriceText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val grossTotal: Double get() = qty * rate
    val discountPercent: Double
        get() = if (discountByAmount) {
            0.0
        } else {
            (discountPercentText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
        }
    val discountAmount: Double
        get() = if (discountByAmount) {
            (discountAmountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, grossTotal)
        } else {
            grossTotal * (discountPercent / 100.0)
        }
    val gstPercent: Double get() = (gstPercentText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
    val lineTotal: Double get() = maxOf(0.0, grossTotal - discountAmount)
    val rawGstAmount: Double get() = lineTotal * (gstPercent / 100.0)
}

private enum class CreateOrderGstMode {
    NO_GST,
    CGST_SGST,
    IGST
}

private fun stripWarehouseFromAddress(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val matchedGroup = OrderLocationGroup.fromLocationText(trimmed)
    return if (matchedGroup != null) {
        OrderLocationGroup.extractAreaDetail(trimmed, matchedGroup).trim()
    } else {
        trimmed
    }
}

private fun cleanPartyAddressOnly(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val gst = BdEntFormatter.extractGstNumber(trimmed)
    var cleaned = if (gst.isNotEmpty()) trimmed.replace(gst, "", ignoreCase = true) else trimmed
    cleaned = cleaned
        .replace(Regex("(?i)\\bGST(?:IN| NO\\.?| NUMBER)?\\s*[:\\-]?\\s*"), "")
        .replace(Regex("\\s*[|•,\\-]\\s*[|•,\\-]+"), ", ")
        .trim(' ', ',', '|', '-', '•', ':')
    return stripWarehouseFromAddress(cleaned)
}

private fun composePartyGstAndAddress(originalGstOrAddress: String, enteredAddress: String): String {
    val cleanAddr = enteredAddress.trim().take(240)
    val existingGst = BdEntFormatter.extractGstNumber(originalGstOrAddress)
    return when {
        cleanAddr.isNotBlank() && existingGst.isNotBlank() && !cleanAddr.contains(existingGst, ignoreCase = true) ->
            "$cleanAddr | GSTIN: $existingGst".take(300)
        cleanAddr.isNotBlank() -> cleanAddr.take(300)
        existingGst.isNotBlank() -> "GSTIN: $existingGst"
        else -> ""
    }
}

private fun resolveSavedPartyAddress(party: Party?): String {
    if (party == null) return ""
    val cleaned = cleanPartyAddressOnly(party.gstOrAddress)
    val city = party.city.trim()
    return when {
        cleaned.isNotBlank() && city.isNotBlank() && !cleaned.contains(city, ignoreCase = true) -> "$cleaned, $city"
        cleaned.isNotBlank() -> cleaned
        city.isNotBlank() -> city
        else -> ""
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateOrderScreen(
    editingOrder: Order? = null,
    isAdmin: Boolean = true,
    isBootstrapOwner: Boolean = isAdmin,
    canCreateOrder: Boolean = isAdmin,
    canCreateEstimate: Boolean = isAdmin,
    canCreatePurchaseOrder: Boolean = isAdmin,
    canDeliverOrder: Boolean = isAdmin,
    canCreateItem: Boolean = isAdmin,
    canDelete: Boolean = isAdmin,
    allowedLocationGroups: Set<OrderLocationGroup> = OrderLocationGroup.entries.toSet(),
    initialDocumentType: OrderDocumentType = OrderDocumentType.ORDER,
    suggestedOrderNumber: String,
    suggestedEstimateNumber: String,
    suggestedPurchaseNumber: String = "",
    suggestedDeliveryNoteNumber: String = "",
    parties: List<Party>,
    products: List<Product>,
    initialProducts: List<Product> = emptyList(),
    existingLocations: List<String> = emptyList(),
    existingTransports: List<String> = emptyList(),
    initialLocation: String = "",
    preselectedPartyId: String? = null,
    onConsumePreselectedParty: () -> Unit = {},
    selectedFirm: BusinessFirm = BusinessFirm.BD_ENTERPRISES,
    onSelectFirm: (BusinessFirm) -> Unit = {},
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onBack: () -> Unit,
    onQuickAddParty: () -> Unit,
    onQuickAddProduct: () -> Unit,
    onSubmitOrder: (
        orderNumber: String,
        party: Party,
        documentType: OrderDocumentType,
        orderLocation: String,
        transportName: String,
        orderDateMillis: Long,
        status: OrderStatus,
        items: List<OrderLineItem>,
        taxPercent: Double,
        gstInclusive: Boolean,
        discountAmount: Double,
        advancePaid: Double,
        advanceMode: PaymentMode,
        notes: String,
        photoBase64List: List<String>
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val coroutineScope = rememberCoroutineScope()
    val semantic = LocalBdEntColors.current

    val isEditing = editingOrder != null
    val originalDocType = editingOrder?.resolvedDocumentType()
    val originalOrderNumber = editingOrder?.orderNumber?.trim().orEmpty()
    val canReturnThisOrder = canDeliverOrder || editingOrder?.resolvedStatus() == OrderStatus.PENDING
    val initialDocType = originalDocType ?: when (initialDocumentType) {
        OrderDocumentType.ORDER, OrderDocumentType.DELIVERY_NOTE -> when {
            canCreateOrder -> OrderDocumentType.ORDER
            canCreateEstimate -> OrderDocumentType.ESTIMATE
            canCreatePurchaseOrder -> OrderDocumentType.PURCHASE_ORDER
            else -> OrderDocumentType.ORDER
        }
        OrderDocumentType.ESTIMATE -> when {
            canCreateEstimate -> OrderDocumentType.ESTIMATE
            canCreateOrder -> OrderDocumentType.ORDER
            canCreatePurchaseOrder -> OrderDocumentType.PURCHASE_ORDER
            else -> OrderDocumentType.ESTIMATE
        }
        OrderDocumentType.PURCHASE_ORDER -> when {
            canCreatePurchaseOrder -> OrderDocumentType.PURCHASE_ORDER
            canCreateOrder -> OrderDocumentType.ORDER
            canCreateEstimate -> OrderDocumentType.ESTIMATE
            else -> OrderDocumentType.PURCHASE_ORDER
        }
    }
    val initialLoc = editingOrder?.orderLocation ?: initialLocation

    var documentType by remember(editingOrder?.id, initialDocType) { mutableStateOf(initialDocType) }
    val isEstimate = documentType == OrderDocumentType.ESTIMATE
    val isPurchaseOrder = documentType == OrderDocumentType.PURCHASE_ORDER
    val isDeliveryNote = documentType == OrderDocumentType.DELIVERY_NOTE
    val isReturningOrderToEstimate = isEditing && originalDocType == OrderDocumentType.ORDER && isEstimate
    val isReturningOrderToPi = isEditing && originalDocType == OrderDocumentType.ORDER && isPurchaseOrder
    val docAccentColor = when (documentType) {
        OrderDocumentType.ESTIMATE -> semantic.estimate
        OrderDocumentType.PURCHASE_ORDER -> semantic.purchase
        OrderDocumentType.DELIVERY_NOTE -> semantic.deliveryNote
        OrderDocumentType.ORDER -> MaterialTheme.colorScheme.primary
    }
    val docContainerColor = when (documentType) {
        OrderDocumentType.ESTIMATE -> semantic.estimateContainer
        OrderDocumentType.PURCHASE_ORDER -> semantic.purchaseContainer
        OrderDocumentType.DELIVERY_NOTE -> semantic.deliveryNoteContainer
        OrderDocumentType.ORDER -> MaterialTheme.colorScheme.primaryContainer
    }
    val currentSuggestedNumber = when (documentType) {
        OrderDocumentType.ESTIMATE -> suggestedEstimateNumber
        OrderDocumentType.PURCHASE_ORDER -> suggestedPurchaseNumber.ifBlank { suggestedOrderNumber }
        OrderDocumentType.DELIVERY_NOTE -> suggestedDeliveryNoteNumber.ifBlank { suggestedOrderNumber }
        OrderDocumentType.ORDER -> suggestedOrderNumber
    }
    val allowSwitchToOrder = canCreateOrder || (isEditing && originalDocType == OrderDocumentType.ORDER)
    val allowSwitchToEstimate = (canCreateEstimate && (!isEditing || originalDocType == OrderDocumentType.ESTIMATE || canReturnThisOrder)) ||
        (isEditing && originalDocType == OrderDocumentType.ESTIMATE)
    val allowSwitchToPurchase = (canCreatePurchaseOrder && (!isEditing || originalDocType == OrderDocumentType.PURCHASE_ORDER || canReturnThisOrder)) ||
        (isEditing && originalDocType == OrderDocumentType.PURCHASE_ORDER)

    var orderNumber by remember(editingOrder?.id, initialDocType) {
        mutableStateOf(
            editingOrder?.orderNumber?.takeIf { it.isNotBlank() }
                ?: when (initialDocType) {
                    OrderDocumentType.ESTIMATE -> suggestedEstimateNumber
                    OrderDocumentType.PURCHASE_ORDER -> suggestedPurchaseNumber.ifBlank { suggestedOrderNumber }
                    OrderDocumentType.DELIVERY_NOTE -> suggestedDeliveryNoteNumber.ifBlank { suggestedOrderNumber }
                    OrderDocumentType.ORDER -> suggestedOrderNumber
                }
        )
    }
    var userEditedOrderNumber by remember(editingOrder?.id) { mutableStateOf(false) }

    LaunchedEffect(selectedFirm, documentType, suggestedOrderNumber, suggestedEstimateNumber, suggestedPurchaseNumber, suggestedDeliveryNoteNumber) {
        if (!isEditing && !userEditedOrderNumber) {
            orderNumber = currentSuggestedNumber
        } else if (isEditing && !userEditedOrderNumber) {
            val trimmed = orderNumber.trim()
            val targetPrefix = when (documentType) {
                OrderDocumentType.ESTIMATE -> "EST-${selectedFirm.shortCode}-"
                OrderDocumentType.PURCHASE_ORDER -> "PI-${selectedFirm.shortCode}-"
                OrderDocumentType.DELIVERY_NOTE -> "DN-${selectedFirm.shortCode}-"
                OrderDocumentType.ORDER -> "${selectedFirm.shortCode}-"
            }
            val knownPrefixes = listOf(
                "EST-BD-", "EST-SSC-", "EST-SNG-", "EST-",
                "PI-BD-", "PI-SSC-", "PI-SNG-", "PI-",
                "DN-BD-", "DN-SSC-", "DN-SNG-", "DN-",
                "BD-", "SSC-", "SNG-"
            )
            val matched = knownPrefixes.firstOrNull { trimmed.uppercase(Locale.ROOT).startsWith(it) }
            if (matched != null) {
                orderNumber = targetPrefix + trimmed.drop(matched.length)
            }
        }
    }
    var selectedPartyId by remember(editingOrder?.id) {
        mutableStateOf(editingOrder?.partyId?.takeIf { it.isNotBlank() } ?: "")
    }
    var transportName by remember(editingOrder?.id) {
        mutableStateOf(editingOrder?.transportName ?: "")
    }
    var lastAutoFilledTransport by remember(editingOrder?.id) {
        mutableStateOf("")
    }

    val selectedParty = parties.firstOrNull { it.id == selectedPartyId }
        ?: editingOrder?.let { existing ->
            Party(
                id = existing.partyId,
                name = existing.partyName,
                mobile = existing.partyMobile,
                gstOrAddress = existing.partyGstOrAddress,
                transportName = existing.transportName
            )
        }
    var showPartyPicker by remember { mutableStateOf(false) }

    val quickTransports = remember(existingTransports, selectedParty?.transportName) {
        val partyDefault = selectedParty?.transportName?.trim().orEmpty()
        (listOf(partyDefault) + existingTransports)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(8)
    }

    val availableLocationGroups = remember(isBootstrapOwner, allowedLocationGroups) {
        if (isBootstrapOwner) {
            OrderLocationGroup.entries
        } else {
            OrderLocationGroup.entries.filter { it in allowedLocationGroups }
        }
    }

    var selectedLocationGroup by remember(editingOrder?.id, initialLoc, availableLocationGroups) {
        val parsed = OrderLocationGroup.fromLocationText(initialLoc)
        mutableStateOf(
            when {
                parsed != null && (isBootstrapOwner || parsed in availableLocationGroups) -> parsed
                availableLocationGroups.isNotEmpty() -> availableLocationGroups.first()
                else -> OrderLocationGroup.LOCAL_INDORE
            }
        )
    }
    var partyAddressInput by remember(editingOrder?.id) {
        mutableStateOf(
            if (editingOrder != null) {
                cleanPartyAddressOnly(editingOrder.partyGstOrAddress)
                    .ifBlank { resolveSavedPartyAddress(selectedParty) }
                    .take(200)
            } else {
                resolveSavedPartyAddress(selectedParty).take(200)
            }
        )
    }
    var lastAutoFilledAddress by remember(editingOrder?.id) {
        mutableStateOf("")
    }
    var partyMobileInput by remember(editingOrder?.id) {
        mutableStateOf(
            (editingOrder?.partyMobile?.trim()?.ifBlank { null }
                ?: selectedParty?.mobile?.trim().orEmpty()).take(20)
        )
    }
    var lastAutoFilledMobile by remember(editingOrder?.id) {
        mutableStateOf("")
    }
    var isDetectingLocation by remember { mutableStateOf(false) }
    var locationStatusMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(preselectedPartyId, parties) {
        if (!preselectedPartyId.isNullOrBlank()) {
            val matched = parties.firstOrNull { it.id == preselectedPartyId }
            if (matched != null) {
                selectedPartyId = matched.id
                if (transportName.isBlank() || transportName == lastAutoFilledTransport) {
                    transportName = matched.transportName
                    lastAutoFilledTransport = matched.transportName
                }
                val savedAddr = resolveSavedPartyAddress(matched).take(200)
                if (partyAddressInput.isBlank() || partyAddressInput == lastAutoFilledAddress) {
                    partyAddressInput = savedAddr
                    lastAutoFilledAddress = savedAddr
                }
                val savedMobile = matched.mobile.trim().take(20)
                if (partyMobileInput.isBlank() || partyMobileInput == lastAutoFilledMobile) {
                    partyMobileInput = savedMobile
                    lastAutoFilledMobile = savedMobile
                }
                onConsumePreselectedParty()
            }
        }
    }

    // CameraX / Gallery Multi-Photo Attachment State (up to 5 photos; draft cache survives Activity recreation)
    var draftPhotoCachePaths by rememberSaveable(editingOrder?.id) { mutableStateOf("") }
    var photosBase64 by remember(editingOrder?.id) {
        mutableStateOf(editingOrder?.allPhotosBase64().orEmpty())
    }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var photoStatusMessage by remember(editingOrder?.id) {
        val count = editingOrder?.photoCount() ?: 0
        mutableStateOf(
            if (count > 0) {
                biText(lang, "$count existing photo(s) loaded", "$count मौजूदा फोटो लोड हो गईं")
            } else null
        )
    }
    var showCameraXCapture by remember { mutableStateOf(false) }
    var previewPhotoIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(draftPhotoCachePaths) {
        if (draftPhotoCachePaths.isNotBlank() && photosBase64.isEmpty()) {
            val restored = OrderPhotoHelper.loadDraftPhotosFromCache(draftPhotoCachePaths)
            if (restored.isNotEmpty()) {
                photosBase64 = restored
                photoStatusMessage = biText(
                    lang,
                    "${restored.size} photo(s) attached & ready to save",
                    "${restored.size} फोटो अटैच हो गईं और सेव के लिए तैयार हैं"
                )
            }
        }
    }

    val previewBitmaps = remember(photosBase64) {
        photosBase64.map { OrderPhotoHelper.decodeBase64ToBitmap(it) }
    }
    val remainingPhotoSlots = (OrderPhotoHelper.MAX_ORDER_PHOTOS - photosBase64.size).coerceAtLeast(0)

    suspend fun updatePhotosAndCache(updated: List<String>, statusMsg: String?) {
        val clean = updated.filter { it.isNotBlank() }.take(OrderPhotoHelper.MAX_ORDER_PHOTOS)
        OrderPhotoHelper.deleteDraftPhotosCache(draftPhotoCachePaths)
        draftPhotoCachePaths = OrderPhotoHelper.saveDraftPhotosToCache(context, clean)
        photosBase64 = clean
        photoStatusMessage = statusMsg
    }

    fun processSelectedPhotoUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        coroutineScope.launch {
            val slotsLeft = (OrderPhotoHelper.MAX_ORDER_PHOTOS - photosBase64.size).coerceAtLeast(0)
            if (slotsLeft <= 0) {
                photoStatusMessage = biText(
                    lang,
                    "Maximum ${OrderPhotoHelper.MAX_ORDER_PHOTOS} photos allowed.",
                    "अधिकतम ${OrderPhotoHelper.MAX_ORDER_PHOTOS} फोटो ही जोड़ सकते हैं।"
                )
                return@launch
            }
            isProcessingPhoto = true
            photoStatusMessage = null
            val added = mutableListOf<String>()
            var failCount = 0
            uris.take(slotsLeft).forEach { uri ->
                OrderPhotoHelper.encodeUriToCompressedBase64(
                    context = context,
                    uri = uri,
                    maxBase64Chars = OrderPhotoHelper.MULTI_PHOTO_TARGET_BASE64_CHARS
                ).onSuccess { encoded ->
                    added.add(encoded)
                }.onFailure {
                    failCount++
                }
            }
            if (added.isNotEmpty()) {
                val updated = (photosBase64 + added).take(OrderPhotoHelper.MAX_ORDER_PHOTOS)
                val status = if (uris.size > slotsLeft) {
                    biText(
                        lang,
                        "${updated.size}/${OrderPhotoHelper.MAX_ORDER_PHOTOS} photos attached (max limit reached)",
                        "${updated.size}/${OrderPhotoHelper.MAX_ORDER_PHOTOS} फोटो अटैच हो गईं (अधिकतम सीमा पूरी)"
                    )
                } else {
                    biText(
                        lang,
                        "${updated.size}/${OrderPhotoHelper.MAX_ORDER_PHOTOS} photo(s) attached & ready to save",
                        "${updated.size}/${OrderPhotoHelper.MAX_ORDER_PHOTOS} फोटो अटैच हो गईं और सेव के लिए तैयार हैं"
                    )
                }
                updatePhotosAndCache(updated, status)
            } else if (failCount > 0) {
                photoStatusMessage = biText(lang, "Unable to process selected photo(s)", "चुनी गई फोटो प्रोसेस नहीं हो सकी")
            }
            isProcessingPhoto = false
        }
    }

    fun processCapturedPhotoFile(file: File) {
        coroutineScope.launch {
            if (photosBase64.size >= OrderPhotoHelper.MAX_ORDER_PHOTOS) {
                photoStatusMessage = biText(
                    lang,
                    "Maximum ${OrderPhotoHelper.MAX_ORDER_PHOTOS} photos allowed.",
                    "अधिकतम ${OrderPhotoHelper.MAX_ORDER_PHOTOS} फोटो ही जोड़ सकते हैं।"
                )
                return@launch
            }
            isProcessingPhoto = true
            photoStatusMessage = null
            OrderPhotoHelper.encodeFileToCompressedBase64(
                context = context,
                file = file,
                maxBase64Chars = OrderPhotoHelper.MULTI_PHOTO_TARGET_BASE64_CHARS
            ).onSuccess { encoded ->
                val updated = (photosBase64 + encoded).take(OrderPhotoHelper.MAX_ORDER_PHOTOS)
                updatePhotosAndCache(
                    updated,
                    biText(
                        lang,
                        "Camera photo added (${updated.size}/${OrderPhotoHelper.MAX_ORDER_PHOTOS})",
                        "कैमरा फोटो जुड़ गई (${updated.size}/${OrderPhotoHelper.MAX_ORDER_PHOTOS})"
                    )
                )
            }.onFailure { err ->
                photoStatusMessage = err.message ?: biText(lang, "Unable to process captured photo", "कैमरा फोटो प्रोसेस नहीं हो सकी")
            }
            isProcessingPhoto = false
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(OrderPhotoHelper.MAX_ORDER_PHOTOS)
    ) { uris ->
        if (uris.isNotEmpty()) {
            processSelectedPhotoUris(uris)
        }
    }

    fun triggerGpsLookup() {
        coroutineScope.launch {
            isDetectingLocation = true
            locationStatusMessage = null
            DeviceLocationHelper.fetchCurrentLocationLabel(context)
                .onSuccess { detected ->
                    val detectedGroup = OrderLocationGroup.fromLocationText(detected)
                    val cleanDetectedAddr = OrderLocationGroup.extractAreaDetail(detected, detectedGroup).trim()
                    if (cleanDetectedAddr.isNotBlank()) {
                        partyAddressInput = cleanDetectedAddr.take(200)
                    }
                    locationStatusMessage = biText(lang, "Party address detected from GPS", "GPS से पार्टी का पता मिल गया")
                }
                .onFailure { err ->
                    locationStatusMessage = err.message ?: biText(lang, "Unable to detect address", "पता नहीं मिल सका")
                }
            isDetectingLocation = false
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            triggerGpsLookup()
        } else {
            locationStatusMessage = biText(
                lang,
                "Location permission denied. You can type or pick an area below.",
                "लोकेशन की अनुमति नहीं मिली। आप नीचे एरिया टाइप या चुन सकते हैं।"
            )
        }
    }

    var orderDateMillis by remember(editingOrder?.id) {
        mutableLongStateOf(editingOrder?.orderDateMillis?.takeIf { it > 0L } ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var orderStatus by remember(editingOrder?.id) {
        mutableStateOf(editingOrder?.resolvedStatus() ?: OrderStatus.PENDING)
    }

    val draftItems = remember(editingOrder?.id, initialProducts) {
        mutableStateListOf<DraftLineItem>().apply {
            if (editingOrder != null) {
                editingOrder.items.forEachIndexed { index, item ->
                    val matchedProduct = products.firstOrNull { it.id == item.productId }
                        ?: Product(
                            id = item.productId,
                            name = item.productName,
                            sku = item.sku,
                            unit = item.unit.ifBlank { "Pcs" },
                            sellingRate = item.unitPrice,
                            description = item.description
                        )
                    val initialGstPct = editingOrder.effectiveItemGstPercent(item)
                    val initialDiscAmt = item.resolvedDiscountAmount()
                    add(
                        DraftLineItem(
                            uid = (index + 1).toLong(),
                            product = matchedProduct,
                            descriptionText = item.description,
                            unit = item.unit.ifBlank { matchedProduct.unit.ifBlank { "Pcs" } },
                            quantityText = BdEntFormatter.formatQty(item.quantity),
                            unitPriceText = BdEntFormatter.formatQty(item.unitPrice),
                            discountPercentText = "",
                            discountAmountText = if (initialDiscAmt > 0.0) BdEntFormatter.formatQty(initialDiscAmt) else "",
                            discountByAmount = true,
                            gstPercentText = initialGstPct.takeIf { it > 0.0 }?.let { BdEntFormatter.formatQty(it) } ?: "",
                            delivered = editingOrder.isItemDelivered(item),
                            deliveredQty = editingOrder.itemDeliveredQty(item),
                            dispatched = editingOrder.isItemDispatched(item),
                            notStock = editingOrder.isItemNotStock(item),
                            isSavedLine = true
                        )
                    )
                }
            } else if (initialProducts.isNotEmpty()) {
                initialProducts.forEachIndexed { index, prod ->
                    val defaultRate = if (initialDocType == OrderDocumentType.PURCHASE_ORDER && prod.purchaseRate > 0.0) {
                        prod.purchaseRate
                    } else {
                        prod.sellingRate
                    }
                    add(
                        DraftLineItem(
                            uid = (index + 1).toLong(),
                            product = prod,
                            descriptionText = "",
                            unit = prod.unit.ifBlank { "Pcs" },
                            quantityText = "",
                            unitPriceText = if (defaultRate > 0.0) BdEntFormatter.formatQty(defaultRate) else "",
                            discountByAmount = true,
                            gstPercentText = prod.gstPercent.takeIf { it > 0.0 }?.let { BdEntFormatter.formatQty(it) } ?: "",
                            delivered = false,
                            isSavedLine = false
                        )
                    )
                }
            }
        }
    }
    var nextLineUid by remember(editingOrder?.id, initialProducts) {
        mutableLongStateOf(draftItems.size.toLong() + 1L)
    }
    var showProductPicker by remember { mutableStateOf(false) }

    var gstBillingMode by remember(editingOrder?.id) {
        val initMode = when {
            editingOrder == null -> CreateOrderGstMode.NO_GST
            editingOrder.notes.contains("[IGST]", ignoreCase = true) -> CreateOrderGstMode.IGST
            editingOrder.taxPercent > 0.0 || editingOrder.items.any { it.gstPercent > 0.0 } -> CreateOrderGstMode.CGST_SGST
            else -> CreateOrderGstMode.NO_GST
        }
        mutableStateOf(initMode)
    }
    var selectedOrderGstSlab by remember(editingOrder?.id) {
        mutableStateOf<Int?>(null)
    }

    var discountText by remember(editingOrder?.id) {
        mutableStateOf(
            editingOrder?.discountAmount?.takeIf { it > 0.0 }?.let { BdEntFormatter.formatQty(it) } ?: ""
        )
    }
    var freightExtraText by remember(editingOrder?.id) {
        mutableStateOf(
            editingOrder?.freightExtraAmount()?.takeIf { it > 0.0 }?.let { BdEntFormatter.formatQty(it) } ?: ""
        )
    }
    var notes by remember(editingOrder?.id) {
        mutableStateOf(editingOrder?.cleanDisplayNotes().orEmpty())
    }
    var validationError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(validationError) {
        val msg = validationError
        if (!msg.isNullOrBlank()) {
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    val grossSubtotal = draftItems.sumOf { it.grossTotal }
    val totalItemDiscount = draftItems.sumOf { it.discountAmount }
    val subtotal = draftItems.sumOf { it.lineTotal }
    val discountAmt = (discountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, subtotal)
    val freightExtraAmt = (freightExtraText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val netBase = maxOf(0.0, subtotal - discountAmt)
    val discountRatio = if (subtotal > 0.0) netBase / subtotal else 1.0
    val gstSlabTotals = if (gstBillingMode == CreateOrderGstMode.NO_GST) {
        emptyList()
    } else {
        draftItems
            .filter { it.gstPercent > 0.0 && it.lineTotal > 0.0 }
            .groupBy { kotlin.math.round(it.gstPercent * 100.0) / 100.0 }
            .map { (rate, lines) ->
                rate to lines.sumOf { it.lineTotal * discountRatio * (it.gstPercent / 100.0) }
            }
            .sortedBy { it.first }
    }
    val taxAmount = gstSlabTotals.sumOf { it.second }
    val effectiveTaxPercent = when {
        gstBillingMode == CreateOrderGstMode.NO_GST -> 0.0
        gstSlabTotals.size == 1 -> gstSlabTotals.first().first
        netBase > 0.0 && taxAmount > 0.0 -> (kotlin.math.round((taxAmount / netBase) * 10000.0) / 100.0)
        else -> 0.0
    }
    val uniformItemGstPercent: Double? = draftItems
        .map { kotlin.math.round(it.gstPercent * 100.0) / 100.0 }
        .distinct()
        .singleOrNull()
    val grandTotal = netBase + taxAmount + freightExtraAmt

    if (showCameraXCapture) {
        CameraXCaptureScreen(
            title = stringResource(
                when (documentType) {
                    OrderDocumentType.ESTIMATE -> R.string.camerax_title_estimate
                    OrderDocumentType.PURCHASE_ORDER -> R.string.camerax_title_purchase
                    OrderDocumentType.DELIVERY_NOTE -> R.string.camerax_title_delivery_note
                    OrderDocumentType.ORDER -> R.string.camerax_title_order
                }
            ),
            onPhotoCaptured = { file ->
                showCameraXCapture = false
                processCapturedPhotoFile(file)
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
        val safeIdx = activeIdx.coerceIn(0, (previewBitmaps.size - 1).coerceAtLeast(0))
        val previewBmp = previewBitmaps.getOrNull(safeIdx)
        if (previewBmp != null) {
            AlertDialog(
                onDismissRequest = { previewPhotoIndex = null },
                title = {
                    Text(
                        bi(
                            "Photo Preview (${safeIdx + 1}/${previewBitmaps.size})",
                            "फोटो प्रीव्यू (${safeIdx + 1}/${previewBitmaps.size})"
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
                                .height(320.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        if (previewBitmaps.size > 1) {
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
                                    text = "${safeIdx + 1} / ${previewBitmaps.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedButton(
                                    enabled = safeIdx < previewBitmaps.lastIndex,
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

    if (showDatePicker) {
        BdEntDatePickerDialog(
            initialMillis = orderDateMillis,
            onDismiss = { showDatePicker = false },
            onDateSelected = { pickedDateMillis ->
                val prevCal = java.util.Calendar.getInstance().apply { timeInMillis = orderDateMillis }
                val mergedCal = java.util.Calendar.getInstance().apply {
                    timeInMillis = pickedDateMillis
                    set(java.util.Calendar.HOUR_OF_DAY, prevCal.get(java.util.Calendar.HOUR_OF_DAY))
                    set(java.util.Calendar.MINUTE, prevCal.get(java.util.Calendar.MINUTE))
                    set(java.util.Calendar.SECOND, prevCal.get(java.util.Calendar.SECOND))
                }
                orderDateMillis = mergedCal.timeInMillis
                showDatePicker = false
            }
        )
    }

    if (showPartyPicker) {
        PartyPickerDialog(
            parties = parties,
            selectedPartyId = selectedParty?.id,
            onDismiss = { showPartyPicker = false },
            onQuickAddParty = {
                showPartyPicker = false
                onQuickAddParty()
            },
            onSelectParty = { party ->
                selectedPartyId = party.id
                if (transportName.isBlank() || transportName == lastAutoFilledTransport) {
                    transportName = party.transportName
                    lastAutoFilledTransport = party.transportName
                }
                val savedAddr = resolveSavedPartyAddress(party).take(200)
                if (partyAddressInput.isBlank() || partyAddressInput == lastAutoFilledAddress) {
                    partyAddressInput = savedAddr
                    lastAutoFilledAddress = savedAddr
                }
                val savedMobile = party.mobile.trim().take(20)
                if (partyMobileInput.isBlank() || partyMobileInput == lastAutoFilledMobile) {
                    partyMobileInput = savedMobile
                    lastAutoFilledMobile = savedMobile
                }
                validationError = null
                showPartyPicker = false
            }
        )
    }

    if (showProductPicker) {
        StockItemPickerDialog(
            products = products,
            isAdmin = isAdmin,
            canCreateItem = canCreateItem,
            onDismiss = { showProductPicker = false },
            onQuickAddProduct = {
                showProductPicker = false
                onQuickAddProduct()
            },
            onSelectProduct = { product ->
                val existingIdx = draftItems.indexOfFirst { it.product.id == product.id }
                if (existingIdx >= 0) {
                    val existing = draftItems[existingIdx]
                    val newQty = existing.qty + 1.0
                    draftItems[existingIdx] = existing.copy(quantityText = BdEntFormatter.formatQty(newQty))
                } else {
                    val autoRate = if (isPurchaseOrder && product.purchaseRate > 0.0) {
                        product.purchaseRate
                    } else {
                        product.sellingRate
                    }
                    val autoGstText = when {
                        gstBillingMode == CreateOrderGstMode.NO_GST -> ""
                        selectedOrderGstSlab != null -> selectedOrderGstSlab?.takeIf { it > 0 }?.toString() ?: ""
                        else -> product.gstPercent.takeIf { it > 0.0 }?.let { BdEntFormatter.formatQty(it) } ?: ""
                    }
                    draftItems.add(
                        DraftLineItem(
                            uid = nextLineUid++,
                            product = product,
                            descriptionText = "",
                            unit = product.unit.ifBlank { "Box" },
                            quantityText = "",
                            unitPriceText = if (autoRate > 0.0) BdEntFormatter.formatQty(autoRate) else "",
                            discountByAmount = true,
                            gstPercentText = autoGstText
                        )
                    )
                }
                validationError = null
                showProductPicker = false
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = semantic.glassFillStrong
                ),
                title = {
                    Text(
                        text = when {
                            isEditing && isEstimate -> bi("Edit Sale Estimate", "सेल एस्टीमेट संपादित करें")
                            isEditing && isPurchaseOrder -> bi("Edit PI", "PI संपादित करें")
                            isEditing && isDeliveryNote -> bi("Edit Delivery Note", "डिलीवरी नोट संपादित करें")
                            isEditing -> bi("Edit Order", "ऑर्डर संपादित करें")
                            isEstimate -> stringResource(R.string.create_estimate_title)
                            isPurchaseOrder -> stringResource(R.string.create_purchase_title)
                            isDeliveryNote -> stringResource(R.string.create_delivery_note_title)
                            else -> stringResource(R.string.create_order_title)
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("create_order_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = bi("Back", "वापस"))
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Firm Selector + Compact Invoice # & Date Row right below Firm Name (Doc type switcher hidden on Create New Order)
            item {
                val autoNumbers = setOf(
                    suggestedOrderNumber,
                    suggestedEstimateNumber,
                    suggestedPurchaseNumber,
                    originalOrderNumber
                ).filter { it.isNotBlank() }.toSet()

                fun switchDocumentType(target: OrderDocumentType) {
                    if (documentType == target) return
                    documentType = target
                    if (orderNumber.isBlank() || orderNumber in autoNumbers) {
                        orderNumber = if (isEditing && target == originalDocType && originalOrderNumber.isNotBlank()) {
                            originalOrderNumber
                        } else {
                            when (target) {
                                OrderDocumentType.ESTIMATE -> suggestedEstimateNumber
                                OrderDocumentType.PURCHASE_ORDER -> suggestedPurchaseNumber.ifBlank { suggestedOrderNumber }
                                else -> suggestedOrderNumber
                            }
                        }
                    }
                    if (isEditing && originalDocType == OrderDocumentType.ORDER &&
                        (target == OrderDocumentType.ESTIMATE || target == OrderDocumentType.PURCHASE_ORDER)
                    ) {
                        orderStatus = OrderStatus.PENDING
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isEditing && (allowSwitchToEstimate || allowSwitchToPurchase || allowSwitchToOrder)) {
                        Text(
                            text = if (originalDocType == OrderDocumentType.ORDER) {
                                bi("Document Type — Return to Sale Estimate or PI", "दस्तावेज़ प्रकार — वापस सेल एस्टीमेट या PI में बदलें")
                            } else {
                                bi("Document Type — Switch Order / Sale Estimate / PI", "दस्तावेज़ प्रकार — ऑर्डर / सेल एस्टीमेट / PI बदलें")
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = documentType == OrderDocumentType.ORDER,
                                    enabled = allowSwitchToOrder,
                                    onClick = {
                                        if (allowSwitchToOrder) switchDocumentType(OrderDocumentType.ORDER)
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text(OrderDocumentType.ORDER.localizedLabel(lang), maxLines = 1) },
                                    modifier = Modifier.testTag("create_type_order")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = isEstimate,
                                    enabled = allowSwitchToEstimate,
                                    onClick = {
                                        if (allowSwitchToEstimate) switchDocumentType(OrderDocumentType.ESTIMATE)
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Filled.RequestQuote, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text(OrderDocumentType.ESTIMATE.localizedLabel(lang), maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = semantic.estimateContainer,
                                        selectedLabelColor = semantic.estimate,
                                        selectedLeadingIconColor = semantic.estimate
                                    ),
                                    modifier = Modifier.testTag("create_type_estimate")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = isPurchaseOrder,
                                    enabled = allowSwitchToPurchase,
                                    onClick = {
                                        if (allowSwitchToPurchase) switchDocumentType(OrderDocumentType.PURCHASE_ORDER)
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Filled.ShoppingBag, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text(OrderDocumentType.PURCHASE_ORDER.localizedLabel(lang), maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = semantic.purchaseContainer,
                                        selectedLabelColor = semantic.purchase,
                                        selectedLeadingIconColor = semantic.purchase
                                    ),
                                    modifier = Modifier.testTag("create_type_purchase")
                                )
                            }
                        }
                    }

                    // 3-Firm Selector (BD Enterprises / Sharda Sales Corporation / Shree Narayan Group)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = bi("Select Firm", "फर्म चुनें"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_order_firm_row"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(BusinessFirm.entries, key = { it.id }) { firm ->
                                FilterChip(
                                    selected = selectedFirm == firm,
                                    onClick = { onSelectFirm(firm) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Business,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    label = { Text("${firm.shortCode} • ${firm.defaultName}", maxLines = 1) },
                                    modifier = Modifier.testTag("create_order_firm_${firm.id}")
                                )
                            }
                        }
                    }

                    // Compact Small Box for Order / Invoice # and Date right below Firm Name
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = orderNumber,
                                onValueChange = {
                                    userEditedOrderNumber = true
                                    orderNumber = it.take(40)
                                },
                                label = {
                                    Text(
                                        when (documentType) {
                                            OrderDocumentType.ESTIMATE -> bi("Estimate #", "एस्टीमेट नं.")
                                            OrderDocumentType.PURCHASE_ORDER -> bi("PI #", "PI नं.")
                                            OrderDocumentType.DELIVERY_NOTE -> bi("DN #", "DN नं.")
                                            OrderDocumentType.ORDER -> bi("Order / Invoice #", "ऑर्डर / बिल नं.")
                                        },
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("order_number_input")
                            )
                            Surface(
                                onClick = { showDatePicker = true },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("order_date_picker_box")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CalendarToday,
                                        contentDescription = bi("Select Date", "तारीख चुनें"),
                                        tint = docAccentColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = BdEntFormatter.formatDateTime(orderDateMillis),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (isReturningOrderToEstimate) {
                        Surface(
                            color = semantic.estimateContainer.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, semantic.estimate.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = bi(
                                    "Returning Order $originalOrderNumber back to Sale Estimate ($orderNumber). Tap the button below to save.",
                                    "ऑर्डर $originalOrderNumber को वापस सेल एस्टीमेट ($orderNumber) में बदला जा रहा है। सेव करने के लिए नीचे बटन पर टैप करें।"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = semantic.estimate,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    } else if (isReturningOrderToPi) {
                        Surface(
                            color = semantic.purchaseContainer.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, semantic.purchase.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = bi(
                                    "Returning Order $originalOrderNumber back to Pending PI ($orderNumber). Tap the button below to save.",
                                    "ऑर्डर $originalOrderNumber को वापस पेंडिंग PI ($orderNumber) में बदला जा रहा है। सेव करने के लिए नीचे बटन पर टैप करें।"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = semantic.purchase,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    } else if (isEstimate) {
                        Surface(
                            color = semantic.estimateContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, semantic.estimate.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = bi(
                                    "Sale Estimate mode — Share quotation first and convert to a Sale Order anytime.",
                                    "सेल एस्टीमेट मोड — पहले कोटेशन शेयर करें और कभी भी सेल ऑर्डर में बदलें।"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.estimate,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    } else if (isPurchaseOrder) {
                        Surface(
                            color = semantic.purchaseContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, semantic.purchase.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = bi(
                                    "PI mode — Create supplier PI with GST, transport & pending items tracking.",
                                    "PI मोड — GST, ट्रांसपोर्ट और पेंडिंग आइटम ट्रैकिंग के साथ सप्लायर PI बनाएं।"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.purchase,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // Order / Estimate Header: Party, #, Date, Location, Status
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when (documentType) {
                                    OrderDocumentType.ESTIMATE -> bi("Estimate Details", "एस्टीमेट विवरण")
                                    OrderDocumentType.PURCHASE_ORDER -> bi("PI Details", "PI विवरण")
                                    OrderDocumentType.DELIVERY_NOTE -> bi("Delivery Note Details", "डिलीवरी नोट विवरण")
                                    OrderDocumentType.ORDER -> bi("Order Details", "ऑर्डर विवरण")
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(onClick = onQuickAddParty) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(bi("New Party", "नई पार्टी"))
                            }
                        }

                        if (parties.isEmpty()) {
                            Surface(
                                color = semantic.warningContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = bi(
                                            "Add a party first to assign this ${documentType.label.lowercase(Locale.ROOT)}.",
                                            "इस ${documentType.localizedLabel(lang)} के लिए पहले एक पार्टी जोड़ें।"
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.warning,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = onQuickAddParty) { Text(bi("+ Add", "+ जोड़ें")) }
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = selectedParty?.name ?: "",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = {
                                        Text(
                                            if (isPurchaseOrder) {
                                                bi("Party Name / Supplier *", "पार्टी का नाम / सप्लायर *")
                                            } else {
                                                bi("Party Name *", "पार्टी का नाम *")
                                            }
                                        )
                                    },
                                    placeholder = {
                                        Text(bi("Tap to search & select party", "पार्टी खोजें और चुनें"))
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    supportingText = selectedParty?.let { party ->
                                        val meta = listOfNotNull(
                                            party.mobile.takeIf { it.isNotBlank() },
                                            party.city.takeIf { it.isNotBlank() },
                                            party.transportName.takeIf { it.isNotBlank() }?.let { biText(lang, "Transport: $it", "ट्रांसपोर्ट: $it") }
                                        ).joinToString(" • ")
                                        if (meta.isNotBlank()) {
                                            { Text(meta, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                        } else {
                                            null
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Search,
                                            contentDescription = null,
                                            tint = docAccentColor
                                        )
                                    },
                                    trailingIcon = {
                                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = bi("Search and select party", "पार्टी चुनें"))
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("order_party_selector")
                                )
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .clickable { showPartyPicker = true }
                                )
                            }
                            selectedParty?.let { party ->
                                val partyGst = BdEntFormatter.extractGstNumber(party.gstOrAddress)
                                val hasGst = partyGst.isNotEmpty()
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (hasGst) semantic.success.copy(alpha = 0.10f) else Color(0xFFFFF3E0),
                                    border = BorderStroke(
                                        1.dp,
                                        if (hasGst) semantic.success.copy(alpha = 0.35f) else Color(0xFFF59E0B).copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("order_party_gst_status")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (hasGst) {
                                                bi("GSTIN: $partyGst", "GSTIN: $partyGst")
                                            } else {
                                                bi("GST Not Available", "GST उपलब्ध नहीं (GST Not Available)")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (hasGst) semantic.success else Color(0xFFB45309)
                                        )
                                    }
                                }
                            }
                        }

                        // Location Group (Hidden for Sale Estimates — warehouse is assigned item-wise after creating the estimate)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!isEstimate) {
                                Text(
                                    text = bi("Location Group *", "लोकेशन ग्रुप *"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (availableLocationGroups.isEmpty()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = bi(
                                                "No location group access assigned. Ask your Admin to enable at least one location in Team settings.",
                                                "कोई लोकेशन ग्रुप एक्सेस नहीं दिया गया है। अपने एडमिन से टीम सेटिंग्स में कम से कम एक लोकेशन चालू करने को कहें।"
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                } else {
                                    val theme = LocalAppThemePreset.current
                                    val isDark = semantic.isDark
                                    val tileCardTop = if (isDark) theme.darkCardTop else Color(0xFFFFFFFF)
                                    val tileCardBottom = if (isDark) theme.darkCardBottom else theme.lightCardBottom
                                    val tileBorderColor = if (isDark) theme.darkCardBorder else theme.lightCardBorder
                                    val tileShadowColor = if (isDark) Color(0x55000000) else theme.primary.copy(alpha = 0.16f)

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("order_location_group_tiles_row"),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        availableLocationGroups.forEach { group ->
                                            val isSelected = selectedLocationGroup == group
                                            val (line1, line2) = when (group) {
                                                OrderLocationGroup.LOCAL_INDORE -> biText(lang, "Warehouse", "वेयरहाउस") to biText(lang, "local", "लोकल")
                                                OrderLocationGroup.OUT_OF_INDORE -> biText(lang, "Warehouse", "वेयरहाउस") to biText(lang, "outside", "आउटसाइड")
                                                OrderLocationGroup.SHOP_ORDER -> biText(lang, "Counter", "काउंटर") to biText(lang, "local", "लोकल")
                                                OrderLocationGroup.COUNTER_OUTSIDE -> biText(lang, "Counter", "काउंटर") to biText(lang, "outside", "आउटसाइड")
                                            }
                                            val groupIcon = when (group) {
                                                OrderLocationGroup.LOCAL_INDORE -> Icons.Filled.Warehouse
                                                OrderLocationGroup.OUT_OF_INDORE -> Icons.Filled.LocalShipping
                                                OrderLocationGroup.SHOP_ORDER -> Icons.Filled.Storefront
                                                OrderLocationGroup.COUNTER_OUTSIDE -> Icons.Filled.Public
                                            }
                                            val locationAccent = when (group) {
                                                OrderLocationGroup.LOCAL_INDORE -> Color(0xFF2563EB)
                                                OrderLocationGroup.OUT_OF_INDORE -> Color(0xFFF97316)
                                                OrderLocationGroup.SHOP_ORDER -> Color(0xFF10B981)
                                                OrderLocationGroup.COUNTER_OUTSIDE -> Color(0xFF8B5CF6)
                                            }
                                            val locationIconTint = when (group) {
                                                OrderLocationGroup.LOCAL_INDORE -> if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
                                                OrderLocationGroup.OUT_OF_INDORE -> if (isDark) Color(0xFFFB923C) else Color(0xFFEA580C)
                                                OrderLocationGroup.SHOP_ORDER -> if (isDark) Color(0xFF34D399) else Color(0xFF059669)
                                                OrderLocationGroup.COUNTER_OUTSIDE -> if (isDark) Color(0xFFA78BFA) else Color(0xFF7C3AED)
                                            }
                                            val tileShape = RoundedCornerShape(18.dp)
                                            val tileBgBrush = if (isSelected) {
                                                Brush.verticalGradient(
                                                    listOf(
                                                        locationAccent.copy(alpha = if (isDark) 0.24f else 0.12f),
                                                        locationAccent.copy(alpha = if (isDark) 0.14f else 0.05f)
                                                    )
                                                )
                                            } else {
                                                Brush.verticalGradient(listOf(tileCardTop, tileCardBottom))
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .shadow(
                                                        elevation = if (isSelected) 6.dp else 3.dp,
                                                        shape = tileShape,
                                                        ambientColor = if (isSelected) locationAccent.copy(alpha = 0.28f) else tileShadowColor,
                                                        spotColor = if (isSelected) locationAccent.copy(alpha = 0.28f) else tileShadowColor
                                                    )
                                                    .clip(tileShape)
                                                    .background(tileBgBrush)
                                                    .border(
                                                        width = if (isSelected) 1.8.dp else 1.dp,
                                                        color = if (isSelected) locationAccent else tileBorderColor,
                                                        shape = tileShape
                                                    )
                                                    .clickable {
                                                        selectedLocationGroup = group
                                                        locationStatusMessage = null
                                                    }
                                                    .testTag("order_loc_group_${group.name.lowercase(Locale.ROOT)}")
                                            ) {
                                                if (isSelected) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .padding(top = 5.dp, end = 5.dp)
                                                            .size(17.dp)
                                                            .clip(CircleShape)
                                                            .background(locationAccent)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Check,
                                                            contentDescription = null,
                                                            tint = Color.White,
                                                            modifier = Modifier.size(11.dp)
                                                        )
                                                    }
                                                }
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 3.dp, vertical = 10.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .size(38.dp)
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .background(
                                                                locationAccent.copy(
                                                                    alpha = if (isSelected) {
                                                                        if (isDark) 0.34f else 0.20f
                                                                    } else {
                                                                        if (isDark) 0.22f else 0.13f
                                                                    }
                                                                )
                                                            )
                                                    ) {
                                                        Icon(
                                                            imageVector = groupIcon,
                                                            contentDescription = "$line1 $line2",
                                                            tint = locationIconTint,
                                                            modifier = Modifier.size(21.dp)
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = line1,
                                                        color = if (isSelected) locationIconTint else (if (isDark) theme.darkInk else theme.lightInk),
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        textAlign = TextAlign.Center,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = line2,
                                                        color = if (isSelected) locationIconTint.copy(alpha = 0.90f) else (if (isDark) theme.darkSubInk else theme.lightSubInk),
                                                        fontSize = 10.5.sp,
                                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                        textAlign = TextAlign.Center,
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

                            // Pure Party Address Field (completely separate from Warehouse)
                            OutlinedTextField(
                                value = partyAddressInput,
                                onValueChange = {
                                    partyAddressInput = it.take(200)
                                    locationStatusMessage = null
                                },
                                label = {
                                    Text(bi("Party Address", "पार्टी का पता"))
                                },
                                placeholder = {
                                    Text(bi("Enter party address only", "केवल पार्टी का पता लिखें"))
                                },
                                shape = RoundedCornerShape(14.dp),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                trailingIcon = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (partyAddressInput.isNotEmpty()) {
                                            IconButton(
                                                onClick = { partyAddressInput = "" },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = bi("Clear party address", "पता हटाएं"),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        if (isDetectingLocation) {
                                            CircularProgressIndicator(
                                                strokeWidth = 2.dp,
                                                modifier = Modifier
                                                    .padding(end = 10.dp)
                                                    .size(20.dp)
                                            )
                                        } else {
                                            IconButton(
                                                onClick = {
                                                    if (DeviceLocationHelper.hasLocationPermission(context)) {
                                                        triggerGpsLookup()
                                                    } else {
                                                        locationPermissionLauncher.launch(
                                                            arrayOf(
                                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                                            )
                                                        )
                                                    }
                                                },
                                                modifier = Modifier.testTag("order_use_gps_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.MyLocation,
                                                    contentDescription = stringResource(R.string.cd_detect_gps_location),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("order_location_input")
                            )

                            if (locationStatusMessage != null) {
                                Text(
                                    text = locationStatusMessage ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            val savedPartyAddr = resolveSavedPartyAddress(selectedParty)
                            if (savedPartyAddr.isNotBlank() && !partyAddressInput.trim().equals(savedPartyAddr, ignoreCase = true)) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    item {
                                        FilterChip(
                                            selected = false,
                                            onClick = { partyAddressInput = savedPartyAddr.take(200) },
                                            label = { Text(bi("Fill Saved Party Address", "सेव पार्टी पता भरें"), maxLines = 1) }
                                        )
                                    }
                                }
                            }

                            // Party Mobile Number Field directly on Order
                            OutlinedTextField(
                                value = partyMobileInput,
                                onValueChange = { raw ->
                                    partyMobileInput = raw.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }.take(20)
                                },
                                label = {
                                    Text(bi("Party Mobile Number", "पार्टी मोबाइल नंबर"))
                                },
                                placeholder = {
                                    Text(bi("Enter mobile number", "मोबाइल नंबर लिखें"))
                                },
                                shape = RoundedCornerShape(14.dp),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Phone,
                                        contentDescription = null,
                                        tint = Color(0xFF0F766E)
                                    )
                                },
                                trailingIcon = {
                                    if (partyMobileInput.isNotEmpty()) {
                                        IconButton(
                                            onClick = { partyMobileInput = "" },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = bi("Clear mobile number", "मोबाइल नंबर हटाएं"),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("order_party_mobile_input")
                            )
                        }

                        // Transport Name (Optional, auto-filled from Party if configured)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = transportName,
                                onValueChange = { transportName = it.take(120) },
                                label = { Text(stringResource(R.string.transport_label)) },
                                placeholder = { Text(stringResource(R.string.transport_placeholder)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.LocalShipping,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                trailingIcon = {
                                    if (transportName.isNotEmpty()) {
                                        IconButton(onClick = { transportName = "" }) {
                                            Icon(Icons.Filled.Close, contentDescription = "Clear transport")
                                        }
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("order_transport_input")
                            )
                            if (quickTransports.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(quickTransports) { tr ->
                                        FilterChip(
                                            selected = transportName.trim().equals(tr, ignoreCase = true),
                                            onClick = { transportName = tr },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Filled.LocalShipping,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            },
                                            label = { Text(tr, maxLines = 1) }
                                        )
                                    }
                                }
                            }
                        }

                    }
                }
            }

            // Optional GST Billing Option Card (No GST | CGST+SGST | IGST + Item GST % & Slab Chips)
            item(key = "create_order_gst_billing_option_card") {
                val gstCardBg = Color(0xFFFFF5EB)
                val gstCardBorder = Color(0xFFF6C296)
                val gstTitleColor = Color(0xFF0F4C5C)
                val gstSelectedFill = Color(0xFFFFE4C4)
                val gstSelectedText = Color(0xFF7C2D12)
                val gstSegmentBorder = Color(0xFFD6E4F0)
                val gstSlabs = remember { listOf(0, 5, 12, 18, 28) }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = gstCardBg,
                    border = BorderStroke(1.2.dp, gstCardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_gst_billing_option_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = bi("GST Billing Option", "GST बिलिंग विकल्प"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = gstTitleColor
                        )

                        // Segmented 3-Way Toggle: No GST | CGST+SGST | IGST
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, gstSegmentBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                val segments = listOf(
                                    CreateOrderGstMode.NO_GST to bi("No GST", "बिना GST"),
                                    CreateOrderGstMode.CGST_SGST to "CGST+SGST",
                                    CreateOrderGstMode.IGST to "IGST"
                                )
                                segments.forEachIndexed { idx, (mode, label) ->
                                    val isSelected = gstBillingMode == mode
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxSize()
                                            .background(if (isSelected) gstSelectedFill else Color.Transparent)
                                            .clickable {
                                                gstBillingMode = mode
                                                if (mode == CreateOrderGstMode.NO_GST) {
                                                    selectedOrderGstSlab = 0
                                                    for (i in draftItems.indices) {
                                                        draftItems[i] = draftItems[i].copy(gstPercentText = "")
                                                    }
                                                } else {
                                                    if (selectedOrderGstSlab == 0) {
                                                        selectedOrderGstSlab = null
                                                    }
                                                    val slab = selectedOrderGstSlab
                                                    if (slab != null && slab > 0) {
                                                        for (i in draftItems.indices) {
                                                            draftItems[i] = draftItems[i].copy(gstPercentText = slab.toString())
                                                        }
                                                    } else if (draftItems.all { it.gstPercent <= 0.0 }) {
                                                        for (i in draftItems.indices) {
                                                            val defPct = draftItems[i].product.gstPercent
                                                            if (defPct > 0.0) {
                                                                draftItems[i] = draftItems[i].copy(
                                                                    gstPercentText = BdEntFormatter.formatQty(defPct)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            .testTag("gst_mode_${mode.name.lowercase(Locale.ROOT)}")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = null,
                                                    tint = gstSelectedText,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) gstSelectedText else Color(0xFF1F2937),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (idx < segments.lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .width(1.dp)
                                                .fillMaxSize()
                                                .background(gstSegmentBorder)
                                        )
                                    }
                                }
                            }
                        }

                        // Row 2: Item GST % pill + 0% | 5% | 12% | 18% | 28%
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item(key = "gst_item_wise_pill") {
                                val isItemWiseSelected = gstBillingMode != CreateOrderGstMode.NO_GST && selectedOrderGstSlab == null
                                Surface(
                                    onClick = {
                                        selectedOrderGstSlab = null
                                        if (gstBillingMode == CreateOrderGstMode.NO_GST) {
                                            gstBillingMode = CreateOrderGstMode.CGST_SGST
                                        }
                                        for (i in draftItems.indices) {
                                            val defPct = draftItems[i].product.gstPercent
                                            if (draftItems[i].gstPercent <= 0.0 && defPct > 0.0) {
                                                draftItems[i] = draftItems[i].copy(
                                                    gstPercentText = BdEntFormatter.formatQty(defPct)
                                                )
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isItemWiseSelected) gstSelectedFill else Color.White,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isItemWiseSelected) gstCardBorder else gstSegmentBorder
                                    ),
                                    modifier = Modifier.testTag("order_gst_item_wise_chip")
                                ) {
                                    Text(
                                        text = bi("Item GST %", "आइटम GST %"),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isItemWiseSelected) gstSelectedText else Color(0xFF475569),
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                    )
                                }
                            }
                            items(gstSlabs) { slab ->
                                val isSlabSelected = (slab == 0 && gstBillingMode == CreateOrderGstMode.NO_GST) ||
                                    (slab > 0 && gstBillingMode != CreateOrderGstMode.NO_GST && (
                                        selectedOrderGstSlab == slab ||
                                            (selectedOrderGstSlab == null && uniformItemGstPercent != null &&
                                                kotlin.math.abs(uniformItemGstPercent - slab.toDouble()) < 0.001)
                                        ))
                                Surface(
                                    onClick = {
                                        selectedOrderGstSlab = slab
                                        if (slab == 0) {
                                            gstBillingMode = CreateOrderGstMode.NO_GST
                                            for (i in draftItems.indices) {
                                                draftItems[i] = draftItems[i].copy(gstPercentText = "")
                                            }
                                        } else {
                                            if (gstBillingMode == CreateOrderGstMode.NO_GST) {
                                                gstBillingMode = CreateOrderGstMode.CGST_SGST
                                            }
                                            val textVal = slab.toString()
                                            for (i in draftItems.indices) {
                                                draftItems[i] = draftItems[i].copy(gstPercentText = textVal)
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSlabSelected) gstSelectedFill else Color.White,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSlabSelected) gstCardBorder else gstSegmentBorder
                                    ),
                                    modifier = Modifier.testTag("order_gst_top_slab_$slab")
                                ) {
                                    Text(
                                        text = "$slab%",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isSlabSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSlabSelected) gstSelectedText else Color(0xFF475569),
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Line Items Section Header (Single clean Add Items card below — duplicate top button removed)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when (documentType) {
                            OrderDocumentType.ESTIMATE -> bi("Estimate Items", "एस्टीमेट आइटम")
                            OrderDocumentType.PURCHASE_ORDER -> bi("PI Items", "PI आइटम")
                            OrderDocumentType.DELIVERY_NOTE -> bi("Delivery Note Items", "डिलीवरी नोट आइटम")
                            OrderDocumentType.ORDER -> bi("Order Items", "ऑर्डर आइटम")
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = docContainerColor
                    ) {
                        Text(
                            text = bi("${draftItems.size} ${if (draftItems.size == 1) "item" else "items"}", "${draftItems.size} आइटम"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (documentType == OrderDocumentType.ORDER) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                docAccentColor
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (draftItems.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showProductPicker = true }
                            .testTag("empty_add_order_item_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF1A1A1A),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = stringResource(R.string.action_add_item),
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            Text(
                                text = bi("Tap here to add items", "आइटम जोड़ने के लिए यहाँ टैप करें"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = if (isPurchaseOrder) {
                                    bi("Item purchase rate auto-fills when selected.", "चुनने पर आइटम की खरीद दर अपने-आप भर जाएगी।")
                                } else {
                                    bi("Item selling rate auto-fills when selected.", "चुनने पर आइटम की बिक्री दर अपने-आप भर जाएगी।")
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(draftItems, key = { _, it -> it.uid }) { index, line ->
                    val itemNumber = index + 1
                    val effectiveLineGst = if (gstBillingMode == CreateOrderGstMode.NO_GST) 0.0 else line.gstPercent
                    val lineTaxable = line.lineTotal * discountRatio
                    val lineGstAmt = lineTaxable * (effectiveLineGst / 100.0)
                    val lineDisplayTotal = lineTaxable + lineGstAmt
                    val formattedLineTotal = BdEntFormatter.formatInr(
                        lineDisplayTotal,
                        showDecimals = lineDisplayTotal % 1.0 != 0.0
                    )

                    val screenshotUnitOrder = remember(line.unit) {
                        val baseUnits = listOf(
                            "kg", "bag", "drum", "bottle", "cane",
                            "box", "pcs", "pkt", "ltr", "gm", "jar", "tin", "ctn", "set", "case"
                        )
                        val extras = ITEM_UNIT_PRESETS.filter { preset ->
                            baseUnits.none { it.equals(preset, ignoreCase = true) }
                        }
                        val merged = baseUnits + extras
                        if (line.unit.isNotBlank() && merged.none { it.equals(line.unit, ignoreCase = true) }) {
                            merged + line.unit
                        } else {
                            merged
                        }
                    }
                    val itemGstSlabs = remember { listOf(0, 5, 12, 18, 28) }
                    val cleanFieldColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF0077A8),
                        unfocusedBorderColor = Color(0xFFCBD5E1),
                        focusedLabelColor = Color(0xFF0077A8),
                        unfocusedLabelColor = Color(0xFF475569),
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        cursorColor = Color(0xFF0077A8)
                    )

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFD6E6F2)),
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = tween(durationMillis = 260),
                                placementSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                fadeOutSpec = tween(durationMillis = 200)
                            )
                            .animateContentSize(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                            .testTag("draft_line_item_card_${line.uid}")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Top Row: Numbered Badge (1, 2, 3...) + Item Name & Subtitle on Left | Animated Orange Total + Red Delete on Right
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFFE0F2FE),
                                        border = BorderStroke(1.dp, Color(0xFF93C5FD)),
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(28.dp)
                                            .testTag("draft_line_item_number_${line.uid}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            AnimatedContent(
                                                targetState = itemNumber,
                                                transitionSpec = {
                                                    (fadeIn(tween(180)) + scaleIn(initialScale = 0.8f, animationSpec = tween(180)))
                                                        .togetherWith(fadeOut(tween(140)) + scaleOut(targetScale = 0.8f, animationSpec = tween(140)))
                                                },
                                                label = "item_number_badge"
                                            ) { num ->
                                                Text(
                                                    text = num.toString(),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF006491)
                                                )
                                            }
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = line.product.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = Color(0xFF1E293B),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val rateLabel = BdEntFormatter.formatQty(line.rate)
                                        val gstLabel = BdEntFormatter.formatQty(effectiveLineGst)
                                        Text(
                                            text = "₹$rateLabel / ${line.unit} · GST $gstLabel%",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color(0xFF475569),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    AnimatedContent(
                                        targetState = formattedLineTotal,
                                        transitionSpec = {
                                            (fadeIn(tween(180)) + slideInVertically(tween(180)) { -it / 3 })
                                                .togetherWith(fadeOut(tween(140)) + slideOutVertically(tween(140)) { it / 3 })
                                        },
                                        label = "line_total_amount"
                                    ) { totalLabel ->
                                        Text(
                                            text = totalLabel,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFD96518),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { draftItems.removeAll { it.uid == line.uid } },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("remove_draft_item_${line.uid}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Remove item",
                                            tint = Color(0xFFC62828),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }

                            // Preserve Edit-mode item delivery status & Sent Qty controls when editing an active order
                            if (isEditing && !isEstimate && canDeliverOrder) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val draftStatusChoices = listOf(
                                        Triple(OrderStatus.PENDING, bi("Pending", "पेंडिंग"), semantic.danger),
                                        Triple(OrderStatus.DISPATCHED, bi("Dispatch", "डिस्पैच"), semantic.warning),
                                        Triple(OrderStatus.DELIVERED, bi("Delivered", "डिलीवर"), semantic.success),
                                        Triple(OrderStatus.NOT_STOCK, bi("Not Stock", "स्टॉक नहीं"), IosPalette.SystemPurple)
                                    )
                                    val currentLineStatus = when {
                                        line.delivered -> OrderStatus.DELIVERED
                                        line.notStock -> OrderStatus.NOT_STOCK
                                        line.dispatched -> OrderStatus.DISPATCHED
                                        else -> OrderStatus.PENDING
                                    }
                                    draftStatusChoices.forEach { (st, lbl, _) ->
                                        val active = currentLineStatus == st
                                        BlinkingStatusPillButton(
                                            status = st,
                                            label = lbl,
                                            selected = active,
                                            shape = RoundedCornerShape(10.dp),
                                            onClick = {
                                                val idx = draftItems.indexOfFirst { it.uid == line.uid }
                                                if (idx >= 0) {
                                                    draftItems[idx] = when (st) {
                                                        OrderStatus.DELIVERED -> line.copy(
                                                            delivered = true,
                                                            deliveredQty = line.qty,
                                                            dispatched = false,
                                                            notStock = false
                                                        )
                                                        OrderStatus.DISPATCHED -> line.copy(
                                                            delivered = false,
                                                            deliveredQty = 0.0,
                                                            dispatched = true,
                                                            notStock = false
                                                        )
                                                        OrderStatus.NOT_STOCK -> line.copy(
                                                            delivered = false,
                                                            deliveredQty = 0.0,
                                                            dispatched = false,
                                                            notStock = true
                                                        )
                                                        else -> line.copy(
                                                            delivered = false,
                                                            deliveredQty = if (line.deliveredQty > 0.0 && line.deliveredQty < line.qty - 0.0001) {
                                                                line.deliveredQty
                                                            } else {
                                                                0.0
                                                            },
                                                            dispatched = false,
                                                            notStock = false
                                                        )
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(34.dp)
                                                .testTag("draft_item_status_${line.uid}_${st.name.lowercase()}")
                                        )
                                    }
                                }
                                val currentSentQty = if (line.delivered) line.qty else line.deliveredQty.coerceIn(0.0, line.qty)
                                val currentRemainingPend = maxOf(0.0, line.qty - currentSentQty)
                                var sentQtyText by remember(line.uid) { mutableStateOf(BdEntFormatter.formatQty(currentSentQty)) }
                                LaunchedEffect(currentSentQty) {
                                    val parsedText = sentQtyText.toDoubleOrNull()
                                    if (sentQtyText.isEmpty() && currentSentQty <= 0.0001) {
                                        // Keep empty while user types new Sent Qty
                                    } else if (parsedText == null || kotlin.math.abs(parsedText - currentSentQty) > 0.0001) {
                                        sentQtyText = BdEntFormatter.formatQty(currentSentQty)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = sentQtyText,
                                        onValueChange = { raw ->
                                            val filtered = raw.filter { it.isDigit() || it == '.' }
                                            if (filtered.count { it == '.' } <= 1) {
                                                val limited = filtered.take(8)
                                                sentQtyText = limited
                                                val parsedSent = (limited.toDoubleOrNull() ?: 0.0).coerceIn(0.0, line.qty)
                                                val isFull = line.qty > 0.0 && parsedSent >= line.qty - 0.0001
                                                val idx = draftItems.indexOfFirst { it.uid == line.uid }
                                                if (idx >= 0) {
                                                    draftItems[idx] = line.copy(
                                                        delivered = isFull,
                                                        deliveredQty = if (isFull) line.qty else parsedSent,
                                                        dispatched = if (isFull || parsedSent > 0.0001) false else line.dispatched,
                                                        notStock = if (isFull || parsedSent > 0.0001) false else line.notStock
                                                    )
                                                }
                                            }
                                        },
                                        label = { Text(bi("Sent Qty (${line.unit})", "गया (${line.unit})")) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        textStyle = MaterialTheme.typography.bodySmall,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = cleanFieldColors,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("draft_item_sent_qty_${line.uid}")
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (currentRemainingPend > 0.0001) Color(0xFFFFF3E0) else semantic.success.copy(alpha = 0.12f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (currentRemainingPend > 0.0001) Color(0xFFF59E0B).copy(alpha = 0.55f) else semantic.success.copy(alpha = 0.40f)
                                        ),
                                        modifier = Modifier.weight(1.1f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(1.dp)
                                        ) {
                                            Text(
                                                text = bi("Remaining Pending", "बाकी पेंडिंग"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (currentRemainingPend > 0.0001) Color(0xFFB45309) else semantic.success
                                            )
                                            Text(
                                                text = "${BdEntFormatter.formatQty(currentRemainingPend)} ${line.unit}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (currentRemainingPend > 0.0001) Color(0xFFB45309) else semantic.success
                                            )
                                        }
                                    }
                                }
                            }

                            // Qty (Unit) & Rate (₹) Side-by-Side Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = line.quantityText,
                                    onValueChange = { raw ->
                                        val filtered = raw.filter { it.isDigit() || it == '.' }
                                        if (filtered.count { it == '.' } <= 1) {
                                            val limited = filtered.take(9)
                                            val idx = draftItems.indexOfFirst { it.uid == line.uid }
                                            if (idx >= 0) {
                                                val nextQty = limited.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                                val nextDeliveredQty = if (line.delivered) nextQty else line.deliveredQty.coerceIn(0.0, nextQty)
                                                val nextDelivered = line.delivered || (nextQty > 0.0 && nextDeliveredQty >= nextQty - 0.0001)
                                                draftItems[idx] = line.copy(
                                                    quantityText = limited,
                                                    delivered = nextDelivered,
                                                    deliveredQty = if (nextDelivered) nextQty else nextDeliveredQty
                                                )
                                            }
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = bi("Qty (${line.unit})", "मात्रा (${line.unit})"),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    placeholder = { Text("0") },
                                    suffix = {
                                        Text(
                                            text = line.unit,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color(0xFF64748B)
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = cleanFieldColors,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("line_item_qty_input_${line.uid}")
                                )
                                OutlinedTextField(
                                    value = line.unitPriceText,
                                    onValueChange = { raw ->
                                        val filtered = raw.filter { it.isDigit() || it == '.' }
                                        if (filtered.count { it == '.' } <= 1) {
                                            val idx = draftItems.indexOfFirst { it.uid == line.uid }
                                            if (idx >= 0) {
                                                draftItems[idx] = line.copy(unitPriceText = filtered.take(10))
                                            }
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = bi("Rate (₹)", "दर (₹)"),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    placeholder = { Text("0") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = cleanFieldColors,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("line_item_rate_input_${line.uid}")
                                )
                            }

                            // Unit Pill Selector (kg, bag, drum, bottle, cane, box, pcs...) with Spring Animations
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = bi("Unit", "इकाई"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF334155)
                                )
                                LazyRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("line_item_unit_selector_${line.uid}"),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    items(screenshotUnitOrder, key = { "u_${line.uid}_$it" }) { unitOption ->
                                        val isUnitSelected = line.unit.equals(unitOption, ignoreCase = true)
                                        val pillBg by animateColorAsState(
                                            targetValue = if (isUnitSelected) Color(0xFFE0F2FE) else Color.White,
                                            animationSpec = tween(180),
                                            label = "unit_bg"
                                        )
                                        val pillBorder by animateColorAsState(
                                            targetValue = if (isUnitSelected) Color(0xFF0077A8) else Color(0xFFCBD5E1),
                                            animationSpec = tween(180),
                                            label = "unit_border"
                                        )
                                        val pillText by animateColorAsState(
                                            targetValue = if (isUnitSelected) Color(0xFF006491) else Color(0xFF334155),
                                            animationSpec = tween(180),
                                            label = "unit_text"
                                        )
                                        val pillScale by animateFloatAsState(
                                            targetValue = if (isUnitSelected) 1.04f else 1f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            ),
                                            label = "unit_scale"
                                        )
                                        Surface(
                                            onClick = {
                                                val idx = draftItems.indexOfFirst { it.uid == line.uid }
                                                if (idx >= 0) draftItems[idx] = line.copy(unit = unitOption)
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            color = pillBg,
                                            border = BorderStroke(
                                                width = if (isUnitSelected) 1.25.dp else 1.dp,
                                                color = pillBorder
                                            ),
                                            modifier = Modifier
                                                .graphicsLayer {
                                                    scaleX = pillScale
                                                    scaleY = pillScale
                                                }
                                                .heightIn(min = 38.dp)
                                                .testTag("line_item_unit_chip_${line.uid}_${unitOption.lowercase()}")
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp)
                                            ) {
                                                Text(
                                                    text = unitOption,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (isUnitSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = pillText
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // GST: 0% 5% 12% 18% 28% Full-Fit Animated Pill Row (zero clipping)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "GST:",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF334155)
                                )
                                itemGstSlabs.forEach { slab ->
                                    val isSelected = (slab == 0 && effectiveLineGst == 0.0) ||
                                        (slab > 0 && kotlin.math.abs(effectiveLineGst - slab.toDouble()) < 0.001)
                                    val gstBg by animateColorAsState(
                                        targetValue = if (isSelected) Color(0xFFFFE4C4) else Color.White,
                                        animationSpec = tween(180),
                                        label = "gst_bg"
                                    )
                                    val gstBorder by animateColorAsState(
                                        targetValue = if (isSelected) Color(0xFFFFC78A) else Color(0xFFCBD5E1),
                                        animationSpec = tween(180),
                                        label = "gst_border"
                                    )
                                    val gstText by animateColorAsState(
                                        targetValue = if (isSelected) Color(0xFFD96518) else Color(0xFF334155),
                                        animationSpec = tween(180),
                                        label = "gst_text"
                                    )
                                    val gstScale by animateFloatAsState(
                                        targetValue = if (isSelected) 1.05f else 1f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        ),
                                        label = "gst_scale"
                                    )
                                    Surface(
                                        onClick = {
                                            val idx = draftItems.indexOfFirst { it.uid == line.uid }
                                            if (idx >= 0) {
                                                if (slab > 0 && gstBillingMode == CreateOrderGstMode.NO_GST) {
                                                    gstBillingMode = CreateOrderGstMode.CGST_SGST
                                                }
                                                selectedOrderGstSlab = null
                                                draftItems[idx] = line.copy(
                                                    gstPercentText = if (slab == 0) "" else slab.toString()
                                                )
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        color = gstBg,
                                        border = BorderStroke(1.dp, gstBorder),
                                        modifier = Modifier
                                            .weight(1f)
                                            .graphicsLayer {
                                                scaleX = gstScale
                                                scaleY = gstScale
                                            }
                                            .heightIn(min = 38.dp)
                                            .testTag("line_item_gst_chip_${line.uid}_$slab")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = "$slab%",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = gstText,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showProductPicker = true }
                            .testTag("add_more_order_item_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF1A1A1A),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = stringResource(R.string.action_add_more_item),
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = bi("Tap here to add more items", "और आइटम जोड़ने के लिए यहाँ टैप करें"),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isPurchaseOrder) {
                                        bi("Item purchase rate auto-fills when selected.", "चुनने पर आइटम की खरीद दर अपने-आप भर जाएगी।")
                                    } else {
                                        bi("Item selling rate auto-fills when selected.", "चुनने पर आइटम की बिक्री दर अपने-आप भर जाएगी।")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Order Discount (₹) & Freight / Extra (₹) Side-by-Side Row (Screenshot Style)
            item {
                val summaryFieldColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF0077A8),
                    unfocusedBorderColor = Color(0xFFCBD5E1),
                    focusedLabelColor = Color(0xFF0077A8),
                    unfocusedLabelColor = Color(0xFF475569),
                    focusedContainerColor = Color(0xFFF3F9FD),
                    unfocusedContainerColor = Color(0xFFF3F9FD),
                    cursorColor = Color(0xFF0077A8)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = discountText,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() || it == '.' }
                            if (filtered.count { it == '.' } <= 1) {
                                discountText = filtered.take(10)
                            }
                        },
                        label = {
                            Text(
                                text = bi("Order Discount (₹)", "ऑर्डर छूट (₹)"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        colors = summaryFieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("order_discount_input")
                    )
                    OutlinedTextField(
                        value = freightExtraText,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() || it == '.' }
                            if (filtered.count { it == '.' } <= 1) {
                                freightExtraText = filtered.take(10)
                            }
                        },
                        label = {
                            Text(
                                text = bi("Freight / Extra (₹)", "भाड़ा / अतिरिक्त (₹)"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        colors = summaryFieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("order_freight_extra_input")
                    )
                }
            }

            // Pricing Summary, Item-Wise GST Breakdown & Notes Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = when (documentType) {
                                OrderDocumentType.ESTIMATE -> bi("Estimate Summary & GST", "एस्टीमेट सारांश व GST")
                                OrderDocumentType.PURCHASE_ORDER -> bi("PI Summary & GST", "PI सारांश व GST")
                                OrderDocumentType.DELIVERY_NOTE -> bi("Delivery Note Summary & GST", "डिलीवरी नोट सारांश व GST")
                                OrderDocumentType.ORDER -> bi("Order Summary & GST", "ऑर्डर सारांश व GST")
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        // GST Billing Summary Box (Warm Saffron/Peach Card with Item-Wise Slab CGST & SGST Split)
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFFFFF3E6),
                            border = BorderStroke(1.5.dp, Color(0xFFF6C296)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("order_gst_summary_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (totalItemDiscount > 0.0) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = bi("Gross Amount", "कुल राशि (छूट से पहले)"),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color(0xFF4B5563)
                                        )
                                        Text(
                                            text = BdEntFormatter.formatInr(grossSubtotal, showDecimals = grossSubtotal % 1.0 != 0.0),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color(0xFF1F2937)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = bi("Item Discounts", "आइटम छूट"),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = semantic.success
                                        )
                                        Text(
                                            text = "-${BdEntFormatter.formatInr(totalItemDiscount, showDecimals = totalItemDiscount % 1.0 != 0.0)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = semantic.success
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = bi("Items Subtotal", "आइटम उप-योग (Items Subtotal)"),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = Color(0xFF1C1917)
                                    )
                                    Text(
                                        text = BdEntFormatter.formatInr(subtotal, showDecimals = subtotal % 1.0 != 0.0),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = Color(0xFF1C1917)
                                    )
                                }
                                if (discountAmt > 0.0) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = bi("Discount", "छूट"),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = semantic.success
                                        )
                                        Text(
                                            text = "-${BdEntFormatter.formatInr(discountAmt, showDecimals = discountAmt % 1.0 != 0.0)}",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = semantic.success
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = bi("Taxable Value", "कर योग्य मूल्य (Taxable Value)"),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = Color(0xFF1C1917)
                                    )
                                    Text(
                                        text = BdEntFormatter.formatInr(netBase, showDecimals = netBase % 1.0 != 0.0),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = Color(0xFF1C1917)
                                    )
                                }
                                if (gstBillingMode == CreateOrderGstMode.NO_GST) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = bi("GST (No GST Selected)", "GST (बिना GST)"),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = Color(0xFF1E4E5F)
                                        )
                                        Text(
                                            text = BdEntFormatter.formatInr(0.0, showDecimals = false),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = Color(0xFF1E4E5F)
                                        )
                                    }
                                } else if (gstSlabTotals.isEmpty()) {
                                    if (gstBillingMode == CreateOrderGstMode.IGST) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "IGST (0%)",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = Color(0xFF1E4E5F)
                                            )
                                            Text(
                                                text = "+${BdEntFormatter.formatInr(0.0, showDecimals = false)}",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = Color(0xFF1E4E5F)
                                            )
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "CGST (0%)",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = Color(0xFF1E4E5F)
                                            )
                                            Text(
                                                text = "+${BdEntFormatter.formatInr(0.0, showDecimals = false)}",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = Color(0xFF1E4E5F)
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "SGST (0%)",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = Color(0xFF1E4E5F)
                                            )
                                            Text(
                                                text = "+${BdEntFormatter.formatInr(0.0, showDecimals = false)}",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = Color(0xFF1E4E5F)
                                            )
                                        }
                                    }
                                } else {
                                    gstSlabTotals.forEach { (slabRate, slabTax) ->
                                        if (gstBillingMode == CreateOrderGstMode.IGST) {
                                            val rateLabel = BdEntFormatter.formatQty(slabRate)
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "IGST ($rateLabel%)",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = Color(0xFF1E4E5F)
                                                )
                                                Text(
                                                    text = "+${BdEntFormatter.formatInr(slabTax, showDecimals = slabTax % 1.0 != 0.0)}",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = Color(0xFF1E4E5F)
                                                )
                                            }
                                        } else {
                                            val halfLabel = BdEntFormatter.formatQty(slabRate / 2.0)
                                            val slabCgst = slabTax / 2.0
                                            val slabSgst = slabTax - slabCgst
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "CGST ($halfLabel%)",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = Color(0xFF1E4E5F)
                                                )
                                                Text(
                                                    text = "+${BdEntFormatter.formatInr(slabCgst, showDecimals = slabCgst % 1.0 != 0.0)}",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = Color(0xFF1E4E5F)
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "SGST ($halfLabel%)",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = Color(0xFF1E4E5F)
                                                )
                                                Text(
                                                    text = "+${BdEntFormatter.formatInr(slabSgst, showDecimals = slabSgst % 1.0 != 0.0)}",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = Color(0xFF1E4E5F)
                                                )
                                            }
                                        }
                                    }
                                }
                                if (freightExtraAmt > 0.004) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = bi("Freight / Extra", "भाड़ा / अतिरिक्त शुल्क"),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = Color(0xFF1E4E5F)
                                        )
                                        Text(
                                            text = "+${BdEntFormatter.formatInr(freightExtraAmt, showDecimals = freightExtraAmt % 1.0 != 0.0)}",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = Color(0xFF1E4E5F)
                                        )
                                    }
                                }
                                HorizontalDivider(color = Color(0xFFD6CFC7), thickness = 1.dp)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val netTotalLabel = when (documentType) {
                                        OrderDocumentType.ESTIMATE -> bi("Net GST Estimate Total", "नेट GST एस्टीमेट कुल")
                                        OrderDocumentType.PURCHASE_ORDER -> bi("Net GST PI Total", "नेट GST PI कुल")
                                        OrderDocumentType.DELIVERY_NOTE -> bi("Net GST Delivery Total", "नेट GST डिलीवरी कुल")
                                        OrderDocumentType.ORDER -> bi("Net GST Order Total", "नेट GST ऑर्डर कुल")
                                    }
                                    Text(
                                        text = netTotalLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF1C1917)
                                    )
                                    Text(
                                        text = BdEntFormatter.formatInr(grandTotal, showDecimals = grandTotal % 1.0 != 0.0),
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFE66A12)
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it.take(500) },
                            label = {
                                Text(
                                    when (documentType) {
                                        OrderDocumentType.ESTIMATE -> bi("Estimate Terms / Notes (Optional)", "एस्टीमेट शर्तें / नोट्स (वैकल्पिक)")
                                        OrderDocumentType.PURCHASE_ORDER -> bi("PI / Supplier Notes (Optional)", "PI / सप्लायर नोट्स (वैकल्पिक)")
                                        OrderDocumentType.DELIVERY_NOTE -> bi("Delivery / Receiver Notes (Optional)", "डिलीवरी / रिसीवर नोट्स (वैकल्पिक)")
                                        OrderDocumentType.ORDER -> bi("Order / Delivery Notes (Optional)", "ऑर्डर / डिलीवरी नोट्स (वैकल्पिक)")
                                    }
                                )
                            },
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (validationError != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = validationError ?: "",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            item {
                Button(
                    enabled = !isBusy && !isProcessingPhoto,
                    shape = RoundedCornerShape(14.dp),
                    colors = if (documentType != OrderDocumentType.ORDER) {
                        ButtonDefaults.buttonColors(containerColor = docAccentColor, contentColor = Color.White)
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("submit_create_order_button"),
                    onClick = {
                        if (!isEditing) {
                            if (isEstimate && !canCreateEstimate) {
                                validationError = biText(lang, "Admin permission is required to create a Sale Estimate.", "सेल एस्टीमेट बनाने के लिए एडमिन की अनुमति आवश्यक है।")
                                return@Button
                            }
                            if (isPurchaseOrder && !canCreatePurchaseOrder) {
                                validationError = biText(lang, "Admin permission is required to create a PI.", "PI बनाने के लिए एडमिन की अनुमति आवश्यक है।")
                                return@Button
                            }
                            if ((documentType == OrderDocumentType.ORDER || isDeliveryNote) && !canCreateOrder) {
                                validationError = if (isDeliveryNote) {
                                    biText(lang, "Admin permission is required to create a Delivery Note.", "डिलीवरी नोट बनाने के लिए एडमिन की अनुमति आवश्यक है।")
                                } else {
                                    biText(lang, "Admin permission is required to create a Sale Order.", "सेल ऑर्डर बनाने के लिए एडमिन की अनुमति आवश्यक है।")
                                }
                                return@Button
                            }
                        } else if (editingOrder?.resolvedDocumentType() != documentType) {
                            if (isEstimate && !canCreateEstimate) {
                                validationError = biText(lang, "Admin permission is required to switch to Sale Estimate.", "सेल एस्टीमेट में बदलने के लिए एडमिन की अनुमति आवश्यक है।")
                                return@Button
                            }
                            if (isPurchaseOrder && !canCreatePurchaseOrder) {
                                validationError = biText(lang, "Admin permission is required to switch to PI.", "PI में बदलने के लिए एडमिन की अनुमति आवश्यक है।")
                                return@Button
                            }
                            if ((documentType == OrderDocumentType.ORDER || isDeliveryNote) && !canCreateOrder) {
                                validationError = if (isDeliveryNote) {
                                    biText(lang, "Admin permission is required to switch to Delivery Note.", "डिलीवरी नोट में बदलने के लिए एडमिन की अनुमति आवश्यक है।")
                                } else {
                                    biText(lang, "Admin permission is required to switch to Sale Order.", "सेल ऑर्डर में बदलने के लिए एडमिन की अनुमति आवश्यक है।")
                                }
                                return@Button
                            }
                        }
                        val party = selectedParty
                        if (party == null) {
                            validationError = biText(lang, "Please select or add a Party first.", "कृपया पहले पार्टी चुनें या जोड़ें।")
                            return@Button
                        }
                        if (draftItems.isEmpty()) {
                            validationError = biText(lang, "Add at least one item.", "कम से कम एक आइटम जोड़ें।")
                            return@Button
                        }
                        val validLineItems = draftItems.map { d ->
                            val effectiveItemGstPct = if (gstBillingMode == CreateOrderGstMode.NO_GST) 0.0 else d.gstPercent
                            val itemTax = d.lineTotal * discountRatio * (effectiveItemGstPct / 100.0)
                            val clampedSent = if (canDeliverOrder) d.deliveredQty.coerceIn(0.0, d.qty) else 0.0
                            val itemDelivered = canDeliverOrder && d.qty > 0.0 && (d.delivered || clampedSent >= d.qty - 0.0001)
                            val itemNotStock = canDeliverOrder && !itemDelivered && clampedSent <= 0.0001 && d.notStock
                            val itemDispatched = canDeliverOrder && !itemDelivered && !itemNotStock && clampedSent <= 0.0001 && d.dispatched
                            OrderLineItem(
                                productId = d.product.id,
                                productName = d.product.name,
                                sku = d.product.sku,
                                description = d.descriptionText.trim().take(300),
                                unit = d.unit.trim().ifBlank { "Pcs" },
                                quantity = d.qty,
                                unitPrice = d.rate,
                                discountPercent = d.discountPercent,
                                discountAmount = d.discountAmount,
                                lineTotal = d.lineTotal,
                                gstPercent = effectiveItemGstPct,
                                gstAmount = itemTax,
                                delivered = itemDelivered,
                                deliveredQty = if (itemDelivered) d.qty else clampedSent,
                                dispatched = itemDispatched,
                                notStock = itemNotStock
                            )
                        }
                        if (validLineItems.any { it.quantity <= 0.0 }) {
                            validationError = biText(lang, "Every line item must have quantity greater than 0.", "हर आइटम की मात्रा 0 से अधिक होनी चाहिए।")
                            return@Button
                        }
                        if (!isEstimate && !isBootstrapOwner && selectedLocationGroup !in availableLocationGroups) {
                            validationError = biText(
                                lang,
                                "You do not have permission for this location group. Contact your Admin.",
                                "आपको इस लोकेशन ग्रुप की अनुमति नहीं है। अपने एडमिन से संपर्क करें।"
                            )
                            return@Button
                        }
                        // Keep Warehouse strictly separate from Party Address
                        val formattedLocation = if (isEstimate) {
                            ""
                        } else {
                            selectedLocationGroup.label
                        }
                        val submittedParty = party.copy(
                            mobile = partyMobileInput.trim().take(20),
                            gstOrAddress = composePartyGstAndAddress(
                                originalGstOrAddress = party.gstOrAddress,
                                enteredAddress = partyAddressInput
                            )
                        )
                        OrderPhotoHelper.deleteDraftPhotosCache(draftPhotoCachePaths)
                        val returningOrder = isReturningOrderToEstimate || isReturningOrderToPi
                        val submittedItems = if (returningOrder || isEstimate) {
                            validLineItems.map { it.copy(delivered = false, deliveredQty = 0.0, dispatched = false, notStock = false) }
                        } else {
                            validLineItems
                        }
                        val submittedStatus = when {
                            isEstimate || returningOrder || !canDeliverOrder -> OrderStatus.PENDING
                            submittedItems.all { it.delivered } -> OrderStatus.DELIVERED
                            submittedItems.all { !it.delivered && it.notStock } -> OrderStatus.NOT_STOCK
                            submittedItems.all { it.delivered || it.dispatched } -> OrderStatus.DISPATCHED
                            orderStatus == OrderStatus.DELIVERED -> OrderStatus.PENDING
                            else -> orderStatus
                        }
                        val finalNotes = encodeOrderSystemTags(
                            cleanNotes = notes.trim(),
                            isIgst = gstBillingMode == CreateOrderGstMode.IGST && taxAmount > 0.0,
                            freightExtra = freightExtraAmt
                        )
                        onSubmitOrder(
                            orderNumber.trim().ifBlank { currentSuggestedNumber },
                            submittedParty,
                            documentType,
                            formattedLocation,
                            transportName.trim(),
                            orderDateMillis,
                            submittedStatus,
                            submittedItems,
                            effectiveTaxPercent,
                            false,
                            discountAmt,
                            0.0,
                            PaymentMode.UPI,
                            finalNotes,
                            photosBase64
                        )
                    }
                ) {
                    val label = when {
                        isBusy && isReturningOrderToEstimate -> bi("Returning to Sale Estimate...", "सेल एस्टीमेट में बदला जा रहा है...")
                        isBusy && isReturningOrderToPi -> bi("Returning to PI...", "PI में बदला जा रहा है...")
                        isBusy && isEditing && isEstimate -> bi("Updating Sale Estimate...", "सेल एस्टीमेट अपडेट हो रहा है...")
                        isBusy && isEditing && isPurchaseOrder -> bi("Updating PI...", "PI अपडेट हो रहा है...")
                        isBusy && isEditing -> bi("Updating Order...", "ऑर्डर अपडेट हो रहा है...")
                        isBusy && isEstimate -> bi("Saving Sale Estimate...", "सेल एस्टीमेट सेव हो रहा है...")
                        isBusy && isPurchaseOrder -> bi("Saving PI...", "PI सेव हो रहा है...")
                        isBusy -> bi("Creating Order...", "ऑर्डर बन रहा है...")
                        isReturningOrderToEstimate -> bi("Return to Sale Estimate (${BdEntFormatter.formatInr(grandTotal)})", "वापस सेल एस्टीमेट बनाएं (${BdEntFormatter.formatInr(grandTotal)})")
                        isReturningOrderToPi -> bi("Return to PI (${BdEntFormatter.formatInr(grandTotal)})", "वापस PI बनाएं (${BdEntFormatter.formatInr(grandTotal)})")
                        isEditing && isEstimate -> bi("Update Sale Estimate (${BdEntFormatter.formatInr(grandTotal)})", "सेल एस्टीमेट अपडेट करें (${BdEntFormatter.formatInr(grandTotal)})")
                        isEditing && isPurchaseOrder -> bi("Update PI (${BdEntFormatter.formatInr(grandTotal)})", "PI अपडेट करें (${BdEntFormatter.formatInr(grandTotal)})")
                        isEditing -> bi("Update Order (${BdEntFormatter.formatInr(grandTotal)})", "ऑर्डर अपडेट करें (${BdEntFormatter.formatInr(grandTotal)})")
                        isEstimate -> bi("Save Sale Estimate (${BdEntFormatter.formatInr(grandTotal)})", "सेल एस्टीमेट सेव करें (${BdEntFormatter.formatInr(grandTotal)})")
                        isPurchaseOrder -> bi("Save PI (${BdEntFormatter.formatInr(grandTotal)})", "PI सेव करें (${BdEntFormatter.formatInr(grandTotal)})")
                        else -> bi("Save Order (${BdEntFormatter.formatInr(grandTotal)})", "ऑर्डर सेव करें (${BdEntFormatter.formatInr(grandTotal)})")
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun SummaryCalcRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MonoCurrencyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun StockItemPickerDialog(
    products: List<Product>,
    isAdmin: Boolean,
    canCreateItem: Boolean = isAdmin,
    onDismiss: () -> Unit,
    onQuickAddProduct: () -> Unit,
    onSelectProduct: (Product) -> Unit
) {
    val semantic = LocalBdEntColors.current
    var query by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    val itemGroups = remember(products) {
        products
            .map { it.effectiveGroup() }
            .filter { it.isNotEmpty() && !it.equals("General", ignoreCase = true) }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
    }
    val filtered = remember(products, query, selectedGroup) {
        val q = query.trim().lowercase()
        products.filter {
            val groupOk = selectedGroup == null || it.effectiveGroup().equals(selectedGroup, ignoreCase = true)
            val queryOk = q.isEmpty() ||
                it.name.lowercase().contains(q) ||
                it.effectiveGroup().lowercase().contains(q) ||
                it.description.lowercase().contains(q) ||
                it.unit.lowercase().contains(q)
            groupOk && queryOk
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bi("Select Item", "आइटम चुनें"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (canCreateItem) {
                    FilledTonalButton(
                        onClick = onQuickAddProduct,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("picker_quick_add_item_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(bi("New Item", "नया आइटम"), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(bi("Search item name, group or unit...", "आइटम का नाम, ग्रुप या यूनिट खोजें...")) },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = null)
                    },
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stock_item_picker_search")
                )
                if (itemGroups.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedGroup == null,
                                onClick = { selectedGroup = null },
                                label = { Text(bi("All Groups", "सभी ग्रुप"), maxLines = 1) }
                            )
                        }
                        items(itemGroups, key = { it.lowercase() }) { grp ->
                            FilterChip(
                                selected = selectedGroup != null && selectedGroup.equals(grp, ignoreCase = true),
                                onClick = {
                                    selectedGroup = if (selectedGroup != null && selectedGroup.equals(grp, ignoreCase = true)) null else grp
                                },
                                label = { Text(grp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    Text(
                        text = if (products.isEmpty()) {
                            if (canCreateItem) {
                                bi("No items available. Tap + New Item to add one.", "कोई आइटम उपलब्ध नहीं। नया जोड़ने के लिए + नया आइटम पर टैप करें।")
                            } else {
                                bi("No items available yet. Ask Admin to add items.", "अभी कोई आइटम उपलब्ध नहीं है। कृपया एडमिन से आइटम जुड़वाएँ।")
                            }
                        } else {
                            bi("No matching items.", "कोई मिलता-जुलता आइटम नहीं।")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 300.dp, max = 440.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { prod ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectProduct(prod) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ProductPhotoThumbnail(
                                        photoBase64 = prod.photoBase64,
                                        productName = prod.name,
                                        size = 48.dp
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = prod.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val metaLine = buildString {
                                            if (prod.category.isNotBlank()) {
                                                append(prod.category.trim())
                                                append(" • ")
                                            }
                                            append(bi("Unit: ${prod.unit}", "यूनिट: ${prod.unit}"))
                                        }
                                        Text(
                                            text = metaLine,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (prod.description.isNotBlank()) {
                                            Text(
                                                text = prod.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = BdEntFormatter.formatInr(prod.sellingRate),
                                            style = MonoCurrencyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.Add,
                                                    contentDescription = "Add ${prod.name}",
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(18.dp)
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
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(bi("Close", "बंद करें"), style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}

@Composable
private fun PartyPickerDialog(
    parties: List<Party>,
    selectedPartyId: String?,
    onDismiss: () -> Unit,
    onQuickAddParty: () -> Unit,
    onSelectParty: (Party) -> Unit
) {
    val lang = LocalAppLanguage.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(parties, query) {
        val q = query.trim().lowercase(Locale.ROOT)
        parties.filter { p ->
            q.isEmpty() ||
                p.name.lowercase(Locale.ROOT).contains(q) ||
                p.mobile.lowercase(Locale.ROOT).contains(q) ||
                p.transportName.lowercase(Locale.ROOT).contains(q) ||
                p.gstOrAddress.lowercase(Locale.ROOT).contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bi("Select Party", "पार्टी चुनें"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                FilledTonalButton(
                    onClick = onQuickAddParty,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("picker_quick_add_party_button")
                ) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(bi("New Party", "नई पार्टी"), style = MaterialTheme.typography.labelLarge)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.party_search_placeholder)) },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = bi("Clear search", "खोज हटाएं"))
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("party_picker_search")
                )
                if (filtered.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (parties.isEmpty()) {
                                bi("No parties added yet.", "अभी कोई पार्टी नहीं जोड़ी गई है।")
                            } else {
                                bi("No party found for \"${query.trim()}\".", "\"${query.trim()}\" के लिए कोई पार्टी नहीं मिली।")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        FilledTonalButton(
                            onClick = onQuickAddParty,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(bi("Create New Party", "नई पार्टी बनाएं"))
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 260.dp, max = 440.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { party ->
                            val isSelected = party.id == selectedPartyId
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectParty(party) }
                                    .testTag("party_picker_item_${party.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = party.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            StatusPill(
                                                text = party.resolvedType().localizedLabel(lang),
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        if (party.mobile.isNotBlank()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Phone,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = party.mobile,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (party.transportName.isNotBlank()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.LocalShipping,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = bi("Transport: ${party.transportName}", "ट्रांसपोर्ट: ${party.transportName}"),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (party.gstOrAddress.isNotBlank()) {
                                            Text(
                                                text = party.gstOrAddress,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (isSelected) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = bi("Selected party", "चयनित पार्टी"),
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(17.dp)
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
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(bi("Close", "बंद करें"), style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}
