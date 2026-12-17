package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BackupPayload
import com.example.data.BdEntRepository
import com.example.data.CatalogFolder
import com.example.data.CloudSyncState
import com.example.data.DashboardMetrics
import com.example.data.DeletedEntry
import com.example.data.EMPLOYEE_NEW_ITEMS_FOLDER
import com.example.data.FirestoreSyncProvider
import com.example.data.ItemGroupPhoto
import com.example.data.PrimaryDataStore
import com.example.data.LocationGroupMetric
import com.example.data.MasterItemListImporter
import com.example.data.MasterPartyListImporter
import com.example.data.Order
import com.example.data.OrderLineItem
import com.example.data.OrderLocationGroup
import com.example.data.OrderStatus
import com.example.data.Party
import com.example.data.PartyLedgerSummary
import com.example.data.PartyType
import com.example.data.Payment
import com.example.data.PaymentMode
import com.example.data.PriceListItem
import com.example.data.Product
import com.example.data.StaffMember
import com.example.data.StaffRole
import com.example.data.StockMovement
import com.example.data.SyncedCollection
import com.example.data.isEmployeeNewItemFolder
import com.example.data.normalizeItemGroupPhotoKey
import com.example.data.normalizePriceListKey
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

data class MasterImportProgress(
    val isImporting: Boolean = false,
    val importedCount: Int = 0,
    val totalCount: Int = 0,
    val statusLabel: String = ""
)

sealed interface BdEntUiState {
    data object Loading : BdEntUiState
    data class Ready(
        val parties: List<Party>,
        val products: List<Product>,
        val priceListItems: List<PriceListItem> = emptyList(),
        val itemGroupPhotos: Map<String, ItemGroupPhoto> = emptyMap(),
        val catalogFolders: List<CatalogFolder> = emptyList(),
        val stockMovements: List<StockMovement>,
        val orders: List<Order>,
        val payments: List<Payment>,
        val staff: List<StaffMember>,
        val partySummaries: List<PartyLedgerSummary>,
        val metrics: DashboardMetrics,
        val syncState: CloudSyncState = CloudSyncState()
    ) : BdEntUiState
    data class Error(
        val message: String,
        val isPermissionDenied: Boolean = false,
        val isQuotaExceeded: Boolean = false
    ) : BdEntUiState
}

private data class CoreBusinessData(
    val partiesSync: SyncedCollection<Party>,
    val productsSync: SyncedCollection<Product>,
    val ordersSync: SyncedCollection<Order>,
    val payments: List<Payment>
)

private data class CatalogExtras(
    val priceListSync: SyncedCollection<PriceListItem>,
    val itemGroupPhotos: List<ItemGroupPhoto>,
    val catalogFolders: List<CatalogFolder>
)

class BdEntViewModel(
    private val repository: BdEntRepository,
    private val currentRole: StaffRole,
    private val isBootstrapOwner: Boolean = false,
    private val isMainAdmin: Boolean = isBootstrapOwner,
    private val canDeliverOrder: Boolean = (currentRole == StaffRole.ADMIN),
    private val canCreateItem: Boolean = (currentRole == StaffRole.ADMIN),
    private val canViewPriceList: Boolean = (currentRole == StaffRole.ADMIN),
    private val canDelete: Boolean = (currentRole == StaffRole.ADMIN),
    initialAllowedLocationGroups: Set<OrderLocationGroup> = OrderLocationGroup.entries.toSet()
) : ViewModel() {

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    val deletedEntries: StateFlow<List<DeletedEntry>> =
        if (isMainAdmin) PrimaryDataStore.deletedEntries else MutableStateFlow(emptyList())

    private val _masterImportProgress = MutableStateFlow(MasterImportProgress())
    val masterImportProgress: StateFlow<MasterImportProgress> = _masterImportProgress.asStateFlow()
    private val masterImportRunning = AtomicBoolean(false)

    private val _partyImportProgress = MutableStateFlow(MasterImportProgress())
    val partyImportProgress: StateFlow<MasterImportProgress> = _partyImportProgress.asStateFlow()
    private val partyImportRunning = AtomicBoolean(false)
    private val descriptionBackfillRunning = AtomicBoolean(false)

    private val isAnyAdmin: Boolean
        get() = isMainAdmin || currentRole == StaffRole.ADMIN

    private val _allowedLocationGroups = MutableStateFlow(initialAllowedLocationGroups)

    fun setAllowedLocationGroups(groups: Set<OrderLocationGroup>) {
        val target = if (isMainAdmin) {
            OrderLocationGroup.entries.toSet()
        } else {
            groups
        }
        if (_allowedLocationGroups.value != target) {
            _allowedLocationGroups.value = target
        }
    }

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _syncRetryTick = MutableStateFlow(0)
    @Volatile
    private var lastServerSyncMillis: Long = 0L

    fun retrySync() {
        viewModelScope.launch {
            repository.refreshAuthSession()
            _syncRetryTick.value = _syncRetryTick.value + 1
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            _busy.value = true
            val result = try {
                repository.waitForPendingWrites()
            } finally {
                _busy.value = false
            }
            result.onSuccess {
                val ready = uiState.value as? BdEntUiState.Ready
                val invCount = ready?.products?.size ?: 0
                val ordCount = ready?.orders?.size ?: 0
                val fbLive = com.example.data.PrimaryDataStore.firebaseLive.value
                val sbLive = com.example.data.PrimaryDataStore.supabaseLive.value
                val modeLabel = when {
                    fbLive && sbLive -> "Firebase + Supabase Live"
                    sbLive -> "Supabase Live"
                    fbLive -> "Firebase Live"
                    else -> "Local Cache Saved"
                }
                emitMessage("$modeLabel: $invCount items & $ordCount orders synced")
            }.onFailure { err ->
                emitMessage(err.message ?: "Saved locally — will sync to Firebase & Supabase when online")
            }
        }
    }

    private fun <T> kotlinx.coroutines.flow.Flow<List<T>>.fallbackEmptyOnPermissionDenied(
        collectionLabel: String
    ): kotlinx.coroutines.flow.Flow<List<T>> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            Log.w(TAG, "Permission denied for optional collection $collectionLabel; falling back to empty list", firestoreError)
            emit(emptyList())
        } else {
            throw error
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<BdEntUiState> = _syncRetryTick.flatMapLatest {
        // Employees never list /staff to stay strictly compliant with RBAC Firestore rules.
        val staffFlow = if (currentRole == StaffRole.ADMIN) {
            repository.observeStaff().fallbackEmptyOnPermissionDenied("staff")
        } else {
            flowOf(emptyList())
        }

        val stockMovementsFlow = if (currentRole == StaffRole.ADMIN) {
            repository.observeStockMovements(currentRole).fallbackEmptyOnPermissionDenied("stock_movements")
        } else {
            flowOf(emptyList())
        }

        val priceListFlow = if (isMainAdmin || canViewPriceList) {
            repository.observePriceListItemsWithSync().catch { error ->
                val firestoreError = FirestoreSyncProvider.extractFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    Log.w(TAG, "Permission denied for optional collection price_list_items; falling back to empty list", firestoreError)
                    emit(SyncedCollection(emptyList()))
                } else {
                    throw error
                }
            }
        } else {
            flowOf(SyncedCollection(emptyList()))
        }

        val itemGroupPhotosFlow = repository.observeItemGroupPhotos()
            .fallbackEmptyOnPermissionDenied("item_group_photos")

        val catalogFoldersFlow = repository.observeCatalogFolders()
            .fallbackEmptyOnPermissionDenied("catalog_folders")

        val catalogExtrasFlow = combine(
            priceListFlow,
            itemGroupPhotosFlow,
            catalogFoldersFlow
        ) { priceListSync, groupPhotos, catalogFolders ->
            CatalogExtras(priceListSync, groupPhotos, catalogFolders)
        }

        val coreDataFlow = combine(
            repository.observePartiesWithSync(currentRole),
            repository.observeProductsWithSync(),
            repository.observeOrdersWithSync(currentRole),
            repository.observePayments(currentRole)
        ) { partiesSync, productsSync, ordersSync, payments ->
            CoreBusinessData(partiesSync, productsSync, ordersSync, payments)
        }

        combine(
            coreDataFlow,
            catalogExtrasFlow,
            stockMovementsFlow,
            staffFlow,
            _allowedLocationGroups
        ) { core, extras, rawMovements, rawStaff, allowedGroups ->
            val syncState = CloudSyncState.fromSnapshots(
                inventory = core.productsSync,
                orders = core.ordersSync,
                additionalQuotaExceeded = core.partiesSync.isQuotaExceeded || extras.priceListSync.isQuotaExceeded,
                previousCloudSyncMillis = lastServerSyncMillis
            )
            if (syncState.lastCloudSyncMillis > lastServerSyncMillis) {
                lastServerSyncMillis = syncState.lastCloudSyncMillis
            }

            val parties = core.partiesSync.items.sortedBy { it.name.lowercase(Locale.ROOT) }
            val products = core.productsSync.items.sortedBy { it.name.lowercase(Locale.ROOT) }
            val stockMovements = rawMovements.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            val scopedOrders = when {
                isMainAdmin -> core.ordersSync.items
                currentRole == StaffRole.ADMIN -> core.ordersSync.items.filter { order ->
                    val group = order.resolvedLocationGroup()
                    if (group != null) {
                        group in allowedGroups
                    } else {
                        allowedGroups.size >= OrderLocationGroup.entries.size
                    }
                }
                // Employee orders are already strictly scoped by OrderRepository to their own orders + split/delivered parts
                else -> core.ordersSync.items
            }
            val orders = scopedOrders.sortedWith(
                compareByDescending<Order> { it.orderDateMillis }
                    .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
            )
            val payments = core.payments.sortedWith(
                compareByDescending<Payment> { it.paymentDateMillis }
                    .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
            )
            val staff = rawStaff.sortedWith(
                compareByDescending<StaffMember> { it.active }
                    .thenBy { if (it.resolvedRole() == StaffRole.ADMIN) 0 else 1 }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )

            val saleOrders = orders.filter { it.isSaleOrder() }
            val purchaseOrders = orders.filter { it.isPurchaseOrder() }
            val deliveryNotes = orders.filter { it.isDeliveryNote() }
            val trackableOrders = orders.filterNot { it.isEstimate() }
            val estimates = orders.filter { it.isEstimate() }

            val ordersByParty = saleOrders.groupBy { it.partyId }
            val paymentsByParty = payments.groupBy { it.partyId }

            val partySummaries = parties.map { party ->
                val pOrders = ordersByParty[party.id].orEmpty()
                val pPayments = paymentsByParty[party.id].orEmpty()
                val totalOrdersAmt = pOrders.sumOf { it.grandTotal }
                val totalPaidAmt = pPayments.sumOf { it.amount }
                val pendingDue = party.openingBalance + totalOrdersAmt - totalPaidAmt
                PartyLedgerSummary(
                    party = party,
                    totalOrderAmount = totalOrdersAmt,
                    totalPaidAmount = totalPaidAmt,
                    pendingDue = pendingDue,
                    orderCount = pOrders.size,
                    paymentCount = pPayments.size
                )
            }

            val totalReceivable = partySummaries.sumOf { maxOf(0.0, it.pendingDue) }
            val totalSalesValue = saleOrders.sumOf { it.grandTotal }
            val totalEstimateValue = estimates.sumOf { it.grandTotal }
            val totalCollected = payments.sumOf { it.amount }
            val lowStockCount = products.count { it.lowStockAlert() }
            val outOfStockCount = products.count { it.outOfStock() }
            val totalStockUnits = products.sumOf { maxOf(0.0, it.stockQty) }
            val totalStockVal = products.sumOf { it.stockValue() }

            val visibleLocationGroups = if (isMainAdmin) {
                OrderLocationGroup.entries
            } else {
                OrderLocationGroup.entries.filter { it in allowedGroups }
            }
            val locationGroupMetrics = visibleLocationGroups.map { group ->
                val groupRecords = orders.filter { it.resolvedLocationGroup() == group }
                val groupSaleOrders = groupRecords.filter { it.isSaleOrder() }
                val groupEstimates = groupRecords.filter { it.isEstimate() }
                val groupPurchaseOrders = groupRecords.filter { it.isPurchaseOrder() }
                val groupDeliveryNotes = groupRecords.filter { it.isDeliveryNote() }
                LocationGroupMetric(
                    group = group,
                    orderCount = groupSaleOrders.size,
                    estimateCount = groupEstimates.size,
                    purchaseOrderCount = groupPurchaseOrders.size,
                    deliveryNoteCount = groupDeliveryNotes.size,
                    totalValue = groupSaleOrders.sumOf { it.grandTotal }
                )
            }

            val pendingItemCount = trackableOrders.sumOf { it.pendingItemCount() }
            val ordersWithPendingItems = trackableOrders.count { it.hasPendingItems() }

            val metrics = DashboardMetrics(
                totalOrders = saleOrders.size,
                totalEstimates = estimates.size,
                totalPurchaseOrders = purchaseOrders.size,
                totalDeliveryNotes = deliveryNotes.size,
                totalEstimateValue = totalEstimateValue,
                pendingOrders = trackableOrders.count {
                    !it.isCancelled() && (it.resolvedStatus() == OrderStatus.PENDING || it.strictPendingItemCount() > 0)
                },
                dispatchedOrders = trackableOrders.count { !it.isCancelled() && it.resolvedStatus() == OrderStatus.DISPATCHED },
                notStockOrders = trackableOrders.count { !it.isCancelled() && it.resolvedStatus() == OrderStatus.NOT_STOCK },
                pendingItemCount = pendingItemCount,
                ordersWithPendingItems = ordersWithPendingItems,
                lowStockCount = lowStockCount,
                outOfStockCount = outOfStockCount,
                totalStockUnits = totalStockUnits,
                totalReceivable = totalReceivable,
                totalSalesValue = totalSalesValue,
                totalCollected = totalCollected,
                totalStockValuation = totalStockVal,
                locationGroupMetrics = locationGroupMetrics
            )

            val priceListItems = extras.priceListSync.items.sortedBy { it.name.lowercase(Locale.ROOT) }
            val itemGroupPhotos = extras.itemGroupPhotos
                .filter { it.hasPhoto() }
                .associateBy { it.effectiveKey() }

            BdEntUiState.Ready(
                parties = parties,
                products = products,
                priceListItems = priceListItems,
                itemGroupPhotos = itemGroupPhotos,
                catalogFolders = extras.catalogFolders,
                stockMovements = stockMovements,
                orders = orders,
                payments = payments,
                staff = staff,
                partySummaries = partySummaries,
                metrics = metrics,
                syncState = syncState
            ) as BdEntUiState
        }
            .catch { error ->
                val firestoreError = FirestoreSyncProvider.extractFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing BD Ent Firestore collections", error)
                val isDenied = firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                val isQuota = FirestoreSyncProvider.isQuotaExceededError(error)
                emit(
                    BdEntUiState.Error(
                        message = firestoreError?.message ?: error.message ?: "Failed to sync BD Enterprises data.",
                        isPermissionDenied = isDenied,
                        isQuotaExceeded = isQuota
                    )
                )
            }
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = BdEntUiState.Loading
        )

    fun nextSuggestedOrderNumber(existingOrders: List<Order>): String {
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val nextNum = existingOrders.size + 1
        return String.format(Locale.US, "BD-%d-%04d", year, nextNum)
    }

    fun emitMessage(text: String) {
        _messages.tryEmit(text)
    }

    // --- STAFF MANAGEMENT (ADMIN ONLY) ---

    fun saveStaffMember(
        email: String,
        name: String,
        role: StaffRole,
        active: Boolean,
        canCreateOrder: Boolean,
        canCreateEstimate: Boolean,
        canCreatePurchaseOrder: Boolean = false,
        canDeliverOrder: Boolean = (role == StaffRole.ADMIN),
        canCreateItem: Boolean = (role == StaffRole.ADMIN),
        canViewPriceList: Boolean = (role == StaffRole.ADMIN),
        canDelete: Boolean = (role == StaffRole.ADMIN),
        canAccessLocalIndore: Boolean = true,
        canAccessOutOfIndore: Boolean = true,
        canAccessShopOrder: Boolean = true,
        canAccessCounterOutside: Boolean = true,
        isUpdate: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        if (!isMainAdmin) {
            emitMessage("Only Main Admin can add staff or change Admin/Employee rights")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.saveStaffMember(
                emailRaw = email,
                name = name,
                role = role,
                active = active,
                canCreateOrder = canCreateOrder,
                canCreateEstimate = canCreateEstimate,
                canCreatePurchaseOrder = canCreatePurchaseOrder,
                canDeliverOrder = canDeliverOrder,
                canCreateItem = canCreateItem,
                canViewPriceList = canViewPriceList,
                canDelete = canDelete,
                canAccessLocalIndore = canAccessLocalIndore,
                canAccessOutOfIndore = canAccessOutOfIndore,
                canAccessShopOrder = canAccessShopOrder,
                canAccessCounterOutside = canAccessCounterOutside,
                isUpdate = isUpdate
            )
            _busy.value = false
            result.onSuccess {
                emitMessage(if (isUpdate) "Staff access updated" else "${role.label} added successfully")
                onSuccess()
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not save staff member")
            }
        }
    }

    fun updateStaffPermissions(
        email: String,
        canCreateOrder: Boolean,
        canCreateEstimate: Boolean,
        canCreatePurchaseOrder: Boolean,
        canDeliverOrder: Boolean,
        canCreateItem: Boolean,
        canViewPriceList: Boolean,
        canDelete: Boolean,
        canAccessLocalIndore: Boolean,
        canAccessOutOfIndore: Boolean,
        canAccessShopOrder: Boolean,
        canAccessCounterOutside: Boolean
    ) {
        if (!isMainAdmin) {
            emitMessage("Only Main Admin can change Admin/Employee permissions")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.updateStaffPermissions(
                email = email,
                canCreateOrder = canCreateOrder,
                canCreateEstimate = canCreateEstimate,
                canCreatePurchaseOrder = canCreatePurchaseOrder,
                canDeliverOrder = canDeliverOrder,
                canCreateItem = canCreateItem,
                canViewPriceList = canViewPriceList,
                canDelete = canDelete,
                canAccessLocalIndore = canAccessLocalIndore,
                canAccessOutOfIndore = canAccessOutOfIndore,
                canAccessShopOrder = canAccessShopOrder,
                canAccessCounterOutside = canAccessCounterOutside
            )
            _busy.value = false
            result.onSuccess {
                emitMessage("Staff permissions updated")
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not update permissions")
            }
        }
    }

    fun toggleStaffActive(email: String, active: Boolean) {
        if (!isMainAdmin) {
            emitMessage("Only Main Admin can activate or suspend staff accounts")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.toggleStaffActive(email, active)
            _busy.value = false
            result.onSuccess {
                emitMessage(if (active) "Staff access activated" else "Staff access suspended")
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not update staff status")
            }
        }
    }

    fun deleteStaffMember(email: String) {
        if (!isMainAdmin) {
            emitMessage("Only Main Admin can remove staff accounts")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.deleteStaffMember(email)
            _busy.value = false
            result.onSuccess {
                emitMessage("Staff member removed")
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not remove staff member")
            }
        }
    }

    // --- PARTY OPERATIONS ---

    fun saveParty(
        existingId: String?,
        name: String,
        mobile: String,
        gstOrAddress: String,
        city: String = "",
        transportName: String = "",
        partyType: PartyType,
        openingBalance: Double,
        onSuccess: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.saveParty(
                existingId = existingId,
                name = name,
                mobile = mobile,
                gstOrAddress = gstOrAddress,
                city = city,
                transportName = transportName,
                partyType = partyType,
                openingBalance = openingBalance
            )
            _busy.value = false
            result.onSuccess { savedId ->
                emitMessage(if (existingId.isNullOrBlank()) "Party added" else "Party updated")
                onSuccess(savedId)
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not save party")
            }
        }
    }

    fun autoDefineMissingPartyCities(updates: Map<String, String>) {
        if (updates.isEmpty()) {
            emitMessage("All parties already have cities defined")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.batchUpdatePartyCities(updates)
            _busy.value = false
            result.onSuccess { count ->
                emitMessage("Auto-defined cities saved for $count parties")
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not save auto-detected cities")
            }
        }
    }

    fun deleteParty(partyId: String) {
        if (!isMainAdmin) {
            emitMessage("Only Main Admin can permanently delete parties")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.deleteParty(partyId)
            _busy.value = false
            result.onSuccess {
                emitMessage("Party deleted")
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not delete party")
            }
        }
    }

    // --- PRODUCT / INVENTORY OPERATIONS ---

    private fun resolveItemFolderForRole(
        isNewItem: Boolean,
        requestedCategory: String,
        requestedSubGroup: String
    ): Pair<String, String> {
        val cleanCategory = requestedCategory.trim()
        val cleanSubGroup = requestedSubGroup.trim()
        if (isNewItem) {
            val preservedSubGroup = when {
                cleanSubGroup.isNotEmpty() -> cleanSubGroup
                cleanCategory.isNotEmpty() && !isEmployeeNewItemFolder(cleanCategory) -> cleanCategory
                else -> ""
            }
            return EMPLOYEE_NEW_ITEMS_FOLDER to preservedSubGroup
        }
        val normalizedCategory = if (isEmployeeNewItemFolder(cleanCategory)) {
            EMPLOYEE_NEW_ITEMS_FOLDER
        } else {
            cleanCategory
        }
        return normalizedCategory to cleanSubGroup
    }

    fun saveProduct(
        existingId: String?,
        name: String,
        sku: String,
        unit: String,
        category: String = "",
        subGroup: String = "",
        location: String = "",
        purchaseRate: Double,
        sellingRate: Double,
        gstPercent: Double = 0.0,
        stockQty: Double,
        minAlertLevel: Double,
        description: String = "",
        photoBase64: String = "",
        previousStockQty: Double? = null,
        onSuccess: () -> Unit = {}
    ) {
        val isNewItem = existingId.isNullOrBlank()
        if (isNewItem && !canCreateItem) {
            emitMessage("Admin permission required to create new items")
            return
        }
        val (resolvedCategory, resolvedSubGroup) = resolveItemFolderForRole(
            isNewItem = isNewItem,
            requestedCategory = category,
            requestedSubGroup = subGroup
        )
        val resolvedDescription = description.trim()
        val existingSavedPhoto = if (!isNewItem) {
            (uiState.value as? BdEntUiState.Ready)?.products
                ?.firstOrNull { it.id == existingId }
                ?.photoBase64
                .orEmpty()
        } else {
            ""
        }
        val finalPhotoBase64 = photoBase64.trim().ifBlank { existingSavedPhoto }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.saveProduct(
                existingId = existingId,
                name = name,
                sku = sku,
                unit = unit,
                category = resolvedCategory,
                subGroup = resolvedSubGroup,
                location = location,
                purchaseRate = purchaseRate,
                sellingRate = sellingRate,
                gstPercent = gstPercent,
                stockQty = stockQty,
                minAlertLevel = minAlertLevel,
                description = resolvedDescription,
                photoBase64 = finalPhotoBase64,
                previousStockQty = previousStockQty
            )
            _busy.value = false
            if (result.isFailure) {
                emitMessage(result.exceptionOrNull()?.message ?: "Could not save item")
                return@launch
            }

            val message = when {
                isNewItem -> "Item saved in '$EMPLOYEE_NEW_ITEMS_FOLDER' folder (top of Items Catalog)"
                else -> "Item updated"
            }
            emitMessage(message)
            onSuccess()
        }
    }

    fun renameItemGroup(
        oldGroupName: String,
        newGroupName: String,
        onSuccess: (String) -> Unit = {}
    ) {
        if (currentRole != StaffRole.ADMIN) {
            emitMessage("Only Main Admin or Admin can edit item folders")
            return
        }
        if (isEmployeeNewItemFolder(oldGroupName)) {
            emitMessage("Move items individually from '$EMPLOYEE_NEW_ITEMS_FOLDER' to a main folder")
            return
        }
        val cleanNew = com.example.data.normalizeCatalogFolderPath(newGroupName)
        if (cleanNew.isEmpty()) {
            emitMessage("Please enter a valid folder name")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.renameItemGroup(oldGroupName, cleanNew)
            _busy.value = false
            result.onSuccess { count ->
                emitMessage("Folder updated to \"$cleanNew\" ($count item${if (count == 1) "" else "s"})")
                onSuccess(cleanNew)
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not update folder")
            }
        }
    }

    fun createCatalogFolder(
        parentPath: String?,
        folderName: String,
        onSuccess: (String) -> Unit = {}
    ) {
        if (!isMainAdmin && !canCreateItem) {
            emitMessage("You don't have permission to create folders")
            return
        }
        val cleanName = com.example.data.normalizeCatalogFolderPath(folderName)
        if (cleanName.isEmpty()) {
            emitMessage("Please enter a valid folder name")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.createCatalogFolder(parentPath, cleanName)
            _busy.value = false
            result.onSuccess { createdPath ->
                emitMessage("Folder created: $createdPath")
                onSuccess(createdPath)
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not create folder")
            }
        }
    }

    fun moveProductsToFolder(
        products: List<Product>,
        targetFolderPath: String,
        onSuccess: () -> Unit = {}
    ) {
        if (!isMainAdmin && !canCreateItem) {
            emitMessage("You don't have permission to move items")
            return
        }
        if (products.isEmpty()) return
        viewModelScope.launch {
            _busy.value = true
            val result = repository.moveProductsToFolder(products, targetFolderPath)
            _busy.value = false
            result.onSuccess { count ->
                val dest = com.example.data.normalizeCatalogFolderPath(targetFolderPath).ifBlank { "General" }
                emitMessage("$count item${if (count == 1) "" else "s"} moved to $dest")
                onSuccess()
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not move items")
            }
        }
    }

    fun renameItemSubGroup(
        groupName: String,
        oldSubGroupName: String,
        newSubGroupName: String,
        onSuccess: (String) -> Unit = {}
    ) {
        if (currentRole != StaffRole.ADMIN) {
            emitMessage("Only Main Admin or Admin can edit item sub folders")
            return
        }
        val cleanNew = newSubGroupName.trim().take(60)
        viewModelScope.launch {
            _busy.value = true
            val result = repository.renameItemSubGroup(groupName, oldSubGroupName, cleanNew)
            _busy.value = false
            result.onSuccess { count ->
                val display = cleanNew.ifBlank { "General" }
                emitMessage("Sub group updated to \"$display\" ($count item${if (count == 1) "" else "s"})")
                onSuccess(display)
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not update sub group")
            }
        }
    }

    fun updateProductGroup(
        product: Product,
        newGroupName: String,
        newSubGroupName: String,
        onSuccess: () -> Unit = {}
    ) {
        if (currentRole != StaffRole.ADMIN) {
            emitMessage("Only Main Admin or Admin can move items to a main folder")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.updateProductGroup(product, newGroupName, newSubGroupName)
            _busy.value = false
            result.onSuccess {
                val targetLabel = newGroupName.trim().ifBlank { "General" }
                emitMessage("\"${product.name}\" moved to $targetLabel")
                onSuccess()
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not change item group")
            }
        }
    }

    fun adjustStock(
        product: Product,
        deltaQty: Double,
        reason: String = "",
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.adjustProductStock(product, deltaQty, reason)
            _busy.value = false
            result.onSuccess {
                emitMessage(if (deltaQty > 0) "Stock added to ${product.name}" else "Stock deducted from ${product.name}")
                onSuccess()
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not adjust stock")
            }
        }
    }

    fun deleteProduct(productId: String) {
        if (!isMainAdmin) {
            emitMessage("Only Main Admin can permanently delete items")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.deleteProduct(productId)
            _busy.value = false
            result.onSuccess {
                emitMessage("Item permanently deleted")
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not remove item")
            }
        }
    }

    fun deleteProductsPermanently(
        productIds: List<String>,
        onSuccess: () -> Unit = {}
    ) {
        if (!isMainAdmin) {
            emitMessage("Only Main Admin can permanently delete items")
            return
        }
        val cleanIds = productIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return
        viewModelScope.launch {
            _busy.value = true
            val result = repository.deleteProductsPermanently(cleanIds)
            _busy.value = false
            result.onSuccess { count ->
                emitMessage("$count item${if (count == 1) "" else "s"} permanently deleted")
                onSuccess()
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not delete selected items")
            }
        }
    }

    // --- BULK MASTER ITEM LIST IMPORT & ONE-TIME V2 CATALOG REPLACEMENT ---

    fun autoTriggerMasterImportIfNeeded(context: Context) {
        if (currentRole != StaffRole.ADMIN) return
        val ready = uiState.value as? BdEntUiState.Ready ?: return
        if (ready.syncState.isQuotaExceeded || ready.syncState.isUsingLocalCache) return
        val prefs = context.getSharedPreferences(MASTER_IMPORT_PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_MASTER_CATALOG_V2_DONE, false)) return
        if (!masterImportRunning.compareAndSet(false, true)) return

        val appContext = context.applicationContext
        viewModelScope.launch {
            try {
                // Check cloud catalog version first so replacement runs strictly ONCE across all devices
                // and deleted items NEVER reappear after app updates or reinstalls.
                val cloudVersion = com.example.data.FirestoreDualBridge.getCatalogVersion().getOrNull().orEmpty()
                if (cloudVersion == MasterItemListImporter.CATALOG_VERSION) {
                    appContext.getSharedPreferences(MASTER_IMPORT_PREFS, Context.MODE_PRIVATE)
                        .edit()
                        .putBoolean(KEY_MASTER_CATALOG_V2_DONE, true)
                        .putBoolean(KEY_MASTER_IMPORT_V1_DONE, true)
                        .apply()
                    return@launch
                }

                _masterImportProgress.value = MasterImportProgress(
                    isImporting = true,
                    importedCount = 0,
                    totalCount = MasterItemListImporter.BUNDLED_ITEM_COUNT_HINT,
                    statusLabel = "Replacing old catalog with new item list..."
                )
                val parsedItems = withContext(Dispatchers.IO) {
                    MasterItemListImporter.loadBundledMasterItems(appContext)
                }
                val result = repository.replaceCatalogWithBundledMasterV2(
                    items = parsedItems,
                    onProgress = { written, totalToImport ->
                        _masterImportProgress.value = MasterImportProgress(
                            isImporting = true,
                            importedCount = written,
                            totalCount = totalToImport,
                            statusLabel = "Uploading new catalog $written / $totalToImport items..."
                        )
                    }
                )
                result.onSuccess { count ->
                    appContext.getSharedPreferences(MASTER_IMPORT_PREFS, Context.MODE_PRIVATE)
                        .edit()
                        .putBoolean(KEY_MASTER_CATALOG_V2_DONE, true)
                        .putBoolean(KEY_MASTER_IMPORT_V1_DONE, true)
                        .apply()
                    emitMessage("Item Catalogue updated with $count new items (existing orders untouched)")
                }.onFailure { err ->
                    Log.w(TAG, "Auto V2 catalog replacement failed; will retry on next launch", err)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Error during V2 catalog replacement", e)
            } finally {
                _masterImportProgress.value = MasterImportProgress()
                masterImportRunning.set(false)
            }
        }
    }

    fun importBundledMasterItems(context: Context, isAutoTrigger: Boolean = false) {
        if (currentRole != StaffRole.ADMIN) {
            if (!isAutoTrigger) {
                emitMessage("Only Main Admin or Admin can import master item list")
            }
            return
        }
        if (!masterImportRunning.compareAndSet(false, true)) {
            if (!isAutoTrigger) {
                emitMessage("Item list import is already running...")
            }
            return
        }
        val appContext = context.applicationContext
        viewModelScope.launch {
            try {
                val cloudVersion = com.example.data.FirestoreDualBridge.getCatalogVersion().getOrNull().orEmpty()
                val parsedItems = withContext(Dispatchers.IO) {
                    MasterItemListImporter.loadBundledMasterItems(appContext)
                }
                if (cloudVersion != MasterItemListImporter.CATALOG_VERSION) {
                    _masterImportProgress.value = MasterImportProgress(
                        isImporting = true,
                        importedCount = 0,
                        totalCount = parsedItems.size,
                        statusLabel = "Replacing old catalog with new item list..."
                    )
                    val replaceResult = repository.replaceCatalogWithBundledMasterV2(
                        items = parsedItems,
                        onProgress = { written, totalToImport ->
                            _masterImportProgress.value = MasterImportProgress(
                                isImporting = true,
                                importedCount = written,
                                totalCount = totalToImport,
                                statusLabel = "Uploading new catalog $written / $totalToImport items..."
                            )
                        }
                    )
                    replaceResult.onSuccess { count ->
                        appContext.getSharedPreferences(MASTER_IMPORT_PREFS, Context.MODE_PRIVATE)
                            .edit()
                            .putBoolean(KEY_MASTER_CATALOG_V2_DONE, true)
                            .putBoolean(KEY_MASTER_IMPORT_V1_DONE, true)
                            .apply()
                        emitMessage("Replaced old catalog permanently with $count new items (orders untouched)")
                    }.onFailure { err ->
                        if (!isAutoTrigger) {
                            emitMessage(err.message ?: "Could not replace item catalog")
                        }
                    }
                    return@launch
                }

                val existing = (uiState.value as? BdEntUiState.Ready)?.products.orEmpty()
                _masterImportProgress.value = MasterImportProgress(
                    isImporting = true,
                    importedCount = 0,
                    totalCount = parsedItems.size,
                    statusLabel = "Checking existing items..."
                )
                val result = repository.bulkImportProducts(
                    items = parsedItems,
                    existingProducts = existing,
                    onProgress = { written, totalToImport ->
                        _masterImportProgress.value = MasterImportProgress(
                            isImporting = true,
                            importedCount = written,
                            totalCount = totalToImport,
                            statusLabel = if (totalToImport > 0) {
                                "Importing $written / $totalToImport items..."
                            } else {
                                "Verifying catalog..."
                            }
                        )
                    }
                )
                result.onSuccess { summary ->
                    appContext.getSharedPreferences(MASTER_IMPORT_PREFS, Context.MODE_PRIVATE)
                        .edit()
                        .putBoolean(KEY_MASTER_CATALOG_V2_DONE, true)
                        .putBoolean(KEY_MASTER_IMPORT_V1_DONE, true)
                        .apply()
                    val msg = when {
                        summary.newlyImported > 0 && summary.skippedExisting > 0 ->
                            "Imported ${summary.newlyImported} new items (${summary.skippedExisting} already existed or deleted)"
                        summary.newlyImported > 0 ->
                            "All ${summary.newlyImported} items imported into Items catalog"
                        else ->
                            if (isAutoTrigger) "" else "All active master items are already in your catalog"
                    }
                    if (msg.isNotBlank()) emitMessage(msg)
                }.onFailure { err ->
                    if (!isAutoTrigger) {
                        emitMessage(err.message ?: "Could not import item list")
                    } else {
                        Log.w(TAG, "Auto master item import failed; user can retry manually", err)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Error during bundled master item import", e)
                if (!isAutoTrigger) {
                    emitMessage(e.message ?: "Could not read bundled item list")
                }
            } finally {
                _masterImportProgress.value = MasterImportProgress()
                masterImportRunning.set(false)
            }
        }
    }

    fun importItemsFromUri(context: Context, uri: Uri) {
        if (!isMainAdmin && !canCreateItem) {
            emitMessage("Create Item permission required to import items")
            return
        }
        if (!masterImportRunning.compareAndSet(false, true)) {
            emitMessage("Item list import is already running...")
            return
        }
        val appContext = context.applicationContext
        viewModelScope.launch {
            try {
                _masterImportProgress.value = MasterImportProgress(
                    isImporting = true,
                    importedCount = 0,
                    totalCount = 0,
                    statusLabel = "Reading selected item file..."
                )
                val parsedItems = withContext(Dispatchers.IO) {
                    MasterItemListImporter.loadItemsFromUri(appContext, uri)
                }
                if (parsedItems.isEmpty()) {
                    emitMessage("No valid items found in selected file")
                    return@launch
                }
                val existing = (uiState.value as? BdEntUiState.Ready)?.products.orEmpty()
                val result = repository.bulkImportProducts(
                    items = parsedItems,
                    existingProducts = existing,
                    onProgress = { written, totalToImport ->
                        _masterImportProgress.value = MasterImportProgress(
                            isImporting = true,
                            importedCount = written,
                            totalCount = totalToImport,
                            statusLabel = if (totalToImport > 0) {
                                "Importing $written / $totalToImport items..."
                            } else {
                                "Checking duplicates..."
                            }
                        )
                    }
                )
                result.onSuccess { summary ->
                    val msg = when {
                        summary.newlyImported > 0 && summary.skippedExisting > 0 ->
                            "Imported ${summary.newlyImported} items (${summary.skippedExisting} duplicates skipped)"
                        summary.newlyImported > 0 ->
                            "Imported ${summary.newlyImported} items into Items catalog"
                        else ->
                            "All ${summary.totalParsed} items in this file already exist"
                    }
                    emitMessage(msg)
                }.onFailure { err ->
                    emitMessage(err.message ?: "Could not import selected file")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Error importing items from file URI", e)
                emitMessage(e.message ?: "Could not read selected item file")
            } finally {
                _masterImportProgress.value = MasterImportProgress()
                masterImportRunning.set(false)
            }
        }
    }

    // --- AUTO-FILL ITEM-WISE DESCRIPTIONS FOR EXISTING CATALOG ITEMS ---

    fun autoFillMissingProductDescriptionsIfNeeded(context: Context) {
        // Disabled: item descriptions are strictly manual only.
    }

    fun fillMissingProductDescriptions(context: Context, isAutoTrigger: Boolean = false) {
        if (currentRole != StaffRole.ADMIN) {
            if (!isAutoTrigger) {
                emitMessage("Only Admin can auto-fill item descriptions")
            }
            return
        }
        val ready = uiState.value as? BdEntUiState.Ready ?: return
        val missingProducts = ready.products.filter { it.id.isNotBlank() && it.description.isBlank() }
        if (missingProducts.isEmpty()) {
            if (!isAutoTrigger) {
                emitMessage("All items already have item-wise descriptions")
            }
            return
        }
        if (!descriptionBackfillRunning.compareAndSet(false, true)) {
            if (!isAutoTrigger) {
                emitMessage("Updating item descriptions...")
            }
            return
        }
        val appContext = context.applicationContext
        viewModelScope.launch {
            try {
                val updates = withContext(Dispatchers.Default) {
                    buildMap<String, String>(missingProducts.size) {
                        for (p in missingProducts) {
                            val generated = MasterItemListImporter.generateItemDescription(
                                name = p.name,
                                category = p.category,
                                subGroup = p.subGroup,
                                sku = p.sku,
                                unit = p.unit
                            )
                            if (generated.isNotBlank()) {
                                put(p.id, generated)
                            }
                        }
                    }
                }
                if (updates.isEmpty()) return@launch
                if (!masterImportRunning.get()) {
                    _masterImportProgress.value = MasterImportProgress(
                        isImporting = true,
                        importedCount = 0,
                        totalCount = updates.size,
                        statusLabel = "Adding item-wise descriptions..."
                    )
                }
                val result = repository.bulkUpdateProductDescriptions(
                    updates = updates,
                    onProgress = { updated, total ->
                        if (!masterImportRunning.get()) {
                            _masterImportProgress.value = MasterImportProgress(
                                isImporting = true,
                                importedCount = updated,
                                totalCount = total,
                                statusLabel = "Adding descriptions $updated / $total items..."
                            )
                        }
                    }
                )
                result.onSuccess { count ->
                    appContext.getSharedPreferences(MASTER_IMPORT_PREFS, Context.MODE_PRIVATE)
                        .edit()
                        .putBoolean(KEY_MASTER_DESC_V1_DONE, true)
                        .apply()
                    if (count > 0) {
                        emitMessage("Added item-wise descriptions to $count items")
                    }
                }.onFailure { err ->
                    if (!isAutoTrigger) {
                        emitMessage(err.message ?: "Could not update item descriptions")
                    } else {
                        Log.w(TAG, "Auto item description backfill failed", err)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Error generating item-wise descriptions", e)
            } finally {
                if (!masterImportRunning.get()) {
                    _masterImportProgress.value = MasterImportProgress()
                }
                descriptionBackfillRunning.set(false)
            }
        }
    }

    // --- BULK MASTER PARTY LIST IMPORT (BUNDLED 5,571 PARTIES + TXT/CSV FILE PICKER) ---

    fun autoTriggerPartyImportIfNeeded(context: Context) {
        if (currentRole != StaffRole.ADMIN) return
        val ready = uiState.value as? BdEntUiState.Ready ?: return
        if (ready.syncState.isQuotaExceeded || ready.syncState.isUsingLocalCache) return
        val prefs = context.getSharedPreferences(MASTER_IMPORT_PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_MASTER_PARTY_V1_DONE, false)) return
        importBundledMasterParties(context = context, isAutoTrigger = true)
    }

    fun importBundledMasterParties(context: Context, isAutoTrigger: Boolean = false) {
        if (currentRole != StaffRole.ADMIN) {
            if (!isAutoTrigger) {
                emitMessage("Admin permission required to import master party list")
            }
            return
        }
        if (!partyImportRunning.compareAndSet(false, true)) {
            if (!isAutoTrigger) {
                emitMessage("Party list import is already running...")
            }
            return
        }
        val appContext = context.applicationContext
        viewModelScope.launch {
            try {
                _partyImportProgress.value = MasterImportProgress(
                    isImporting = true,
                    importedCount = 0,
                    totalCount = MasterPartyListImporter.BUNDLED_PARTY_COUNT_HINT,
                    statusLabel = "Reading party master list..."
                )
                val parsedParties = withContext(Dispatchers.IO) {
                    MasterPartyListImporter.loadBundledMasterParties(appContext)
                }
                val existing = (uiState.value as? BdEntUiState.Ready)?.parties.orEmpty()
                _partyImportProgress.value = MasterImportProgress(
                    isImporting = true,
                    importedCount = 0,
                    totalCount = parsedParties.size,
                    statusLabel = "Checking existing parties..."
                )
                val result = repository.bulkImportParties(
                    parties = parsedParties,
                    existingParties = existing,
                    onProgress = { written, totalToImport ->
                        _partyImportProgress.value = MasterImportProgress(
                            isImporting = true,
                            importedCount = written,
                            totalCount = totalToImport,
                            statusLabel = if (totalToImport > 0) {
                                "Importing $written / $totalToImport parties..."
                            } else {
                                "Verifying party directory..."
                            }
                        )
                    }
                )
                result.onSuccess { summary ->
                    appContext.getSharedPreferences(MASTER_IMPORT_PREFS, Context.MODE_PRIVATE)
                        .edit()
                        .putBoolean(KEY_MASTER_PARTY_V1_DONE, true)
                        .apply()
                    val msg = when {
                        summary.newlyImported > 0 && summary.skippedExisting > 0 ->
                            "Imported ${summary.newlyImported} new parties (${summary.skippedExisting} already existed)"
                        summary.newlyImported > 0 ->
                            "All ${summary.newlyImported} parties imported into Party Directory"
                        else ->
                            if (isAutoTrigger) "" else "All ${summary.totalParsed} master parties are already in your directory"
                    }
                    if (msg.isNotBlank()) emitMessage(msg)
                }.onFailure { err ->
                    if (!isAutoTrigger) {
                        emitMessage(err.message ?: "Could not import party list")
                    } else {
                        Log.w(TAG, "Auto master party import failed; user can retry manually", err)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Error during bundled master party import", e)
                if (!isAutoTrigger) {
                    emitMessage(e.message ?: "Could not read bundled party list")
                }
            } finally {
                _partyImportProgress.value = MasterImportProgress()
                partyImportRunning.set(false)
            }
        }
    }

    fun importPartiesFromUri(context: Context, uri: Uri) {
        if (currentRole != StaffRole.ADMIN) {
            emitMessage("Admin permission required to import party list")
            return
        }
        if (!partyImportRunning.compareAndSet(false, true)) {
            emitMessage("Party list import is already running...")
            return
        }
        val appContext = context.applicationContext
        viewModelScope.launch {
            try {
                _partyImportProgress.value = MasterImportProgress(
                    isImporting = true,
                    importedCount = 0,
                    totalCount = 0,
                    statusLabel = "Reading selected party file..."
                )
                val parsedParties = withContext(Dispatchers.IO) {
                    MasterPartyListImporter.loadPartiesFromUri(appContext, uri)
                }
                if (parsedParties.isEmpty()) {
                    emitMessage("No valid parties found in selected file")
                    return@launch
                }
                val existing = (uiState.value as? BdEntUiState.Ready)?.parties.orEmpty()
                val result = repository.bulkImportParties(
                    parties = parsedParties,
                    existingParties = existing,
                    onProgress = { written, totalToImport ->
                        _partyImportProgress.value = MasterImportProgress(
                            isImporting = true,
                            importedCount = written,
                            totalCount = totalToImport,
                            statusLabel = if (totalToImport > 0) {
                                "Importing $written / $totalToImport parties..."
                            } else {
                                "Checking duplicates..."
                            }
                        )
                    }
                )
                result.onSuccess { summary ->
                    val msg = when {
                        summary.newlyImported > 0 && summary.skippedExisting > 0 ->
                            "Imported ${summary.newlyImported} parties (${summary.skippedExisting} duplicates skipped)"
                        summary.newlyImported > 0 ->
                            "Imported ${summary.newlyImported} parties into Party Directory"
                        else ->
                            "All ${summary.totalParsed} parties in this file already exist"
                    }
                    emitMessage(msg)
                }.onFailure { err ->
                    emitMessage(err.message ?: "Could not import selected party file")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Error importing parties from file URI", e)
                emitMessage(e.message ?: "Could not read selected party file")
            } finally {
                _partyImportProgress.value = MasterImportProgress()
                partyImportRunning.set(false)
            }
        }
    }

    // --- PRICE LIST OPERATIONS (AUTO-SYNCS NEW ITEMS TO ITEMS CATALOG) ---

    fun savePriceListItem(
        existingId: String?,
        name: String,
        category: String = "",
        subGroup: String = "",
        unit: String,
        rate: Double,
        gstPercent: Double = 0.0,
        mrp: Double = 0.0,
        minOrderQty: String = "",
        description: String = "",
        photoBase64: String = "",
        onSuccess: () -> Unit = {}
    ) {
        val isNewItem = existingId.isNullOrBlank()
        if (isNewItem && !canCreateItem) {
            emitMessage("Admin permission required to add Price List items")
            return
        }
        if (!isNewItem && currentRole != StaffRole.ADMIN) {
            emitMessage("Only Admin can edit Price List items")
            return
        }
        val (resolvedCategory, resolvedSubGroup) = resolveItemFolderForRole(
            isNewItem = isNewItem,
            requestedCategory = category,
            requestedSubGroup = subGroup
        )
        val existingPriceListPhoto = if (!isNewItem) {
            (uiState.value as? BdEntUiState.Ready)?.priceListItems
                ?.firstOrNull { it.id == existingId }
                ?.photoBase64
                .orEmpty()
        } else {
            ""
        }
        val finalPriceListPhoto = photoBase64.trim().ifBlank { existingPriceListPhoto }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.savePriceListItem(
                existingId = existingId,
                name = name,
                category = resolvedCategory,
                subGroup = resolvedSubGroup,
                unit = unit,
                rate = rate,
                gstPercent = gstPercent,
                mrp = mrp,
                minOrderQty = minOrderQty,
                description = description,
                photoBase64 = finalPriceListPhoto
            )
            if (result.isFailure) {
                _busy.value = false
                emitMessage(result.exceptionOrNull()?.message ?: "Could not save price list item")
                return@launch
            }

            // Automatically sync new Price List items into the main Items Catalog (products) if not already present
            var syncedToCatalog = false
            val ready = uiState.value as? BdEntUiState.Ready
            val targetKey = normalizePriceListKey(name)
            val alreadyInCatalog = ready?.products?.any {
                normalizePriceListKey(it.name) == targetKey
            } == true
            if (isNewItem && !alreadyInCatalog && canCreateItem) {
                val resolvedDesc = description.trim()
                val prodRes = repository.saveProduct(
                    existingId = null,
                    name = name,
                    sku = "",
                    unit = unit,
                    category = resolvedCategory,
                    subGroup = resolvedSubGroup,
                    location = "",
                    purchaseRate = rate,
                    sellingRate = rate,
                    gstPercent = gstPercent,
                    stockQty = 0.0,
                    minAlertLevel = 0.0,
                    description = resolvedDesc,
                    photoBase64 = photoBase64,
                    previousStockQty = null
                )
                syncedToCatalog = prodRes.isSuccess
            }
            _busy.value = false
            val msg = when {
                isNewItem && syncedToCatalog ->
                    "Saved to Price List & '$EMPLOYEE_NEW_ITEMS_FOLDER' folder (top of Items Catalog)"
                isNewItem ->
                    "Price List item added to '$EMPLOYEE_NEW_ITEMS_FOLDER' folder"
                else ->
                    "Price List item updated"
            }
            emitMessage(msg)
            onSuccess()
        }
    }

    fun deletePriceListItem(itemId: String) {
        if (!isMainAdmin) {
            emitMessage("Only Main Admin can permanently delete Price List items")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.deletePriceListItem(itemId)
            _busy.value = false
            result.onSuccess {
                emitMessage("Price List item deleted")
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not remove price list item")
            }
        }
    }

    // --- ITEM GROUP FOLDER COVER PHOTOS ---

    fun saveItemGroupPhoto(
        groupName: String,
        photoBase64: String,
        onSuccess: () -> Unit = {}
    ) {
        if (!isMainAdmin && !canCreateItem) {
            emitMessage("Create Item permission required to update group photo")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.saveItemGroupPhoto(groupName, photoBase64)
            _busy.value = false
            result.onSuccess {
                emitMessage("Group photo updated for $groupName")
                onSuccess()
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not update group photo")
            }
        }
    }

    fun deleteItemGroupPhoto(
        groupName: String,
        onSuccess: () -> Unit = {}
    ) {
        emitMessage("Once added, group photo cannot be deleted")
    }

    // --- ORDER OPERATIONS ---

    fun createOrder(
        orderNumber: String,
        party: Party,
        orderDateMillis: Long,
        status: OrderStatus,
        items: List<OrderLineItem>,
        taxPercent: Double,
        discountAmount: Double,
        advancePaid: Double,
        advancePaymentMode: PaymentMode,
        notes: String,
        onSuccess: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.createOrderWithStockDeduction(
                orderNumber = orderNumber,
                party = party,
                orderDateMillis = orderDateMillis,
                status = status,
                items = items,
                taxPercent = taxPercent,
                discountAmount = discountAmount,
                advancePaid = advancePaid,
                advancePaymentMode = advancePaymentMode,
                notes = notes
            )
            _busy.value = false
            result.onSuccess { orderId ->
                emitMessage("Order created")
                onSuccess(orderId)
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not create order")
            }
        }
    }

    fun updateOrderStatus(orderId: String, newStatus: OrderStatus) {
        if (!canDeliverOrder) {
            emitMessage("Deliver Order permission required to dispatch or deliver orders")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.updateOrderStatus(orderId, newStatus)
            _busy.value = false
            result.onSuccess {
                emitMessage("Order marked ${newStatus.label}")
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not update status")
            }
        }
    }

    fun deleteOrder(orderId: String, onSuccess: () -> Unit = {}) {
        if (!isMainAdmin) {
            emitMessage("Only Main Admin can permanently delete orders")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.deleteOrder(orderId)
            _busy.value = false
            result.onSuccess {
                emitMessage("Order deleted")
                onSuccess()
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not delete order")
            }
        }
    }

    // --- PAYMENT OPERATIONS ---

    fun recordPayment(
        party: Party,
        amount: Double,
        paymentMode: PaymentMode,
        paymentDateMillis: Long,
        referenceNote: String,
        orderId: String = "",
        orderNumber: String = "",
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.recordPayment(
                party = party,
                amount = amount,
                paymentMode = paymentMode,
                paymentDateMillis = paymentDateMillis,
                referenceNote = referenceNote,
                orderId = orderId,
                orderNumber = orderNumber
            )
            _busy.value = false
            result.onSuccess {
                emitMessage("Payment recorded")
                onSuccess()
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not record payment")
            }
        }
    }

    fun deletePayment(paymentId: String) {
        if (!isMainAdmin) {
            emitMessage("Only Main Admin can permanently delete payment entries")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.deletePayment(paymentId)
            _busy.value = false
            result.onSuccess {
                emitMessage("Payment entry deleted")
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not delete payment")
            }
        }
    }

    // --- MAIN ADMIN ONLY: PERMANENTLY DELETE ARCHIVED DELETED ENTRIES ---

    fun permanentlyDeleteDeletedEntry(entryId: String) {
        if (!isMainAdmin) return
        viewModelScope.launch {
            _busy.value = true
            val result = PrimaryDataStore.permanentlyDeleteDeletedEntry(entryId)
            _busy.value = false
            result.onSuccess {
                emitMessage("Entry permanently deleted")
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not permanently delete entry")
            }
        }
    }

    fun permanentlyClearAllDeletedEntries() {
        if (!isMainAdmin) return
        viewModelScope.launch {
            _busy.value = true
            val result = PrimaryDataStore.permanentlyClearAllDeletedEntries()
            _busy.value = false
            result.onSuccess { count ->
                emitMessage("Permanently deleted $count archived entry(s)")
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not clear deleted entries")
            }
        }
    }

    // --- JSON RESTORE (ADMIN ONLY) ---

    fun restoreBackup(backup: BackupPayload, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.restoreBackup(backup)
            _busy.value = false
            result.onSuccess { count ->
                emitMessage("Restored $count records to BD Enterprises cloud")
                onSuccess()
            }.onFailure { err ->
                emitMessage(err.message ?: "Restore failed")
            }
        }
    }

    private companion object {
        const val TAG = "BdEntVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val MASTER_IMPORT_PREFS = "bd_ent_master_import"
        const val KEY_MASTER_IMPORT_V1_DONE = "master_item_list_v1_done"
        const val KEY_MASTER_CATALOG_V2_DONE = "master_item_catalog_v3_20261214_done"
        const val KEY_MASTER_PARTY_V1_DONE = "master_party_list_v1_done"
        const val KEY_MASTER_DESC_V1_DONE = "master_item_desc_v1_done"
    }
}
