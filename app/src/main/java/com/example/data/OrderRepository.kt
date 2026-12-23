package com.example.data

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToLong

/**
 * Primary repository for reading, creating, merging, updating, and deleting
 * [Order], Sale Estimate, PI, and Delivery Note documents using [PrimaryDataStore]
 * (Firebase Firestore + atomic local on-device storage + optional Google Drive sync).
 *
 * Role-based scoping is preserved:
 * - [StaffRole.ADMIN] sees all orders.
 * - [StaffRole.EMPLOYEE] sees only orders where `createdByUid == auth.uid`.
 */
class OrderRepository(
    @Suppress("UNUSED_PARAMETER") private val db: FirebaseFirestore? = null,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = null,
        auth = Firebase.auth
    ) {
        PrimaryDataStore.ensureInitialized(context)
    }

    private fun requireSignedInUser(): Pair<String, String> {
        val user = auth.currentUser
            ?: throw IllegalStateException("User must be signed in with Google before accessing orders.")
        val name = user.displayName?.trim()?.take(120).orEmpty()
            .ifBlank { user.email?.substringBefore("@")?.take(120).orEmpty() }
        return user.uid to name
    }

    private fun currentSignedInEmail(): String =
        auth.currentUser?.email?.trim()?.lowercase(Locale.ROOT).orEmpty()

    private fun requireOrderEditable(order: Order?, callerIsMainAdmin: Boolean) {
        if (order != null && order.isFinalDeliveryLocked() && !callerIsMainAdmin) {
            throw IllegalStateException(
                "Final Delivery order is locked (View Only). Only Main Admin can edit."
            )
        }
    }

    private fun roundCurrency(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    private fun normalizeOrderPhotos(
        photoBase64: String = "",
        photoBase64List: List<String> = emptyList()
    ): List<String> {
        val raw = if (photoBase64List.isNotEmpty()) {
            photoBase64List.filter { it.isNotBlank() }
        } else if (photoBase64.isNotBlank()) {
            listOf(photoBase64)
        } else {
            emptyList()
        }
        require(raw.size <= OrderPhotoHelper.MAX_ORDER_PHOTOS) {
            "Maximum ${OrderPhotoHelper.MAX_ORDER_PHOTOS} photos can be attached per order."
        }
        raw.forEach { b64 ->
            require(b64.length <= 400_000) { "Attached photo exceeds maximum sync size." }
        }
        val totalChars = raw.sumOf { it.length }
        require(totalChars <= 880_000) {
            "Combined photos exceed cloud document size limit. Please remove a photo or choose smaller images."
        }
        return raw
    }

    private data class ComputedOrderPricing(
        val items: List<OrderLineItem>,
        val subtotal: Double,
        val discountAmount: Double,
        val effectiveTaxPercent: Double,
        val taxAmount: Double,
        val grandTotal: Double
    )

    data class OrderSplitOutcome(
        val dispatchedOrder: Order,
        val duplicateOrder: Order
    )

    private fun nextMonotonicTimestamp(prev: Timestamp?): Timestamp {
        val prevMs = prev?.toDate()?.time ?: 0L
        return Timestamp(java.util.Date(maxOf(System.currentTimeMillis(), prevMs + 1_000L)))
    }

    private fun computeItemWisePricing(
        items: List<OrderLineItem>,
        discountAmount: Double,
        fallbackTaxPercent: Double = 0.0,
        useFallbackTaxWhenAllZero: Boolean = false,
        freightExtra: Double = 0.0,
        deliveredOverride: (OrderLineItem) -> Boolean = { it.delivered }
    ): ComputedOrderPricing {
        val hasPerItemGst = items.any { it.gstPercent > 0.0 }
        val baseNormalized = items.map { item ->
            val qty = roundCurrency(item.quantity)
            val unitPrice = roundCurrency(item.unitPrice)
            val grossTotal = roundCurrency(qty * unitPrice)
            val itemDiscPct = roundCurrency(item.discountPercent.coerceIn(0.0, 100.0))
            val rawDiscAmt = if (itemDiscPct > 0.0) {
                roundCurrency(grossTotal * (itemDiscPct / 100.0))
            } else {
                roundCurrency(item.discountAmount.coerceAtLeast(0.0))
            }
            val itemDiscAmt = minOf(rawDiscAmt, grossTotal)
            val lineTotal = roundCurrency(maxOf(0.0, grossTotal - itemDiscAmt))
            val itemGstPct = roundCurrency(
                (if (hasPerItemGst || !useFallbackTaxWhenAllZero) item.gstPercent else fallbackTaxPercent)
                    .coerceIn(0.0, 100.0)
            )
            val isDelivered = deliveredOverride(item)
            val resolvedDelivQty = if (isDelivered) {
                qty
            } else {
                roundCurrency(item.deliveredQty.coerceIn(0.0, qty))
            }
            item.copy(
                description = item.description.trim().take(300),
                unit = item.unit.trim().take(20).ifBlank { "Pcs" },
                quantity = qty,
                unitPrice = unitPrice,
                discountPercent = itemDiscPct,
                discountAmount = itemDiscAmt,
                gstPercent = itemGstPct,
                lineTotal = lineTotal,
                delivered = isDelivered,
                deliveredQty = resolvedDelivQty
            )
        }
        val subtotal = roundCurrency(baseNormalized.sumOf { it.lineTotal })
        val clampedDiscount = minOf(roundCurrency(maxOf(0.0, discountAmount)), subtotal)
        val netBase = roundCurrency(maxOf(0.0, subtotal - clampedDiscount))
        val discountRatio = if (subtotal > 0.0) netBase / subtotal else 1.0
        val finalItems = baseNormalized.map { item ->
            val itemGstAmt = roundCurrency(item.lineTotal * discountRatio * (item.gstPercent / 100.0))
            item.copy(gstAmount = itemGstAmt)
        }
        val taxAmount = roundCurrency(finalItems.sumOf { it.gstAmount })
        val effectiveTaxPercent = if (netBase > 0.0 && taxAmount > 0.0) {
            roundCurrency((taxAmount / netBase) * 100.0).coerceIn(0.0, 100.0)
        } else {
            0.0
        }
        val clampedFreight = roundCurrency(maxOf(0.0, freightExtra))
        val grandTotal = roundCurrency(netBase + taxAmount + clampedFreight)
        return ComputedOrderPricing(
            items = finalItems,
            subtotal = subtotal,
            discountAmount = clampedDiscount,
            effectiveTaxPercent = effectiveTaxPercent,
            taxAmount = taxAmount,
            grandTotal = grandTotal
        )
    }

    fun observeOrdersWithSync(currentRole: StaffRole): Flow<SyncedCollection<Order>> = flow {
        val uid = requireSignedInUser().first
        val email = currentSignedInEmail()
        emitAll(
            combine(
                PrimaryDataStore.orders,
                PrimaryDataStore.isUsingLocalCache,
                PrimaryDataStore.hasPendingLocalWrites,
                PrimaryDataStore.lastCloudSyncMillis,
                PrimaryDataStore.statusTick
            ) { allOrders, fromCache, hasPending, syncedAt, _ ->
                val scoped = when (currentRole) {
                    StaffRole.ADMIN -> allOrders
                    StaffRole.DELIVERY_BOY -> allOrders.filter {
                        !it.isEstimate() &&
                            email.trim().isNotBlank() &&
                            it.deliveryBoyId.trim().equals(email.trim(), ignoreCase = true)
                    }
                    StaffRole.EMPLOYEE -> {
                        val ownedFamilyKeys = allOrders
                            .asSequence()
                            .filter { it.createdByUid == uid }
                            .map { it.splitFamilyKey() }
                            .toSet()
                        allOrders.filter { order ->
                            order.createdByUid == uid ||
                                (!order.isEstimate() && order.isSplitChildOrder() && order.splitFamilyKey() in ownedFamilyKeys)
                        }
                    }
                }
                SyncedCollection(
                    items = scoped,
                    isFromCache = fromCache,
                    hasPendingWrites = hasPending,
                    syncedAtMillis = syncedAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
                    isQuotaExceeded = PrimaryDataStore.firebaseQuotaExceeded.value
                )
            }
        )
    }

    fun observeOrders(currentRole: StaffRole): Flow<List<Order>> =
        observeOrdersWithSync(currentRole).map { it.items }

    fun observeOrder(orderId: String): Flow<Order?> = flow {
        requireSignedInUser()
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        emitAll(
            PrimaryDataStore.orders.map { list -> list.firstOrNull { it.id == orderId } }
        )
    }

    suspend fun getOrderById(orderId: String): Result<Order?> = try {
        requireSignedInUser()
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        Result.success(PrimaryDataStore.orders.value.firstOrNull { it.id == orderId })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun storeOrder(order: Order): Result<String> = try {
        val (uid, userName) = requireSignedInUser()
        require(order.partyId.isNotBlank()) { "Please select a valid party." }
        require(order.partyName.trim().isNotEmpty()) { "Party name is required." }
        require(order.items.isNotEmpty() && order.items.size <= 50) { "Add between 1 and 50 line items." }
        val resolvedDateMillis = if (order.orderDateMillis > 0L) order.orderDateMillis else System.currentTimeMillis()
        require(order.taxPercent in 0.0..100.0) { "Tax percent must be between 0 and 100." }
        require(order.discountAmount >= 0.0) { "Discount cannot be negative." }
        require(order.advancePaid >= 0.0) { "Advance paid cannot be negative." }
        val normalizedPhotos = normalizeOrderPhotos(order.photoBase64, order.photoBase64List)

        val pricing = computeItemWisePricing(
            items = order.items,
            discountAmount = order.discountAmount,
            fallbackTaxPercent = order.taxPercent,
            freightExtra = parseFreightExtraFromNotes(order.notes)
        )
        val normalizedItems = pricing.items
        val clampedAdvance = if (order.isEstimate() || order.isPurchaseOrder()) 0.0 else roundCurrency(order.advancePaid)

        val orderId = order.id.ifBlank { PrimaryDataStore.generateId("ord") }
        val prefix = when (order.resolvedDocumentType()) {
            OrderDocumentType.ESTIMATE -> "EST"
            OrderDocumentType.PURCHASE_ORDER -> "PI"
            OrderDocumentType.DELIVERY_NOTE -> "DN"
            OrderDocumentType.ORDER -> "BD"
        }
        val resolvedOrderNumber = order.orderNumber.trim().take(40)
            .ifBlank { "$prefix-${orderId.takeLast(6).uppercase()}" }
        val nowTs = Timestamp.now()

        val normalizedOrder = order.copy(
            id = orderId,
            createdByUid = order.createdByUid.ifBlank { uid },
            createdByName = order.createdByName.ifBlank { userName },
            orderNumber = resolvedOrderNumber,
            orderDateMillis = resolvedDateMillis,
            items = normalizedItems,
            subtotal = pricing.subtotal,
            taxPercent = pricing.effectiveTaxPercent,
            taxAmount = pricing.taxAmount,
            gstInclusive = false,
            discountAmount = pricing.discountAmount,
            grandTotal = pricing.grandTotal,
            advancePaid = clampedAdvance,
            photoBase64 = normalizedPhotos.firstOrNull().orEmpty(),
            photoBase64List = normalizedPhotos,
            createdAt = order.createdAt ?: nowTs,
            updatedAt = nowTs
        )

        PrimaryDataStore.upsertOrders(listOf(normalizedOrder))
        Result.success(orderId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    data class OrderSaveOutcome(
        val orderId: String,
        val orderNumber: String,
        val wasMerged: Boolean,
        val mergedItemNames: List<String> = emptyList()
    )

    companion object {
        private fun normalizeMergeKey(raw: String): String =
            raw.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)

        fun isSameOrderItem(a: OrderLineItem, b: OrderLineItem): Boolean {
            val idA = a.productId.trim()
            val idB = b.productId.trim()
            if (idA.isNotEmpty() && idB.isNotEmpty()) {
                return idA.equals(idB, ignoreCase = true)
            }
            val nameA = normalizeMergeKey(a.productName)
            val nameB = normalizeMergeKey(b.productName)
            return nameA.isNotEmpty() && nameA == nameB
        }

        fun isSameParty(order: Order, party: Party): Boolean {
            if (order.partyId.isNotBlank() && party.id.isNotBlank() &&
                order.partyId.equals(party.id, ignoreCase = true)
            ) {
                return true
            }
            val existingName = normalizeMergeKey(order.partyName)
            val incomingName = normalizeMergeKey(party.name)
            return existingName.isNotEmpty() && existingName == incomingName
        }

        fun findDuplicateMergeTarget(
            existingOrders: List<Order>,
            party: Party,
            documentType: OrderDocumentType,
            incomingItems: List<OrderLineItem>,
            currentUid: String,
            isAdmin: Boolean,
            firmId: String = ""
        ): Order? {
            if (incomingItems.isEmpty()) return null
            val targetFirm = firmId.trim().ifBlank { BusinessFirm.BD_ENTERPRISES.id }
            val candidates = existingOrders.filter { existing ->
                val existingFirm = existing.resolvedFirmId().ifBlank { BusinessFirm.BD_ENTERPRISES.id }
                existing.id.isNotBlank() &&
                    existingFirm.equals(targetFirm, ignoreCase = true) &&
                    existing.resolvedDocumentType() == documentType &&
                    existing.resolvedStatus() != OrderStatus.DELIVERED &&
                    (isAdmin || existing.createdByUid == currentUid) &&
                    isSameParty(existing, party) &&
                    existing.items.any { exItem ->
                        incomingItems.any { inItem -> isSameOrderItem(exItem, inItem) }
                    }
            }
            return candidates.maxByOrNull { order ->
                maxOf(
                    order.updatedAt?.toDate()?.time ?: 0L,
                    order.createdAt?.toDate()?.time ?: 0L,
                    order.orderDateMillis
                )
            }
        }

        private fun stampFirmOnItems(items: List<OrderLineItem>, firmId: String): List<OrderLineItem> {
            val clean = firmId.trim()
            if (clean.isBlank() || items.isEmpty()) return items
            return items.mapIndexed { idx, li ->
                if (idx == 0) li.copy(firmId = clean) else li
            }
        }
    }

    private fun collapseIncomingDuplicateItems(items: List<OrderLineItem>): List<OrderLineItem> {
        val collapsed = mutableListOf<OrderLineItem>()
        items.forEach { incoming ->
            val idx = collapsed.indexOfFirst { isSameOrderItem(it, incoming) }
            if (idx >= 0) {
                collapsed[idx] = mergeLineItems(collapsed[idx], incoming)
            } else {
                collapsed.add(incoming)
            }
        }
        return collapsed
    }

    private fun mergeLineItems(existing: OrderLineItem, incoming: OrderLineItem): OrderLineItem {
        val combinedQty = roundCurrency(existing.quantity + incoming.quantity)
        val effectiveRate = if (incoming.unitPrice > 0.0) incoming.unitPrice else existing.unitPrice
        val mergedDesc = listOf(existing.description.trim(), incoming.description.trim())
            .filter { it.isNotEmpty() }
            .distinctBy { normalizeMergeKey(it) }
            .joinToString(" | ")
            .take(300)
        val mergedDiscPct = if (incoming.discountPercent > 0.0) incoming.discountPercent else existing.discountPercent
        val mergedDiscAmt = if (mergedDiscPct > 0.0) 0.0 else roundCurrency(existing.discountAmount + incoming.discountAmount)
        val mergedGstPct = if (incoming.gstPercent > 0.0) incoming.gstPercent else existing.gstPercent
        return existing.copy(
            productId = existing.productId.ifBlank { incoming.productId },
            sku = existing.sku.ifBlank { incoming.sku },
            description = mergedDesc,
            unit = existing.unit.ifBlank { incoming.unit },
            quantity = combinedQty,
            unitPrice = effectiveRate,
            discountPercent = mergedDiscPct,
            discountAmount = mergedDiscAmt,
            gstPercent = mergedGstPct,
            delivered = existing.delivered
        )
    }

    suspend fun createOrMergeOrderWithStockDeduction(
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
        isAdmin: Boolean = true,
        firmId: String = ""
    ): Result<OrderSaveOutcome> = try {
        val (uid, userName) = requireSignedInUser()
        require(party.id.isNotBlank()) { "Please select a valid party." }
        require(items.isNotEmpty() && items.size <= 50) { "Add between 1 and 50 line items." }
        require(orderDateMillis > 0L) { "Invalid order date." }
        require(taxPercent in 0.0..100.0) { "Tax percent must be between 0 and 100." }
        require(discountAmount >= 0.0) { "Discount cannot be negative." }
        require(advancePaid >= 0.0) { "Advance paid cannot be negative." }
        val normalizedPhotos = normalizeOrderPhotos(photoBase64, photoBase64List)
        require(transportName.trim().length <= 120) { "Transport name must be 120 characters or fewer." }
        val resolvedFirmId = firmId.trim().ifBlank { BusinessFirm.BD_ENTERPRISES.id }

        val collapsedIncoming = collapseIncomingDuplicateItems(items)
        val isEstimate = documentType == OrderDocumentType.ESTIMATE || documentType == OrderDocumentType.PURCHASE_ORDER
        val clampedAdvance = if (isEstimate) 0.0 else roundCurrency(advancePaid)

        val candidatePool = existingOrders.ifEmpty { PrimaryDataStore.orders.value }
        val mergeTarget = findDuplicateMergeTarget(
            existingOrders = candidatePool,
            party = party,
            documentType = documentType,
            incomingItems = collapsedIncoming,
            currentUid = uid,
            isAdmin = isAdmin,
            firmId = resolvedFirmId
        )

        val nowTs = Timestamp.now()

        if (mergeTarget != null) {
            val mergedList = mergeTarget.items.toMutableList()
            val matchedNames = mutableListOf<String>()
            collapsedIncoming.forEach { incomingItem ->
                val matchIdx = mergedList.indexOfFirst { !it.delivered && isSameOrderItem(it, incomingItem) }
                    .takeIf { it >= 0 }
                    ?: mergedList.indexOfFirst { isSameOrderItem(it, incomingItem) }
                if (matchIdx >= 0) {
                    mergedList[matchIdx] = mergeLineItems(mergedList[matchIdx], incomingItem)
                    matchedNames.add(mergedList[matchIdx].productName)
                } else {
                    mergedList.add(incomingItem.copy(delivered = false))
                }
            }

            if (mergedList.size <= 50) {
                val combinedDiscount = roundCurrency(mergeTarget.discountAmount + discountAmount)
                val fallbackTax = if (taxPercent > 0.0) taxPercent else mergeTarget.taxPercent
                val mergedFreight = roundCurrency(
                    parseFreightExtraFromNotes(mergeTarget.notes) + parseFreightExtraFromNotes(notes)
                )
                val mergedPricing = computeItemWisePricing(
                    items = mergedList,
                    discountAmount = combinedDiscount,
                    fallbackTaxPercent = fallbackTax,
                    freightExtra = mergedFreight,
                    deliveredOverride = { it.delivered }
                )
                val isMergedIgst = mergeTarget.notes.contains("[IGST]", ignoreCase = true) ||
                    notes.contains("[IGST]", ignoreCase = true)
                val cleanMergedNotes = listOf(
                    stripOrderSystemTags(mergeTarget.notes),
                    stripOrderSystemTags(notes)
                )
                    .filter { it.isNotEmpty() }
                    .distinctBy { normalizeMergeKey(it) }
                    .joinToString(" • ")
                val mergedNotes = encodeOrderSystemTags(
                    cleanNotes = cleanMergedNotes,
                    isIgst = isMergedIgst,
                    freightExtra = mergedFreight
                )
                val combinedPhotos = (mergeTarget.allPhotosBase64() + normalizedPhotos)
                    .distinct()
                    .take(OrderPhotoHelper.MAX_ORDER_PHOTOS)
                val resolvedLocation = mergeTarget.orderLocation.trim().ifBlank { orderLocation.trim() }.take(160)
                val resolvedTransport = mergeTarget.transportName.trim().ifBlank { transportName.trim() }.take(120)
                val updatedAdvance = if (!isEstimate && clampedAdvance > 0.0) {
                    roundCurrency(mergeTarget.advancePaid + clampedAdvance)
                } else {
                    mergeTarget.advancePaid
                }

                val effectiveMergeFirm = mergeTarget.resolvedFirmId().ifBlank { resolvedFirmId }
                val updatedOrder = mergeTarget.copy(
                    orderLocation = resolvedLocation,
                    transportName = resolvedTransport,
                    items = stampFirmOnItems(mergedPricing.items, effectiveMergeFirm),
                    subtotal = mergedPricing.subtotal,
                    taxPercent = mergedPricing.effectiveTaxPercent,
                    taxAmount = mergedPricing.taxAmount,
                    gstInclusive = false,
                    discountAmount = mergedPricing.discountAmount,
                    grandTotal = mergedPricing.grandTotal,
                    advancePaid = updatedAdvance,
                    notes = mergedNotes,
                    photoBase64 = combinedPhotos.firstOrNull().orEmpty(),
                    photoBase64List = combinedPhotos,
                    firmId = effectiveMergeFirm,
                    updatedAt = nowTs
                )

                PrimaryDataStore.upsertOrders(listOf(updatedOrder), isUpdate = true)

                if (!isEstimate && clampedAdvance > 0.0) {
                    PrimaryDataStore.upsertPayments(
                        listOf(
                            Payment(
                                id = PrimaryDataStore.generateId("pay"),
                                createdByUid = uid,
                                createdByName = userName,
                                partyId = mergeTarget.partyId,
                                partyName = mergeTarget.partyName.trim().take(120),
                                orderId = mergeTarget.id,
                                orderNumber = mergeTarget.orderNumber,
                                amount = clampedAdvance,
                                paymentMode = advancePaymentMode.name,
                                paymentDateMillis = orderDateMillis,
                                referenceNote = "Merged advance on ${mergeTarget.orderNumber}",
                                createdAt = nowTs,
                                updatedAt = nowTs
                            )
                        )
                    )
                }

                Result.success(
                    OrderSaveOutcome(
                        orderId = mergeTarget.id,
                        orderNumber = mergeTarget.orderNumber,
                        wasMerged = true,
                        mergedItemNames = matchedNames.distinct()
                    )
                )
            } else {
                createFreshOrder(
                    uid = uid,
                    userName = userName,
                    orderNumber = orderNumber,
                    party = party,
                    documentType = documentType,
                    orderLocation = orderLocation,
                    transportName = transportName,
                    orderDateMillis = orderDateMillis,
                    status = status,
                    collapsedIncoming = collapsedIncoming,
                    taxPercent = taxPercent,
                    discountAmount = discountAmount,
                    clampedAdvance = clampedAdvance,
                    advancePaymentMode = advancePaymentMode,
                    notes = notes,
                    normalizedPhotos = normalizedPhotos,
                    nowTs = nowTs,
                    firmId = resolvedFirmId
                )
            }
        } else {
            createFreshOrder(
                uid = uid,
                userName = userName,
                orderNumber = orderNumber,
                party = party,
                documentType = documentType,
                orderLocation = orderLocation,
                transportName = transportName,
                orderDateMillis = orderDateMillis,
                status = status,
                collapsedIncoming = collapsedIncoming,
                taxPercent = taxPercent,
                discountAmount = discountAmount,
                clampedAdvance = clampedAdvance,
                advancePaymentMode = advancePaymentMode,
                notes = notes,
                normalizedPhotos = normalizedPhotos,
                nowTs = nowTs,
                firmId = resolvedFirmId
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private suspend fun createFreshOrder(
        uid: String,
        userName: String,
        orderNumber: String,
        party: Party,
        documentType: OrderDocumentType,
        orderLocation: String,
        transportName: String,
        orderDateMillis: Long,
        status: OrderStatus,
        collapsedIncoming: List<OrderLineItem>,
        taxPercent: Double,
        discountAmount: Double,
        clampedAdvance: Double,
        advancePaymentMode: PaymentMode,
        notes: String,
        normalizedPhotos: List<String>,
        nowTs: Timestamp,
        firmId: String = ""
    ): Result<OrderSaveOutcome> {
        val isEstimate = documentType == OrderDocumentType.ESTIMATE || documentType == OrderDocumentType.PURCHASE_ORDER
        val allDelivered = !isEstimate && status == OrderStatus.DELIVERED
        val resolvedFirmId = firmId.trim().ifBlank { BusinessFirm.BD_ENTERPRISES.id }
        val pricing = computeItemWisePricing(
            items = collapsedIncoming,
            discountAmount = discountAmount,
            fallbackTaxPercent = taxPercent,
            freightExtra = parseFreightExtraFromNotes(notes),
            deliveredOverride = { item -> if (isEstimate) false else (allDelivered || item.delivered) }
        )
        val normalizedItems = stampFirmOnItems(pricing.items, resolvedFirmId)

        val orderId = PrimaryDataStore.generateId("ord")
        val prefix = when (documentType) {
            OrderDocumentType.ESTIMATE -> "EST"
            OrderDocumentType.PURCHASE_ORDER -> "PI"
            OrderDocumentType.DELIVERY_NOTE -> "DN"
            OrderDocumentType.ORDER -> "BD"
        }
        val resolvedOrderNumber = orderNumber.trim().take(40)
            .ifBlank { "$prefix-${orderId.takeLast(6).uppercase()}" }

        val orderPayload = Order(
            id = orderId,
            createdByUid = uid,
            createdByName = userName,
            orderNumber = resolvedOrderNumber,
            documentType = documentType.name,
            partyId = party.id,
            partyName = party.name.trim().take(120),
            partyMobile = party.mobile.trim().take(20),
            partyGstOrAddress = party.gstOrAddress.trim().take(300),
            orderLocation = orderLocation.trim().take(160),
            transportName = transportName.trim().take(120),
            orderDateMillis = orderDateMillis,
            status = if (isEstimate) OrderStatus.PENDING.name else status.name,
            items = normalizedItems,
            subtotal = pricing.subtotal,
            taxPercent = pricing.effectiveTaxPercent,
            taxAmount = pricing.taxAmount,
            gstInclusive = false,
            discountAmount = pricing.discountAmount,
            grandTotal = pricing.grandTotal,
            advancePaid = clampedAdvance,
            notes = notes.trim().take(500),
            photoBase64 = normalizedPhotos.firstOrNull().orEmpty(),
            photoBase64List = normalizedPhotos,
            firmId = resolvedFirmId,
            createdAt = nowTs,
            updatedAt = nowTs
        )

        PrimaryDataStore.upsertOrders(listOf(orderPayload))

        if (!isEstimate && clampedAdvance > 0.0) {
            PrimaryDataStore.upsertPayments(
                listOf(
                    Payment(
                        id = PrimaryDataStore.generateId("pay"),
                        createdByUid = uid,
                        createdByName = userName,
                        partyId = party.id,
                        partyName = party.name.trim().take(120),
                        orderId = orderId,
                        orderNumber = resolvedOrderNumber,
                        amount = clampedAdvance,
                        paymentMode = advancePaymentMode.name,
                        paymentDateMillis = orderDateMillis,
                        referenceNote = when (documentType) {
                            OrderDocumentType.PURCHASE_ORDER -> "Advance on PI $resolvedOrderNumber"
                            OrderDocumentType.DELIVERY_NOTE -> "Advance on Delivery Note $resolvedOrderNumber"
                            else -> "Advance on Order $resolvedOrderNumber"
                        },
                        createdAt = nowTs,
                        updatedAt = nowTs
                    )
                )
            )
        }

        return Result.success(
            OrderSaveOutcome(
                orderId = orderId,
                orderNumber = resolvedOrderNumber,
                wasMerged = false
            )
        )
    }

    suspend fun createOrderWithStockDeduction(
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
        isAdmin: Boolean = true,
        firmId: String = ""
    ): Result<String> = createOrMergeOrderWithStockDeduction(
        orderNumber = orderNumber,
        party = party,
        documentType = documentType,
        orderLocation = orderLocation,
        transportName = transportName,
        orderDateMillis = orderDateMillis,
        status = status,
        items = items,
        taxPercent = taxPercent,
        gstInclusive = gstInclusive,
        discountAmount = discountAmount,
        advancePaid = advancePaid,
        advancePaymentMode = advancePaymentMode,
        notes = notes,
        photoBase64 = photoBase64,
        photoBase64List = photoBase64List,
        existingOrders = existingOrders,
        isAdmin = isAdmin,
        firmId = firmId
    ).map { it.orderId }

    suspend fun convertEstimateToOrder(
        estimate: Order,
        newOrderNumber: String
    ): Result<String> {
        val partySnapshot = Party(
            id = estimate.partyId,
            name = estimate.partyName,
            mobile = estimate.partyMobile,
            gstOrAddress = estimate.partyGstOrAddress,
            transportName = estimate.transportName
        )
        val mergedNotes = buildString {
            append("Converted from Estimate ${estimate.orderNumber}")
            if (estimate.notes.isNotBlank()) {
                append(" • ")
                append(estimate.notes.trim())
            }
        }.take(500)
        return createOrderWithStockDeduction(
            orderNumber = newOrderNumber,
            party = partySnapshot,
            documentType = OrderDocumentType.ORDER,
            orderLocation = estimate.orderLocation,
            transportName = estimate.transportName,
            orderDateMillis = System.currentTimeMillis(),
            status = OrderStatus.PENDING,
            items = estimate.items.map { it.copy(delivered = false) },
            taxPercent = estimate.taxPercent,
            gstInclusive = estimate.gstInclusive,
            discountAmount = estimate.discountAmount,
            advancePaid = 0.0,
            advancePaymentMode = PaymentMode.UPI,
            notes = mergedNotes,
            photoBase64 = estimate.primaryPhotoBase64(),
            photoBase64List = estimate.allPhotosBase64(),
            firmId = estimate.resolvedFirmId()
        )
    }

    suspend fun splitEstimateToWarehouses(
        estimate: Order,
        selections: List<EstimateWarehouseItemSelection>,
        targetStatus: OrderStatus = OrderStatus.PENDING,
        existingOrders: List<Order> = emptyList()
    ): Result<EstimateWarehouseSplitResult> = try {
        val (uid, userName) = requireSignedInUser()
        require(estimate.id.isNotBlank()) { "Estimate ID cannot be blank." }
        val existing = PrimaryDataStore.orders.value.firstOrNull { it.id == estimate.id } ?: estimate
        require(existing.isEstimate()) { "Only Sale Estimates can be split to warehouses." }

        val selectionByIdx = selections
            .filter { it.itemIndex in existing.items.indices && it.dispatchQty > 0.0001 }
            .associateBy { it.itemIndex }
        require(selectionByIdx.isNotEmpty()) { "Select at least one item to dispatch to a warehouse." }

        val nowMs = System.currentTimeMillis()
        val nowTs = Timestamp.now()
        val effectiveStatus = if (targetStatus == OrderStatus.DISPATCHED) OrderStatus.DISPATCHED else OrderStatus.PENDING
        val markDispatched = effectiveStatus == OrderStatus.DISPATCHED

        fun scaleLineItem(
            item: OrderLineItem,
            targetQty: Double,
            forDispatch: Boolean
        ): OrderLineItem {
            val origQty = item.quantity.coerceAtLeast(0.0001)
            val ratio = (targetQty / origQty).coerceIn(0.0, 1.0)
            val scaledDiscount = if (item.discountPercent > 0.0) 0.0 else roundCurrency(item.discountAmount * ratio)
            return item.copy(
                quantity = roundCurrency(targetQty),
                discountAmount = scaledDiscount,
                delivered = false,
                deliveredQty = 0.0,
                returned = false,
                returnedQty = 0.0,
                dispatched = forDispatch,
                notStock = false,
                dispatchedAtMillis = if (forDispatch) nowMs else 0L
            )
        }

        val allCurrentOrders = (PrimaryDataStore.orders.value + existingOrders).distinctBy { it.id }
        val existingSummary = buildEstimateStatusSummary(existing, allCurrentOrders)

        val itemsByWarehouse = linkedMapOf<OrderLocationGroup, MutableList<OrderLineItem>>()
        val updatedEstimateItems = mutableListOf<OrderLineItem>()

        existing.items.forEachIndexed { idx, item ->
            val origQty = item.quantity.coerceAtLeast(0.0)
            val alreadyUploaded = maxOf(
                item.deliveredQty.coerceIn(0.0, origQty),
                existingSummary.trackingForItem(idx)?.uploadedQty ?: 0.0
            ).coerceAtMost(origQty)
            val availRem = (origQty - alreadyUploaded).coerceAtLeast(0.0)
            val sel = selectionByIdx[idx]
            if (sel == null || availRem <= 0.0001) {
                updatedEstimateItems.add(item)
            } else {
                val chosenQty = sel.dispatchQty.coerceIn(0.0, availRem)
                if (chosenQty > 0.0001) {
                    itemsByWarehouse.getOrPut(sel.warehouseGroup) { mutableListOf() }
                        .add(scaleLineItem(item, chosenQty, markDispatched))
                    val newUploadedQty = roundCurrency((alreadyUploaded + chosenQty).coerceAtMost(origQty))
                    val fullyUploaded = (origQty - newUploadedQty) <= 0.0001
                    // Keep the original Estimate item quantity, rate, GST & lineTotal 100% intact;
                    // only update deliveredQty/dispatched tracking flags so Estimate stays as originally created.
                    updatedEstimateItems.add(
                        item.copy(
                            delivered = fullyUploaded,
                            deliveredQty = newUploadedQty,
                            dispatched = newUploadedQty > 0.0001,
                            notStock = false,
                            dispatchedAtMillis = nowMs
                        )
                    )
                } else {
                    updatedEstimateItems.add(item)
                }
            }
        }

        require(itemsByWarehouse.isNotEmpty()) { "Select at least one item with remaining quantity greater than 0." }

        val origSubtotal = existing.subtotal.takeIf { it > 0.0 }
            ?: existing.items.sumOf { it.quantity * it.unitPrice }.coerceAtLeast(0.01)
        val areaDetail = OrderLocationGroup.extractAreaDetail(
            existing.orderLocation,
            existing.resolvedLocationGroup()
        )
        val photos = existing.allPhotosBase64()
        val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        val usedNumbers = allCurrentOrders
            .map { it.orderNumber.trim().uppercase(Locale.ROOT) }
            .toMutableSet()
        var nextCounter = allCurrentOrders
            .count { it.resolvedDocumentType() == OrderDocumentType.ORDER } + 1

        val estFirmCode = existing.resolvedFirm().shortCode
        fun nextUniqueOrderNumber(): String {
            while (true) {
                val candidate = String.format(Locale.US, "%s-%d-%04d", estFirmCode, year, nextCounter)
                nextCounter++
                if (usedNumbers.add(candidate.uppercase(Locale.ROOT))) {
                    return candidate
                }
            }
        }

        val orderedWarehouses = OrderLocationGroup.entries.filter { it in itemsByWarehouse.keys }
        val estFirmId = existing.resolvedFirmId()
        val createdOrders = orderedWarehouses.map { warehouse ->
            val splitItems = itemsByWarehouse[warehouse].orEmpty()
            val rawSplitSubtotal = splitItems.sumOf { it.quantity * it.unitPrice }
            val proportionalDiscount = if (existing.discountAmount > 0.0) {
                roundCurrency(existing.discountAmount * (rawSplitSubtotal / origSubtotal).coerceIn(0.0, 1.0))
            } else {
                0.0
            }
            val pricing = computeItemWisePricing(
                items = splitItems,
                discountAmount = proportionalDiscount,
                fallbackTaxPercent = existing.taxPercent
            )
            val newOrderId = PrimaryDataStore.generateId("ord")
            val newOrderNumber = nextUniqueOrderNumber()
            val mergedNotes = buildString {
                append("From Estimate ${existing.orderNumber} • ${warehouse.label}")
                if (existing.notes.isNotBlank()) {
                    append(" • ")
                    append(existing.notes.trim())
                }
            }.take(500)
            Order(
                id = newOrderId,
                createdByUid = existing.createdByUid.ifBlank { uid },
                createdByName = existing.createdByName.ifBlank { userName },
                orderNumber = newOrderNumber,
                documentType = OrderDocumentType.ORDER.name,
                partyId = existing.partyId,
                partyName = existing.partyName,
                partyMobile = existing.partyMobile,
                partyGstOrAddress = existing.partyGstOrAddress,
                orderLocation = OrderLocationGroup.formatLocation(warehouse, areaDetail),
                transportName = existing.transportName,
                orderDateMillis = nowMs,
                status = effectiveStatus.name,
                items = stampFirmOnItems(pricing.items, estFirmId),
                subtotal = pricing.subtotal,
                taxPercent = pricing.effectiveTaxPercent,
                taxAmount = pricing.taxAmount,
                gstInclusive = false,
                discountAmount = pricing.discountAmount,
                grandTotal = pricing.grandTotal,
                advancePaid = 0.0,
                notes = mergedNotes,
                photoBase64 = photos.firstOrNull().orEmpty(),
                photoBase64List = photos,
                firmId = estFirmId,
                createdAt = nowTs,
                updatedAt = nowTs
            )
        }

        PrimaryDataStore.upsertOrders(createdOrders, isUpdate = false)

        val newSplitLogs = createdOrders.map { created ->
            val qtyByUnit = linkedMapOf<String, Double>()
            created.items.forEach { line ->
                val u = line.unit.trim().ifBlank { "Pcs" }
                qtyByUnit[u] = (qtyByUnit[u] ?: 0.0) + line.quantity.coerceAtLeast(0.0)
            }
            val itemsSummaryText = created.items.take(4).joinToString(", ") { line ->
                "${line.productName} ×${BdEntFormatter.formatQty(line.quantity)} ${line.unit.ifBlank { "Pcs" }}"
            } + if (created.items.size > 4) " (+${created.items.size - 4})" else ""
            val whGroup = created.resolvedLocationGroup()
            EstimateSplitLogEntry(
                timestampMillis = nowMs,
                orderNumber = created.orderNumber,
                orderId = created.id,
                warehouseLabel = whGroup?.label ?: created.resolvedLocation(),
                warehouseGroup = whGroup,
                status = created.resolvedStatus(),
                qtySummary = formatQtyByUnitSummary(qtyByUnit),
                itemsSummary = itemsSummaryText,
                amount = created.grandTotal,
                splitByName = userName
            )
        }
        val mergedSplitLogs = decodeEstimateSplitLogs(existing.deliveryNotes) + newSplitLogs
        val encodedSplitLogs = encodeEstimateSplitLogs(mergedSplitLogs)

        val allItemsUploaded = updatedEstimateItems.isNotEmpty() &&
            updatedEstimateItems.all { (it.quantity - it.deliveredQty) <= 0.0001 }

        // Original Estimate stays 100% intact (same items, same quantities, same totals);
        // only status, item upload progress, and split logs are updated on top of it.
        val updatedEstimate = existing.copy(
            status = if (allItemsUploaded) OrderStatus.DELIVERED.name else OrderStatus.PENDING.name,
            items = stampFirmOnItems(updatedEstimateItems, estFirmId),
            deliveryNotes = encodedSplitLogs,
            updatedAt = nowTs
        )
        PrimaryDataStore.upsertOrders(listOf(updatedEstimate), isUpdate = true)

        Result.success(
            EstimateWarehouseSplitResult(
                createdOrders = createdOrders,
                remainingEstimate = updatedEstimate
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun convertPiToOrder(
        piOrder: Order,
        newOrderNumber: String
    ): Result<String> = try {
        val (uid, userName) = requireSignedInUser()
        require(piOrder.id.isNotBlank()) { "PI ID cannot be blank." }
        require(piOrder.isPurchaseOrder()) { "Only PI records can be converted to Sale Order." }
        require(piOrder.resolvedStatus() == OrderStatus.PENDING) {
            "Only Pending PI orders can be converted to Sale Order."
        }
        val existing = PrimaryDataStore.orders.value.firstOrNull { it.id == piOrder.id } ?: piOrder
        val newOrderId = PrimaryDataStore.generateId("ord")
        val resolvedFirmId = existing.resolvedFirmId().ifBlank { BusinessFirm.BD_ENTERPRISES.id }
        val resolvedOrderNumber = newOrderNumber.trim().take(40)
            .ifBlank { "${existing.resolvedFirm().shortCode}-${newOrderId.takeLast(6).uppercase()}" }
        val cleanPiNotes = stripOrderSystemTags(existing.notes)
        val mergedNotes = encodeOrderSystemTags(
            cleanNotes = buildString {
                append("Converted from PI ${existing.orderNumber}")
                if (cleanPiNotes.isNotBlank()) {
                    append(" • ")
                    append(cleanPiNotes)
                }
            }.take(420),
            isIgst = existing.notes.contains("[IGST]", ignoreCase = true),
            freightExtra = parseFreightExtraFromNotes(existing.notes)
        )
        val resetItems = existing.items.map { item ->
            item.copy(
                delivered = false,
                deliveredQty = 0.0,
                returned = false,
                returnedQty = 0.0,
                dispatched = false,
                notStock = false,
                dispatchedAtMillis = 0L
            )
        }
        val pricing = computeItemWisePricing(
            items = resetItems,
            discountAmount = existing.discountAmount,
            fallbackTaxPercent = existing.taxPercent,
            freightExtra = parseFreightExtraFromNotes(mergedNotes),
            deliveredOverride = { false }
        )
        val normalizedPhotos = existing.allPhotosBase64()
        val nowTs = Timestamp.now()
        // Keep the original PI document completely separate so deleting the PI later
        // permanently removes ONLY the PI and never deletes this placed Sale Order.
        val newOrderPayload = Order(
            id = newOrderId,
            createdByUid = uid,
            createdByName = userName,
            orderNumber = resolvedOrderNumber,
            documentType = OrderDocumentType.ORDER.name,
            partyId = existing.partyId,
            partyName = existing.partyName.trim().take(120),
            partyMobile = existing.partyMobile.trim().take(20),
            partyGstOrAddress = existing.partyGstOrAddress.trim().take(300),
            orderLocation = existing.orderLocation.trim().take(160),
            transportName = existing.transportName.trim().take(120),
            orderDateMillis = System.currentTimeMillis(),
            status = OrderStatus.PENDING.name,
            items = stampFirmOnItems(pricing.items, resolvedFirmId),
            subtotal = pricing.subtotal,
            taxPercent = pricing.effectiveTaxPercent,
            taxAmount = pricing.taxAmount,
            gstInclusive = false,
            discountAmount = pricing.discountAmount,
            grandTotal = pricing.grandTotal,
            advancePaid = 0.0,
            notes = mergedNotes,
            photoBase64 = normalizedPhotos.firstOrNull().orEmpty(),
            photoBase64List = normalizedPhotos,
            firmId = resolvedFirmId,
            createdAt = nowTs,
            updatedAt = nowTs
        )
        PrimaryDataStore.upsertOrders(listOf(newOrderPayload))
        Result.success(newOrderId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun returnOrderToDocumentType(
        order: Order,
        targetType: OrderDocumentType,
        newDocumentNumber: String,
        callerIsMainAdmin: Boolean = false
    ): Result<String> = try {
        requireSignedInUser()
        require(order.id.isNotBlank()) { "Order ID cannot be blank." }
        val existing = PrimaryDataStore.orders.value.firstOrNull { it.id == order.id } ?: order
        requireOrderEditable(existing, callerIsMainAdmin)
        require(
            targetType == OrderDocumentType.ESTIMATE ||
                targetType == OrderDocumentType.PURCHASE_ORDER
        ) {
            "Orders can only be returned to Sale Estimate or PI."
        }
        val prefix = if (targetType == OrderDocumentType.ESTIMATE) "EST" else "PI"
        val resolvedNumber = newDocumentNumber.trim().take(40)
            .ifBlank { "$prefix-${order.id.takeLast(6).uppercase()}" }
        val mergedNotes = buildString {
            append("Returned from Order ${order.orderNumber}")
            if (order.notes.isNotBlank()) {
                append(" • ")
                append(order.notes.trim())
            }
        }.take(500)
        PrimaryDataStore.upsertOrders(
            items = listOf(
                existing.copy(
                    orderNumber = resolvedNumber,
                    documentType = targetType.name,
                    status = OrderStatus.PENDING.name,
                    items = existing.items.map { it.copy(delivered = false) },
                    notes = mergedNotes,
                    updatedAt = Timestamp.now()
                )
            ),
            isUpdate = true
        )
        Result.success(order.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateOrder(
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
        callerIsMainAdmin: Boolean = false,
        firmId: String = ""
    ): Result<String> = try {
        val (uid, userName) = requireSignedInUser()
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        val existingForLock = PrimaryDataStore.orders.value.firstOrNull { it.id == orderId }
        requireOrderEditable(existingForLock, callerIsMainAdmin)
        require(party.id.isNotBlank()) { "Please select a valid party." }
        require(items.isNotEmpty() && items.size <= 50) { "Add between 1 and 50 line items." }
        require(orderDateMillis > 0L) { "Invalid order date." }
        require(taxPercent in 0.0..100.0) { "Tax percent must be between 0 and 100." }
        require(discountAmount >= 0.0) { "Discount cannot be negative." }
        val normalizedPhotos = normalizeOrderPhotos(photoBase64, photoBase64List)
        require(transportName.trim().length <= 120) { "Transport name must be 120 characters or fewer." }

        val isEstimate = documentType == OrderDocumentType.ESTIMATE || documentType == OrderDocumentType.PURCHASE_ORDER
        val pricing = computeItemWisePricing(
            items = items,
            discountAmount = discountAmount,
            fallbackTaxPercent = taxPercent,
            freightExtra = parseFreightExtraFromNotes(notes),
            deliveredOverride = { item ->
                if (isEstimate) {
                    false
                } else {
                    item.delivered || (item.quantity > 0.0 && item.deliveredQty >= item.quantity - 0.0001)
                }
            }
        )
        val stampNowMs = System.currentTimeMillis()
        val normalizedItems = pricing.items.mapIndexed { idx, item ->
            val src = items[idx]
            if (isEstimate) {
                item.copy(delivered = false, deliveredQty = 0.0, dispatched = false, notStock = false, dispatchedAtMillis = 0L)
            } else {
                val safeQty = maxOf(0.0, item.quantity)
                val safeSent = if (item.delivered) safeQty else src.deliveredQty.coerceIn(0.0, safeQty)
                val isFullyDeliv = safeQty > 0.0 && (item.delivered || safeSent >= safeQty - 0.0001)
                val isNotStock = if (isFullyDeliv || safeSent > 0.0001) false else src.notStock
                val isDispatched = !isFullyDeliv && !isNotStock && safeSent <= 0.0001 && src.dispatched
                val hasSentActivity = isFullyDeliv || isDispatched || safeSent > 0.0001
                val resolvedDispatchMs = if (hasSentActivity) {
                    src.dispatchedAtMillis.takeIf { it > 0L } ?: stampNowMs
                } else {
                    0L
                }
                item.copy(
                    delivered = isFullyDeliv,
                    deliveredQty = if (isFullyDeliv) safeQty else safeSent,
                    dispatched = isDispatched,
                    notStock = isNotStock,
                    dispatchedAtMillis = resolvedDispatchMs
                )
            }
        }
        val finalStatus = when {
            isEstimate -> OrderStatus.PENDING
            normalizedItems.all { it.delivered } -> OrderStatus.DELIVERED
            normalizedItems.all { !it.delivered && it.notStock } -> OrderStatus.NOT_STOCK
            normalizedItems.all { it.delivered || it.dispatched } -> OrderStatus.DISPATCHED
            status == OrderStatus.DELIVERED -> OrderStatus.PENDING
            else -> status
        }
        val prefix = when (documentType) {
            OrderDocumentType.ESTIMATE -> "EST"
            OrderDocumentType.PURCHASE_ORDER -> "PI"
            OrderDocumentType.DELIVERY_NOTE -> "DN"
            OrderDocumentType.ORDER -> "BD"
        }
        val resolvedOrderNumber = orderNumber.trim().take(40)
            .ifBlank { "$prefix-${orderId.takeLast(6).uppercase()}" }

        val existing = existingForLock
        val preservedPhotos = (existing?.allPhotosBase64().orEmpty() + normalizedPhotos)
            .filter { it.isNotBlank() }
            .distinct()
            .take(OrderPhotoHelper.MAX_ORDER_PHOTOS)
        val nowTs = nextMonotonicTimestamp(existing?.updatedAt)
        val resolvedFirmId = firmId.trim()
            .ifBlank { existing?.resolvedFirmId().orEmpty() }
            .ifBlank { BusinessFirm.BD_ENTERPRISES.id }
        val updated = (existing ?: Order(id = orderId, createdByUid = uid, createdByName = userName, createdAt = nowTs)).copy(
            id = orderId,
            orderNumber = resolvedOrderNumber,
            documentType = documentType.name,
            partyId = party.id,
            partyName = party.name.trim().take(120),
            partyMobile = party.mobile.trim().take(20),
            partyGstOrAddress = party.gstOrAddress.trim().take(300),
            orderLocation = orderLocation.trim().take(160),
            transportName = transportName.trim().take(120),
            orderDateMillis = orderDateMillis,
            status = finalStatus.name,
            items = stampFirmOnItems(normalizedItems, resolvedFirmId),
            subtotal = pricing.subtotal,
            taxPercent = pricing.effectiveTaxPercent,
            taxAmount = pricing.taxAmount,
            gstInclusive = false,
            discountAmount = pricing.discountAmount,
            grandTotal = pricing.grandTotal,
            notes = notes.trim().take(500),
            photoBase64 = preservedPhotos.firstOrNull().orEmpty(),
            photoBase64List = preservedPhotos,
            firmId = resolvedFirmId,
            updatedAt = nowTs
        )
        PrimaryDataStore.upsertOrders(listOf(updated), isUpdate = true)
        PrimaryDataStore.persistNow()
        Result.success(orderId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private fun resolveNextOrderStatus(
        items: List<OrderLineItem>,
        fallbackStatus: OrderStatus = OrderStatus.PENDING
    ): OrderStatus {
        val activeItems = items.filterNot { it.cancelled }
        if (activeItems.isEmpty()) return OrderStatus.CANCELLED
        val isLineFullySettled: (OrderLineItem) -> Boolean = { li ->
            val total = maxOf(0.0, li.quantity)
            val trashed = li.resolvedTrashedQty()
            li.delivered ||
                li.isFullyTrashed() ||
                (total > 0.0001 && li.resolvedDeliveredQty(false) + trashed >= total - 0.0001)
        }
        val isLinePartial: (OrderLineItem) -> Boolean = { li ->
            !isLineFullySettled(li) && li.isPartiallyDelivered(false)
        }
        return when {
            activeItems.any { isLineFullySettled(it) } && activeItems.all { isLineFullySettled(it) } -> OrderStatus.DELIVERED
            activeItems.all { !isLineFullySettled(it) && !isLinePartial(it) && !it.dispatched && it.notStock } -> OrderStatus.NOT_STOCK
            activeItems.any { it.dispatched } && activeItems.none { !it.dispatched && !isLineFullySettled(it) } -> OrderStatus.DISPATCHED
            activeItems.any { !isLineFullySettled(it) && !it.dispatched && (!it.notStock || isLinePartial(it)) } -> OrderStatus.PENDING
            activeItems.any { !isLineFullySettled(it) && !it.dispatched && it.notStock } -> OrderStatus.NOT_STOCK
            else -> fallbackStatus.takeIf { it != OrderStatus.CANCELLED } ?: OrderStatus.PENDING
        }
    }

    suspend fun updateOrderStatus(
        orderId: String,
        newStatus: OrderStatus,
        currentItems: List<OrderLineItem>? = null,
        callerIsMainAdmin: Boolean = false
    ): Result<Unit> = try {
        requireSignedInUser()
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        val existing = PrimaryDataStore.orders.value.firstOrNull { it.id == orderId }
            ?: throw IllegalStateException("Order not found.")
        requireOrderEditable(existing, callerIsMainAdmin)
        val baseItems = currentItems ?: existing.items
        val stampNowMs = System.currentTimeMillis()
        val nextItems = when (newStatus) {
            OrderStatus.DELIVERED -> baseItems.map {
                if (it.cancelled) {
                    it.copy(cancelled = true, dispatched = false, notStock = false)
                } else {
                    it.copy(
                        delivered = true,
                        deliveredQty = it.quantity,
                        dispatched = false,
                        notStock = false,
                        dispatchedAtMillis = it.dispatchedAtMillis.takeIf { ms -> ms > 0L } ?: stampNowMs
                    )
                }
            }
            OrderStatus.DISPATCHED -> baseItems.map { item ->
                if (item.cancelled) {
                    item.copy(cancelled = true, dispatched = false, notStock = false)
                } else {
                    val dispatchMs = item.dispatchedAtMillis.takeIf { ms -> ms > 0L } ?: stampNowMs
                    if (item.delivered) {
                        item.copy(delivered = true, deliveredQty = item.quantity, dispatched = false, notStock = false, dispatchedAtMillis = dispatchMs)
                    } else {
                        item.copy(delivered = false, deliveredQty = 0.0, dispatched = true, notStock = false, dispatchedAtMillis = dispatchMs)
                    }
                }
            }
            OrderStatus.NOT_STOCK -> baseItems.map { item ->
                if (item.cancelled) {
                    item.copy(cancelled = true, dispatched = false, notStock = false)
                } else if (existing.resolvedStatus() == OrderStatus.DELIVERED || !item.delivered) {
                    item.copy(delivered = false, deliveredQty = 0.0, dispatched = false, notStock = true, dispatchedAtMillis = 0L)
                } else {
                    item
                }
            }
            OrderStatus.CANCELLED -> baseItems.map { item ->
                if (item.delivered) {
                    item
                } else {
                    item.copy(
                        delivered = false,
                        deliveredQty = 0.0,
                        dispatched = false,
                        notStock = false,
                        cancelled = true,
                        dispatchedAtMillis = 0L
                    )
                }
            }
            OrderStatus.PENDING -> when (existing.resolvedStatus()) {
                OrderStatus.DELIVERED, OrderStatus.NOT_STOCK, OrderStatus.DISPATCHED ->
                    baseItems.map {
                        if (it.cancelled) it.copy(cancelled = true, dispatched = false, notStock = false)
                        else it.copy(delivered = false, deliveredQty = 0.0, dispatched = false, notStock = false, dispatchedAtMillis = 0L)
                    }
                else -> baseItems
            }
        }
        val effectiveNewStatus = if (newStatus == OrderStatus.CANCELLED) {
            OrderStatus.CANCELLED
        } else {
            resolveNextOrderStatus(nextItems, fallbackStatus = newStatus)
        }
        PrimaryDataStore.upsertOrders(
            items = listOf(
                existing.copy(
                    status = effectiveNewStatus.name,
                    items = nextItems,
                    updatedAt = nextMonotonicTimestamp(existing.updatedAt)
                )
            ),
            isUpdate = true
        )
        PrimaryDataStore.persistNow()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun removeOrderItem(
        orderId: String,
        itemIndex: Int,
        callerIsMainAdmin: Boolean = false
    ): Result<Unit> = try {
        requireSignedInUser()
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        val existing = PrimaryDataStore.orders.value.firstOrNull { it.id == orderId }
            ?: throw IllegalStateException("Order not found.")
        requireOrderEditable(existing, callerIsMainAdmin)
        require(existing.items.size > 1) {
            "Order must keep at least 1 item. Whole order cannot be deleted."
        }
        require(itemIndex in existing.items.indices) { "Invalid item index." }
        val remainingRaw = existing.items.filterIndexed { idx, _ -> idx != itemIndex }
        val pricing = computeItemWisePricing(
            items = remainingRaw,
            discountAmount = existing.discountAmount,
            fallbackTaxPercent = if (existing.hasItemWiseGst()) 0.0 else existing.taxPercent,
            useFallbackTaxWhenAllZero = !existing.hasItemWiseGst() && existing.taxAmount > 0.0,
            freightExtra = existing.freightExtraAmount(),
            deliveredOverride = { existing.isItemDelivered(it) }
        )
        val normalizedRemaining = pricing.items.mapIndexed { idx, item ->
            val src = remainingRaw[idx]
            if (existing.isItemCancelled(src)) {
                item.copy(cancelled = true, dispatched = false, notStock = false)
            } else {
                val delivered = existing.isItemDelivered(src)
                val dispatched = existing.isItemDispatched(src)
                val sentQty = if (delivered) item.quantity else existing.itemDeliveredQty(src).coerceIn(0.0, item.quantity)
                item.copy(
                    delivered = delivered,
                    deliveredQty = sentQty,
                    dispatched = if (delivered) false else dispatched,
                    notStock = if (delivered) false else existing.isItemNotStock(src)
                )
            }
        }
        val nextStatus = resolveNextOrderStatus(normalizedRemaining, existing.resolvedStatus())
        val prevUpdatedMs = existing.updatedAt?.toDate()?.time ?: 0L
        val nextUpdatedAt = Timestamp(java.util.Date(maxOf(System.currentTimeMillis(), prevUpdatedMs + 1_000L)))
        val updated = existing.copy(
            items = normalizedRemaining,
            subtotal = pricing.subtotal,
            taxPercent = pricing.effectiveTaxPercent,
            taxAmount = pricing.taxAmount,
            discountAmount = pricing.discountAmount,
            grandTotal = pricing.grandTotal,
            status = nextStatus.name,
            updatedAt = nextUpdatedAt
        )
        PrimaryDataStore.upsertOrders(listOf(updated), isUpdate = true)
        PrimaryDataStore.persistNow()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateOrderItemQuantity(
        orderId: String,
        itemIndex: Int,
        newQuantity: Double,
        newDeliveredQty: Double,
        callerIsMainAdmin: Boolean = false
    ): Result<Order> = try {
        requireSignedInUser()
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        val existing = PrimaryDataStore.orders.value.firstOrNull { it.id == orderId }
            ?: throw IllegalStateException("Order not found.")
        requireOrderEditable(existing, callerIsMainAdmin)
        require(itemIndex in existing.items.indices) { "Invalid item index." }
        val safeQty = roundCurrency(newQuantity)
        require(safeQty > 0.0) { "Ordered quantity must be greater than 0." }
        val safeDeliveredQty = roundCurrency(newDeliveredQty.coerceIn(0.0, safeQty))
        val targetFullyDelivered = safeDeliveredQty >= safeQty - 0.0001

        val stampNowMs = System.currentTimeMillis()
        val modifiedRaw = existing.items.mapIndexed { idx, item ->
            if (idx == itemIndex) {
                val hasSent = targetFullyDelivered || safeDeliveredQty > 0.0001
                val markDelivered = targetFullyDelivered && callerIsMainAdmin
                val markDispatched = targetFullyDelivered && !callerIsMainAdmin
                item.copy(
                    quantity = safeQty,
                    delivered = markDelivered,
                    deliveredQty = when {
                        markDelivered -> safeQty
                        markDispatched -> 0.0
                        else -> safeDeliveredQty
                    },
                    dispatched = markDispatched,
                    notStock = if (hasSent) false else item.notStock,
                    dispatchedAtMillis = if (hasSent) (item.dispatchedAtMillis.takeIf { it > 0L } ?: stampNowMs) else 0L
                )
            } else {
                if (existing.isItemCancelled(item)) {
                    item.copy(cancelled = true, dispatched = false, notStock = false)
                } else {
                    val curDelivered = existing.isItemDelivered(item)
                    val curDispatched = existing.isItemDispatched(item)
                    val curSent = existing.itemDeliveredQty(item)
                    val curNotStock = existing.isItemNotStock(item)
                    val hasSent = curDelivered || curDispatched || curSent > 0.0001
                    item.copy(
                        delivered = curDelivered,
                        deliveredQty = if (curDelivered) item.quantity else curSent.coerceIn(0.0, item.quantity),
                        dispatched = if (curDelivered || curNotStock) false else curDispatched,
                        notStock = if (curDelivered) false else curNotStock,
                        dispatchedAtMillis = if (hasSent) item.dispatchedAtMillis else 0L
                    )
                }
            }
        }
        val pricing = computeItemWisePricing(
            items = modifiedRaw,
            discountAmount = existing.discountAmount,
            fallbackTaxPercent = if (existing.hasItemWiseGst()) 0.0 else existing.taxPercent,
            useFallbackTaxWhenAllZero = !existing.hasItemWiseGst() && existing.taxAmount > 0.0,
            freightExtra = existing.freightExtraAmount(),
            deliveredOverride = { it.delivered }
        )
        val normalizedItems = pricing.items.mapIndexed { idx, item ->
            val src = modifiedRaw[idx]
            item.copy(
                delivered = src.delivered,
                deliveredQty = if (src.delivered) item.quantity else src.deliveredQty.coerceIn(0.0, item.quantity),
                dispatched = src.dispatched,
                notStock = src.notStock,
                cancelled = src.cancelled,
                dispatchedAtMillis = src.dispatchedAtMillis
            )
        }
        val nextStatus = resolveNextOrderStatus(normalizedItems, existing.resolvedStatus())
        val nextUpdatedAt = nextMonotonicTimestamp(existing.updatedAt)
        val updated = existing.copy(
            items = normalizedItems,
            subtotal = pricing.subtotal,
            taxPercent = pricing.effectiveTaxPercent,
            taxAmount = pricing.taxAmount,
            discountAmount = pricing.discountAmount,
            grandTotal = pricing.grandTotal,
            status = nextStatus.name,
            updatedAt = nextUpdatedAt
        )
        PrimaryDataStore.upsertOrders(listOf(updated), isUpdate = true)
        PrimaryDataStore.persistNow()
        Result.success(updated)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Splits an order into:
     * 1. Current order moved to [OrderStatus.DISPATCHED] (or [OrderStatus.DELIVERED] if all available items are already delivered)
     *    containing ONLY the available / dispatched / sent quantities.
     * 2. An automatic duplicate order for the EXACT SAME PARTY containing all Pending, Less (remaining unfulfilled qty),
     *    and Not Stock items, with accurate item-wise GST and totals.
     */
    suspend fun dispatchAvailableAndDuplicatePending(
        orderId: String,
        callerIsMainAdmin: Boolean = false,
        customSelections: List<OrderItemSplitSelection>? = null
    ): Result<OrderSplitOutcome> = try {
        val (uid, userName) = requireSignedInUser()
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        val existing = PrimaryDataStore.orders.value.firstOrNull { it.id == orderId }
            ?: throw IllegalStateException("Order not found.")
        requireOrderEditable(existing, callerIsMainAdmin)
        val plan = if (!customSelections.isNullOrEmpty()) {
            existing.buildCustomSplitPlan(customSelections)
                ?: throw IllegalStateException("Select at least 1 item for Dispatch and 1 item for Pending / Not Stock to split.")
        } else {
            existing.buildAutoSplitPlan()
                ?: throw IllegalStateException("Mark available items as Dispatch or enter less qty so remaining Pending / Not Stock items can be split.")
        }

        val availRawSub = plan.availableDispatchItems.sumOf { it.lineTotal }
        val dupRawSub = plan.duplicatePendingItems.sumOf { it.lineTotal }
        val totalRawSub = availRawSub + dupRawSub
        val availDiscount = if (totalRawSub > 0.0 && existing.discountAmount > 0.0) {
            roundCurrency(existing.discountAmount * (availRawSub / totalRawSub))
        } else {
            0.0
        }
        val dupDiscount = roundCurrency(maxOf(0.0, existing.discountAmount - availDiscount))

        val availPricing = computeItemWisePricing(
            items = plan.availableDispatchItems,
            discountAmount = availDiscount,
            fallbackTaxPercent = if (existing.hasItemWiseGst()) 0.0 else existing.taxPercent,
            useFallbackTaxWhenAllZero = !existing.hasItemWiseGst() && existing.taxAmount > 0.0,
            freightExtra = existing.freightExtraAmount(),
            deliveredOverride = { it.delivered }
        )
        val splitNowMs = System.currentTimeMillis()
        val availItems = availPricing.items.mapIndexed { idx, item ->
            val src = plan.availableDispatchItems[idx]
            item.copy(
                delivered = src.delivered,
                deliveredQty = if (src.delivered) item.quantity else 0.0,
                dispatched = !src.delivered,
                notStock = false,
                dispatchedAtMillis = src.dispatchedAtMillis.takeIf { it > 0L } ?: splitNowMs
            )
        }

        val dupPricing = computeItemWisePricing(
            items = plan.duplicatePendingItems,
            discountAmount = dupDiscount,
            fallbackTaxPercent = if (existing.hasItemWiseGst()) 0.0 else existing.taxPercent,
            useFallbackTaxWhenAllZero = !existing.hasItemWiseGst() && existing.taxAmount > 0.0,
            deliveredOverride = { false }
        )
        val dupItems = dupPricing.items.mapIndexed { idx, item ->
            val src = plan.duplicatePendingItems[idx]
            item.copy(
                delivered = false,
                deliveredQty = 0.0,
                dispatched = false,
                notStock = src.notStock,
                dispatchedAtMillis = 0L
            )
        }

        // Build collision-free duplicate order number (e.g. BD-2026-0010 -> BD-2026-0010-P1)
        val existingNumbers = PrimaryDataStore.orders.value
            .map { it.orderNumber.trim().uppercase(Locale.ROOT) }
            .toSet()
        val baseNumber = existing.orderNumber.trim()
            .replace(Regex("-P\\d+$", RegexOption.IGNORE_CASE), "")
            .ifBlank { "${existing.resolvedFirm().shortCode}-${existing.id.takeLast(6).uppercase(Locale.ROOT)}" }
        var partIndex = 1
        var duplicateOrderNumber = "${baseNumber.take(35)}-P$partIndex"
        while (duplicateOrderNumber.uppercase(Locale.ROOT) in existingNumbers && partIndex < 999) {
            partIndex++
            duplicateOrderNumber = "${baseNumber.take(35)}-P$partIndex"
        }

        val nowMs = System.currentTimeMillis()
        val updatedTs = nextMonotonicTimestamp(existing.updatedAt)
        val dupTs = Timestamp(java.util.Date(nowMs))

        val preservedCancelledItems = existing.items
            .filter { existing.isItemCancelled(it) }
            .map { it.copy(cancelled = true, dispatched = false, notStock = false) }
        val finalAvailItems = availItems + preservedCancelledItems

        val dispatchedOrderStatus = resolveNextOrderStatus(finalAvailItems, OrderStatus.DISPATCHED)
        val duplicateOrderStatus = if (dupItems.all { it.notStock }) {
            OrderStatus.NOT_STOCK
        } else {
            OrderStatus.PENDING
        }

        val dispatchedNotes = buildString {
            if (existing.notes.isNotBlank()) {
                append(existing.notes.trim())
                append(" • ")
            }
            append("Pending/Less/Not Stock moved to $duplicateOrderNumber")
        }.take(500)

        val duplicateNotes = buildString {
            append("Auto duplicate of ${existing.orderNumber} (Pending / Less / Not Stock)")
            if (existing.notes.isNotBlank()) {
                append(" • ")
                append(existing.notes.trim())
            }
        }.take(500)

        val dispatchedOrder = existing.copy(
            status = dispatchedOrderStatus.name,
            items = finalAvailItems,
            subtotal = availPricing.subtotal,
            taxPercent = availPricing.effectiveTaxPercent,
            taxAmount = availPricing.taxAmount,
            gstInclusive = false,
            discountAmount = availPricing.discountAmount,
            grandTotal = availPricing.grandTotal,
            notes = dispatchedNotes,
            updatedAt = updatedTs
        )

        val familyRoot = PrimaryDataStore.orders.value.firstOrNull {
            !it.isEstimate() && !it.isSplitChildOrder() && it.splitFamilyKey() == existing.splitFamilyKey()
        }
        val originalCreatorUid = familyRoot?.createdByUid?.takeIf { it.isNotBlank() }
            ?: existing.createdByUid.ifBlank { uid }
        val originalCreatorName = familyRoot?.createdByName?.takeIf { it.isNotBlank() }
            ?: existing.createdByName.ifBlank { userName }

        val parentFirmId = existing.resolvedFirmId()
        val duplicateOrderId = UUID.randomUUID().toString()
        val duplicateOrder = Order(
            id = duplicateOrderId,
            createdByUid = originalCreatorUid,
            createdByName = originalCreatorName,
            orderNumber = duplicateOrderNumber,
            documentType = existing.documentType,
            partyId = existing.partyId,
            partyName = existing.partyName,
            partyMobile = existing.partyMobile,
            partyGstOrAddress = existing.partyGstOrAddress,
            orderLocation = existing.orderLocation,
            transportName = existing.transportName,
            orderDateMillis = nowMs,
            status = duplicateOrderStatus.name,
            items = stampFirmOnItems(dupItems, parentFirmId),
            subtotal = dupPricing.subtotal,
            taxPercent = dupPricing.effectiveTaxPercent,
            taxAmount = dupPricing.taxAmount,
            gstInclusive = false,
            discountAmount = dupPricing.discountAmount,
            grandTotal = dupPricing.grandTotal,
            advancePaid = 0.0,
            notes = duplicateNotes,
            photoBase64 = existing.primaryPhotoBase64(),
            photoBase64List = existing.allPhotosBase64(),
            firmId = parentFirmId,
            createdAt = dupTs,
            updatedAt = dupTs
        )

        PrimaryDataStore.upsertOrders(listOf(dispatchedOrder), isUpdate = true)
        PrimaryDataStore.upsertOrders(listOf(duplicateOrder), isUpdate = false)
        PrimaryDataStore.persistNow()
        Result.success(OrderSplitOutcome(dispatchedOrder = dispatchedOrder, duplicateOrder = duplicateOrder))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Main Admin / Admin ONLY: merges accidental split entries (main order + `-P1`, `-P2`, ... children)
     * back into a single Pending order after verifying PIN `1000`.
     * Strictly blocked if ANY order in the split family has already been delivered.
     */
    suspend fun mergeSplitOrderFamily(
        orderId: String,
        password: String,
        callerIsAdmin: Boolean
    ): Result<Order> = try {
        requireSignedInUser()
        require(callerIsAdmin) { "Only Main Admin or Admin can merge split entries." }
        require(password.trim() == "1000") { "Invalid password. Split Entry Merge requires correct password." }
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }

        val allOrders = PrimaryDataStore.orders.value
        val existing = allOrders.firstOrNull { it.id == orderId }
            ?: throw IllegalStateException("Order not found.")
        require(!existing.isEstimate()) { "Sale Estimates cannot be merged here." }

        val familyKey = existing.splitFamilyKey()
        val familyOrders = allOrders
            .filter { !it.isEstimate() && it.splitFamilyKey() == familyKey }
            .sortedWith(
                compareBy<Order>(
                    { if (it.isSplitChildOrder()) 1 else 0 },
                    { it.splitPartNumber() ?: 0 },
                    { it.placedDateTimeMillis() }
                )
            )

        if (familyOrders.size < 2) {
            throw IllegalStateException("No split entries found in this order to merge.")
        }

        val anyDelivered = familyOrders.any { ord ->
            ord.isDeliveredOrderRecord() ||
                ord.isFinalDeliveryDone() ||
                ord.hasDeliveredPortion() ||
                ord.items.any { it.delivered || it.deliveredQty > 0.0001 }
        }
        if (anyDelivered) {
            throw IllegalStateException("Delivery ho chuki hai — ek baar delivery ke baad order me koi change ya merge nahi ho sakta.")
        }

        val rootOrder = familyOrders.firstOrNull { !it.isSplitChildOrder() } ?: familyOrders.first()
        val childOrders = familyOrders.filter { it.id != rootOrder.id }

        // Combine line items across root + all split children, summing quantities for identical items
        val mergedItemsMap = LinkedHashMap<String, OrderLineItem>()
        familyOrders.forEach { ord ->
            ord.items.forEach { item ->
                if (item.quantity <= 0.0001) return@forEach
                val prodKey = item.productId.trim().lowercase(Locale.ROOT)
                    .ifBlank { item.productName.trim().lowercase(Locale.ROOT) }
                val mergeKey = listOf(
                    prodKey,
                    item.productName.trim().lowercase(Locale.ROOT),
                    item.unit.trim().lowercase(Locale.ROOT),
                    String.format(Locale.US, "%.2f", item.unitPrice),
                    String.format(Locale.US, "%.2f", item.gstPercent)
                ).joinToString("|")

                val prev = mergedItemsMap[mergeKey]
                if (prev == null) {
                    mergedItemsMap[mergeKey] = item.copy(
                        delivered = false,
                        deliveredQty = 0.0,
                        dispatched = false,
                        notStock = false,
                        dispatchedAtMillis = 0L,
                        trashedQty = 0.0,
                        lineTotal = roundCurrency(item.quantity * item.unitPrice)
                    )
                } else {
                    val newQty = roundCurrency(prev.quantity + item.quantity)
                    mergedItemsMap[mergeKey] = prev.copy(
                        quantity = newQty,
                        delivered = false,
                        deliveredQty = 0.0,
                        dispatched = false,
                        notStock = false,
                        dispatchedAtMillis = 0L,
                        trashedQty = 0.0,
                        lineTotal = roundCurrency(newQty * prev.unitPrice)
                    )
                }
            }
        }

        val mergedRawItems = mergedItemsMap.values.toList()
        if (mergedRawItems.isEmpty()) {
            throw IllegalStateException("Merged order cannot be empty.")
        }

        val totalDiscount = roundCurrency(familyOrders.sumOf { maxOf(0.0, it.discountAmount) })
        val mergedPricing = computeItemWisePricing(
            items = mergedRawItems,
            discountAmount = totalDiscount,
            fallbackTaxPercent = if (rootOrder.hasItemWiseGst()) 0.0 else rootOrder.taxPercent,
            useFallbackTaxWhenAllZero = !rootOrder.hasItemWiseGst() && rootOrder.taxAmount > 0.0,
            freightExtra = rootOrder.freightExtraAmount(),
            deliveredOverride = { false }
        )
        val mergedItems = mergedPricing.items.map { item ->
            item.copy(
                delivered = false,
                deliveredQty = 0.0,
                dispatched = false,
                notStock = false,
                dispatchedAtMillis = 0L,
                trashedQty = 0.0
            )
        }

        val cleanedRootNote = rootOrder.notes
            .replace(Regex("\\s*•?\\s*Pending/Less/Not Stock moved to [^•]+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s*•?\\s*Auto duplicate of [^•]+", RegexOption.IGNORE_CASE), "")
            .trim(' ', '•', '-')
        val mergedNotes = buildString {
            if (cleanedRootNote.isNotBlank()) {
                append(cleanedRootNote)
                append(" • ")
            }
            append("Split entries merged (${childOrders.size} part(s))")
        }.take(500)

        val mergedOrder = rootOrder.copy(
            status = OrderStatus.PENDING.name,
            items = stampFirmOnItems(mergedItems, rootOrder.resolvedFirmId()),
            subtotal = mergedPricing.subtotal,
            taxPercent = mergedPricing.effectiveTaxPercent,
            taxAmount = mergedPricing.taxAmount,
            gstInclusive = false,
            discountAmount = mergedPricing.discountAmount,
            grandTotal = mergedPricing.grandTotal,
            notes = mergedNotes,
            updatedAt = nextMonotonicTimestamp(rootOrder.updatedAt)
        )

        // Save merged root order FIRST before deleting duplicate split children for crash safety
        PrimaryDataStore.upsertOrders(listOf(mergedOrder), isUpdate = true)
        childOrders.forEach { child ->
            PrimaryDataStore.deleteOrder(child.id, archiveToDeletedVault = false)
        }
        PrimaryDataStore.persistNow()
        Result.success(mergedOrder)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Main Admin ONLY: trashes all remaining pending / not-stock / unfulfilled item quantities
     * across the order and its linked split family, automatically moves every order in the family
     * to [OrderStatus.DELIVERED], and records the timestamped "Remaining Item Trash" entry in Order Status.
     */
    suspend fun trashRemainingOrderItems(
        orderId: String,
        callerIsMainAdmin: Boolean = false
    ): Result<String> = try {
        requireSignedInUser()
        require(callerIsMainAdmin) { "Only Main Admin can trash remaining items." }
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        val target = PrimaryDataStore.orders.value.firstOrNull { it.id == orderId }
            ?: throw IllegalStateException("Order not found.")
        require(!target.isEstimate()) { "Cannot trash remaining items on a Sale Estimate." }

        val familyKey = target.splitFamilyKey()
        val familyOrders = PrimaryDataStore.orders.value.filter {
            !it.isEstimate() && it.splitFamilyKey() == familyKey
        }
        val trashNowMs = System.currentTimeMillis()
        val trashedUnitTotals = linkedMapOf<String, Double>()
        var anyTrashed = false

        val updatedFamily = familyOrders.map { ord ->
            val updatedItems = ord.items.map { item ->
                val safeQty = maxOf(0.0, item.quantity)
                val existingTrashed = item.resolvedTrashedQty()
                val activeQty = maxOf(0.0, safeQty - existingTrashed)
                val isDelivered = ord.isItemDelivered(item)
                val isDispatched = ord.isItemDispatched(item)
                val isPartial = ord.isItemPartiallyDelivered(item)

                val sentQty = when {
                    activeQty <= 0.0001 -> 0.0
                    isDelivered || isDispatched -> activeQty
                    isPartial -> ord.itemDeliveredQty(item)
                    else -> 0.0
                }
                val remQty = maxOf(0.0, activeQty - sentQty)

                if (remQty > 0.0001) {
                    anyTrashed = true
                    val unit = item.unit.trim().ifBlank { "Pcs" }
                    trashedUnitTotals[unit] = (trashedUnitTotals[unit] ?: 0.0) + remQty
                    val newTrashedQty = roundCurrency((existingTrashed + remQty).coerceIn(0.0, safeQty))
                    val sentDispatchMs = if (sentQty > 0.0001) {
                        item.dispatchedAtMillis.takeIf { it > 0L } ?: trashNowMs
                    } else {
                        item.dispatchedAtMillis
                    }
                    item.copy(
                        delivered = false,
                        deliveredQty = roundCurrency(sentQty),
                        dispatched = false,
                        notStock = false,
                        dispatchedAtMillis = sentDispatchMs,
                        trashed = true,
                        trashedQty = newTrashedQty,
                        trashedAtMillis = trashNowMs
                    )
                } else if (item.isFullyTrashed()) {
                    item.copy(
                        delivered = false,
                        deliveredQty = 0.0,
                        dispatched = false,
                        notStock = false
                    )
                } else {
                    val sentDispatchMs = item.dispatchedAtMillis.takeIf { it > 0L } ?: trashNowMs
                    item.copy(
                        delivered = existingTrashed <= 0.0001,
                        deliveredQty = roundCurrency(activeQty),
                        dispatched = false,
                        notStock = false,
                        dispatchedAtMillis = sentDispatchMs
                    )
                }
            }
            val trashNoteTag = "Remaining Item Trash"
            val updatedNotes = if (ord.notes.contains(trashNoteTag, ignoreCase = true)) {
                ord.notes
            } else {
                buildString {
                    if (ord.notes.isNotBlank()) {
                        append(ord.notes.trim())
                        append(" • ")
                    }
                    append(trashNoteTag)
                }.take(500)
            }
            ord.copy(
                status = OrderStatus.DELIVERED.name,
                items = updatedItems,
                notes = updatedNotes,
                updatedAt = nextMonotonicTimestamp(ord.updatedAt)
            )
        }

        require(anyTrashed) { "No remaining pending items found to trash." }

        PrimaryDataStore.upsertOrders(updatedFamily, isUpdate = true)
        PrimaryDataStore.persistNow()
        val trashedLabel = formatQtyByUnitSummary(trashedUnitTotals).ifBlank { "Remaining items" }
        Result.success(trashedLabel)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateOrderItemsDelivery(
        orderId: String,
        updatedItems: List<OrderLineItem>,
        newStatus: OrderStatus,
        callerIsMainAdmin: Boolean = false
    ): Result<Unit> = try {
        requireSignedInUser()
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        require(updatedItems.isNotEmpty() && updatedItems.size <= 50) { "Order must contain between 1 and 50 items." }
        val existing = PrimaryDataStore.orders.value.firstOrNull { it.id == orderId }
            ?: throw IllegalStateException("Order not found.")
        requireOrderEditable(existing, callerIsMainAdmin)
        val stampNowMs = System.currentTimeMillis()
        val normalizedItems = updatedItems.map { item ->
            val safeQty = maxOf(0.0, item.quantity)
            val safeDelivQty = if (item.delivered) safeQty else item.deliveredQty.coerceIn(0.0, safeQty)
            val isNotStock = if (item.delivered || safeDelivQty > 0.0001) false else item.notStock
            val isDispatched = !item.delivered && !isNotStock && safeDelivQty <= 0.0001 && item.dispatched
            val hasSent = item.delivered || isDispatched || safeDelivQty > 0.0001
            item.copy(
                deliveredQty = safeDelivQty,
                dispatched = isDispatched,
                notStock = isNotStock,
                dispatchedAtMillis = if (hasSent) (item.dispatchedAtMillis.takeIf { it > 0L } ?: stampNowMs) else 0L
            )
        }
        PrimaryDataStore.upsertOrders(
            items = listOf(
                existing.copy(
                    items = normalizedItems,
                    status = newStatus.name,
                    updatedAt = nextMonotonicTimestamp(existing.updatedAt)
                )
            ),
            isUpdate = true
        )
        PrimaryDataStore.persistNow()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun assignDeliveryBoy(
        orderId: String,
        deliveryBoyEmail: String,
        deliveryBoyName: String,
        deliveryBoyPhone: String = "",
        callerIsMainAdmin: Boolean = false
    ): Result<Order> = try {
        requireSignedInUser()
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        val existing = PrimaryDataStore.orders.value.firstOrNull { it.id == orderId }
            ?: throw IllegalStateException("Order not found.")
        requireOrderEditable(existing, callerIsMainAdmin)
        val cleanEmail = deliveryBoyEmail.trim().lowercase(Locale.ROOT).take(128)
        val updated = if (cleanEmail.isBlank()) {
            existing.copy(
                deliveryBoyId = "",
                deliveryBoyName = "",
                deliveryBoyPhone = "",
                deliveryAssignmentStatus = "",
                deliveryAssignedAtMillis = 0L,
                deliveryNotes = if (existing.deliveryProof() != null) existing.deliveryNotes else "",
                updatedAt = nextMonotonicTimestamp(existing.updatedAt)
            )
        } else {
            existing.copy(
                deliveryBoyId = cleanEmail,
                deliveryBoyName = deliveryBoyName.trim().ifBlank { cleanEmail.substringBefore("@") }.take(120),
                deliveryBoyPhone = deliveryBoyPhone.trim().take(20),
                deliveryAssignmentStatus = if (existing.isFinalDeliveryDone() && callerIsMainAdmin) {
                    "ASSIGNED"
                } else {
                    "ASSIGNED"
                },
                deliveryAssignedAtMillis = System.currentTimeMillis(),
                updatedAt = nextMonotonicTimestamp(existing.updatedAt)
            )
        }
        val clearDeliveryNotes = cleanEmail.isBlank() && existing.deliveryProof() == null
        val cloudRes = PrimaryDataStore.assignDeliveryBoyOnOrder(
            updatedOrder = updated,
            clearDeliveryNotes = clearDeliveryNotes
        )
        if (cloudRes.isFailure) {
            return Result.failure(cloudRes.exceptionOrNull() ?: IllegalStateException("Could not assign Delivery Boy."))
        }
        Result.success(updated)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Completes an assigned order from the Delivery Boy screen:
     * - Enforces mandatory GPS / location capture before completion.
     * - Records item-wise Delivered vs Returned (with qty & optional reason).
     * - Encodes Cash+Location / Bill Sign+Location / Return+Location proof.
     * - Marks the order as Final Delivery (locked view-only for everyone except Main Admin).
     */
    suspend fun completeDeliveryByDeliveryBoy(
        orderId: String,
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
        callerIsMainAdmin: Boolean = false
    ): Result<Order> = try {
        requireSignedInUser()
        val callerEmail = currentSignedInEmail()
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        val existing = PrimaryDataStore.orders.value.firstOrNull { it.id == orderId }
            ?: throw IllegalStateException("Order not found.")
        require(callerIsMainAdmin || existing.deliveryBoyId.trim().equals(callerEmail.trim(), ignoreCase = true)) {
            "This order is not assigned to your Gmail account."
        }
        require(!existing.isFinalDeliveryLocked() || callerIsMainAdmin) {
            "Final Delivery already submitted. Only Main Admin or Admin can edit."
        }

        val cleanExtraReturn = extraReturnItems.trim().take(360)
        val cleanOutsideMode = OutsideTransportMode.fromCode(outsideTransportMode)?.code.orEmpty()
        val cleanBiltyNumber = biltyNumber.trim().take(60)
        val cleanBiltyLocation = biltyLocation.trim().take(120)
        val cleanBusNumber = busNumber.trim().take(60)
        val cleanBusDriverPhone = busDriverPhone.trim().take(40)
        val cleanBusLocation = busLocation.trim().take(120)

        if (existing.isOutsideOrder()) {
            when (OutsideTransportMode.fromCode(cleanOutsideMode)) {
                OutsideTransportMode.BILTY -> {
                    require(cleanBiltyNumber.isNotEmpty() && cleanBiltyLocation.isNotEmpty()) {
                        "For Outside Orders, enter both Bilty Number and Location."
                    }
                }
                OutsideTransportMode.BUS -> {
                    require(
                        cleanBusNumber.isNotEmpty() &&
                            cleanBusDriverPhone.isNotEmpty() &&
                            cleanBusLocation.isNotEmpty()
                    ) {
                        "For Bus Details, enter Bus Number, Driver Number, and Location."
                    }
                }
                null -> {
                    throw IllegalArgumentException(
                        "For Outside Orders, enter Bilty Details (Bilty No + Location) or Bus Details (Bus No + Driver No + Location)."
                    )
                }
            }
        }

        val fallbackOutsideLoc = when (OutsideTransportMode.fromCode(cleanOutsideMode)) {
            OutsideTransportMode.BILTY -> cleanBiltyLocation
            OutsideTransportMode.BUS -> cleanBusLocation
            null -> ""
        }
        val cleanLocation = locationLabel.trim().ifBlank { fallbackOutsideLoc }.take(120)
        require(cleanLocation.isNotEmpty()) {
            "Location is mandatory before completing delivery."
        }

        val outcomesByIdx = itemOutcomes.associateBy { it.itemIndex }
        val nowMs = System.currentTimeMillis()
        var targetedCount = 0
        var fullReturnCount = 0

        val updatedItems = existing.items.mapIndexed { idx, item ->
            val outcome = outcomesByIdx[idx]
            if (outcome == null) {
                item
            } else {
                targetedCount++
                val safeQty = maxOf(0.0, item.quantity)
                val dispatchMs = item.dispatchedAtMillis.takeIf { it > 0L } ?: nowMs
                if (outcome.returned) {
                    val reqRet = if (outcome.returnedQty > 0.0001) {
                        roundCurrency(outcome.returnedQty.coerceIn(0.0, safeQty))
                    } else {
                        safeQty
                    }
                    val deliveredPortion = roundCurrency(maxOf(0.0, safeQty - reqRet))
                    val isFullReturn = deliveredPortion <= 0.0001
                    if (isFullReturn) fullReturnCount++
                    item.copy(
                        delivered = false,
                        deliveredQty = deliveredPortion,
                        dispatched = false,
                        notStock = false,
                        dispatchedAtMillis = dispatchMs,
                        returned = true,
                        returnedQty = reqRet,
                        returnReason = outcome.returnReason.trim().take(300)
                    )
                } else {
                    item.copy(
                        delivered = true,
                        deliveredQty = safeQty,
                        dispatched = false,
                        notStock = false,
                        dispatchedAtMillis = dispatchMs,
                        returned = false,
                        returnedQty = 0.0,
                        returnReason = ""
                    )
                }
            }
        }

        val anyReturned = updatedItems.any { it.returned || it.returnedQty > 0.0001 } || cleanExtraReturn.isNotBlank()
        val allReturned = targetedCount > 0 && fullReturnCount == targetedCount
        val resolvedProofType = if (allReturned) {
            DeliveryProofType.RETURN_AND_LOCATION
        } else {
            proofType
        }
        val proofRecord = DeliveryProofRecord(
            proofType = resolvedProofType,
            location = cleanLocation,
            completedAtMillis = nowMs,
            completedByEmail = callerEmail,
            note = note.trim().take(100),
            hasReturn = anyReturned,
            extraReturnItems = cleanExtraReturn,
            outsideTransportMode = cleanOutsideMode,
            biltyNumber = if (cleanOutsideMode == OutsideTransportMode.BILTY.code) cleanBiltyNumber else "",
            biltyLocation = if (cleanOutsideMode == OutsideTransportMode.BILTY.code) cleanBiltyLocation else "",
            busNumber = if (cleanOutsideMode == OutsideTransportMode.BUS.code) cleanBusNumber else "",
            busDriverPhone = if (cleanOutsideMode == OutsideTransportMode.BUS.code) cleanBusDriverPhone else "",
            busLocation = if (cleanOutsideMode == OutsideTransportMode.BUS.code) cleanBusLocation else ""
        )

        val updatedOrder = existing.copy(
            status = OrderStatus.DELIVERED.name,
            items = updatedItems,
            deliveryAssignmentStatus = if (allReturned) "FAILED" else "DELIVERED",
            deliveryNotes = proofRecord.encodeToDeliveryNotes(),
            updatedAt = nextMonotonicTimestamp(existing.updatedAt)
        )

        PrimaryDataStore.upsertOrders(listOf(updatedOrder), isUpdate = true)
        PrimaryDataStore.persistNow()
        if (callerEmail.isNotBlank()) {
            runCatching {
                PrimaryDataStore.updateDeliveryBoyLiveLocation(
                    email = callerEmail,
                    locationLabel = cleanLocation,
                    updatedAtMillis = nowMs
                )
            }
        }
        Result.success(updatedOrder)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Allows Main Admin or Admin ONLY to edit a Delivery Boy's submitted delivery entry
     * (item delivered/return status, return qty, spoken/typed return note, extra return item,
     * outside Bilty/Bus details, proof mode, location, and receiver note).
     * Delivery Boys and Employees are strictly blocked from editing after Final Delivery.
     */
    suspend fun updateDeliveryBoyEntryByAdmin(
        orderId: String,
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
        callerIsAdmin: Boolean = false
    ): Result<Order> = try {
        requireSignedInUser()
        require(callerIsAdmin) {
            "Only Main Admin or Admin can edit a Delivery Boy entry."
        }
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        val existing = PrimaryDataStore.orders.value.firstOrNull { it.id == orderId }
            ?: throw IllegalStateException("Order not found.")
        val existingProof = existing.deliveryProof()

        val cleanExtraReturn = extraReturnItems.trim().take(360)
        val cleanOutsideMode = OutsideTransportMode.fromCode(outsideTransportMode)?.code.orEmpty()
        val cleanBiltyNumber = biltyNumber.trim().take(60)
        val cleanBiltyLocation = biltyLocation.trim().take(120)
        val cleanBusNumber = busNumber.trim().take(60)
        val cleanBusDriverPhone = busDriverPhone.trim().take(40)
        val cleanBusLocation = busLocation.trim().take(120)

        val fallbackLoc = when (OutsideTransportMode.fromCode(cleanOutsideMode)) {
            OutsideTransportMode.BILTY -> cleanBiltyLocation
            OutsideTransportMode.BUS -> cleanBusLocation
            null -> existingProof?.location.orEmpty()
        }
        val cleanLocation = locationLabel.trim().ifBlank { fallbackLoc }.take(120)
        require(cleanLocation.isNotEmpty()) {
            "Location cannot be blank."
        }

        val outcomesByIdx = itemOutcomes.associateBy { it.itemIndex }
        val nowMs = System.currentTimeMillis()
        var targetedCount = 0
        var fullReturnCount = 0

        val updatedItems = existing.items.mapIndexed { idx, item ->
            val outcome = outcomesByIdx[idx]
            if (outcome == null) {
                item
            } else {
                targetedCount++
                val safeQty = maxOf(0.0, item.quantity)
                val dispatchMs = item.dispatchedAtMillis.takeIf { it > 0L } ?: nowMs
                if (outcome.returned) {
                    val reqRet = if (outcome.returnedQty > 0.0001) {
                        roundCurrency(outcome.returnedQty.coerceIn(0.0, safeQty))
                    } else {
                        safeQty
                    }
                    val deliveredPortion = roundCurrency(maxOf(0.0, safeQty - reqRet))
                    val isFullReturn = deliveredPortion <= 0.0001
                    if (isFullReturn) fullReturnCount++
                    item.copy(
                        delivered = false,
                        deliveredQty = deliveredPortion,
                        dispatched = false,
                        notStock = false,
                        dispatchedAtMillis = dispatchMs,
                        returned = true,
                        returnedQty = reqRet,
                        returnReason = outcome.returnReason.trim().take(300)
                    )
                } else {
                    item.copy(
                        delivered = true,
                        deliveredQty = safeQty,
                        dispatched = false,
                        notStock = false,
                        dispatchedAtMillis = dispatchMs,
                        returned = false,
                        returnedQty = 0.0,
                        returnReason = ""
                    )
                }
            }
        }

        val anyReturned = updatedItems.any { it.returned || it.returnedQty > 0.0001 } || cleanExtraReturn.isNotBlank()
        val allReturned = targetedCount > 0 && fullReturnCount == targetedCount
        val resolvedProofType = if (allReturned) {
            DeliveryProofType.RETURN_AND_LOCATION
        } else {
            proofType
        }
        val editorName = auth.currentUser?.displayName?.trim().orEmpty()
            .ifBlank { currentSignedInEmail() }
            .take(60)
        val proofRecord = DeliveryProofRecord(
            proofType = resolvedProofType,
            location = cleanLocation,
            completedAtMillis = existingProof?.completedAtMillis?.takeIf { it > 0L } ?: nowMs,
            completedByEmail = existingProof?.completedByEmail?.ifBlank { existing.deliveryBoyId }.orEmpty(),
            note = note.trim().take(100),
            hasReturn = anyReturned,
            extraReturnItems = cleanExtraReturn,
            outsideTransportMode = cleanOutsideMode,
            biltyNumber = if (cleanOutsideMode == OutsideTransportMode.BILTY.code) cleanBiltyNumber else "",
            biltyLocation = if (cleanOutsideMode == OutsideTransportMode.BILTY.code) cleanBiltyLocation else "",
            busNumber = if (cleanOutsideMode == OutsideTransportMode.BUS.code) cleanBusNumber else "",
            busDriverPhone = if (cleanOutsideMode == OutsideTransportMode.BUS.code) cleanBusDriverPhone else "",
            busLocation = if (cleanOutsideMode == OutsideTransportMode.BUS.code) cleanBusLocation else "",
            editedByName = editorName
        )

        val updatedOrder = existing.copy(
            status = OrderStatus.DELIVERED.name,
            items = updatedItems,
            deliveryAssignmentStatus = if (allReturned) "FAILED" else "DELIVERED",
            deliveryNotes = proofRecord.encodeToDeliveryNotes(),
            updatedAt = nextMonotonicTimestamp(existing.updatedAt)
        )

        PrimaryDataStore.upsertOrders(listOf(updatedOrder), isUpdate = true)
        PrimaryDataStore.persistNow()
        Result.success(updatedOrder)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateDeliveryBoyLiveLocation(locationLabel: String): Result<Unit> = try {
        requireSignedInUser()
        val callerEmail = currentSignedInEmail()
        require(callerEmail.isNotBlank()) { "Signed-in Gmail not found." }
        val cleanLoc = locationLabel.trim().take(200)
        require(cleanLoc.isNotEmpty()) { "Location cannot be blank." }
        PrimaryDataStore.updateDeliveryBoyLiveLocation(
            email = callerEmail,
            locationLabel = cleanLoc,
            updatedAtMillis = System.currentTimeMillis()
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateOrderNotes(
        orderId: String,
        notes: String,
        callerIsMainAdmin: Boolean = false
    ): Result<Unit> = try {
        requireSignedInUser()
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        val trimmedNotes = notes.trim()
        require(trimmedNotes.length <= 500) { "Order notes must be 500 characters or fewer." }
        val existing = PrimaryDataStore.orders.value.firstOrNull { it.id == orderId }
            ?: throw IllegalStateException("Order not found.")
        requireOrderEditable(existing, callerIsMainAdmin)
        PrimaryDataStore.upsertOrders(
            items = listOf(existing.copy(notes = trimmedNotes, updatedAt = nextMonotonicTimestamp(existing.updatedAt))),
            isUpdate = true
        )
        PrimaryDataStore.persistNow()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateOrderLocation(
        orderId: String,
        orderLocation: String,
        callerIsMainAdmin: Boolean = false
    ): Result<Unit> = try {
        requireSignedInUser()
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        val trimmedLoc = orderLocation.trim()
        require(trimmedLoc.length <= 160) { "Order location must be 160 characters or fewer." }
        val existing = PrimaryDataStore.orders.value.firstOrNull { it.id == orderId }
            ?: throw IllegalStateException("Order not found.")
        requireOrderEditable(existing, callerIsMainAdmin)
        PrimaryDataStore.upsertOrders(
            items = listOf(existing.copy(orderLocation = trimmedLoc, updatedAt = nextMonotonicTimestamp(existing.updatedAt))),
            isUpdate = true
        )
        PrimaryDataStore.persistNow()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateOrderPhotos(
        orderId: String,
        photosBase64: List<String>,
        callerIsMainAdmin: Boolean = false
    ): Result<Unit> = try {
        requireSignedInUser()
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        val normalizedPhotos = normalizeOrderPhotos(photoBase64List = photosBase64)
        val existing = PrimaryDataStore.orders.value.firstOrNull { it.id == orderId }
            ?: throw IllegalStateException("Order not found.")
        requireOrderEditable(existing, callerIsMainAdmin)
        val mergedPhotos = (existing.allPhotosBase64() + normalizedPhotos)
            .filter { it.isNotBlank() }
            .distinct()
            .take(OrderPhotoHelper.MAX_ORDER_PHOTOS)
        PrimaryDataStore.upsertOrders(
            items = listOf(
                existing.copy(
                    photoBase64 = mergedPhotos.firstOrNull().orEmpty(),
                    photoBase64List = mergedPhotos,
                    updatedAt = nextMonotonicTimestamp(existing.updatedAt)
                )
            ),
            isUpdate = true
        )
        PrimaryDataStore.persistNow()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateOrderPhoto(
        orderId: String,
        photoBase64: String,
        callerIsMainAdmin: Boolean = false
    ): Result<Unit> {
        if (photoBase64.isBlank()) {
            return Result.failure(IllegalStateException("Once added, photos cannot be deleted."))
        }
        return updateOrderPhotos(
            orderId = orderId,
            photosBase64 = listOf(photoBase64),
            callerIsMainAdmin = callerIsMainAdmin
        )
    }

    suspend fun updateOrderFirm(
        orderId: String,
        firmId: String,
        callerIsMainAdmin: Boolean = false
    ): Result<Unit> = try {
        requireSignedInUser()
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        val cleanFirm = firmId.trim().ifBlank { BusinessFirm.BD_ENTERPRISES.id }
        val existing = PrimaryDataStore.orders.value.firstOrNull { it.id == orderId }
            ?: throw IllegalStateException("Order not found.")
        requireOrderEditable(existing, callerIsMainAdmin)
        PrimaryDataStore.upsertOrders(
            items = listOf(
                existing.copy(
                    firmId = cleanFirm,
                    items = stampFirmOnItems(existing.items, cleanFirm),
                    updatedAt = nextMonotonicTimestamp(existing.updatedAt)
                )
            ),
            isUpdate = true
        )
        PrimaryDataStore.persistNow()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Main Admin, Admin, AND Employee can cancel a non-delivered Order.
     * Delivered / Final-Delivery-Locked orders cannot be cancelled.
     */
    suspend fun cancelOrder(
        orderId: String,
        callerIsAdmin: Boolean = false
    ): Result<Order> = try {
        val (uid, userName) = requireSignedInUser()
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        val existing = PrimaryDataStore.orders.value.firstOrNull { it.id == orderId }
            ?: throw IllegalStateException("Order not found.")
        if (!callerIsAdmin && existing.createdByUid.isNotBlank() && existing.createdByUid != uid) {
            throw IllegalStateException("You can only cancel your own orders.")
        }
        if (existing.isDeliveredOrderRecord() || existing.isFinalDeliveryDone() || existing.hasDeliveredPortion()) {
            throw IllegalStateException("Delivered order cancel nahi ho sakta.")
        }
        val cancelledItems = existing.items.map { item ->
            item.copy(
                cancelled = true,
                dispatched = false,
                notStock = false
            )
        }
        val noteAppend = "Cancelled by ${userName.ifBlank { "Staff" }}"
        val updatedNotes = buildString {
            if (existing.notes.isNotBlank()) {
                append(existing.notes.trim())
                append(" • ")
            }
            append(noteAppend)
        }.take(500)
        val updatedOrder = existing.copy(
            status = OrderStatus.CANCELLED.name,
            items = stampFirmOnItems(cancelledItems, existing.resolvedFirmId()),
            notes = updatedNotes,
            updatedAt = nextMonotonicTimestamp(existing.updatedAt)
        )
        PrimaryDataStore.upsertOrders(listOf(updatedOrder), isUpdate = true)
        PrimaryDataStore.persistNow()
        Result.success(updatedOrder)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Main Admin, Admin, AND Employee can cancel an individual non-delivered item inside an order.
     * If all items become cancelled, the order automatically becomes CANCELLED.
     */
    suspend fun cancelOrderItem(
        orderId: String,
        itemIndex: Int,
        callerIsAdmin: Boolean = false
    ): Result<Order> = try {
        val (uid, userName) = requireSignedInUser()
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        val existing = PrimaryDataStore.orders.value.firstOrNull { it.id == orderId }
            ?: throw IllegalStateException("Order not found.")
        if (!callerIsAdmin && existing.createdByUid.isNotBlank() && existing.createdByUid != uid) {
            throw IllegalStateException("You can only cancel items in your own orders.")
        }
        if (existing.isFinalDeliveryDone() || existing.isDeliveredOrderRecord()) {
            throw IllegalStateException("Delivered order me item cancel nahi ho sakta.")
        }
        require(itemIndex in existing.items.indices) { "Item index out of range." }
        val targetItem = existing.items[itemIndex]
        if (existing.isItemDelivered(targetItem) || targetItem.deliveredQty > 0.0001) {
            throw IllegalStateException("Delivered item cancel nahi ho sakta.")
        }
        val updatedItems = existing.items.mapIndexed { idx, item ->
            if (idx == itemIndex) {
                item.copy(
                    cancelled = true,
                    dispatched = false,
                    notStock = false
                )
            } else {
                item
            }
        }
        val activeItems = updatedItems.filterNot { it.cancelled }
        val nextStatus = resolveNextOrderStatus(updatedItems, existing.resolvedStatus())
        val activePricing = if (activeItems.isNotEmpty()) {
            computeItemWisePricing(
                items = activeItems,
                discountAmount = existing.discountAmount,
                fallbackTaxPercent = if (existing.hasItemWiseGst()) 0.0 else existing.taxPercent,
                useFallbackTaxWhenAllZero = !existing.hasItemWiseGst() && existing.taxAmount > 0.0,
                freightExtra = existing.freightExtraAmount(),
                deliveredOverride = { it.delivered }
            )
        } else {
            null
        }
        val cancelNote = "Item cancelled (${targetItem.productName.take(40)}) by ${userName.ifBlank { "Staff" }}"
        val updatedNotes = buildString {
            if (existing.notes.isNotBlank()) {
                append(existing.notes.trim())
                append(" • ")
            }
            append(cancelNote)
        }.take(500)
        val updatedOrder = existing.copy(
            status = nextStatus.name,
            items = stampFirmOnItems(updatedItems, existing.resolvedFirmId()),
            subtotal = activePricing?.subtotal ?: 0.0,
            taxPercent = activePricing?.effectiveTaxPercent ?: existing.taxPercent,
            taxAmount = activePricing?.taxAmount ?: 0.0,
            grandTotal = activePricing?.grandTotal ?: 0.0,
            notes = updatedNotes,
            updatedAt = nextMonotonicTimestamp(existing.updatedAt)
        )
        PrimaryDataStore.upsertOrders(listOf(updatedOrder), isUpdate = true)
        PrimaryDataStore.persistNow()
        Result.success(updatedOrder)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Main Admin, Admin, AND Employee (on own orders) can convert a CANCELLED order back into an active order.
     */
    suspend fun restoreCancelledOrder(
        orderId: String,
        callerIsAdmin: Boolean = false
    ): Result<Order> = try {
        val (uid, userName) = requireSignedInUser()
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        val existing = PrimaryDataStore.orders.value.firstOrNull { it.id == orderId }
            ?: throw IllegalStateException("Order not found.")
        if (!callerIsAdmin && existing.createdByUid.isNotBlank() && existing.createdByUid != uid) {
            throw IllegalStateException("You can only restore your own orders.")
        }
        if (existing.isDeliveredOrderRecord() || existing.isFinalDeliveryDone()) {
            throw IllegalStateException("Delivered order me change nahi ho sakta.")
        }
        if (!existing.isCancelled() && existing.items.none { it.cancelled }) {
            throw IllegalStateException("This order is not cancelled.")
        }
        val restoredItems = existing.items.map { item ->
            if (item.cancelled) {
                item.copy(
                    cancelled = false,
                    dispatched = false,
                    notStock = false
                )
            } else {
                item
            }
        }
        val nextStatus = resolveNextOrderStatus(restoredItems, OrderStatus.PENDING)
        val pricing = if (restoredItems.isNotEmpty()) {
            computeItemWisePricing(
                items = restoredItems,
                discountAmount = existing.discountAmount,
                fallbackTaxPercent = if (existing.hasItemWiseGst()) 0.0 else existing.taxPercent,
                useFallbackTaxWhenAllZero = !existing.hasItemWiseGst() && existing.taxAmount > 0.0,
                freightExtra = existing.freightExtraAmount(),
                deliveredOverride = { it.delivered }
            )
        } else {
            null
        }
        val restoreNote = "Restored to Order by ${userName.ifBlank { "Staff" }}"
        val updatedNotes = buildString {
            if (existing.notes.isNotBlank()) {
                append(existing.notes.trim())
                append(" • ")
            }
            append(restoreNote)
        }.take(500)
        val updatedOrder = existing.copy(
            status = nextStatus.name,
            items = stampFirmOnItems(restoredItems, existing.resolvedFirmId()),
            subtotal = pricing?.subtotal ?: existing.subtotal,
            taxPercent = pricing?.effectiveTaxPercent ?: existing.taxPercent,
            taxAmount = pricing?.taxAmount ?: existing.taxAmount,
            grandTotal = pricing?.grandTotal ?: existing.grandTotal,
            notes = updatedNotes,
            updatedAt = nextMonotonicTimestamp(existing.updatedAt)
        )
        PrimaryDataStore.upsertOrders(listOf(updatedOrder), isUpdate = true)
        PrimaryDataStore.persistNow()
        Result.success(updatedOrder)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Main Admin, Admin, AND Employee (on own orders) can restore a single cancelled item inside an order.
     * If the entire order was CANCELLED, restoring an item also reactivates the order to PENDING.
     */
    suspend fun restoreCancelledOrderItem(
        orderId: String,
        itemIndex: Int,
        callerIsAdmin: Boolean = false
    ): Result<Order> = try {
        val (uid, userName) = requireSignedInUser()
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        val existing = PrimaryDataStore.orders.value.firstOrNull { it.id == orderId }
            ?: throw IllegalStateException("Order not found.")
        if (!callerIsAdmin && existing.createdByUid.isNotBlank() && existing.createdByUid != uid) {
            throw IllegalStateException("You can only restore items in your own orders.")
        }
        if (existing.isFinalDeliveryDone() || existing.isDeliveredOrderRecord()) {
            throw IllegalStateException("Delivered order me item restore nahi ho sakta.")
        }
        require(itemIndex in existing.items.indices) { "Item index out of range." }
        val targetItem = existing.items[itemIndex]
        if (!targetItem.cancelled) {
            throw IllegalStateException("This item is already active.")
        }
        val updatedItems = existing.items.mapIndexed { idx, item ->
            if (idx == itemIndex) {
                item.copy(
                    cancelled = false,
                    dispatched = false,
                    notStock = false
                )
            } else {
                item
            }
        }
        val activeItems = updatedItems.filterNot { it.cancelled }
        val nextStatus = resolveNextOrderStatus(updatedItems, OrderStatus.PENDING)
        val activePricing = if (activeItems.isNotEmpty()) {
            computeItemWisePricing(
                items = activeItems,
                discountAmount = existing.discountAmount,
                fallbackTaxPercent = if (existing.hasItemWiseGst()) 0.0 else existing.taxPercent,
                useFallbackTaxWhenAllZero = !existing.hasItemWiseGst() && existing.taxAmount > 0.0,
                freightExtra = existing.freightExtraAmount(),
                deliveredOverride = { it.delivered }
            )
        } else {
            null
        }
        val restoreNote = "Item restored (${targetItem.productName.take(40)}) by ${userName.ifBlank { "Staff" }}"
        val updatedNotes = buildString {
            if (existing.notes.isNotBlank()) {
                append(existing.notes.trim())
                append(" • ")
            }
            append(restoreNote)
        }.take(500)
        val updatedOrder = existing.copy(
            status = nextStatus.name,
            items = stampFirmOnItems(updatedItems, existing.resolvedFirmId()),
            subtotal = activePricing?.subtotal ?: existing.subtotal,
            taxPercent = activePricing?.effectiveTaxPercent ?: existing.taxPercent,
            taxAmount = activePricing?.taxAmount ?: existing.taxAmount,
            grandTotal = activePricing?.grandTotal ?: existing.grandTotal,
            notes = updatedNotes,
            updatedAt = nextMonotonicTimestamp(existing.updatedAt)
        )
        PrimaryDataStore.upsertOrders(listOf(updatedOrder), isUpdate = true)
        PrimaryDataStore.persistNow()
        Result.success(updatedOrder)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteOrder(
        orderId: String,
        callerIsMainAdmin: Boolean = false,
        callerIsAdmin: Boolean = false
    ): Result<Unit> = try {
        val (uid, _) = requireSignedInUser()
        require(orderId.isNotBlank()) { "Order ID cannot be blank." }
        val existing = PrimaryDataStore.orders.value.firstOrNull { it.id == orderId }
        val isPersonalPiDelete = existing != null &&
            existing.isPurchaseOrder() &&
            existing.createdByUid.isNotBlank() &&
            existing.createdByUid == uid
        if (!callerIsMainAdmin && !isPersonalPiDelete) {
            throw IllegalStateException("Only Main Admin can delete. Admin & Employee can only delete their own PI.")
        }
        PrimaryDataStore.deleteOrder(orderId, archiveToDeletedVault = false)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
