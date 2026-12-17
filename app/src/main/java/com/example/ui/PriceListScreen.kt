package com.example.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCartCheckout
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BdEntFormatter
import com.example.data.CatalogPdfShareHelper
import com.example.data.CompanyDetails
import com.example.data.EMPLOYEE_NEW_ITEMS_FOLDER
import com.example.data.ExportImportUtils
import com.example.data.LocalAppLanguage
import com.example.data.OrderPhotoHelper
import com.example.data.PriceListItem
import com.example.data.Product
import com.example.data.bi
import com.example.data.biText
import com.example.data.isEmployeeNewItemFolder
import com.example.data.normalizeItemGroupPhotoKey
import com.example.data.normalizePriceListKey
import com.example.ui.theme.LocalBdEntColors
import com.example.ui.theme.MonoCurrencyMedium
import com.example.viewmodel.BdEntUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PriceListScreen(
    state: BdEntUiState.Ready,
    companyDetails: CompanyDetails,
    isAdmin: Boolean,
    canCreateItem: Boolean,
    canDelete: Boolean,
    canCreateOrder: Boolean,
    isBusy: Boolean,
    onSavePriceListItem: (
        existingId: String?,
        name: String,
        category: String,
        subGroup: String,
        unit: String,
        rate: Double,
        gstPercent: Double,
        mrp: Double,
        minOrderQty: String,
        description: String,
        photoBase64: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeletePriceListItem: (PriceListItem) -> Unit,
    onSaveGroupPhoto: (groupName: String, photoBase64: String, onSuccess: () -> Unit) -> Unit,
    onDeleteGroupPhoto: (groupName: String, onSuccess: () -> Unit) -> Unit,
    onCreateOrderWithProducts: (List<Product>) -> Unit,
    onSyncNow: () -> Unit = {},
    onSnackbarMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val semantic = LocalBdEntColors.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var filterState by remember { mutableStateOf(CatalogFilterState()) }
    var viewSettings by remember { mutableStateOf(CatalogViewSettings()) }
    var inspectedItemId by remember { mutableStateOf<String?>(null) }
    var viewGroupsMode by remember { mutableStateOf(true) }
    var openedGroup by remember { mutableStateOf<String?>(null) }
    var openedSubGroup by remember { mutableStateOf<String?>(null) }
    var viewSubGroupsMode by remember { mutableStateOf(true) }
    var selectedItemIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showFormDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<PriceListItem?>(null) }
    var itemToDelete by remember { mutableStateOf<PriceListItem?>(null) }
    var previewPhotoData by remember { mutableStateOf<Pair<String, String>?>(null) } // title to photoBase64
    var editingGroupPhotoName by remember { mutableStateOf<String?>(null) }
    var isSharingPdf by remember { mutableStateOf(false) }

    fun groupSortRank(name: String): Int = when {
        isEmployeeNewItemFolder(name) -> 0
        name.equals("General", ignoreCase = true) -> 2
        else -> 1
    }

    fun priceListTimestamp(item: PriceListItem): Long = maxOf(
        item.updatedAt?.toDate()?.time ?: 0L,
        item.createdAt?.toDate()?.time ?: 0L
    )

    val allItems = state.priceListItems
    val canManageGroupPhoto = canCreateItem
    val hasActiveFilter = filterState.hasActiveFilter
    val showDateBadge = filterState.dateRange != CatalogDateRange.ALL ||
        filterState.sortMode == CatalogSortMode.DATE_DESC ||
        filterState.sortMode == CatalogSortMode.DATE_ASC

    val suggestedSizes = remember(allItems) {
        CatalogFilterEngine.collectCatalogSizeChips(
            allItems.map { listOf(it.name, it.subGroup, it.description, it.minOrderQty) to it.unit }
        )
    }

    val groupedItems = remember(allItems, filterState.sortMode) {
        val sortedAll = CatalogFilterEngine.sortItems(
            items = allItems,
            sortMode = filterState.sortMode,
            nameOf = { it.name },
            timestampOf = ::priceListTimestamp,
            sizeWeightOf = { CatalogFilterEngine.sizeSortWeight(listOf(it.name, it.subGroup, it.description), it.unit) }
        )
        val buckets = sortedAll
            .groupBy { item ->
                val eff = item.effectiveGroup()
                if (isEmployeeNewItemFolder(eff)) EMPLOYEE_NEW_ITEMS_FOLDER else eff
            }
            .toList()
        CatalogFilterEngine.sortGroupBuckets(
            buckets = buckets,
            sortMode = filterState.sortMode,
            groupRank = ::groupSortRank,
            timestampOf = ::priceListTimestamp
        )
    }

    val existingGroups = remember(groupedItems, state.products) {
        (groupedItems.map { it.first } + state.products.map { it.effectiveGroup() })
            .map { if (isEmployeeNewItemFolder(it)) EMPLOYEE_NEW_ITEMS_FOLDER else it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .sortedBy { it.lowercase(Locale.ROOT) }
    }

    val existingSubGroups = remember(allItems, state.products) {
        (allItems.map { it.subGroup.trim() } + state.products.map { it.subGroup.trim() })
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .sortedBy { it.lowercase(Locale.ROOT) }
    }

    val activeOpenedGroup = openedGroup?.takeIf { grp ->
        groupedItems.any { it.first.equals(grp, ignoreCase = true) }
    }

    val itemsInOpenedGroup = remember(activeOpenedGroup, groupedItems) {
        if (activeOpenedGroup == null) {
            emptyList()
        } else {
            groupedItems.firstOrNull { it.first.equals(activeOpenedGroup, ignoreCase = true) }?.second.orEmpty()
        }
    }

    val subGroupedInOpenedGroup = remember(itemsInOpenedGroup, filterState.sortMode) {
        val named = itemsInOpenedGroup.filter { it.subGroup.isNotBlank() }
        if (named.isEmpty()) {
            emptyList()
        } else {
            val buckets = itemsInOpenedGroup
                .groupBy { it.subGroup.trim().ifBlank { "General" } }
                .toList()
            CatalogFilterEngine.sortGroupBuckets(
                buckets = buckets,
                sortMode = filterState.sortMode,
                groupRank = { if (it.equals("General", ignoreCase = true)) 2 else 1 },
                timestampOf = ::priceListTimestamp
            )
        }
    }

    val activeOpenedSubGroup = openedSubGroup?.takeIf { sub ->
        subGroupedInOpenedGroup.any { it.first.equals(sub, ignoreCase = true) }
    }

    val filteredItems = remember(allItems, filterState, viewGroupsMode, activeOpenedGroup, activeOpenedSubGroup, itemsInOpenedGroup) {
        val base = when {
            viewGroupsMode && activeOpenedGroup != null && activeOpenedSubGroup != null ->
                itemsInOpenedGroup.filter {
                    it.subGroup.trim().ifBlank { "General" }.equals(activeOpenedSubGroup, ignoreCase = true)
                }
            viewGroupsMode && activeOpenedGroup != null -> itemsInOpenedGroup
            else -> allItems
        }
        val matched = base.filter { item ->
            val ts = priceListTimestamp(item)
            val fields = listOf(item.name, item.effectiveGroup(), item.subGroup, item.description, item.unit, item.minOrderQty)
            CatalogFilterEngine.matchesQuery(filterState.query, fields, ts) &&
                CatalogFilterEngine.matchesDateRange(ts, filterState.dateRange, filterState.customDateMillis) &&
                CatalogFilterEngine.matchesSize(filterState.sizeQuery, listOf(item.name, item.subGroup, item.description), item.unit)
        }
        CatalogFilterEngine.sortItems(
            items = matched,
            sortMode = filterState.sortMode,
            nameOf = { it.name },
            timestampOf = ::priceListTimestamp,
            sizeWeightOf = { CatalogFilterEngine.sizeSortWeight(listOf(it.name, it.subGroup, it.description), it.unit) }
        )
    }

    val selectedItems = remember(allItems, selectedItemIds) {
        allItems.filter { it.id in selectedItemIds }
    }

    val productsByNameKey = remember(state.products) {
        state.products.associateBy { normalizePriceListKey(it.name) }
    }

    fun resolveOrderProducts(items: List<PriceListItem>): List<Product> {
        return items.map { pl ->
            productsByNameKey[pl.effectiveNameKey()]?.let { existing ->
                existing.copy(
                    sellingRate = if (pl.rate > 0.0) pl.rate else existing.sellingRate,
                    gstPercent = if (pl.gstPercent > 0.0) pl.gstPercent else existing.gstPercent,
                    description = pl.description.ifBlank { existing.description }
                )
            } ?: pl.toTemporaryProduct()
        }
    }

    val exportScopeItems = remember(activeOpenedGroup, activeOpenedSubGroup, filteredItems, allItems, filterState) {
        when {
            filterState.hasAnyCustomState -> filteredItems
            activeOpenedGroup != null -> filteredItems
            else -> allItems
        }
    }

    val exportScopeTitle = remember(activeOpenedGroup, activeOpenedSubGroup) {
        when {
            activeOpenedGroup != null && activeOpenedSubGroup != null -> "$activeOpenedGroup - $activeOpenedSubGroup"
            activeOpenedGroup != null -> activeOpenedGroup
            else -> null
        }
    }

    fun triggerSharePdf(itemsToShare: List<PriceListItem>, title: String?) {
        if (itemsToShare.isEmpty()) {
            onSnackbarMessage(biText(lang, "No price list items to share", "शेयर करने के लिए कोई प्राइस लिस्ट आइटम नहीं है"))
            return
        }
        coroutineScope.launch {
            isSharingPdf = true
            val pdfResult = withContext(Dispatchers.IO) {
                ExportImportUtils.generatePriceListPdfFile(
                    context = context,
                    items = itemsToShare,
                    groupTitle = title,
                    company = companyDetails
                )
            }
            isSharingPdf = false
            pdfResult.onSuccess { pdfFile ->
                ExportImportUtils.sharePdfFile(
                    context = context,
                    pdfFile = pdfFile,
                    subject = if (title.isNullOrBlank()) {
                        "${companyDetails.companyName} - Price List"
                    } else {
                        "${companyDetails.companyName} - Price List ($title)"
                    },
                    chooserTitle = biText(lang, "Share Price List PDF", "प्राइस लिस्ट PDF शेयर करें")
                ).onFailure {
                    onSnackbarMessage(biText(lang, "Could not open share sheet for PDF", "PDF शेयर नहीं हो सका"))
                }
            }.onFailure { err ->
                onSnackbarMessage(err.message ?: biText(lang, "Could not generate Price List PDF", "प्राइस लिस्ट PDF नहीं बन सका"))
            }
        }
    }

    fun toDisplayModel(item: PriceListItem): CatalogDisplayItemModel = CatalogDisplayItemModel(
        id = item.id,
        name = item.name,
        groupName = item.effectiveGroup(),
        subGroupName = item.subGroup.trim(),
        unit = item.unit.ifBlank { "Pcs" },
        rate = item.rate,
        gstPercent = item.gstPercent,
        mrp = item.mrp,
        skuOrMoqLabel = if (item.minOrderQty.isNotBlank()) "MOQ" else "",
        skuOrMoqValue = item.minOrderQty.trim(),
        description = item.description.trim(),
        photoBase64 = item.photoBase64,
        dateLabel = CatalogFilterEngine.formatDateTime(priceListTimestamp(item))
    )

    fun triggerSavePdf(itemsToSave: List<PriceListItem>, title: String?) {
        if (itemsToSave.isEmpty()) {
            onSnackbarMessage(biText(lang, "No price list items to save", "सेव करने के लिए कोई प्राइस लिस्ट आइटम नहीं है"))
            return
        }
        coroutineScope.launch {
            isSharingPdf = true
            val saveRes = withContext(Dispatchers.IO) {
                ExportImportUtils.generatePriceListPdfFile(
                    context = context,
                    items = itemsToSave,
                    groupTitle = title,
                    company = companyDetails
                ).mapCatching { file ->
                    CatalogPdfShareHelper.savePdfFileToDownloads(context, file).getOrThrow()
                }
            }
            isSharingPdf = false
            saveRes.onSuccess { saved ->
                onSnackbarMessage(biText(lang, "Price List PDF saved: ${saved.locationLabel}", "प्राइस लिस्ट PDF सेव हो गई: ${saved.locationLabel}"))
            }.onFailure { err ->
                onSnackbarMessage(err.message ?: biText(lang, "Could not save Price List PDF", "प्राइस लिस्ट PDF सेव नहीं हो सकी"))
            }
        }
    }

    fun shareSinglePriceItem(item: PriceListItem) {
        val text = CatalogPdfShareHelper.buildPriceListItemShareText(item, companyDetails)
        CatalogPdfShareHelper.shareItemWithOptionalPhoto(
            context = context,
            title = item.name,
            shareText = text,
            photoBase64 = item.photoBase64
        ).onFailure {
            onSnackbarMessage(biText(lang, "Unable to share item", "आइटम शेयर नहीं हो सका"))
        }
    }

    fun shareSinglePriceItemPdf(item: PriceListItem) {
        if (isSharingPdf) return
        coroutineScope.launch {
            isSharingPdf = true
            val res = withContext(Dispatchers.IO) {
                CatalogPdfShareHelper.generateSingleItemCardPdfFile(
                    context = context,
                    itemName = item.name,
                    groupName = item.effectiveGroup(),
                    subGroupName = item.subGroup.trim(),
                    unit = item.unit.ifBlank { "Pcs" },
                    rate = item.rate,
                    gstPercent = item.gstPercent,
                    mrp = item.mrp,
                    skuOrMoqLabel = if (item.minOrderQty.isNotBlank()) "Min Order Qty" else "",
                    skuOrMoqValue = item.minOrderQty.trim(),
                    description = item.description.trim(),
                    photoBase64 = item.photoBase64,
                    badgeTitle = "PRICE LIST SHEET",
                    company = companyDetails
                )
            }
            isSharingPdf = false
            res.onSuccess { file ->
                ExportImportUtils.sharePdfFile(
                    context = context,
                    pdfFile = file,
                    subject = "${companyDetails.companyName} - ${item.name}",
                    chooserTitle = biText(lang, "Share Price List PDF", "प्राइस लिस्ट PDF शेयर करें")
                ).onFailure {
                    onSnackbarMessage(biText(lang, "Could not share PDF", "PDF शेयर नहीं हो सकी"))
                }
            }.onFailure { err ->
                onSnackbarMessage(err.message ?: biText(lang, "Could not generate PDF", "PDF नहीं बन सकी"))
            }
        }
    }

    fun triggerPrint(itemsToPrint: List<PriceListItem>, title: String?) {
        if (itemsToPrint.isEmpty()) {
            onSnackbarMessage(biText(lang, "No price list items to print", "प्रिंट करने के लिए कोई प्राइस लिस्ट आइटम नहीं है"))
            return
        }
        ExportImportUtils.printPriceListHtml(
            context = context,
            items = itemsToPrint,
            groupTitle = title,
            company = companyDetails
        )
    }

    BackHandler(enabled = viewGroupsMode && (openedSubGroup != null || openedGroup != null)) {
        if (openedSubGroup != null) {
            openedSubGroup = null
        } else {
            openedGroup = null
        }
    }

    // Full-screen photo zoom dialog
    previewPhotoData?.let { (title, photoBase64) ->
        FullScreenProductPhotoDialog(
            photoBase64 = photoBase64,
            title = title,
            onDismiss = { previewPhotoData = null }
        )
    }

    // Item Group Cover Photo editor dialog
    editingGroupPhotoName?.let { targetGroup ->
        val groupKey = normalizeItemGroupPhotoKey(targetGroup)
        val existingCustom = state.itemGroupPhotos[groupKey]?.photoBase64.orEmpty()
        ItemGroupPhotoEditorDialog(
            groupName = targetGroup,
            existingPhotoBase64 = existingCustom,
            isBusy = isBusy,
            onDismiss = { editingGroupPhotoName = null },
            onSavePhoto = { base64 ->
                onSaveGroupPhoto(targetGroup, base64) {
                    editingGroupPhotoName = null
                }
            },
            onRemovePhoto = {
                onDeleteGroupPhoto(targetGroup) {
                    editingGroupPhotoName = null
                }
            },
            onError = onSnackbarMessage
        )
    }

    // Add / Edit Price List Item Dialog
    if (showFormDialog) {
        PriceListItemFormDialog(
            editingItem = editingItem,
            existingGroups = existingGroups,
            existingSubGroups = existingSubGroups,
            initialGroup = if (editingItem == null) activeOpenedGroup.orEmpty() else "",
            initialSubGroup = if (editingItem == null) activeOpenedSubGroup.orEmpty() else "",
            isAdmin = isAdmin,
            isBusy = isBusy,
            onDismiss = {
                showFormDialog = false
                editingItem = null
            },
            onSave = { existingId, name, cat, sub, unit, rate, gstPct, mrp, moq, desc, photoB64 ->
                onSavePriceListItem(
                    existingId,
                    name,
                    cat,
                    sub,
                    unit,
                    rate,
                    gstPct,
                    mrp,
                    moq,
                    desc,
                    photoB64
                ) {
                    showFormDialog = false
                    editingItem = null
                }
            },
            onError = onSnackbarMessage
        )
    }

    // Confirm Delete Dialog
    itemToDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            title = { Text(bi("Delete Price List Item?", "प्राइस लिस्ट आइटम हटाएं?")) },
            text = {
                Text(
                    bi(
                        "Remove \"${item.name}\" from Price List?",
                        "क्या \"${item.name}\" को प्राइस लिस्ट से हटाएं?"
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePriceListItem(item)
                        selectedItemIds = selectedItemIds - item.id
                        itemToDelete = null
                    }
                ) {
                    Text(bi("Delete", "हटाएं"))
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToDelete = null }) {
                    Text(bi("Cancel", "रद्द करें"))
                }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Liquid Glass Header Card
            item(key = "price_list_header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    IosGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        strong = true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bi("Price List", "प्राइस लिस्ट"),
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = bi(
                                            "${allItems.size} items • ${groupedItems.size} item groups",
                                            "${allItems.size} आइटम • ${groupedItems.size} आइटम ग्रुप"
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                CloudSyncStatusPill(
                                    syncState = state.syncState,
                                    onClick = onSyncNow
                                )
                            }

                            // Action Row: Share PDF, Save PDF, Print, + Add Item
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = { triggerSharePdf(exportScopeItems, exportScopeTitle) },
                                    enabled = exportScopeItems.isNotEmpty() && !isSharingPdf,
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .height(46.dp)
                                        .testTag("price_list_share_pdf_button")
                                ) {
                                    if (isSharingPdf) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = IosPalette.SystemPink, modifier = Modifier.size(17.dp))
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = bi("Share PDF", "PDF शेयर"),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = { triggerSavePdf(exportScopeItems, exportScopeTitle) },
                                    enabled = exportScopeItems.isNotEmpty() && !isSharingPdf,
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .testTag("price_list_save_pdf_button")
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, tint = IosPalette.SystemBlue, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = bi("Save PDF", "PDF सेव"),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = { triggerPrint(exportScopeItems, exportScopeTitle) },
                                    enabled = exportScopeItems.isNotEmpty() && !isSharingPdf,
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(0.85f)
                                        .height(46.dp)
                                        .testTag("price_list_print_button")
                                ) {
                                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = bi("Print", "प्रिंट"),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (canCreateItem) {
                                Button(
                                    onClick = {
                                        editingItem = null
                                        showFormDialog = true
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .testTag("price_list_add_item_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = bi("Add Price List Item", "नया प्राइस लिस्ट आइटम जोड़ें"),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Pill Search Bar + View ▾ Menu + Voice Mic + A-Z / Date & Time / Size Sort & Search
                    CatalogSearchBar(
                        filterState = filterState,
                        onFilterChange = { filterState = it },
                        placeholder = bi("Search", "खोजें"),
                        suggestedSizes = suggestedSizes,
                        testTagPrefix = "price_list",
                        viewControls = {
                            CatalogViewMenuButton(
                                settings = viewSettings,
                                onSettingsChange = { viewSettings = it },
                                testTagPrefix = "price_list"
                            )
                        },
                        onVoiceUnavailable = onSnackbarMessage
                    )

                    // View Mode Toggle (Item Groups vs All Items)
                    if (!hasActiveFilter && activeOpenedGroup == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = viewGroupsMode,
                                onClick = { viewGroupsMode = true },
                                label = {
                                    Text(bi("Item Groups (${groupedItems.size})", "आइटम ग्रुप (${groupedItems.size})"))
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier.testTag("price_list_mode_groups")
                            )
                            FilterChip(
                                selected = !viewGroupsMode,
                                onClick = { viewGroupsMode = false },
                                label = {
                                    Text(bi("All Items (${allItems.size})", "सभी आइटम (${allItems.size})"))
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.RequestQuote, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier.testTag("price_list_mode_all")
                            )
                        }
                    }
                }
            }

            // Opened Group Breadcrumb Header with Group Cover Photo
            if (viewGroupsMode && activeOpenedGroup != null) {
                item(key = "price_list_group_breadcrumb") {
                    val customGroupPhoto = state.itemGroupPhotos[normalizeItemGroupPhotoKey(activeOpenedGroup)]?.photoBase64.orEmpty()
                    val fallbackGroupPhoto = itemsInOpenedGroup.firstOrNull { it.hasPhoto() }?.photoBase64.orEmpty()
                    val displayGroupPhoto = customGroupPhoto.ifBlank { fallbackGroupPhoto }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (activeOpenedSubGroup != null) {
                                        openedSubGroup = null
                                    } else {
                                        openedGroup = null
                                    }
                                },
                                modifier = Modifier.testTag("price_list_group_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = bi("Back to groups", "ग्रुप पर वापस जाएं"),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            ItemGroupCoverThumbnail(
                                photoBase64 = displayGroupPhoto,
                                folderName = activeOpenedGroup,
                                isNewItemsFolder = isEmployeeNewItemFolder(activeOpenedGroup),
                                size = 48.dp,
                                onClick = {
                                    if (displayGroupPhoto.isNotBlank()) {
                                        previewPhotoData = activeOpenedGroup to displayGroupPhoto
                                    } else if (canManageGroupPhoto) {
                                        editingGroupPhotoName = activeOpenedGroup
                                    }
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (activeOpenedSubGroup != null) {
                                        "$activeOpenedGroup › $activeOpenedSubGroup"
                                    } else {
                                        activeOpenedGroup
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = bi(
                                        "${filteredItems.size} items in this group",
                                        "इस ग्रुप में ${filteredItems.size} आइटम"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (canManageGroupPhoto && activeOpenedSubGroup == null) {
                                IconButton(
                                    onClick = { editingGroupPhotoName = activeOpenedGroup },
                                    modifier = Modifier.testTag("price_list_opened_group_photo_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AddAPhoto,
                                        contentDescription = bi("Set group photo", "ग्रुप फोटो लगाएं"),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    val title = if (activeOpenedSubGroup != null) "$activeOpenedGroup - $activeOpenedSubGroup" else activeOpenedGroup
                                    triggerSharePdf(filteredItems.ifEmpty { itemsInOpenedGroup }, title)
                                },
                                modifier = Modifier.testTag("price_list_opened_group_pdf_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureAsPdf,
                                    contentDescription = bi("Share group PDF", "ग्रुप PDF शेयर करें"),
                                    tint = IosPalette.SystemPink
                                )
                            }
                        }
                    }
                }
            }

            // Live Details / Preview Pane when toggled from View menu
            val isShowingGroups = viewGroupsMode && activeOpenedGroup == null && !hasActiveFilter
            val isShowingSubGroups = viewGroupsMode && activeOpenedGroup != null && activeOpenedSubGroup == null && viewSubGroupsMode && subGroupedInOpenedGroup.isNotEmpty() && !hasActiveFilter
            if ((viewSettings.detailsPaneEnabled || viewSettings.previewPaneEnabled) && !isShowingGroups && !isShowingSubGroups) {
                item(key = "price_list_inspector_pane") {
                    val activeItem = filteredItems.firstOrNull { it.id == inspectedItemId } ?: filteredItems.firstOrNull()
                    CatalogInspectorPane(
                        item = activeItem?.let(::toDisplayModel),
                        isPreviewMode = viewSettings.previewPaneEnabled,
                        isAdmin = isAdmin,
                        canDelete = canDelete,
                        canCreateOrder = canCreateOrder,
                        onClosePane = {
                            viewSettings = viewSettings.copy(detailsPaneEnabled = false, previewPaneEnabled = false)
                        },
                        onPhotoClick = {
                            if (activeItem != null && activeItem.hasPhoto()) {
                                previewPhotoData = activeItem.name to activeItem.photoBase64
                            }
                        },
                        onShareText = { if (activeItem != null) shareSinglePriceItem(activeItem) },
                        onSharePdf = { if (activeItem != null) shareSinglePriceItemPdf(activeItem) },
                        onQuickOrder = {
                            if (activeItem != null) {
                                selectedItemIds = emptySet()
                                onCreateOrderWithProducts(resolveOrderProducts(listOf(activeItem)))
                            }
                        },
                        onEdit = {
                            if (activeItem != null) {
                                editingItem = activeItem
                                showFormDialog = true
                            }
                        },
                        onDelete = { if (canDelete && activeItem != null) itemToDelete = activeItem }
                    )
                }
            }

            // Content: Level 1 Item Groups, Level 2 Sub-Groups, or Price List Items (All 8 View Modes)
            if (isShowingGroups) {
                if (groupedItems.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.RequestQuote,
                            title = bi("Price List is empty", "प्राइस लिस्ट खाली है"),
                            subtitle = bi(
                                "Add items with group, rate, GST, and photo. Newly added items also sync automatically to the Items catalog.",
                                "ग्रुप, रेट, GST और फोटो के साथ आइटम जोड़ें। नए आइटम अपने आप आइटम लिस्ट में भी सेव होंगे।"
                            ),
                            ctaLabel = if (canCreateItem) bi("+ Add First Price Item", "+ पहला प्राइस आइटम जोड़ें") else null,
                            onCtaClick = if (canCreateItem) {
                                {
                                    editingItem = null
                                    showFormDialog = true
                                }
                            } else {
                                null
                            },
                            ctaTag = "empty_add_price_list_button"
                        )
                    }
                } else if (viewSettings.layout == CatalogViewLayout.CONTENT) {
                    items(groupedItems, key = { "pl_group_${it.first.lowercase(Locale.ROOT)}" }) { (groupName, groupItems) ->
                        val customPhoto = state.itemGroupPhotos[normalizeItemGroupPhotoKey(groupName)]?.photoBase64.orEmpty()
                        val fallbackPhoto = groupItems.firstOrNull { it.hasPhoto() }?.photoBase64.orEmpty()
                        val displayPhoto = customPhoto.ifBlank { fallbackPhoto }
                        val namedSubCount = groupItems
                            .map { it.subGroup.trim() }
                            .filter { it.isNotEmpty() }
                            .distinctBy { it.lowercase(Locale.ROOT) }
                            .size
                        PriceListGroupFolderCard(
                            folderName = groupName,
                            itemCount = groupItems.size,
                            subGroupCount = namedSubCount,
                            previewNames = groupItems.take(3).joinToString(", ") { it.name },
                            photoBase64 = displayPhoto,
                            hasCustomPhoto = customPhoto.isNotBlank(),
                            canEditGroupPhoto = canManageGroupPhoto,
                            onPhotoClick = {
                                if (displayPhoto.isNotBlank()) {
                                    previewPhotoData = groupName to displayPhoto
                                } else if (canManageGroupPhoto) {
                                    editingGroupPhotoName = groupName
                                }
                            },
                            onEditGroupPhoto = { editingGroupPhotoName = groupName },
                            onShareGroupPdf = { triggerSharePdf(groupItems, groupName) },
                            onOpen = {
                                openedGroup = groupName
                                openedSubGroup = null
                                viewSubGroupsMode = namedSubCount > 0
                            }
                        )
                    }
                } else {
                    val cols = viewSettings.layout.columns
                    val rows = groupedItems.chunked(cols)
                    items(rows, key = { row -> "pl_group_row_${row.first().first.lowercase(Locale.ROOT)}" }) { rowFolders ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(if (cols >= 3) 8.dp else 10.dp)
                        ) {
                            rowFolders.forEach { (groupName, groupItems) ->
                                val customPhoto = state.itemGroupPhotos[normalizeItemGroupPhotoKey(groupName)]?.photoBase64.orEmpty()
                                val fallbackPhoto = groupItems.firstOrNull { it.hasPhoto() }?.photoBase64.orEmpty()
                                val displayPhoto = customPhoto.ifBlank { fallbackPhoto }
                                val namedSubCount = groupItems
                                    .map { it.subGroup.trim() }
                                    .filter { it.isNotEmpty() }
                                    .distinctBy { it.lowercase(Locale.ROOT) }
                                    .size
                                CatalogFolderViewCell(
                                    layout = viewSettings.layout,
                                    folderName = groupName,
                                    itemCount = groupItems.size,
                                    subGroupCount = namedSubCount,
                                    previewNames = groupItems.take(3).joinToString(", ") { it.name },
                                    photoBase64 = displayPhoto,
                                    isSubGroup = false,
                                    isNewItemsFolder = isEmployeeNewItemFolder(groupName),
                                    canEditGroupPhoto = canManageGroupPhoto,
                                    onOpen = {
                                        openedGroup = groupName
                                        openedSubGroup = null
                                        viewSubGroupsMode = namedSubCount > 0
                                    },
                                    onPhotoClick = {
                                        if (displayPhoto.isNotBlank()) {
                                            previewPhotoData = groupName to displayPhoto
                                        } else if (canManageGroupPhoto) {
                                            editingGroupPhotoName = groupName
                                        }
                                    },
                                    onEditGroupPhoto = { editingGroupPhotoName = groupName },
                                    onShareGroupPdf = { triggerSharePdf(groupItems, groupName) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(cols - rowFolders.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else if (isShowingSubGroups) {
                if (viewSettings.layout == CatalogViewLayout.CONTENT) {
                    items(subGroupedInOpenedGroup, key = { "pl_sub_${it.first.lowercase(Locale.ROOT)}" }) { (subName, subItems) ->
                        val fallbackPhoto = subItems.firstOrNull { it.hasPhoto() }?.photoBase64.orEmpty()
                        PriceListGroupFolderCard(
                            folderName = subName,
                            itemCount = subItems.size,
                            subGroupCount = 0,
                            previewNames = subItems.take(3).joinToString(", ") { it.name },
                            photoBase64 = fallbackPhoto,
                            hasCustomPhoto = false,
                            isSubGroup = true,
                            canEditGroupPhoto = false,
                            onPhotoClick = {
                                if (fallbackPhoto.isNotBlank()) {
                                    previewPhotoData = subName to fallbackPhoto
                                }
                            },
                            onEditGroupPhoto = {},
                            onShareGroupPdf = { triggerSharePdf(subItems, "$activeOpenedGroup - $subName") },
                            onOpen = { openedSubGroup = subName }
                        )
                    }
                } else {
                    val cols = viewSettings.layout.columns
                    val rows = subGroupedInOpenedGroup.chunked(cols)
                    items(rows, key = { row -> "pl_sub_row_${row.first().first.lowercase(Locale.ROOT)}" }) { rowFolders ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(if (cols >= 3) 8.dp else 10.dp)
                        ) {
                            rowFolders.forEach { (subName, subItems) ->
                                val fallbackPhoto = subItems.firstOrNull { it.hasPhoto() }?.photoBase64.orEmpty()
                                CatalogFolderViewCell(
                                    layout = viewSettings.layout,
                                    folderName = subName,
                                    itemCount = subItems.size,
                                    subGroupCount = 0,
                                    previewNames = subItems.take(3).joinToString(", ") { it.name },
                                    photoBase64 = fallbackPhoto,
                                    isSubGroup = true,
                                    isNewItemsFolder = false,
                                    canEditGroupPhoto = false,
                                    onOpen = { openedSubGroup = subName },
                                    onPhotoClick = {
                                        if (fallbackPhoto.isNotBlank()) {
                                            previewPhotoData = subName to fallbackPhoto
                                        }
                                    },
                                    onEditGroupPhoto = {},
                                    onShareGroupPdf = { triggerSharePdf(subItems, "$activeOpenedGroup - $subName") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(cols - rowFolders.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else if (filteredItems.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Search,
                        title = bi("No matching price list items", "कोई मिलता प्राइस लिस्ट आइटम नहीं मिला"),
                        subtitle = bi("Try a different search keyword, date, or size filter.", "कृपया दूसरा नाम, तारीख या साइज फ़िल्टर बदलें।"),
                        ctaLabel = if (filterState.hasAnyCustomState) bi("Reset Filters", "फ़िल्टर रीसेट करें") else null,
                        onCtaClick = if (filterState.hasAnyCustomState) {
                            { filterState = CatalogFilterState() }
                        } else {
                            null
                        }
                    )
                }
            } else if (viewSettings.layout == CatalogViewLayout.CONTENT) {
                items(filteredItems, key = { it.id }) { item ->
                    val isSelected = item.id in selectedItemIds
                    PriceListItemCard(
                        item = item,
                        isAdmin = isAdmin,
                        canDelete = canDelete,
                        canCreateOrder = canCreateOrder && viewSettings.showCheckboxes,
                        isSelected = isSelected,
                        showDateBadge = showDateBadge || viewSettings.showDateAndTime,
                        showDescriptions = viewSettings.showDescriptions,
                        showRatesAndGst = viewSettings.showRatesAndGst,
                        onToggleSelect = {
                            inspectedItemId = item.id
                            selectedItemIds = if (isSelected) {
                                selectedItemIds - item.id
                            } else {
                                selectedItemIds + item.id
                            }
                        },
                        onQuickOrder = {
                            selectedItemIds = emptySet()
                            onCreateOrderWithProducts(resolveOrderProducts(listOf(item)))
                        },
                        onPhotoClick = {
                            inspectedItemId = item.id
                            if (item.hasPhoto()) {
                                previewPhotoData = item.name to item.photoBase64
                            }
                        },
                        onShareItem = { shareSinglePriceItem(item) },
                        onShareItemPdf = { shareSinglePriceItemPdf(item) },
                        onEdit = {
                            editingItem = item
                            showFormDialog = true
                        },
                        onDelete = { itemToDelete = item }
                    )
                }
            } else {
                val cols = viewSettings.layout.columns
                val rows = filteredItems.chunked(cols)
                items(rows, key = { row -> "pl_item_row_${row.first().id}" }) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (cols >= 3) 8.dp else 10.dp)
                    ) {
                        rowItems.forEach { item ->
                            val isSelected = item.id in selectedItemIds
                            val isInspected = inspectedItemId == item.id
                            CatalogItemViewCell(
                                item = toDisplayModel(item),
                                settings = viewSettings,
                                canCreateOrder = canCreateOrder,
                                isSelected = isSelected,
                                isInspected = isInspected,
                                onPrimaryClick = {
                                    inspectedItemId = item.id
                                    if (!viewSettings.detailsPaneEnabled && !viewSettings.previewPaneEnabled) {
                                        if (canCreateOrder) {
                                            selectedItemIds = if (isSelected) selectedItemIds - item.id else selectedItemIds + item.id
                                        } else {
                                            viewSettings = viewSettings.copy(detailsPaneEnabled = true)
                                        }
                                    }
                                },
                                onToggleSelect = {
                                    inspectedItemId = item.id
                                    selectedItemIds = if (isSelected) selectedItemIds - item.id else selectedItemIds + item.id
                                },
                                onShareItem = { shareSinglePriceItem(item) },
                                onShareItemPdf = { shareSinglePriceItemPdf(item) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(cols - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(if (canCreateOrder && selectedItems.isNotEmpty()) 104.dp else 72.dp)) }
        }

        // Floating Multi-Select Instant Order Bar
        AnimatedVisibility(
            visible = canCreateOrder && selectedItems.isNotEmpty(),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("price_list_selected_order_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = bi(
                                "${selectedItems.size} item${if (selectedItems.size == 1) "" else "s"} selected",
                                "${selectedItems.size} आइटम चुने गए"
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = bi("Create order directly from Price List", "प्राइस लिस्ट से सीधे ऑर्डर बनाएं"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                    IconButton(
                        onClick = { triggerSharePdf(selectedItems, "Selected (${selectedItems.size})") },
                        modifier = Modifier.testTag("price_list_selected_share_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = bi("Share selected PDF", "चुने गए PDF शेयर करें"),
                            tint = IosPalette.SystemPink
                        )
                    }
                    TextButton(
                        onClick = { selectedItemIds = emptySet() },
                        modifier = Modifier.testTag("price_list_clear_selection_button")
                    ) {
                        Text(bi("Clear", "हटाएं"))
                    }
                    Button(
                        onClick = {
                            val chosen = resolveOrderProducts(selectedItems)
                            selectedItemIds = emptySet()
                            onCreateOrderWithProducts(chosen)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("price_list_create_order_selected_button")
                    ) {
                        Icon(Icons.Filled.ShoppingCartCheckout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(bi("Order", "ऑर्डर"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceListGroupFolderCard(
    folderName: String,
    itemCount: Int,
    subGroupCount: Int,
    previewNames: String,
    photoBase64: String,
    hasCustomPhoto: Boolean,
    isSubGroup: Boolean = false,
    canEditGroupPhoto: Boolean,
    onPhotoClick: () -> Unit,
    onEditGroupPhoto: () -> Unit,
    onShareGroupPdf: () -> Unit = {},
    onOpen: () -> Unit
) {
    val isNewItemsFolder = !isSubGroup && isEmployeeNewItemFolder(folderName)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isNewItemsFolder) {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isNewItemsFolder) 1.5.dp else 1.dp,
            color = if (isNewItemsFolder) {
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("price_list_group_card_${folderName.lowercase(Locale.ROOT)}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ItemGroupCoverThumbnail(
                photoBase64 = photoBase64,
                folderName = folderName,
                isSubGroup = isSubGroup,
                isNewItemsFolder = isNewItemsFolder,
                size = 56.dp,
                onClick = onPhotoClick
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = folderName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isNewItemsFolder) {
                        StatusPill(
                            text = bi("NEW ITEM", "नया आइटम"),
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!isSubGroup && subGroupCount > 0) {
                        StatusPill(
                            text = bi("$subGroupCount sub", "$subGroupCount सब ग्रुप"),
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    StatusPill(
                        text = bi("$itemCount items", "$itemCount आइटम"),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                if (previewNames.isNotBlank()) {
                    Text(
                        text = previewNames,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (canEditGroupPhoto && !isSubGroup) {
                IconButton(
                    onClick = onEditGroupPhoto,
                    modifier = Modifier.testTag("price_list_group_photo_btn_${folderName.lowercase(Locale.ROOT)}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddAPhoto,
                        contentDescription = if (hasCustomPhoto) {
                            bi("Change photo for $folderName", "$folderName की फोटो बदलें")
                        } else {
                            bi("Add photo for $folderName", "$folderName पर फोटो लगाएं")
                        },
                        tint = if (hasCustomPhoto) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(
                onClick = onOpen,
                modifier = Modifier.testTag("price_list_group_open_${folderName.lowercase(Locale.ROOT)}")
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isSubGroup) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = bi("Open $folderName", "$folderName खोलें"),
                            tint = if (isSubGroup) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceListItemCard(
    item: PriceListItem,
    isAdmin: Boolean,
    canDelete: Boolean,
    canCreateOrder: Boolean,
    isSelected: Boolean,
    showDateBadge: Boolean = false,
    showDescriptions: Boolean = true,
    showRatesAndGst: Boolean = true,
    onToggleSelect: () -> Unit,
    onQuickOrder: () -> Unit,
    onPhotoClick: () -> Unit,
    onShareItem: () -> Unit = {},
    onShareItemPdf: () -> Unit = {},
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                if (canCreateOrder) onToggleSelect()
            }
            .testTag("price_list_item_card_${item.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canCreateOrder) {
                    IconButton(
                        onClick = onToggleSelect,
                        modifier = Modifier.testTag("price_list_select_${item.id}")
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                            contentDescription = bi("Select ${item.name}", "${item.name} चुनें"),
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                ProductPhotoThumbnail(
                    photoBase64 = item.photoBase64,
                    productName = item.name,
                    size = 56.dp,
                    category = item.effectiveGroup(),
                    onClick = if (item.hasPhoto()) onPhotoClick else null
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = item.effectiveGroup(),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (item.gstPercent > 0.0) {
                            StatusPill(
                                text = "GST ${BdEntFormatter.formatQty(item.gstPercent)}%",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                    if (showDateBadge) {
                        val dateStr = CatalogFilterEngine.formatDateTime(
                            maxOf(
                                item.updatedAt?.toDate()?.time ?: 0L,
                                item.createdAt?.toDate()?.time ?: 0L
                            )
                        )
                        if (dateStr.isNotBlank()) {
                            Text(
                                text = dateStr,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (showRatesAndGst) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = BdEntFormatter.formatInr(item.rate),
                            style = MonoCurrencyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "/ ${item.unit.ifBlank { "Pcs" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (showRatesAndGst && (item.mrp > 0.0 || item.minOrderQty.isNotBlank() || item.gstPercent > 0.0)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (item.mrp > 0.0) {
                        Text(
                            text = "MRP: ${BdEntFormatter.formatInr(item.mrp)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (item.minOrderQty.isNotBlank()) {
                        Text(
                            text = "MOQ: ${item.minOrderQty}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (item.gstPercent > 0.0) {
                        Text(
                            text = bi(
                                "Incl. GST: ${BdEntFormatter.formatInr(item.rateWithGst())}",
                                "GST सहित: ${BdEntFormatter.formatInr(item.rateWithGst())}"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (showDescriptions && item.description.isNotBlank()) {
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onShareItem,
                    modifier = Modifier.testTag("price_list_share_item_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = bi("Share ${item.name}", "${item.name} शेयर करें"),
                        tint = IosPalette.SystemBlue
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canCreateOrder) {
                        FilledTonalButton(
                            onClick = onQuickOrder,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("price_list_quick_order_${item.id}")
                        ) {
                            Icon(Icons.Filled.ShoppingCartCheckout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(bi("+ Order", "+ ऑर्डर"), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (isAdmin) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("price_list_edit_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = bi("Edit ${item.name}", "${item.name} बदलें"),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (canDelete) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("price_list_delete_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = bi("Delete ${item.name}", "${item.name} हटाएं"),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceListItemFormDialog(
    editingItem: PriceListItem?,
    existingGroups: List<String>,
    existingSubGroups: List<String>,
    initialGroup: String,
    initialSubGroup: String,
    isAdmin: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        name: String,
        category: String,
        subGroup: String,
        unit: String,
        rate: Double,
        gstPercent: Double,
        mrp: Double,
        minOrderQty: String,
        description: String,
        photoBase64: String
    ) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val scope = rememberCoroutineScope()

    var name by remember(editingItem) { mutableStateOf(editingItem?.name.orEmpty()) }
    var category by remember(editingItem, initialGroup) {
        mutableStateOf(editingItem?.category ?: EMPLOYEE_NEW_ITEMS_FOLDER)
    }
    var subGroup by remember(editingItem, initialSubGroup) { mutableStateOf(editingItem?.subGroup ?: initialSubGroup) }
    var unit by remember(editingItem) { mutableStateOf(editingItem?.unit?.ifBlank { "Pcs" } ?: "Pcs") }
    var rateText by remember(editingItem) {
        mutableStateOf(editingItem?.rate?.takeIf { it > 0.0 }?.let { BdEntFormatter.formatQty(it) }.orEmpty())
    }
    var gstText by remember(editingItem) {
        mutableStateOf(editingItem?.gstPercent?.takeIf { it > 0.0 }?.let { BdEntFormatter.formatQty(it) }.orEmpty())
    }
    var mrpText by remember(editingItem) {
        mutableStateOf(editingItem?.mrp?.takeIf { it > 0.0 }?.let { BdEntFormatter.formatQty(it) }.orEmpty())
    }
    var moq by remember(editingItem) { mutableStateOf(editingItem?.minOrderQty.orEmpty()) }
    var description by remember(editingItem) { mutableStateOf(editingItem?.description.orEmpty()) }
    var photoBase64 by remember(editingItem) { mutableStateOf(editingItem?.photoBase64.orEmpty()) }
    var isEncodingPhoto by remember { mutableStateOf(false) }
    var showCameraX by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val previewBitmap = remember(photoBase64) {
        OrderPhotoHelper.decodeBase64ToBitmap(photoBase64)?.asImageBitmap()
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isEncodingPhoto = true
                OrderPhotoHelper.encodeUriToCompressedBase64(context, uri)
                    .onSuccess { photoBase64 = it }
                    .onFailure { onError(it.message ?: "Failed to load image") }
                isEncodingPhoto = false
            }
        }
    }

    if (showCameraX) {
        CameraXCaptureScreen(
            title = bi("Capture Price List Photo", "प्राइस लिस्ट फोटो खींचें"),
            onPhotoCaptured = { file ->
                showCameraX = false
                scope.launch {
                    isEncodingPhoto = true
                    OrderPhotoHelper.encodeFileToCompressedBase64(context, file)
                        .onSuccess { photoBase64 = it }
                        .onFailure { onError(it.message ?: "Failed to encode photo") }
                    isEncodingPhoto = false
                }
            },
            onPickFromGallery = {
                showCameraX = false
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDismiss = { showCameraX = false }
        )
        return
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy && !isEncodingPhoto) onDismiss() },
        title = {
            Text(
                text = if (editingItem == null) {
                    bi("Add Price List Item", "प्राइस लिस्ट आइटम जोड़ें")
                } else {
                    bi("Edit Price List Item", "प्राइस लिस्ट आइटम बदलें")
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (editingItem == null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = bi(
                                "Every newly created item is saved automatically in the \"$EMPLOYEE_NEW_ITEMS_FOLDER\" folder at the top of Items Catalog. Main Admin or Admin can move it to any main folder.",
                                "हर नया आइटम अपने आप आइटम लिस्ट के सबसे ऊपर \"$EMPLOYEE_NEW_ITEMS_FOLDER\" फ़ोल्डर में सेव होगा। मेन एडमिन या एडमिन इसे किसी भी मेन फ़ोल्डर में डाल सकते हैं।"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Item Photo Picker Preview
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.size(68.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            when {
                                isEncodingPhoto -> CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                previewBitmap != null -> Image(
                                    bitmap = previewBitmap,
                                    contentDescription = name.ifBlank { "Item photo" },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                else -> Icon(
                                    imageVector = Icons.Filled.AddAPhoto,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(
                                onClick = { showCameraX = true },
                                enabled = !isBusy && !isEncodingPhoto,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(bi("Camera", "कैमरा"), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = {
                                    galleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !isBusy && !isEncodingPhoto,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(bi("Gallery", "गैलरी"), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                        if (photoBase64.isNotBlank()) {
                            Text(
                                text = bi("Photo locked — cannot be deleted", "फ़ोटो सुरक्षित है — डिलीट नहीं होगी"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; validationError = null },
                    label = { Text(bi("Item Name *", "आइटम का नाम *")) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("price_list_form_name")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it; validationError = null },
                        label = { Text(bi("Rate (INR) *", "रेट (₹) *")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("price_list_form_rate")
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text(bi("Unit", "इकाई")) },
                        singleLine = true,
                        modifier = Modifier.weight(0.75f)
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("Pcs", "Box", "Carton", "Set", "Kg", "Mtr", "Can", "ml", "Ltr")) { unitOption ->
                        FilterChip(
                            selected = unit.equals(unitOption, ignoreCase = true),
                            onClick = { unit = unitOption },
                            label = { Text(unitOption, maxLines = 1) },
                            modifier = Modifier.testTag("price_list_unit_${unitOption.lowercase()}")
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = gstText,
                        onValueChange = { gstText = it },
                        label = { Text("GST %") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = mrpText,
                        onValueChange = { mrpText = it },
                        label = { Text("MRP (INR)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                val isLockedToNewItemFolder = editingItem == null
                OutlinedTextField(
                    value = if (isLockedToNewItemFolder) EMPLOYEE_NEW_ITEMS_FOLDER else category,
                    onValueChange = { if (!isLockedToNewItemFolder) category = it },
                    readOnly = isLockedToNewItemFolder,
                    label = {
                        Text(
                            if (isLockedToNewItemFolder) bi("Item Folder (Auto)", "आइटम फ़ोल्डर (ऑटो)")
                            else bi("Item Group", "आइटम ग्रुप")
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("price_list_form_group")
                )

                if (!isLockedToNewItemFolder && existingGroups.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(existingGroups.take(12)) { grp ->
                            FilterChip(
                                selected = category.equals(grp, ignoreCase = true),
                                onClick = { category = grp },
                                label = { Text(grp, maxLines = 1) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = subGroup,
                    onValueChange = { subGroup = it },
                    label = { Text(bi("Sub Group (Optional)", "सब ग्रुप (वैकल्पिक)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (existingSubGroups.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(existingSubGroups.take(10)) { sub ->
                            FilterChip(
                                selected = subGroup.equals(sub, ignoreCase = true),
                                onClick = { subGroup = sub },
                                label = { Text(sub, maxLines = 1) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = moq,
                    onValueChange = { moq = it },
                    label = { Text(bi("Min Order Qty (Optional)", "न्यूनतम ऑर्डर मात्रा (वैकल्पिक)")) },
                    placeholder = { Text("e.g. 10 Pcs / 1 Box") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(bi("Description / Specs (Optional)", "विवरण / स्पेक्स (वैकल्पिक)")) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy && !isEncodingPhoto,
                onClick = {
                    val cleanName = name.trim()
                    val parsedRate = rateText.trim().toDoubleOrNull()
                    val parsedGst = gstText.trim().toDoubleOrNull() ?: 0.0
                    val parsedMrp = mrpText.trim().toDoubleOrNull() ?: 0.0
                    if (cleanName.isBlank()) {
                        validationError = biText(lang, "Please enter item name.", "कृपया आइटम का नाम दर्ज करें।")
                        return@Button
                    }
                    if (parsedRate == null || parsedRate < 0.0) {
                        validationError = biText(lang, "Please enter a valid rate.", "कृपया सही रेट दर्ज करें।")
                        return@Button
                    }
                    onSave(
                        editingItem?.id,
                        cleanName,
                        category.trim(),
                        subGroup.trim(),
                        unit.trim().ifBlank { "Pcs" },
                        parsedRate,
                        parsedGst.coerceIn(0.0, 100.0),
                        parsedMrp.coerceAtLeast(0.0),
                        moq.trim(),
                        description.trim(),
                        photoBase64
                    )
                },
                modifier = Modifier.testTag("price_list_form_save_button")
            ) {
                Text(bi("Save", "सेव करें"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy && !isEncodingPhoto) {
                Text(bi("Cancel", "रद्द करें"))
            }
        }
    )
}
