package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BusinessFirm
import com.example.data.CloudSyncStatus
import com.example.data.DeliveryItemOutcome
import com.example.data.DeliveryProofType
import com.example.data.Order
import com.example.data.OrderDocumentType
import com.example.data.OrderLineItem
import com.example.data.OrderRepository
import com.example.data.OrderStatus
import com.example.data.Party
import com.example.data.PaymentMode
import com.example.data.StaffRole
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

sealed interface OrderUiState {
    data object Loading : OrderUiState
    data class Ready(
        val orders: List<Order>,
        val totalSalesValue: Double,
        val totalEstimateCount: Int,
        val totalPurchaseOrderCount: Int = 0,
        val totalDeliveryNoteCount: Int = 0,
        val totalEstimateValue: Double,
        val pendingCount: Int,
        val dispatchedCount: Int,
        val deliveredCount: Int,
        val notStockCount: Int = 0,
        val syncStatus: CloudSyncStatus = CloudSyncStatus.LIVE_SYNCED,
        val isFromCache: Boolean = false,
        val hasPendingWrites: Boolean = false
    ) : OrderUiState
    data class Error(val message: String) : OrderUiState
}

/**
 * ViewModel dedicated to creating, reading, storing, and updating [Order] & Sale Estimate documents
 * in Firebase Firestore via [OrderRepository].
 */
class OrderViewModel(
    private val orderRepository: OrderRepository,
    private val currentRole: StaffRole,
    private val canDeliverOrder: Boolean = (currentRole == StaffRole.ADMIN),
    private val canDelete: Boolean = (currentRole == StaffRole.ADMIN),
    private val isMainAdmin: Boolean = false
) : ViewModel() {

    private fun currentOrdersList(): List<Order> =
        com.example.data.PrimaryDataStore.orders.value.ifEmpty {
            (uiState.value as? OrderUiState.Ready)?.orders.orEmpty()
        }

    private fun findOrderById(orderId: String): Order? =
        com.example.data.PrimaryDataStore.orders.value.firstOrNull { it.id == orderId }
            ?: (uiState.value as? OrderUiState.Ready)?.orders?.firstOrNull { it.id == orderId }

    private fun checkOrderEditable(order: Order?): Boolean {
        if (order != null && order.isFinalDeliveryLocked() && !isMainAdmin) {
            _messages.tryEmit("Final Delivery order is View Only — only Main Admin can edit.")
            return false
        }
        return true
    }

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _selectedOrder = MutableStateFlow<Order?>(null)
    val selectedOrder: StateFlow<Order?> = _selectedOrder.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _syncRetryTick = MutableStateFlow(0)

    fun retrySync() {
        _syncRetryTick.value = _syncRetryTick.value + 1
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<OrderUiState> = _syncRetryTick.flatMapLatest {
        orderRepository.observeOrdersWithSync(currentRole)
            .map { synced ->
                val sorted = synced.items.sortedWith(
                    compareByDescending<Order> { it.orderDateMillis }
                        .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                )
                val saleOrders = sorted.filter { it.isSaleOrder() }
                val purchaseOrders = sorted.filter { it.isPurchaseOrder() }
                val deliveryNotes = sorted.filter { it.isDeliveryNote() }
                val trackableOrders = sorted.filterNot { it.isEstimate() }
                val estimates = sorted.filter { it.isEstimate() }
                val syncStatus = when {
                    synced.hasPendingWrites -> CloudSyncStatus.SYNCING_CHANGES
                    synced.isFromCache -> CloudSyncStatus.OFFLINE_CACHE
                    else -> CloudSyncStatus.LIVE_SYNCED
                }
                OrderUiState.Ready(
                    orders = sorted,
                    totalSalesValue = saleOrders.sumOf { it.grandTotal },
                    totalEstimateCount = estimates.size,
                    totalPurchaseOrderCount = purchaseOrders.size,
                    totalDeliveryNoteCount = deliveryNotes.size,
                    totalEstimateValue = estimates.sumOf { it.grandTotal },
                    pendingCount = trackableOrders.count { it.effectiveOrderStatus() == OrderStatus.PENDING },
                    dispatchedCount = trackableOrders.count { it.effectiveOrderStatus() == OrderStatus.DISPATCHED },
                    deliveredCount = trackableOrders.count { it.effectiveOrderStatus() == OrderStatus.DELIVERED },
                    notStockCount = trackableOrders.count { it.effectiveOrderStatus() == OrderStatus.NOT_STOCK },
                    syncStatus = syncStatus,
                    isFromCache = synced.isFromCache,
                    hasPendingWrites = synced.hasPendingWrites
                ) as OrderUiState
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing Firestore orders collection", error)
                emit(
                    OrderUiState.Error(
                        firestoreError?.message ?: error.message ?: "Failed to load orders."
                    )
                )
            }
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = OrderUiState.Loading
        )

    fun nextSuggestedOrderNumber(
        existingOrders: List<Order>,
        documentType: OrderDocumentType = OrderDocumentType.ORDER,
        firm: BusinessFirm = BusinessFirm.BD_ENTERPRISES
    ): String {
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val used = existingOrders.map { it.orderNumber.trim().uppercase(Locale.ROOT) }.toSet()
        val firmCode = firm.shortCode
        val prefix = when (documentType) {
            OrderDocumentType.ESTIMATE -> "EST-$firmCode"
            OrderDocumentType.PURCHASE_ORDER -> "PI-$firmCode"
            OrderDocumentType.DELIVERY_NOTE -> "DN-$firmCode"
            OrderDocumentType.ORDER -> firmCode
        }
        var count = existingOrders.count { it.resolvedDocumentType() == documentType } + 1
        while (true) {
            val candidate = String.format(Locale.US, "%s-%d-%04d", prefix, year, count)
            if (candidate.uppercase(Locale.ROOT) !in used) return candidate
            count++
        }
    }

    fun loadOrder(orderId: String, onLoaded: (Order?) -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            val result = orderRepository.getOrderById(orderId)
            _busy.value = false
            result.onSuccess { order ->
                _selectedOrder.value = order
                onLoaded(order)
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not load order")
            }
        }
    }

    fun storeOrder(order: Order, onSuccess: (String) -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            val result = orderRepository.storeOrder(order)
            _busy.value = false
            result.onSuccess { orderId ->
                _messages.tryEmit(
                    when (order.resolvedDocumentType()) {
                        OrderDocumentType.ESTIMATE -> "Sale Estimate saved"
                        OrderDocumentType.PURCHASE_ORDER -> "PI saved"
                        OrderDocumentType.DELIVERY_NOTE -> "Delivery Note saved"
                        OrderDocumentType.ORDER -> "Order saved"
                    }
                )
                onSuccess(orderId)
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not save document")
            }
        }
    }

    fun createOrder(
        orderNumber: String,
        party: Party,
        documentType: OrderDocumentType = OrderDocumentType.ORDER,
        orderLocation: String = "",
        transportName: String = "",
        orderDateMillis: Long,
        status: OrderStatus,
        items: List<OrderLineItem>,
        taxPercent: Double,
        gstInclusive: Boolean = false,
        discountAmount: Double,
        advancePaid: Double,
        advancePaymentMode: PaymentMode,
        notes: String,
        photoBase64: String = "",
        photoBase64List: List<String> = emptyList(),
        existingOrders: List<Order> = emptyList(),
        firmId: String = "",
        onSuccess: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = try {
                val effectiveStatus = if (canDeliverOrder) status else OrderStatus.PENDING
                val effectiveItems = if (canDeliverOrder) items else items.map { it.copy(delivered = false) }
                val resolvedPhotos = if (photoBase64List.isNotEmpty()) {
                    photoBase64List.filter { it.isNotBlank() }
                } else if (photoBase64.isNotBlank()) {
                    listOf(photoBase64)
                } else {
                    emptyList()
                }
                val currentOrders = existingOrders.ifEmpty { currentOrdersList() }
                orderRepository.createOrMergeOrderWithStockDeduction(
                    orderNumber = orderNumber,
                    party = party,
                    documentType = documentType,
                    orderLocation = orderLocation,
                    transportName = transportName,
                    orderDateMillis = orderDateMillis,
                    status = effectiveStatus,
                    items = effectiveItems,
                    taxPercent = taxPercent,
                    gstInclusive = false,
                    discountAmount = discountAmount,
                    advancePaid = advancePaid,
                    advancePaymentMode = advancePaymentMode,
                    notes = notes,
                    photoBase64 = resolvedPhotos.firstOrNull().orEmpty(),
                    photoBase64List = resolvedPhotos,
                    existingOrders = currentOrders,
                    isAdmin = (currentRole == StaffRole.ADMIN),
                    firmId = firmId
                )
            } finally {
                _busy.value = false
            }
            val resolvedPhotos = if (photoBase64List.isNotEmpty()) {
                photoBase64List.filter { it.isNotBlank() }
            } else if (photoBase64.isNotBlank()) {
                listOf(photoBase64)
            } else {
                emptyList()
            }
            result.onSuccess { outcome ->
                if (outcome.wasMerged) {
                    val itemsPreview = outcome.mergedItemNames.take(2).joinToString(", ")
                    val suffix = if (itemsPreview.isNotBlank()) " ($itemsPreview)" else ""
                    _messages.tryEmit(
                        "Same party & item merged into existing ${outcome.orderNumber}$suffix — no duplicate order created"
                    )
                } else {
                    val hasPhotos = resolvedPhotos.isNotEmpty()
                    val photoWord = if (resolvedPhotos.size > 1) "${resolvedPhotos.size} photos" else "photo"
                    _messages.tryEmit(
                        when {
                            documentType == OrderDocumentType.ESTIMATE && hasPhotos ->
                                "Sale Estimate & $photoWord saved"
                            documentType == OrderDocumentType.ESTIMATE ->
                                "Sale Estimate created"
                            documentType == OrderDocumentType.PURCHASE_ORDER && hasPhotos ->
                                "PI & $photoWord saved"
                            documentType == OrderDocumentType.PURCHASE_ORDER ->
                                "PI created"
                            documentType == OrderDocumentType.DELIVERY_NOTE && hasPhotos ->
                                "Delivery Note & $photoWord saved"
                            documentType == OrderDocumentType.DELIVERY_NOTE ->
                                "Delivery Note created"
                            hasPhotos ->
                                "Order & $photoWord saved"
                            else ->
                                "Order created"
                        }
                    )
                }
                onSuccess(outcome.orderId)
            }.onFailure { err ->
                _messages.tryEmit(
                    err.message ?: when (documentType) {
                        OrderDocumentType.ESTIMATE -> "Could not create sale estimate"
                        OrderDocumentType.PURCHASE_ORDER -> "Could not create PI"
                        OrderDocumentType.DELIVERY_NOTE -> "Could not create delivery note"
                        OrderDocumentType.ORDER -> "Could not create order"
                    }
                )
            }
        }
    }

    fun updateOrder(
        orderId: String,
        orderNumber: String,
        party: Party,
        documentType: OrderDocumentType,
        orderLocation: String,
        transportName: String = "",
        orderDateMillis: Long,
        status: OrderStatus,
        items: List<OrderLineItem>,
        taxPercent: Double,
        gstInclusive: Boolean = false,
        discountAmount: Double,
        notes: String,
        photoBase64: String = "",
        photoBase64List: List<String> = emptyList(),
        firmId: String = "",
        onSuccess: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val existingOrder = findOrderById(orderId)
            if (!checkOrderEditable(existingOrder)) return@launch
            _busy.value = true
            val result = try {
                val effectiveStatus = if (canDeliverOrder) status else OrderStatus.PENDING
                val effectiveItems = if (canDeliverOrder) items else items.map { it.copy(delivered = false) }
                val incomingPhotos = if (photoBase64List.isNotEmpty()) {
                    photoBase64List.filter { it.isNotBlank() }
                } else if (photoBase64.isNotBlank()) {
                    listOf(photoBase64)
                } else {
                    emptyList()
                }
                val existingSavedPhotos = existingOrder?.allPhotosBase64().orEmpty()
                val resolvedPhotos = (existingSavedPhotos + incomingPhotos)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .take(com.example.data.OrderPhotoHelper.MAX_ORDER_PHOTOS)
                orderRepository.updateOrder(
                    orderId = orderId,
                    orderNumber = orderNumber,
                    party = party,
                    documentType = documentType,
                    orderLocation = orderLocation,
                    transportName = transportName,
                    orderDateMillis = orderDateMillis,
                    status = effectiveStatus,
                    items = effectiveItems,
                    taxPercent = taxPercent,
                    gstInclusive = false,
                    discountAmount = discountAmount,
                    notes = notes,
                    photoBase64 = resolvedPhotos.firstOrNull().orEmpty(),
                    photoBase64List = resolvedPhotos,
                    callerIsMainAdmin = isMainAdmin,
                    firmId = firmId
                )
            } finally {
                _busy.value = false
            }
            result.onSuccess { updatedId ->
                _messages.tryEmit(
                    when (documentType) {
                        OrderDocumentType.ESTIMATE -> "Sale Estimate updated"
                        OrderDocumentType.PURCHASE_ORDER -> "PI updated"
                        OrderDocumentType.DELIVERY_NOTE -> "Delivery Note updated"
                        OrderDocumentType.ORDER -> "Order updated"
                    }
                )
                onSuccess(updatedId)
            }.onFailure { err ->
                _messages.tryEmit(
                    err.message ?: when (documentType) {
                        OrderDocumentType.ESTIMATE -> "Could not update sale estimate"
                        OrderDocumentType.PURCHASE_ORDER -> "Could not update PI"
                        OrderDocumentType.DELIVERY_NOTE -> "Could not update delivery note"
                        OrderDocumentType.ORDER -> "Could not update order"
                    }
                )
            }
        }
    }

    fun convertEstimateToOrder(
        estimate: Order,
        existingOrders: List<Order>,
        onSuccess: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val nextNumber = nextSuggestedOrderNumber(existingOrders, OrderDocumentType.ORDER, estimate.resolvedFirm())
            val result = orderRepository.convertEstimateToOrder(estimate, nextNumber)
            _busy.value = false
            result.onSuccess { newOrderId ->
                _messages.tryEmit("Estimate converted to Order $nextNumber")
                onSuccess(newOrderId)
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not convert estimate to order")
            }
        }
    }

    fun splitEstimateToWarehouses(
        estimate: Order,
        selections: List<com.example.data.EstimateWarehouseItemSelection>,
        targetStatus: OrderStatus = OrderStatus.PENDING,
        existingOrders: List<Order> = emptyList(),
        onSuccess: (com.example.data.EstimateWarehouseSplitResult) -> Unit = {}
    ) {
        if (currentRole != StaffRole.ADMIN) {
            _messages.tryEmit("Only Main Admin or Admin can split Sale Estimates to warehouses")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = try {
                val currentOrders = existingOrders.ifEmpty { currentOrdersList() }
                orderRepository.splitEstimateToWarehouses(
                    estimate = estimate,
                    selections = selections,
                    targetStatus = targetStatus,
                    existingOrders = currentOrders
                )
            } finally {
                _busy.value = false
            }
            result.onSuccess { splitRes ->
                val count = splitRes.createdOrders.size
                val summary = splitRes.createdOrders.joinToString(", ") { created ->
                    val grp = created.resolvedLocationGroup()?.label ?: created.orderLocation
                    "${created.orderNumber} ($grp)"
                }
                val remainingCount = splitRes.remainingEstimate?.items?.count {
                    (it.quantity - it.deliveredQty) > 0.0001
                } ?: 0
                val remSuffix = if (remainingCount > 0) {
                    " • Estimate updated ($remainingCount item(s) still remaining)"
                } else {
                    " • Estimate updated (all items uploaded)"
                }
                _messages.tryEmit("Uploaded to $count warehouse order(s): $summary$remSuffix")
                onSuccess(splitRes)
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not split estimate to warehouses")
            }
        }
    }

    fun convertPiToOrder(
        piOrder: Order,
        existingOrders: List<Order>,
        onSuccess: (String) -> Unit = {}
    ) {
        if (!piOrder.isPurchaseOrder() || piOrder.resolvedStatus() != OrderStatus.PENDING) {
            _messages.tryEmit("Only Pending PI orders can be converted to Sale Order")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val nextNumber = nextSuggestedOrderNumber(existingOrders, OrderDocumentType.ORDER, piOrder.resolvedFirm())
            val result = orderRepository.convertPiToOrder(piOrder, nextNumber)
            _busy.value = false
            result.onSuccess { convertedOrderId ->
                _messages.tryEmit("Sale Order $nextNumber created from PI (PI kept separate)")
                onSuccess(convertedOrderId)
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not convert PI to Sale Order")
            }
        }
    }

    fun returnOrderToDocumentType(
        order: Order,
        targetType: OrderDocumentType,
        existingOrders: List<Order>,
        onSuccess: (String) -> Unit = {}
    ) {
        if (targetType != OrderDocumentType.ESTIMATE && targetType != OrderDocumentType.PURCHASE_ORDER) {
            return
        }
        if (!checkOrderEditable(order)) return
        if (!canDeliverOrder && order.resolvedStatus() != OrderStatus.PENDING) {
            _messages.tryEmit("Only Pending orders can be returned without Deliver Order permission")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val nextNumber = nextSuggestedOrderNumber(existingOrders, targetType, order.resolvedFirm())
            val result = orderRepository.returnOrderToDocumentType(
                order = order,
                targetType = targetType,
                newDocumentNumber = nextNumber,
                callerIsMainAdmin = isMainAdmin
            )
            _busy.value = false
            result.onSuccess { updatedOrderId ->
                val label = if (targetType == OrderDocumentType.ESTIMATE) "Sale Estimate" else "PI"
                _messages.tryEmit("Order returned to $label $nextNumber")
                onSuccess(updatedOrderId)
            }.onFailure { err ->
                val label = if (targetType == OrderDocumentType.ESTIMATE) "Sale Estimate" else "PI"
                _messages.tryEmit(err.message ?: "Could not return order to $label")
            }
        }
    }

    fun updateOrderStatus(
        orderId: String,
        newStatus: OrderStatus,
        currentItems: List<OrderLineItem>? = null,
        onDuplicateCreated: (Order) -> Unit = {}
    ) {
        val currentOrder = (uiState.value as? OrderUiState.Ready)
            ?.orders
            ?.firstOrNull { it.id == orderId }
        if (!checkOrderEditable(currentOrder)) return
        val canDirectDeliver = isMainAdmin || (currentRole == StaffRole.ADMIN && canDeliverOrder)
        if (newStatus == OrderStatus.DELIVERED && !canDirectDeliver) {
            _messages.tryEmit("Deliver Order permission required to mark an order Delivered.")
            return
        }
        val allowedForRole = isMainAdmin || canDeliverOrder
        if (!allowedForRole) {
            _messages.tryEmit("Deliver / Dispatch permission required to update order status")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            // Automatic Split & Duplicate Order when Dispatching an order that has Pending / Less / Not Stock items!
            if (newStatus == OrderStatus.DISPATCHED && currentOrder?.buildAutoSplitPlan() != null) {
                val splitResult = orderRepository.dispatchAvailableAndDuplicatePending(
                    orderId = orderId,
                    callerIsMainAdmin = isMainAdmin
                )
                _busy.value = false
                splitResult.onSuccess { outcome ->
                    _messages.tryEmit(
                        "Dispatched ${outcome.dispatchedOrder.orderNumber}! Auto duplicate ${outcome.duplicateOrder.orderNumber} created for ${outcome.duplicateOrder.items.size} pending/less/not-stock item(s)."
                    )
                    onDuplicateCreated(outcome.duplicateOrder)
                }.onFailure { err ->
                    _messages.tryEmit(err.message ?: "Could not dispatch and split order")
                }
                return@launch
            }
            val result = orderRepository.updateOrderStatus(
                orderId = orderId,
                newStatus = newStatus,
                currentItems = currentItems,
                callerIsMainAdmin = isMainAdmin
            )
            _busy.value = false
            result.onSuccess {
                _messages.tryEmit("Order marked ${newStatus.label}")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not update order status")
            }
        }
    }

    fun dispatchAvailableAndDuplicatePending(
        order: Order,
        onDuplicateCreated: (Order) -> Unit = {}
    ) {
        if (!checkOrderEditable(order)) return
        if (!isMainAdmin && !canDeliverOrder) {
            _messages.tryEmit("Deliver Order permission required to dispatch or split orders")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val splitResult = orderRepository.dispatchAvailableAndDuplicatePending(
                orderId = order.id,
                callerIsMainAdmin = isMainAdmin
            )
            _busy.value = false
            splitResult.onSuccess { outcome ->
                _messages.tryEmit(
                    "Available items dispatched in ${outcome.dispatchedOrder.orderNumber}! Duplicate order ${outcome.duplicateOrder.orderNumber} created for ${outcome.duplicateOrder.partyName}."
                )
                onDuplicateCreated(outcome.duplicateOrder)
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not split and create duplicate order")
            }
        }
    }

    fun splitOrderAllItems(
        order: Order,
        selections: List<com.example.data.OrderItemSplitSelection>,
        onDuplicateCreated: (Order) -> Unit = {}
    ) {
        if (!checkOrderEditable(order)) return
        if (!isMainAdmin && !canDeliverOrder) {
            _messages.tryEmit("Deliver Order permission required to split orders")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val splitResult = orderRepository.dispatchAvailableAndDuplicatePending(
                orderId = order.id,
                callerIsMainAdmin = isMainAdmin,
                customSelections = selections
            )
            _busy.value = false
            splitResult.onSuccess { outcome ->
                _messages.tryEmit(
                    "Split complete! Dispatched ${outcome.dispatchedOrder.items.size} item(s) in ${outcome.dispatchedOrder.orderNumber} • Pending ${outcome.duplicateOrder.items.size} item(s) in ${outcome.duplicateOrder.orderNumber}."
                )
                onDuplicateCreated(outcome.duplicateOrder)
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not split order")
            }
        }
    }

    fun mergeSplitOrderFamily(
        order: Order,
        password: String,
        onMerged: (Order) -> Unit = {}
    ) {
        val callerIsAdmin = isMainAdmin || currentRole == StaffRole.ADMIN
        if (!callerIsAdmin) {
            _messages.tryEmit("Only Main Admin or Admin can merge split entries")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = orderRepository.mergeSplitOrderFamily(
                orderId = order.id,
                password = password,
                callerIsAdmin = callerIsAdmin
            )
            _busy.value = false
            result.onSuccess { mergedOrder ->
                _messages.tryEmit(
                    "Split Entry Merge complete! ${mergedOrder.orderNumber} (${mergedOrder.items.size} item(s)) merged back."
                )
                onMerged(mergedOrder)
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not merge split entries")
            }
        }
    }

    fun trashRemainingOrderItems(order: Order) {
        if (!isMainAdmin) {
            _messages.tryEmit("Only Main Admin can trash remaining pending items")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = orderRepository.trashRemainingOrderItems(
                orderId = order.id,
                callerIsMainAdmin = isMainAdmin
            )
            _busy.value = false
            result.onSuccess { trashedSummary ->
                _messages.tryEmit(
                    "Remaining Item Trash ($trashedSummary) • ${order.rootOrderNumber()} automatically moved to Delivered"
                )
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not trash remaining items")
            }
        }
    }

    fun updateOrderItemStatus(
        order: Order,
        itemIndex: Int,
        targetStatus: OrderStatus
    ) {
        if (!checkOrderEditable(order)) return
        val canDirectDeliver = isMainAdmin || (currentRole == StaffRole.ADMIN && canDeliverOrder)
        if (targetStatus == OrderStatus.DELIVERED && !canDirectDeliver) {
            _messages.tryEmit("Deliver Order permission required to mark items Delivered.")
            return
        }
        val canSetStatus = isMainAdmin || canDeliverOrder
        if (!canSetStatus) {
            _messages.tryEmit("Deliver / Dispatch permission required to update item status")
            return
        }
        if (itemIndex !in order.items.indices) return
        val updatedItems = order.items.mapIndexed { idx, item ->
            if (idx == itemIndex) {
                if (order.isItemCancelled(item)) {
                    item.copy(cancelled = true, dispatched = false, notStock = false)
                } else {
                    when (targetStatus) {
                        OrderStatus.DELIVERED -> item.copy(
                            delivered = true,
                            deliveredQty = item.quantity,
                            dispatched = false,
                            notStock = false
                        )
                        OrderStatus.DISPATCHED -> item.copy(
                            delivered = false,
                            deliveredQty = 0.0,
                            dispatched = true,
                            notStock = false
                        )
                        OrderStatus.NOT_STOCK -> item.copy(
                            delivered = false,
                            deliveredQty = 0.0,
                            dispatched = false,
                            notStock = true
                        )
                        else -> item.copy(
                            delivered = false,
                            deliveredQty = 0.0,
                            dispatched = false,
                            notStock = false
                        )
                    }
                }
            } else {
                if (order.isItemCancelled(item)) {
                    item.copy(cancelled = true, dispatched = false, notStock = false)
                } else {
                    val curDelivered = order.isItemDelivered(item)
                    val curDispatched = order.isItemDispatched(item)
                    val curNotStock = order.isItemNotStock(item)
                    val curSent = order.itemDeliveredQty(item)
                    item.copy(
                        delivered = curDelivered,
                        deliveredQty = if (curDelivered) item.quantity else curSent.coerceIn(0.0, item.quantity),
                        dispatched = if (curDelivered || curNotStock) false else curDispatched,
                        notStock = if (curDelivered) false else curNotStock
                    )
                }
            }
        }
        val activeItems = updatedItems.filterNot { it.cancelled }
        val allCancelled = activeItems.isEmpty()
        val allDelivered = activeItems.isNotEmpty() && activeItems.all { it.delivered || it.isFullyTrashed() }
        val allNotStock = activeItems.isNotEmpty() && activeItems.all { !it.delivered && !it.isFullyTrashed() && !it.dispatched && it.notStock }
        val allDispatchedOrDelivered = activeItems.isNotEmpty() && activeItems.all { it.delivered || it.isFullyTrashed() || it.dispatched }
        val anyStrictPending = activeItems.any { !it.delivered && !it.isFullyTrashed() && !it.dispatched && !it.notStock }
        val nextStatus = when {
            allCancelled -> OrderStatus.CANCELLED
            allDelivered -> OrderStatus.DELIVERED
            allNotStock -> OrderStatus.NOT_STOCK
            allDispatchedOrDelivered -> OrderStatus.DISPATCHED
            targetStatus == OrderStatus.PENDING || anyStrictPending -> OrderStatus.PENDING
            else -> order.effectiveOrderStatus()
        }
        val targetName = order.items[itemIndex].productName
        viewModelScope.launch {
            _busy.value = true
            val result = orderRepository.updateOrderItemsDelivery(
                orderId = order.id,
                updatedItems = updatedItems,
                newStatus = nextStatus,
                callerIsMainAdmin = isMainAdmin
            )
            _busy.value = false
            result.onSuccess {
                val msg = when {
                    allDelivered -> "All items delivered — ${order.orderNumber} completed"
                    allDispatchedOrDelivered -> "All items dispatched — ${order.orderNumber} dispatched"
                    targetStatus == OrderStatus.DELIVERED -> "$targetName marked Delivered"
                    targetStatus == OrderStatus.DISPATCHED -> "$targetName marked Dispatched"
                    targetStatus == OrderStatus.NOT_STOCK -> "$targetName marked Not Stock"
                    else -> "$targetName marked Pending"
                }
                _messages.tryEmit(msg)
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not update item status")
            }
        }
    }

    fun updateOrderItemQuantity(
        order: Order,
        itemIndex: Int,
        newQuantity: Double,
        newDeliveredQty: Double,
        autoSplitAfterSave: Boolean = false,
        onDuplicateCreated: (Order) -> Unit = {},
        onSuccess: () -> Unit = {}
    ) {
        if (!checkOrderEditable(order)) return
        val canEditQty = currentRole == StaffRole.ADMIN || canDeliverOrder || order.resolvedStatus() != OrderStatus.DELIVERED
        if (!canEditQty) {
            _messages.tryEmit("Permission required to edit item quantity")
            return
        }
        if (itemIndex !in order.items.indices) return
        val targetItem = order.items[itemIndex]
        viewModelScope.launch {
            _busy.value = true
            val result = orderRepository.updateOrderItemQuantity(
                orderId = order.id,
                itemIndex = itemIndex,
                newQuantity = newQuantity,
                newDeliveredQty = newDeliveredQty,
                callerIsMainAdmin = isMainAdmin
            )
            result.onSuccess { updatedOrder ->
                if (autoSplitAfterSave && (isMainAdmin || canDeliverOrder) && updatedOrder.buildAutoSplitPlan() != null) {
                    val splitRes = orderRepository.dispatchAvailableAndDuplicatePending(
                        orderId = updatedOrder.id,
                        callerIsMainAdmin = isMainAdmin
                    )
                    _busy.value = false
                    splitRes.onSuccess { outcome ->
                        _messages.tryEmit(
                            "Dispatched ${outcome.dispatchedOrder.orderNumber}! Auto duplicate ${outcome.duplicateOrder.orderNumber} created for remaining items."
                        )
                        onDuplicateCreated(outcome.duplicateOrder)
                        onSuccess()
                    }.onFailure { err ->
                        _messages.tryEmit(err.message ?: "Quantity saved, but duplicate order split failed")
                        onSuccess()
                    }
                    return@launch
                }
                _busy.value = false
                val updatedItem = updatedOrder.items.getOrNull(itemIndex)
                val unit = updatedItem?.unit ?: targetItem.unit
                val sent = updatedItem?.let { updatedOrder.itemDeliveredQty(it) } ?: newDeliveredQty
                val pending = updatedItem?.let { updatedOrder.itemPendingQty(it) } ?: maxOf(0.0, newQuantity - newDeliveredQty)
                val msg = if (pending <= 0.0001) {
                    if (isMainAdmin) {
                        "${targetItem.productName}: ${com.example.data.BdEntFormatter.formatQty(newQuantity)} $unit delivered"
                    } else {
                        "${targetItem.productName}: ${com.example.data.BdEntFormatter.formatQty(newQuantity)} $unit dispatched"
                    }
                } else if (sent > 0.0001) {
                    "${targetItem.productName}: Sent ${com.example.data.BdEntFormatter.formatQty(sent)} $unit • Pending ${com.example.data.BdEntFormatter.formatQty(pending)} $unit"
                } else {
                    "${targetItem.productName} qty updated to ${com.example.data.BdEntFormatter.formatQty(newQuantity)} $unit"
                }
                _messages.tryEmit(msg)
                onSuccess()
            }.onFailure { err ->
                _busy.value = false
                _messages.tryEmit(err.message ?: "Could not update item quantity")
            }
        }
    }

    fun toggleOrderItemDelivered(
        order: Order,
        itemIndex: Int,
        delivered: Boolean
    ) {
        updateOrderItemStatus(
            order = order,
            itemIndex = itemIndex,
            targetStatus = if (delivered) OrderStatus.DELIVERED else OrderStatus.PENDING
        )
    }

    fun markAllOrderItemsDelivered(order: Order) {
        if (!checkOrderEditable(order)) return
        if (!isMainAdmin && !(currentRole == StaffRole.ADMIN && canDeliverOrder)) {
            _messages.tryEmit("Deliver Order permission required to directly mark an order Delivered.")
            return
        }
        if (order.items.isEmpty()) return
        val updatedItems = order.items.map {
            if (order.isItemCancelled(it)) {
                it.copy(cancelled = true, dispatched = false, notStock = false)
            } else {
                it.copy(delivered = true, deliveredQty = it.quantity, dispatched = false, notStock = false)
            }
        }
        val nextStatus = if (updatedItems.any { !it.cancelled }) OrderStatus.DELIVERED else OrderStatus.CANCELLED
        viewModelScope.launch {
            _busy.value = true
            val result = orderRepository.updateOrderItemsDelivery(
                orderId = order.id,
                updatedItems = updatedItems,
                newStatus = nextStatus,
                callerIsMainAdmin = isMainAdmin
            )
            _busy.value = false
            result.onSuccess {
                _messages.tryEmit("All items delivered — ${order.orderNumber} completed")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not mark all items delivered")
            }
        }
    }

    fun assignDeliveryBoy(
        order: Order,
        deliveryBoyEmail: String,
        deliveryBoyName: String,
        deliveryBoyPhone: String = "",
        onSuccess: () -> Unit = {}
    ) {
        if (!checkOrderEditable(order)) return
        if (!isMainAdmin && !canDeliverOrder) {
            _messages.tryEmit("Deliver Order permission required to assign a Delivery Boy")
            return
        }
        val previousEmail = order.deliveryBoyId.trim().lowercase()
        val previousName = order.deliveryBoyName.ifBlank { order.deliveryBoyId }.trim()
        val nextEmail = deliveryBoyEmail.trim().lowercase()
        val nextName = deliveryBoyName.ifBlank { deliveryBoyEmail }.trim()
        viewModelScope.launch {
            _busy.value = true
            val result = try {
                orderRepository.assignDeliveryBoy(
                    orderId = order.id,
                    deliveryBoyEmail = deliveryBoyEmail,
                    deliveryBoyName = deliveryBoyName,
                    deliveryBoyPhone = deliveryBoyPhone,
                    callerIsMainAdmin = isMainAdmin
                )
            } finally {
                _busy.value = false
            }
            result.onSuccess {
                val msg = when {
                    nextEmail.isBlank() -> {
                        if (previousName.isNotBlank()) {
                            "Removed from $previousName (${order.orderNumber})"
                        } else {
                            "Delivery Boy removed from ${order.orderNumber}"
                        }
                    }
                    previousEmail.isNotBlank() && previousEmail != nextEmail -> {
                        "Delivery changed: $previousName → $nextName (${order.orderNumber})"
                    }
                    else -> {
                        "Assigned to $nextName (${order.orderNumber})"
                    }
                }
                _messages.tryEmit(msg)
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not assign Delivery Boy")
            }
        }
    }

    fun submitDeliveryBoyCompletion(
        order: Order,
        itemOutcomes: List<DeliveryItemOutcome>,
        proofType: DeliveryProofType,
        locationLabel: String,
        note: String = "",
        extraReturnItems: String = "",
        outsideTransportMode: String = "",
        biltyNumber: String = "",
        biltyLocation: String = "",
        busNumber: String = "",
        busDriverPhone: String = "",
        busLocation: String = "",
        onSuccess: () -> Unit = {}
    ) {
        val fallbackLoc = when (outsideTransportMode.uppercase()) {
            "BILTY" -> biltyLocation.trim()
            "BUS" -> busLocation.trim()
            else -> ""
        }
        val effectiveLocation = locationLabel.trim().ifBlank { fallbackLoc }
        if (effectiveLocation.isEmpty()) {
            _messages.tryEmit("Location is mandatory! Capture location before completing delivery.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = orderRepository.completeDeliveryByDeliveryBoy(
                orderId = order.id,
                itemOutcomes = itemOutcomes,
                proofType = proofType,
                locationLabel = effectiveLocation,
                note = note,
                extraReturnItems = extraReturnItems,
                outsideTransportMode = outsideTransportMode,
                biltyNumber = biltyNumber,
                biltyLocation = biltyLocation,
                busNumber = busNumber,
                busDriverPhone = busDriverPhone,
                busLocation = busLocation,
                callerIsMainAdmin = isMainAdmin
            )
            _busy.value = false
            result.onSuccess { updated ->
                val msg = if (updated.hasReturnedItems()) {
                    "Final Delivery + Return saved for ${order.orderNumber}"
                } else {
                    "Final Delivery completed for ${order.orderNumber}"
                }
                _messages.tryEmit(msg)
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not complete delivery")
            }
        }
    }

    fun updateDeliveryBoyEntryByAdmin(
        order: Order,
        itemOutcomes: List<DeliveryItemOutcome>,
        proofType: DeliveryProofType,
        locationLabel: String,
        note: String = "",
        extraReturnItems: String = "",
        outsideTransportMode: String = "",
        biltyNumber: String = "",
        biltyLocation: String = "",
        busNumber: String = "",
        busDriverPhone: String = "",
        busLocation: String = "",
        onSuccess: () -> Unit = {}
    ) {
        val isAdminCaller = currentRole == StaffRole.ADMIN || isMainAdmin
        if (!isAdminCaller) {
            _messages.tryEmit("Only Main Admin or Admin can edit a Delivery Boy entry.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = orderRepository.updateDeliveryBoyEntryByAdmin(
                orderId = order.id,
                itemOutcomes = itemOutcomes,
                proofType = proofType,
                locationLabel = locationLabel,
                note = note,
                extraReturnItems = extraReturnItems,
                outsideTransportMode = outsideTransportMode,
                biltyNumber = biltyNumber,
                biltyLocation = biltyLocation,
                busNumber = busNumber,
                busDriverPhone = busDriverPhone,
                busLocation = busLocation,
                callerIsAdmin = isAdminCaller
            )
            _busy.value = false
            result.onSuccess {
                _messages.tryEmit("Delivery entry updated for ${order.orderNumber}")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not update delivery entry")
            }
        }
    }

    fun updateDeliveryBoyLiveLocation(
        locationLabel: String,
        silent: Boolean = false
    ) {
        val clean = locationLabel.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val result = orderRepository.updateDeliveryBoyLiveLocation(clean)
            if (!silent) {
                result.onSuccess {
                    _messages.tryEmit("Live GPS location updated: $clean")
                }.onFailure { err ->
                    _messages.tryEmit(err.message ?: "Could not update live location")
                }
            }
        }
    }

    fun removeOrderItem(order: Order, itemIndex: Int) {
        if (!checkOrderEditable(order)) return
        if (order.items.size <= 1) {
            _messages.tryEmit("Last item in order — use Delete Order to remove the entire order.")
            return
        }
        if (itemIndex !in order.items.indices) return
        val removedName = order.items[itemIndex].productName
        viewModelScope.launch {
            _busy.value = true
            val result = try {
                orderRepository.removeOrderItem(
                    orderId = order.id,
                    itemIndex = itemIndex,
                    callerIsMainAdmin = isMainAdmin
                )
            } finally {
                _busy.value = false
            }
            result.onSuccess {
                _messages.tryEmit("$removedName deleted from ${order.orderNumber}")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not delete item from order")
            }
        }
    }

    fun updateOrderNotes(orderId: String, notes: String, onSuccess: () -> Unit = {}) {
        val currentOrder = findOrderById(orderId)
        if (!checkOrderEditable(currentOrder)) return
        viewModelScope.launch {
            _busy.value = true
            val result = try {
                orderRepository.updateOrderNotes(orderId, notes, callerIsMainAdmin = isMainAdmin)
            } finally {
                _busy.value = false
            }
            result.onSuccess {
                _messages.tryEmit("Notes updated")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not update notes")
            }
        }
    }

    fun updateOrderLocation(orderId: String, orderLocation: String, onSuccess: () -> Unit = {}) {
        val currentOrder = findOrderById(orderId)
        if (!checkOrderEditable(currentOrder)) return
        viewModelScope.launch {
            _busy.value = true
            val result = try {
                orderRepository.updateOrderLocation(orderId, orderLocation, callerIsMainAdmin = isMainAdmin)
            } finally {
                _busy.value = false
            }
            result.onSuccess {
                _messages.tryEmit("Location updated")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not update location")
            }
        }
    }

    fun updateOrderPhotos(orderId: String, photosBase64: List<String>, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val existingOrder = findOrderById(orderId)
            if (!checkOrderEditable(existingOrder)) return@launch
            val existingSaved = existingOrder?.allPhotosBase64().orEmpty()
            val incoming = photosBase64.filter { it.isNotBlank() }
            val merged = (existingSaved + incoming)
                .distinct()
                .take(com.example.data.OrderPhotoHelper.MAX_ORDER_PHOTOS)
            if (existingSaved.isNotEmpty() && merged.size <= existingSaved.size && incoming.size < existingSaved.size) {
                _messages.tryEmit("Once added, photos cannot be deleted")
                return@launch
            }
            if (merged.isEmpty()) {
                _messages.tryEmit("Once added, photos cannot be deleted")
                return@launch
            }
            _busy.value = true
            val result = try {
                orderRepository.updateOrderPhotos(orderId, merged, callerIsMainAdmin = isMainAdmin)
            } finally {
                _busy.value = false
            }
            result.onSuccess {
                _messages.tryEmit(
                    when {
                        merged.size == 1 -> "Photo saved to cloud"
                        else -> "${merged.size} photos saved to cloud"
                    }
                )
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not save photos")
            }
        }
    }

    fun updateOrderPhoto(orderId: String, photoBase64: String, onSuccess: () -> Unit = {}) {
        if (photoBase64.isBlank()) {
            _messages.tryEmit("Once added, photos cannot be deleted")
            return
        }
        updateOrderPhotos(
            orderId = orderId,
            photosBase64 = listOf(photoBase64),
            onSuccess = onSuccess
        )
    }

    fun updateOrderFirm(orderId: String, firmId: String, onSuccess: () -> Unit = {}) {
        val existingOrder = findOrderById(orderId)
        if (!checkOrderEditable(existingOrder)) return
        viewModelScope.launch {
            val result = orderRepository.updateOrderFirm(orderId, firmId, callerIsMainAdmin = isMainAdmin)
            result.onSuccess { onSuccess() }
        }
    }

    fun cancelOrder(order: Order, onSuccess: () -> Unit = {}) {
        val isAdminCaller = currentRole == StaffRole.ADMIN || isMainAdmin
        viewModelScope.launch {
            _busy.value = true
            val result = try {
                orderRepository.cancelOrder(
                    orderId = order.id,
                    callerIsAdmin = isAdminCaller
                )
            } finally {
                _busy.value = false
            }
            result.onSuccess {
                _messages.tryEmit("Order ${order.orderNumber} marked Cancelled")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not cancel order")
            }
        }
    }

    fun cancelOrderItem(order: Order, itemIndex: Int, onSuccess: () -> Unit = {}) {
        val isAdminCaller = currentRole == StaffRole.ADMIN || isMainAdmin
        val itemName = order.items.getOrNull(itemIndex)?.productName.orEmpty().ifBlank { "Item" }
        viewModelScope.launch {
            _busy.value = true
            val result = try {
                orderRepository.cancelOrderItem(
                    orderId = order.id,
                    itemIndex = itemIndex,
                    callerIsAdmin = isAdminCaller
                )
            } finally {
                _busy.value = false
            }
            result.onSuccess { updated ->
                val msg = if (updated.isCancelled()) {
                    "$itemName cancelled • Order ${order.orderNumber} marked Cancelled"
                } else {
                    "$itemName marked Cancelled"
                }
                _messages.tryEmit(msg)
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not cancel item")
            }
        }
    }

    fun restoreCancelledOrder(order: Order, onSuccess: () -> Unit = {}) {
        val isAdminCaller = currentRole == StaffRole.ADMIN || isMainAdmin
        viewModelScope.launch {
            _busy.value = true
            val result = try {
                orderRepository.restoreCancelledOrder(
                    orderId = order.id,
                    callerIsAdmin = isAdminCaller
                )
            } finally {
                _busy.value = false
            }
            result.onSuccess { updated ->
                _messages.tryEmit("Order ${updated.orderNumber} converted back to ${updated.resolvedStatus().label}")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not restore cancelled order")
            }
        }
    }

    fun restoreCancelledOrderItem(order: Order, itemIndex: Int, onSuccess: () -> Unit = {}) {
        val isAdminCaller = currentRole == StaffRole.ADMIN || isMainAdmin
        val itemName = order.items.getOrNull(itemIndex)?.productName.orEmpty().ifBlank { "Item" }
        viewModelScope.launch {
            _busy.value = true
            val result = try {
                orderRepository.restoreCancelledOrderItem(
                    orderId = order.id,
                    itemIndex = itemIndex,
                    callerIsAdmin = isAdminCaller
                )
            } finally {
                _busy.value = false
            }
            result.onSuccess { updated ->
                _messages.tryEmit("$itemName restored to Order ${updated.orderNumber}")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not restore cancelled item")
            }
        }
    }

    fun deleteOrder(orderId: String, onSuccess: () -> Unit = {}) {
        val existingOrder = findOrderById(orderId)
        val isAdminCaller = currentRole == StaffRole.ADMIN || isMainAdmin
        val currentUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        val isPersonalPi = existingOrder != null &&
            existingOrder.isPurchaseOrder() &&
            currentUid.isNotBlank() &&
            existingOrder.createdByUid == currentUid
        if (!isMainAdmin && !isPersonalPi) {
            _messages.tryEmit("Only Main Admin can delete. Admin & Employee can delete only their own PI.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = try {
                orderRepository.deleteOrder(
                    orderId = orderId,
                    callerIsMainAdmin = isMainAdmin,
                    callerIsAdmin = isAdminCaller
                )
            } finally {
                _busy.value = false
            }
            result.onSuccess {
                val msg = if (existingOrder?.isPurchaseOrder() == true) {
                    "PI permanently deleted (placed order not deleted)"
                } else {
                    "Permanently deleted"
                }
                _messages.tryEmit(msg)
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not delete order")
            }
        }
    }

    private companion object {
        const val TAG = "OrderViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
