package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date
import java.util.Locale

enum class OrderLocationGroup(val label: String) {
    LOCAL_INDORE("Warehouse Local Order"),
    OUT_OF_INDORE("Warehouse Outstation Order"),
    SHOP_ORDER("Counter Local Order"),
    COUNTER_OUTSIDE("Counter Outside Order");

    companion object {
        private fun legacyPrefixes(group: OrderLocationGroup): List<String> = when (group) {
            LOCAL_INDORE -> listOf(group.label, "Local Indore")
            OUT_OF_INDORE -> listOf(group.label, "Out of Indore")
            SHOP_ORDER -> listOf(group.label, "Shop Order")
            COUNTER_OUTSIDE -> listOf(group.label)
        }

        fun fromRaw(raw: String?): OrderLocationGroup? {
            if (raw.isNullOrBlank()) return null
            val trimmed = raw.trim()
            return entries.firstOrNull { grp ->
                grp.name.equals(trimmed, ignoreCase = true) ||
                    legacyPrefixes(grp).any { it.equals(trimmed, ignoreCase = true) }
            }
        }

        fun fromLocationText(raw: String): OrderLocationGroup? {
            val lower = raw.trim().lowercase(Locale.ROOT)
            if (lower.isEmpty()) return null
            return when {
                lower.contains("counter outside") ||
                    (lower.contains("counter") && (lower.contains("outside") || lower.contains("outstation"))) -> COUNTER_OUTSIDE

                lower.contains("counter local") ||
                    lower.startsWith("shop order") ||
                    lower.contains("shop order") ||
                    lower == "shop" ||
                    lower.contains("counter") -> SHOP_ORDER

                lower.contains("warehouse outstation") ||
                    lower.startsWith("out of indore") ||
                    lower.contains("out of indore") ||
                    lower.contains("outstation") ||
                    lower.contains("pithampur") ||
                    lower.contains("ujjain") ||
                    lower.contains("bhopal") ||
                    (lower.contains("dewas") && !lower.contains("dewas naka")) -> OUT_OF_INDORE

                lower.contains("warehouse local") ||
                    lower.startsWith("local indore") ||
                    lower.contains("local indore") ||
                    lower.contains("warehouse") ||
                    lower.contains("indore") -> LOCAL_INDORE

                else -> null
            }
        }

        fun formatLocation(group: OrderLocationGroup, areaDetail: String): String {
            val detail = areaDetail.trim()
            if (detail.isEmpty()) return group.label
            if (detail.startsWith(group.label, ignoreCase = true)) return detail.take(160)
            return "${group.label} - $detail".take(160)
        }

        fun extractAreaDetail(raw: String, group: OrderLocationGroup?): String {
            val trimmed = raw.trim()
            if (group == null) return trimmed
            for (prefix in legacyPrefixes(group)) {
                val prefixDash = "$prefix - "
                val prefixEmDash = "$prefix — "
                when {
                    trimmed.equals(prefix, ignoreCase = true) -> return ""
                    trimmed.startsWith(prefixDash, ignoreCase = true) -> return trimmed.substring(prefixDash.length).trim()
                    trimmed.startsWith(prefixEmDash, ignoreCase = true) -> return trimmed.substring(prefixEmDash.length).trim()
                }
            }
            return trimmed
        }
    }
}

enum class OrderDocumentType(val label: String) {
    ORDER("Sale Order"),
    ESTIMATE("Sale Estimate"),
    PURCHASE_ORDER("PI"),
    DELIVERY_NOTE("Delivery Note");

    companion object {
        fun fromRaw(raw: String): OrderDocumentType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ORDER
    }
}

enum class OrderStatus(val label: String) {
    PENDING("Pending"),
    DISPATCHED("Dispatched"),
    DELIVERED("Delivered"),
    NOT_STOCK("Not Stock"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String): OrderStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class DeliveryProofType(val code: String, val labelEn: String, val labelHi: String) {
    CASH_AND_LOCATION("CASH", "Cash + Location", "कैश लिया + लोकेशन"),
    BILL_SIGN_AND_LOCATION("BILL_SIGN", "Bill Sign + Location", "बिल साइन + लोकेशन"),
    RETURN_AND_LOCATION("RETURN", "Return + Location", "माल वापस आया + लोकेशन");

    companion object {
        fun fromCode(raw: String?): DeliveryProofType? {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.code.equals(clean, ignoreCase = true) || it.name.equals(clean, ignoreCase = true)
            }
        }
    }
}

enum class OutsideTransportMode(val code: String, val labelEn: String, val labelHi: String) {
    BILTY("BILTY", "Bilty / Transport", "बिल्टी की जानकारी"),
    BUS("BUS", "Bus Details", "बस की जानकारी");

    companion object {
        fun fromCode(raw: String?): OutsideTransportMode? {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.code.equals(clean, ignoreCase = true) || it.name.equals(clean, ignoreCase = true)
            }
        }
    }
}

data class DeliveryProofRecord(
    val proofType: DeliveryProofType,
    val location: String,
    val completedAtMillis: Long = 0L,
    val completedByEmail: String = "",
    val note: String = "",
    val hasReturn: Boolean = false,
    val extraReturnItems: String = "",
    val outsideTransportMode: String = "",
    val biltyNumber: String = "",
    val biltyLocation: String = "",
    val busNumber: String = "",
    val busDriverPhone: String = "",
    val busLocation: String = "",
    val editedByName: String = ""
) {
    fun hasExtraReturnItems(): Boolean = extraReturnItems.isNotBlank()

    fun resolvedOutsideMode(): OutsideTransportMode? {
        OutsideTransportMode.fromCode(outsideTransportMode)?.let { return it }
        return when {
            busNumber.isNotBlank() || busDriverPhone.isNotBlank() || busLocation.isNotBlank() -> OutsideTransportMode.BUS
            biltyNumber.isNotBlank() || biltyLocation.isNotBlank() -> OutsideTransportMode.BILTY
            else -> null
        }
    }

    fun hasOutsideTransportDetails(): Boolean =
        biltyNumber.isNotBlank() ||
            biltyLocation.isNotBlank() ||
            busNumber.isNotBlank() ||
            busDriverPhone.isNotBlank() ||
            busLocation.isNotBlank()

    fun encodeToDeliveryNotes(): String {
        fun sanitize(raw: String, maxLen: Int): String =
            raw.replace("|", " ").replace("\r", " ").replace("\n", "; ").trim().take(maxLen)

        val cleanLoc = sanitize(location, 120)
        val cleanNote = sanitize(note, 100)
        val cleanEmail = sanitize(completedByEmail, 60)
        val cleanExtraRet = sanitize(extraReturnItems, 360)
        val cleanMode = OutsideTransportMode.fromCode(outsideTransportMode)?.code.orEmpty()
        val cleanBilty = sanitize(biltyNumber, 60)
        val cleanBiltyLoc = sanitize(biltyLocation, 120)
        val cleanBusNo = sanitize(busNumber, 60)
        val cleanBusDrv = sanitize(busDriverPhone, 40)
        val cleanBusLoc = sanitize(busLocation, 120)
        val cleanEditedBy = sanitize(editedByName, 60)

        return buildString {
            append("FINAL|MODE=").append(proofType.code)
            append("|LOC=").append(cleanLoc)
            if (completedAtMillis > 0L) append("|AT=").append(completedAtMillis)
            if (cleanEmail.isNotBlank()) append("|BY=").append(cleanEmail)
            if (hasReturn || cleanExtraRet.isNotBlank()) append("|RET=1")
            if (cleanNote.isNotBlank()) append("|NOTE=").append(cleanNote)
            if (cleanExtraRet.isNotBlank()) append("|EXRET=").append(cleanExtraRet)
            if (cleanMode.isNotBlank()) append("|OMODE=").append(cleanMode)
            if (cleanBilty.isNotBlank()) append("|BLTY=").append(cleanBilty)
            if (cleanBiltyLoc.isNotBlank()) append("|BLOC=").append(cleanBiltyLoc)
            if (cleanBusNo.isNotBlank()) append("|BUSNO=").append(cleanBusNo)
            if (cleanBusDrv.isNotBlank()) append("|BUSDR=").append(cleanBusDrv)
            if (cleanBusLoc.isNotBlank()) append("|BUSLC=").append(cleanBusLoc)
            if (cleanEditedBy.isNotBlank()) append("|EDBY=").append(cleanEditedBy)
        }.take(1500)
    }

    companion object {
        fun decode(raw: String?): DeliveryProofRecord? {
            val text = raw?.trim().orEmpty()
            if (!text.startsWith("FINAL|")) return null
            val parts = text.split("|").drop(1)
            val map = linkedMapOf<String, String>()
            for (part in parts) {
                val eq = part.indexOf('=')
                if (eq > 0) {
                    map[part.substring(0, eq).trim().uppercase(Locale.ROOT)] = part.substring(eq + 1).trim()
                }
            }
            val mode = DeliveryProofType.fromCode(map["MODE"]) ?: return null
            val loc = map["LOC"].orEmpty()
            val at = map["AT"]?.toLongOrNull() ?: 0L
            val by = map["BY"].orEmpty()
            val note = map["NOTE"].orEmpty()
            val extraRet = map["EXRET"].orEmpty()
            val ret = map["RET"] == "1" || mode == DeliveryProofType.RETURN_AND_LOCATION || extraRet.isNotBlank()
            return DeliveryProofRecord(
                proofType = mode,
                location = loc,
                completedAtMillis = at,
                completedByEmail = by,
                note = note,
                hasReturn = ret,
                extraReturnItems = extraRet,
                outsideTransportMode = map["OMODE"].orEmpty(),
                biltyNumber = map["BLTY"].orEmpty(),
                biltyLocation = map["BLOC"].orEmpty(),
                busNumber = map["BUSNO"].orEmpty(),
                busDriverPhone = map["BUSDR"].orEmpty(),
                busLocation = map["BUSLC"].orEmpty(),
                editedByName = map["EDBY"].orEmpty()
            )
        }
    }
}

data class DeliveryItemOutcome(
    val itemIndex: Int,
    val returned: Boolean,
    val returnedQty: Double = 0.0,
    val returnReason: String = ""
)

@Keep
@IgnoreExtraProperties
data class OrderLineItem(
    val productId: String = "",
    val productName: String = "",
    val sku: String = "",
    val description: String = "",
    val unit: String = "Pcs",
    val quantity: Double = 1.0,
    val unitPrice: Double = 0.0,
    val discountPercent: Double = 0.0,
    val discountAmount: Double = 0.0,
    val gstPercent: Double = 0.0,
    val gstAmount: Double = 0.0,
    val lineTotal: Double = 0.0,
    val delivered: Boolean = false,
    val deliveredQty: Double = 0.0,
    val dispatched: Boolean = false,
    val notStock: Boolean = false,
    val dispatchedAtMillis: Long = 0L,
    val returned: Boolean = false,
    val returnedQty: Double = 0.0,
    val returnReason: String = "",
    val trashed: Boolean = false,
    val trashedQty: Double = 0.0,
    val trashedAtMillis: Long = 0L,
    val cancelled: Boolean = false,
    val firmId: String = ""
) {
    fun grossLineTotal(): Double = maxOf(0.0, quantity * unitPrice)

    fun resolvedDiscountPercent(): Double = discountPercent.coerceIn(0.0, 100.0)

    fun resolvedDiscountAmount(): Double {
        val gross = grossLineTotal()
        return when {
            discountAmount > 0.0 -> discountAmount.coerceIn(0.0, gross)
            resolvedDiscountPercent() > 0.0 -> (gross * resolvedDiscountPercent()) / 100.0
            else -> 0.0
        }
    }

    fun hasDiscount(): Boolean = resolvedDiscountAmount() > 0.004 || resolvedDiscountPercent() > 0.0

    fun resolvedGstPercent(): Double = gstPercent.coerceIn(0.0, 100.0)

    fun resolvedGstAmount(): Double = if (gstAmount > 0.0) {
        gstAmount
    } else if (resolvedGstPercent() > 0.0) {
        (lineTotal * resolvedGstPercent()) / 100.0
    } else {
        0.0
    }

    fun totalWithGst(): Double = lineTotal + resolvedGstAmount()

    fun resolvedTrashedQty(): Double {
        val total = maxOf(0.0, quantity)
        return when {
            trashedQty > 0.0001 -> trashedQty.coerceIn(0.0, total)
            trashed -> total
            else -> 0.0
        }
    }

    fun hasTrashedQty(): Boolean = trashed || trashedQty > 0.0001

    fun isFullyTrashed(): Boolean {
        val total = maxOf(0.0, quantity)
        return total > 0.0001 && resolvedTrashedQty() >= total - 0.0001
    }

    fun resolvedDeliveredQty(orderDelivered: Boolean = false): Double {
        val total = maxOf(0.0, quantity)
        val trashedAmt = resolvedTrashedQty()
        val maxDeliverable = maxOf(0.0, total - trashedAmt)
        return if (delivered || (orderDelivered && !hasTrashedQty())) {
            maxDeliverable
        } else {
            deliveredQty.coerceIn(0.0, maxDeliverable)
        }
    }

    fun pendingQty(orderDelivered: Boolean = false): Double =
        maxOf(0.0, maxOf(0.0, quantity) - resolvedDeliveredQty(orderDelivered) - resolvedTrashedQty())

    fun isPartiallyDelivered(orderDelivered: Boolean = false): Boolean {
        val sent = resolvedDeliveredQty(orderDelivered)
        val rem = pendingQty(orderDelivered)
        return sent > 0.0001 && rem > 0.0001
    }

    fun toFirestoreMap(overrideFirmId: String = ""): Map<String, Any> = buildMap {
        put("productId", productId)
        put("productName", productName)
        put("sku", sku)
        put("description", description.trim().take(300))
        put("unit", unit)
        put("quantity", quantity)
        put("unitPrice", unitPrice)
        put("discountPercent", resolvedDiscountPercent())
        put("discountAmount", resolvedDiscountAmount())
        put("gstPercent", resolvedGstPercent())
        put("gstAmount", gstAmount)
        put("lineTotal", lineTotal)
        put("delivered", delivered)
        put("deliveredQty", deliveredQty.coerceIn(0.0, maxOf(0.0, quantity)))
        put("dispatched", dispatched)
        put("notStock", notStock)
        put("dispatchedAtMillis", dispatchedAtMillis)
        put("returned", returned)
        put("returnedQty", returnedQty.coerceIn(0.0, maxOf(0.0, quantity)))
        put("returnReason", returnReason.trim().take(300))
        put("trashed", trashed)
        put("trashedQty", trashedQty.coerceIn(0.0, maxOf(0.0, quantity)))
        put("trashedAtMillis", trashedAtMillis)
        put("cancelled", cancelled)
        val effectiveFirm = overrideFirmId.trim().ifBlank { firmId.trim() }
        if (effectiveFirm.isNotBlank()) {
            put("firmId", effectiveFirm.take(64))
        }
    }
}

data class OrderSplitPlan(
    val availableDispatchItems: List<OrderLineItem>,
    val duplicatePendingItems: List<OrderLineItem>
)

data class OrderItemSplitSelection(
    val itemIndex: Int,
    val dispatchQty: Double,
    val markRemainingNotStock: Boolean = false
)

data class PendingOrderItem(
    val order: Order,
    val itemIndex: Int,
    val item: OrderLineItem
)

data class OrderDispatchDateEntry(
    val dateMillis: Long,
    val dateLabel: String,
    val qtySummary: String,
    val itemCount: Int,
    val orderNumbers: List<String>,
    val itemsPreview: List<String>,
    val dispatchedAmount: Double
)

data class OrderStatusItemEntry(
    val productName: String,
    val quantity: Double,
    val unit: String,
    val unitPrice: Double,
    val lineTotal: Double,
    val status: OrderStatus
)

data class OrderStatusProductSummary(
    val productName: String,
    val unit: String,
    val fullOrderQty: Double,
    val sentQty: Double,
    val remainingQty: Double,
    val notStockQty: Double,
    val trashedQty: Double = 0.0,
    val cancelledQty: Double = 0.0
)

data class OrderStatusSplitEntry(
    val entryIndex: Int,
    val orderId: String,
    val orderNumber: String,
    val splitTag: String,
    val status: OrderStatus,
    val timestampMillis: Long,
    val dateTimeLabel: String,
    val qtySummary: String,
    val items: List<OrderStatusItemEntry>,
    val amount: Double,
    val isDispatchedOrDelivered: Boolean,
    val isTrashed: Boolean = false,
    val isCancelled: Boolean = false
)

data class OrderSplitFamilySummary(
    val rootOrderNumber: String,
    val mainOrder: Order?,
    val splitOrders: List<Order>,
    val splitCount: Int,
    val dispatchHistory: List<OrderDispatchDateEntry>,
    val totalDispatchedQtyLabel: String,
    val totalDispatchedItemCount: Int,
    val totalDispatchedAmount: Double,
    val remainingQtyLabel: String,
    val remainingItemCount: Int,
    val remainingNotStockCount: Int,
    val remainingItemsPreview: List<String>,
    val remainingAmount: Double,
    val totalOrderedQtyLabel: String,
    val statusEntries: List<OrderStatusSplitEntry> = emptyList(),
    val productSummaries: List<OrderStatusProductSummary> = emptyList(),
    val trashedQtyLabel: String = "",
    val trashedItemCount: Int = 0,
    val trashedAmount: Double = 0.0,
    val cancelledQtyLabel: String = "",
    val cancelledItemCount: Int = 0,
    val cancelledItemsPreview: List<String> = emptyList(),
    val cancelledAmount: Double = 0.0
) {
    val hasRemaining: Boolean get() = remainingItemCount > 0 && remainingQtyLabel.isNotBlank()
    val hasDispatches: Boolean get() = dispatchHistory.isNotEmpty()
    val hasSplits: Boolean get() = splitCount > 0
    val hasTrashed: Boolean get() = trashedItemCount > 0 && trashedQtyLabel.isNotBlank()
    val hasCancelled: Boolean get() = cancelledItemCount > 0 && cancelledQtyLabel.isNotBlank()
}

private val SPLIT_ORDER_SUFFIX_REGEX = Regex("^(.*)-P(\\d+)$", RegexOption.IGNORE_CASE)

fun formatQtyByUnitSummary(unitTotals: Map<String, Double>): String {
    return unitTotals.entries
        .filter { it.value > 0.0001 }
        .joinToString(", ") { (unit, qty) ->
            val cleanUnit = unit.trim().ifBlank { "Pcs" }
            "${BdEntFormatter.formatQty(qty)} $cleanUnit"
        }
}

/**
 * Groups all orders sharing the same root order number (e.g. `BD-2026-0015`, `BD-2026-0015-P1`, `BD-2026-0015-P2`)
 * and builds a date/time-wise split & dispatch ledger, item-wise full summary, remaining qty, and exact split count.
 */
fun buildOrderSplitFamilyMap(orders: List<Order>): Map<String, OrderSplitFamilySummary> {
    if (orders.isEmpty()) return emptyMap()
    val grouped = orders.groupBy { it.splitFamilyKey() }
    val result = HashMap<String, OrderSplitFamilySummary>(grouped.size)

    grouped.forEach { (familyKey, rawMembers) ->
        val nonEstimates = rawMembers.filter { !it.isEstimate() }
        if (nonEstimates.isEmpty()) return@forEach

        val mainOrder = nonEstimates.firstOrNull { !it.isSplitChildOrder() }
        val splitOrders = nonEstimates
            .filter { it.isSplitChildOrder() }
            .sortedWith(
                compareBy<Order>(
                    { it.splitPartNumber() ?: Int.MAX_VALUE },
                    { it.placedDateTimeMillis() }
                )
            )
        val orderedFamily = buildList {
            if (mainOrder != null) add(mainOrder)
            addAll(splitOrders)
        }
        val rootNumber = mainOrder?.orderNumber?.trim()?.ifBlank { nonEstimates.first().rootOrderNumber() }
            ?: nonEstimates.first().rootOrderNumber()

        // Accumulate date-wise dispatches across main + all split orders
        data class MutableDateBucket(
            var earliestMillis: Long,
            val dateLabel: String,
            val qtyByUnit: LinkedHashMap<String, Double> = linkedMapOf(),
            var itemCount: Int = 0,
            val orderNumbers: LinkedHashSet<String> = linkedSetOf(),
            val itemsPreview: MutableList<String> = mutableListOf(),
            var amount: Double = 0.0
        )

        data class MutableProductSummary(
            val productName: String,
            val unit: String,
            var fullQty: Double = 0.0,
            var sentQty: Double = 0.0,
            var remQty: Double = 0.0,
            var notStockQty: Double = 0.0,
            var trashedQty: Double = 0.0,
            var cancelledQty: Double = 0.0
        )

        data class RawStatusEntry(
            val orderId: String,
            val orderNumber: String,
            val splitTag: String,
            val splitPartSort: Int,
            val status: OrderStatus,
            val timestampMillis: Long,
            val qtySummary: String,
            val items: List<OrderStatusItemEntry>,
            val amount: Double,
            val isDispatchedOrDelivered: Boolean,
            val isTrashed: Boolean = false,
            val isCancelled: Boolean = false
        )

        val dateBuckets = linkedMapOf<String, MutableDateBucket>()
        val productMap = linkedMapOf<String, MutableProductSummary>()
        val rawStatusEntries = mutableListOf<RawStatusEntry>()
        val totalDispatchedByUnit = linkedMapOf<String, Double>()
        val totalRemainingByUnit = linkedMapOf<String, Double>()
        val totalTrashedByUnit = linkedMapOf<String, Double>()
        val totalCancelledByUnit = linkedMapOf<String, Double>()
        val totalOrderedByUnit = linkedMapOf<String, Double>()
        val remainingPreview = mutableListOf<String>()
        val cancelledPreview = mutableListOf<String>()
        var totalDispatchedItemCount = 0
        var totalDispatchedAmount = 0.0
        var remainingItemCount = 0
        var remainingNotStockCount = 0
        var remainingAmount = 0.0
        var trashedItemCount = 0
        var trashedAmount = 0.0
        var cancelledItemCount = 0
        var cancelledAmount = 0.0

        for (ord in orderedFamily) {
            val fallbackDispatchMs = ord.updatedAt?.toDate()?.time
                ?.takeIf { it > 0L }
                ?: ord.placedDateTimeMillis().takeIf { it > 0L }
                ?: System.currentTimeMillis()
            val partNum = ord.splitPartNumber()
            val ordLabel = partNum?.let { "Split #$it" } ?: "Main Order"
            val ordShortLabel = partNum?.let { "Split #$it" } ?: "Main"

            val sentItemsForOrd = mutableListOf<OrderStatusItemEntry>()
            val sentUnitsForOrd = linkedMapOf<String, Double>()
            var sentAmountForOrd = 0.0
            var sentLatestMsForOrd = 0L

            val trashedItemsForOrd = mutableListOf<OrderStatusItemEntry>()
            val trashedUnitsForOrd = linkedMapOf<String, Double>()
            var trashedAmountForOrd = 0.0
            var trashedLatestMsForOrd = 0L

            val cancelledItemsForOrd = mutableListOf<OrderStatusItemEntry>()
            val cancelledUnitsForOrd = linkedMapOf<String, Double>()
            var cancelledAmountForOrd = 0.0

            val remItemsForOrd = mutableListOf<OrderStatusItemEntry>()
            val remUnitsForOrd = linkedMapOf<String, Double>()
            var remAmountForOrd = 0.0

            for (item in ord.items) {
                val safeQty = maxOf(0.0, item.quantity)
                if (safeQty <= 0.0001) continue
                val unit = item.unit.trim().ifBlank { "Pcs" }
                totalOrderedByUnit[unit] = (totalOrderedByUnit[unit] ?: 0.0) + safeQty

                val prodKey = "${item.productName.trim().lowercase(Locale.ROOT)}|${unit.lowercase(Locale.ROOT)}"
                val prodBucket = productMap.getOrPut(prodKey) {
                    MutableProductSummary(productName = item.productName.trim(), unit = unit)
                }
                prodBucket.fullQty += safeQty

                if (ord.isItemCancelled(item)) {
                    val cancelVal = item.totalWithGst()
                    prodBucket.cancelledQty += safeQty
                    totalCancelledByUnit[unit] = (totalCancelledByUnit[unit] ?: 0.0) + safeQty
                    cancelledItemCount += 1
                    cancelledAmount += cancelVal
                    cancelledPreview.add("${item.productName} ×${BdEntFormatter.formatQty(safeQty)} $unit")

                    cancelledUnitsForOrd[unit] = (cancelledUnitsForOrd[unit] ?: 0.0) + safeQty
                    cancelledAmountForOrd += cancelVal
                    cancelledItemsForOrd.add(
                        OrderStatusItemEntry(
                            productName = item.productName,
                            quantity = safeQty,
                            unit = unit,
                            unitPrice = item.unitPrice,
                            lineTotal = cancelVal,
                            status = OrderStatus.CANCELLED
                        )
                    )
                    continue
                }

                val trashedQty = item.resolvedTrashedQty()
                val activeQty = maxOf(0.0, safeQty - trashedQty)
                val isDelivered = ord.isItemDelivered(item)
                val isDispatched = ord.isItemDispatched(item)
                val isPartial = ord.isItemPartiallyDelivered(item)
                val isNotStock = ord.isItemNotStock(item)

                val sentQty = when {
                    activeQty <= 0.0001 -> 0.0
                    isDelivered || isDispatched -> activeQty
                    isPartial -> ord.itemDeliveredQty(item)
                    else -> 0.0
                }
                val remQty = maxOf(0.0, activeQty - sentQty)

                prodBucket.sentQty += sentQty
                prodBucket.remQty += remQty
                prodBucket.trashedQty += trashedQty
                if (isNotStock && remQty > 0.0001) {
                    prodBucket.notStockQty += remQty
                }

                val itemFullValue = item.totalWithGst()
                if (sentQty > 0.0001) {
                    val sentRatio = (sentQty / safeQty).coerceIn(0.0, 1.0)
                    val sentVal = itemFullValue * sentRatio
                    val dispatchMs = item.dispatchedAtMillis.takeIf { it > 0L } ?: fallbackDispatchMs
                    if (dispatchMs > sentLatestMsForOrd) {
                        sentLatestMsForOrd = dispatchMs
                    }
                    val dayKey = BdEntFormatter.formatCsvDate(dispatchMs).ifBlank { "unknown" }
                    val dayLabel = BdEntFormatter.formatDate(dispatchMs)
                    val bucket = dateBuckets.getOrPut(dayKey) {
                        MutableDateBucket(earliestMillis = dispatchMs, dateLabel = dayLabel)
                    }
                    if (dispatchMs < bucket.earliestMillis) {
                        bucket.earliestMillis = dispatchMs
                    }
                    bucket.qtyByUnit[unit] = (bucket.qtyByUnit[unit] ?: 0.0) + sentQty
                    bucket.itemCount += 1
                    bucket.orderNumbers.add(ordShortLabel)
                    bucket.itemsPreview.add("${item.productName} ×${BdEntFormatter.formatQty(sentQty)} $unit")
                    bucket.amount += sentVal

                    totalDispatchedByUnit[unit] = (totalDispatchedByUnit[unit] ?: 0.0) + sentQty
                    totalDispatchedItemCount += 1
                    totalDispatchedAmount += sentVal

                    sentUnitsForOrd[unit] = (sentUnitsForOrd[unit] ?: 0.0) + sentQty
                    sentAmountForOrd += sentVal
                    val isDeliveredPortion = isDelivered || (isPartial && ord.itemDeliveredQty(item) > 0.0001 && !isDispatched)
                    sentItemsForOrd.add(
                        OrderStatusItemEntry(
                            productName = item.productName,
                            quantity = sentQty,
                            unit = unit,
                            unitPrice = item.unitPrice,
                            lineTotal = sentVal,
                            status = if (isDeliveredPortion) OrderStatus.DELIVERED else OrderStatus.DISPATCHED
                        )
                    )
                }

                if (trashedQty > 0.0001) {
                    val trashRatio = (trashedQty / safeQty).coerceIn(0.0, 1.0)
                    val trashVal = itemFullValue * trashRatio
                    val trashMs = item.trashedAtMillis.takeIf { it > 0L } ?: fallbackDispatchMs
                    if (trashMs > trashedLatestMsForOrd) {
                        trashedLatestMsForOrd = trashMs
                    }
                    totalTrashedByUnit[unit] = (totalTrashedByUnit[unit] ?: 0.0) + trashedQty
                    trashedItemCount += 1
                    trashedAmount += trashVal

                    trashedUnitsForOrd[unit] = (trashedUnitsForOrd[unit] ?: 0.0) + trashedQty
                    trashedAmountForOrd += trashVal
                    trashedItemsForOrd.add(
                        OrderStatusItemEntry(
                            productName = item.productName,
                            quantity = trashedQty,
                            unit = unit,
                            unitPrice = item.unitPrice,
                            lineTotal = trashVal,
                            status = OrderStatus.DELIVERED
                        )
                    )
                }

                if (remQty > 0.0001) {
                    val remRatio = (remQty / safeQty).coerceIn(0.0, 1.0)
                    val remVal = itemFullValue * remRatio
                    totalRemainingByUnit[unit] = (totalRemainingByUnit[unit] ?: 0.0) + remQty
                    remainingItemCount += 1
                    if (isNotStock) remainingNotStockCount += 1
                    remainingAmount += remVal
                    val nsTag = if (isNotStock) " [NS]" else ""
                    remainingPreview.add("${item.productName}$nsTag ×${BdEntFormatter.formatQty(remQty)} $unit")

                    remUnitsForOrd[unit] = (remUnitsForOrd[unit] ?: 0.0) + remQty
                    remAmountForOrd += remVal
                    remItemsForOrd.add(
                        OrderStatusItemEntry(
                            productName = item.productName,
                            quantity = remQty,
                            unit = unit,
                            unitPrice = item.unitPrice,
                            lineTotal = remVal,
                            status = if (isNotStock) OrderStatus.NOT_STOCK else OrderStatus.PENDING
                        )
                    )
                }
            }

            if (sentItemsForOrd.isNotEmpty()) {
                val deliveredEntries = sentItemsForOrd.filter { it.status == OrderStatus.DELIVERED }
                val dispatchedEntries = sentItemsForOrd.filter { it.status != OrderStatus.DELIVERED }
                val ts = sentLatestMsForOrd.takeIf { it > 0L } ?: fallbackDispatchMs
                if (deliveredEntries.isNotEmpty()) {
                    val delUnits = linkedMapOf<String, Double>()
                    deliveredEntries.forEach { e ->
                        delUnits[e.unit] = (delUnits[e.unit] ?: 0.0) + e.quantity
                    }
                    rawStatusEntries.add(
                        RawStatusEntry(
                            orderId = ord.id,
                            orderNumber = ord.orderNumber,
                            splitTag = ordLabel,
                            splitPartSort = partNum ?: 0,
                            status = OrderStatus.DELIVERED,
                            timestampMillis = ts,
                            qtySummary = formatQtyByUnitSummary(delUnits),
                            items = deliveredEntries,
                            amount = deliveredEntries.sumOf { it.lineTotal },
                            isDispatchedOrDelivered = true
                        )
                    )
                }
                if (dispatchedEntries.isNotEmpty()) {
                    val dispUnits = linkedMapOf<String, Double>()
                    dispatchedEntries.forEach { e ->
                        dispUnits[e.unit] = (dispUnits[e.unit] ?: 0.0) + e.quantity
                    }
                    rawStatusEntries.add(
                        RawStatusEntry(
                            orderId = ord.id,
                            orderNumber = ord.orderNumber,
                            splitTag = ordLabel,
                            splitPartSort = partNum ?: 0,
                            status = OrderStatus.DISPATCHED,
                            timestampMillis = ts,
                            qtySummary = formatQtyByUnitSummary(dispUnits),
                            items = dispatchedEntries,
                            amount = dispatchedEntries.sumOf { it.lineTotal },
                            isDispatchedOrDelivered = true
                        )
                    )
                }
            }

            if (trashedItemsForOrd.isNotEmpty()) {
                val ts = trashedLatestMsForOrd.takeIf { it > 0L } ?: fallbackDispatchMs
                rawStatusEntries.add(
                    RawStatusEntry(
                        orderId = ord.id,
                        orderNumber = ord.orderNumber,
                        splitTag = "Remaining Item Trash",
                        splitPartSort = (partNum ?: 0) + 1000,
                        status = OrderStatus.DELIVERED,
                        timestampMillis = ts,
                        qtySummary = formatQtyByUnitSummary(trashedUnitsForOrd),
                        items = trashedItemsForOrd.toList(),
                        amount = trashedAmountForOrd,
                        isDispatchedOrDelivered = false,
                        isTrashed = true
                    )
                )
            }

            if (remItemsForOrd.isNotEmpty()) {
                val entryStatus = if (remItemsForOrd.all { it.status == OrderStatus.NOT_STOCK }) {
                    OrderStatus.NOT_STOCK
                } else {
                    OrderStatus.PENDING
                }
                val ts = ord.placedDateTimeMillis().takeIf { it > 0L } ?: fallbackDispatchMs
                rawStatusEntries.add(
                    RawStatusEntry(
                        orderId = ord.id,
                        orderNumber = ord.orderNumber,
                        splitTag = ordLabel,
                        splitPartSort = partNum ?: 0,
                        status = entryStatus,
                        timestampMillis = ts,
                        qtySummary = formatQtyByUnitSummary(remUnitsForOrd),
                        items = remItemsForOrd.toList(),
                        amount = remAmountForOrd,
                        isDispatchedOrDelivered = false
                    )
                )
            }

            if (cancelledItemsForOrd.isNotEmpty()) {
                rawStatusEntries.add(
                    RawStatusEntry(
                        orderId = ord.id,
                        orderNumber = ord.orderNumber,
                        splitTag = if (ord.isCancelled()) "$ordLabel • Cancelled" else "$ordLabel • Item Cancelled",
                        splitPartSort = (partNum ?: 0) + 500,
                        status = OrderStatus.CANCELLED,
                        timestampMillis = fallbackDispatchMs,
                        qtySummary = formatQtyByUnitSummary(cancelledUnitsForOrd),
                        items = cancelledItemsForOrd.toList(),
                        amount = cancelledAmountForOrd,
                        isDispatchedOrDelivered = false,
                        isTrashed = false,
                        isCancelled = true
                    )
                )
            }
        }

        val sortedStatusEntries = rawStatusEntries
            .sortedWith(
                compareBy<RawStatusEntry>(
                    {
                        when {
                            it.isDispatchedOrDelivered -> 0
                            it.isTrashed -> 1
                            it.isCancelled -> 2
                            else -> 3
                        }
                    },
                    { it.timestampMillis },
                    { it.splitPartSort }
                )
            )
            .mapIndexed { idx, raw ->
                OrderStatusSplitEntry(
                    entryIndex = idx + 1,
                    orderId = raw.orderId,
                    orderNumber = raw.orderNumber,
                    splitTag = raw.splitTag,
                    status = raw.status,
                    timestampMillis = raw.timestampMillis,
                    dateTimeLabel = BdEntFormatter.formatFullDateTime(raw.timestampMillis),
                    qtySummary = raw.qtySummary,
                    items = raw.items,
                    amount = raw.amount,
                    isDispatchedOrDelivered = raw.isDispatchedOrDelivered,
                    isTrashed = raw.isTrashed,
                    isCancelled = raw.isCancelled
                )
            }

        val productSummaries = productMap.values.map { p ->
            OrderStatusProductSummary(
                productName = p.productName,
                unit = p.unit,
                fullOrderQty = p.fullQty,
                sentQty = p.sentQty,
                remainingQty = p.remQty,
                notStockQty = p.notStockQty,
                trashedQty = p.trashedQty,
                cancelledQty = p.cancelledQty
            )
        }

        val dispatchHistory = dateBuckets.values
            .sortedBy { it.earliestMillis }
            .map { b ->
                OrderDispatchDateEntry(
                    dateMillis = b.earliestMillis,
                    dateLabel = b.dateLabel,
                    qtySummary = formatQtyByUnitSummary(b.qtyByUnit),
                    itemCount = b.itemCount,
                    orderNumbers = b.orderNumbers.toList(),
                    itemsPreview = b.itemsPreview.toList(),
                    dispatchedAmount = b.amount
                )
            }

        result[familyKey] = OrderSplitFamilySummary(
            rootOrderNumber = rootNumber,
            mainOrder = mainOrder,
            splitOrders = splitOrders,
            splitCount = splitOrders.size,
            dispatchHistory = dispatchHistory,
            totalDispatchedQtyLabel = formatQtyByUnitSummary(totalDispatchedByUnit),
            totalDispatchedItemCount = totalDispatchedItemCount,
            totalDispatchedAmount = totalDispatchedAmount,
            remainingQtyLabel = formatQtyByUnitSummary(totalRemainingByUnit),
            remainingItemCount = remainingItemCount,
            remainingNotStockCount = remainingNotStockCount,
            remainingItemsPreview = remainingPreview,
            remainingAmount = remainingAmount,
            totalOrderedQtyLabel = formatQtyByUnitSummary(totalOrderedByUnit),
            statusEntries = sortedStatusEntries,
            productSummaries = productSummaries,
            trashedQtyLabel = formatQtyByUnitSummary(totalTrashedByUnit),
            trashedItemCount = trashedItemCount,
            trashedAmount = trashedAmount,
            cancelledQtyLabel = formatQtyByUnitSummary(totalCancelledByUnit),
            cancelledItemCount = cancelledItemCount,
            cancelledItemsPreview = cancelledPreview,
            cancelledAmount = cancelledAmount
        )
    }
    return result
}

private const val EST_SPLIT_LOG_PREFIX = "EST_SPLIT|"

data class EstimateItemWarehouseAllocation(
    val warehouseLabel: String,
    val warehouseGroup: OrderLocationGroup?,
    val orderNumber: String,
    val orderId: String,
    val quantity: Double,
    val unit: String,
    val orderStatus: OrderStatus,
    val liveStatusSummary: String,
    val timestampMillis: Long,
    val linkedOrder: Order? = null
)

data class EstimateItemTracking(
    val itemIndex: Int,
    val originalQty: Double,
    val uploadedQty: Double,
    val remainingQty: Double,
    val allocations: List<EstimateItemWarehouseAllocation>
) {
    val isFullyUploaded: Boolean get() = originalQty > 0.0001 && remainingQty <= 0.0001
    val hasAllocations: Boolean get() = allocations.isNotEmpty() || uploadedQty > 0.0001
}

data class EstimateSplitLogEntry(
    val timestampMillis: Long,
    val orderNumber: String,
    val orderId: String = "",
    val warehouseLabel: String,
    val warehouseGroup: OrderLocationGroup? = null,
    val status: OrderStatus = OrderStatus.PENDING,
    val liveOrderStatusSummary: String = "",
    val qtySummary: String,
    val itemsSummary: String,
    val amount: Double = 0.0,
    val splitByName: String = "",
    val linkedOrder: Order? = null
) {
    val dateTimeLabel: String get() = BdEntFormatter.formatFullDateTime(timestampMillis)
}

data class EstimateStatusSummary(
    val estimateId: String,
    val estimateNumber: String,
    val isFullyConverted: Boolean,
    val splitCount: Int,
    val totalEstimateQtyLabel: String,
    val convertedQtyLabel: String,
    val remainingQtyLabel: String,
    val remainingItemCount: Int,
    val convertedAmount: Double,
    val remainingAmount: Double,
    val entries: List<EstimateSplitLogEntry>,
    val itemTrackings: Map<Int, EstimateItemTracking> = emptyMap()
) {
    val hasSplits: Boolean get() = entries.isNotEmpty()
    val hasRemaining: Boolean get() = !isFullyConverted && remainingItemCount > 0 && remainingQtyLabel.isNotBlank()
    fun trackingForItem(index: Int): EstimateItemTracking? = itemTrackings[index]
}

fun encodeEstimateSplitLogs(entries: List<EstimateSplitLogEntry>): String {
    if (entries.isEmpty()) return ""
    fun clean(raw: String, maxLen: Int): String =
        raw.replace("|", " ").replace("\n", " ").replace("\r", " ").trim().take(maxLen)

    val lines = entries.map { e ->
        buildString {
            append(EST_SPLIT_LOG_PREFIX)
            append("AT=").append(e.timestampMillis)
            append("|ORD=").append(clean(e.orderNumber, 40))
            if (e.orderId.isNotBlank()) append("|OID=").append(clean(e.orderId, 60))
            append("|WH=").append(clean(e.warehouseGroup?.name ?: e.warehouseLabel, 40))
            append("|ST=").append(e.status.name)
            append("|QTY=").append(clean(e.qtySummary, 80))
            append("|AMT=").append(String.format(Locale.US, "%.2f", e.amount))
            if (e.splitByName.isNotBlank()) append("|BY=").append(clean(e.splitByName, 40))
            if (e.itemsSummary.isNotBlank()) append("|ITEMS=").append(clean(e.itemsSummary, 160))
        }
    }
    // Keep most recent entries within Firestore deliveryNotes 1600-char limit
    val kept = ArrayDeque<String>()
    var totalLen = 0
    for (line in lines.asReversed()) {
        val addLen = line.length + if (kept.isEmpty()) 0 else 1
        if (totalLen + addLen <= 1560) {
            kept.addFirst(line)
            totalLen += addLen
        } else {
            break
        }
    }
    return kept.joinToString("\n")
}

fun decodeEstimateSplitLogs(raw: String?): List<EstimateSplitLogEntry> {
    val text = raw?.trim().orEmpty()
    if (text.isBlank()) return emptyList()
    return text.lineSequence()
        .map { it.trim() }
        .filter { it.startsWith(EST_SPLIT_LOG_PREFIX) }
        .mapNotNull { line ->
            val map = linkedMapOf<String, String>()
            line.removePrefix(EST_SPLIT_LOG_PREFIX).split("|").forEach { token ->
                val eq = token.indexOf('=')
                if (eq > 0) {
                    map[token.substring(0, eq).trim().uppercase(Locale.ROOT)] = token.substring(eq + 1).trim()
                }
            }
            val ordNo = map["ORD"].orEmpty()
            if (ordNo.isBlank()) return@mapNotNull null
            val whRaw = map["WH"].orEmpty()
            val whGroup = OrderLocationGroup.fromRaw(whRaw) ?: OrderLocationGroup.fromLocationText(whRaw)
            EstimateSplitLogEntry(
                timestampMillis = map["AT"]?.toLongOrNull() ?: 0L,
                orderNumber = ordNo,
                orderId = map["OID"].orEmpty(),
                warehouseLabel = whGroup?.label ?: whRaw.ifBlank { "Warehouse" },
                warehouseGroup = whGroup,
                status = OrderStatus.fromRaw(map["ST"].orEmpty()),
                qtySummary = map["QTY"].orEmpty(),
                itemsSummary = map["ITEMS"].orEmpty(),
                amount = map["AMT"]?.toDoubleOrNull() ?: 0.0,
                splitByName = map["BY"].orEmpty()
            )
        }
        .toList()
}

private val FREIGHT_TAG_REGEX = Regex("\\[FREIGHT:([0-9]+(?:\\.[0-9]+)?)\\]", RegexOption.IGNORE_CASE)
private val IGST_TAG_REGEX = Regex("\\[IGST\\]", RegexOption.IGNORE_CASE)

fun parseFreightExtraFromNotes(notes: String): Double {
    if (notes.isBlank()) return 0.0
    return FREIGHT_TAG_REGEX.findAll(notes)
        .mapNotNull { it.groupValues.getOrNull(1)?.toDoubleOrNull() }
        .filter { it > 0.0 }
        .sum()
}

fun stripOrderSystemTags(notes: String): String {
    if (notes.isBlank()) return ""
    return notes
        .replace(FREIGHT_TAG_REGEX, "")
        .replace(IGST_TAG_REGEX, "")
        .replace(Regex("\\s*[•|]\\s*(?=[•|]|$)"), "")
        .replace(Regex("^[•|\\s]+|[•|\\s]+$"), "")
        .replace(Regex("\\s{2,}"), " ")
        .trim()
}

fun encodeOrderSystemTags(
    cleanNotes: String,
    isIgst: Boolean,
    freightExtra: Double
): String {
    val base = stripOrderSystemTags(cleanNotes)
    val safeFreight = if (freightExtra > 0.004) {
        val rounded = kotlin.math.round(freightExtra * 100.0) / 100.0
        if (rounded == kotlin.math.floor(rounded)) rounded.toLong().toString()
        else String.format(Locale.US, "%.2f", rounded)
    } else ""
    val tags = buildList {
        if (isIgst) add("[IGST]")
        if (safeFreight.isNotEmpty()) add("[FREIGHT:$safeFreight]")
    }.joinToString(" ")
    return when {
        tags.isEmpty() -> base
        base.isEmpty() -> tags
        else -> "$tags $base"
    }.take(500)
}

fun Order.freightExtraAmount(): Double = parseFreightExtraFromNotes(notes)

fun Order.cleanDisplayNotes(): String = stripOrderSystemTags(notes)

private val SOURCE_ESTIMATE_REGEX = Regex(
    "(?:converted\\s+from\\s+estimate|from\\s+estimate)\\s+([A-Za-z0-9\\-_]+)",
    RegexOption.IGNORE_CASE
)

fun Order.sourceEstimateNumber(): String {
    if (isEstimate()) return ""
    val match = SOURCE_ESTIMATE_REGEX.find(notes) ?: return ""
    return match.groupValues.getOrNull(1)?.trim().orEmpty()
}

private val SOURCE_PI_REGEX = Regex(
    "(?:converted\\s+from\\s+pi|from\\s+pi)\\s+([A-Za-z0-9\\-_]+)",
    RegexOption.IGNORE_CASE
)

fun Order.sourcePiNumber(): String {
    if (isPurchaseOrder()) return ""
    val match = SOURCE_PI_REGEX.find(notes) ?: return ""
    return match.groupValues.getOrNull(1)?.trim().orEmpty()
}

fun Order.isEstimateFullyConverted(): Boolean =
    isEstimate() && resolvedStatus() == OrderStatus.DELIVERED

private fun normalizeEstimateItemMatchKey(raw: String): String =
    raw.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)

private fun estimateItemMatchesOrderLine(estItem: OrderLineItem, ordItem: OrderLineItem): Boolean {
    val estId = estItem.productId.trim()
    val ordId = ordItem.productId.trim()
    if (estId.isNotEmpty() && ordId.isNotEmpty()) {
        return estId.equals(ordId, ignoreCase = true)
    }
    val estName = normalizeEstimateItemMatchKey(estItem.productName)
    val ordName = normalizeEstimateItemMatchKey(ordItem.productName)
    return estName.isNotEmpty() && estName == ordName
}

private fun formatOrderLiveStatusText(
    status: OrderStatus,
    familySummary: OrderSplitFamilySummary?,
    familyOrders: List<Order>
): Pair<OrderStatus, String> {
    if (familySummary == null || familyOrders.isEmpty()) {
        return status to status.label
    }
    val allDelivered = familyOrders.all { it.resolvedStatus() == OrderStatus.DELIVERED }
    val allNotStock = familyOrders.all { it.resolvedStatus() == OrderStatus.NOT_STOCK }
    val anyDispatched = familyOrders.any { it.resolvedStatus() == OrderStatus.DISPATCHED }
    val anyDelivered = familyOrders.any { it.resolvedStatus() == OrderStatus.DELIVERED }
    return when {
        allDelivered && !familySummary.hasRemaining ->
            OrderStatus.DELIVERED to "Delivered"
        familySummary.hasDispatches && familySummary.hasRemaining ->
            OrderStatus.DISPATCHED to "Sent ${familySummary.totalDispatchedQtyLabel} • Rem ${familySummary.remainingQtyLabel}"
        anyDispatched && !familySummary.hasRemaining ->
            OrderStatus.DISPATCHED to "Dispatched"
        anyDelivered && familySummary.hasRemaining ->
            OrderStatus.DISPATCHED to "Sent ${familySummary.totalDispatchedQtyLabel} • Rem ${familySummary.remainingQtyLabel}"
        allNotStock ->
            OrderStatus.NOT_STOCK to "Not Stock"
        else ->
            status to status.label
    }
}

fun buildEstimateStatusSummary(
    estimate: Order,
    allOrders: List<Order>
): EstimateStatusSummary {
    val estNumKey = estimate.orderNumber.trim().uppercase(Locale.ROOT)
    val estFirm = estimate.resolvedFirm()

    val storedLogs = decodeEstimateSplitLogs(estimate.deliveryNotes)
    val linkedOrders = allOrders
        .filter { candidate ->
            !candidate.isEstimate() &&
                candidate.sourceEstimateNumber().equals(estNumKey, ignoreCase = true) &&
                candidate.resolvedFirm() == estFirm
        }
        .sortedBy { it.placedDateTimeMillis() }

    // Group linked warehouse orders by their split family (so if a warehouse order is later split into -P1/-P2,
    // it stays grouped as one warehouse allocation with live Order Status tracking and zero double-counting).
    val familyMap = buildOrderSplitFamilyMap(linkedOrders)
    val linkedFamilies = linkedOrders.groupBy { it.splitFamilyKey() }
    val linkedRootByOrderNo = linkedFamilies.values.associate { members ->
        val root = members.firstOrNull { !it.isSplitChildOrder() } ?: members.first()
        root.orderNumber.trim().uppercase(Locale.ROOT) to root
    }

    val mergedEntries = mutableListOf<EstimateSplitLogEntry>()
    val seenOrderNos = mutableSetOf<String>()

    data class LiveFamilyInfo(
        val rootOrder: Order,
        val familyOrders: List<Order>,
        val warehouseGroup: OrderLocationGroup?,
        val warehouseLabel: String,
        val liveStatus: OrderStatus,
        val liveStatusText: String,
        val timestampMillis: Long
    )
    val liveFamilyInfos = mutableListOf<LiveFamilyInfo>()

    // 1. Live linked warehouse order families (real-time Order Status, exact items, click-to-open order)
    linkedFamilies.forEach { (familyKey, members) ->
        val rootOrder = members.firstOrNull { !it.isSplitChildOrder() } ?: members.first()
        val ordKey = rootOrder.orderNumber.trim().uppercase(Locale.ROOT)
        seenOrderNos.add(ordKey)
        val storedMatch = storedLogs.firstOrNull { it.orderNumber.trim().equals(ordKey, ignoreCase = true) }
        val familySummary = familyMap[familyKey]
        val (liveStatus, liveStatusText) = formatOrderLiveStatusText(
            status = rootOrder.resolvedStatus(),
            familySummary = familySummary,
            familyOrders = members
        )

        // Combine items across the root + any -P child splits so qty matches original uploaded qty
        val combinedQtyByUnit = linkedMapOf<String, Double>()
        val combinedByProduct = linkedMapOf<String, Pair<String, Double>>()
        val unitByProduct = linkedMapOf<String, String>()
        members.forEach { ord ->
            ord.items.forEach { line ->
                val safeQ = line.quantity.coerceAtLeast(0.0)
                if (safeQ <= 0.0001) return@forEach
                val u = line.unit.trim().ifBlank { "Pcs" }
                combinedQtyByUnit[u] = (combinedQtyByUnit[u] ?: 0.0) + safeQ
                val pKey = normalizeEstimateItemMatchKey(line.productName) + "|" + u.lowercase(Locale.ROOT)
                val prev = combinedByProduct[pKey]
                combinedByProduct[pKey] = (prev?.first ?: line.productName.trim()) to ((prev?.second ?: 0.0) + safeQ)
                unitByProduct[pKey] = u
            }
        }
        val itemsText = combinedByProduct.entries.take(4).joinToString(", ") { (pKey, pair) ->
            val u = unitByProduct[pKey] ?: "Pcs"
            "${pair.first} ×${BdEntFormatter.formatQty(pair.second)} $u"
        } + if (combinedByProduct.size > 4) " (+${combinedByProduct.size - 4} more)" else ""

        val whGroup = rootOrder.resolvedLocationGroup() ?: storedMatch?.warehouseGroup
        val whLabel = whGroup?.label ?: rootOrder.resolvedLocation().ifBlank { storedMatch?.warehouseLabel ?: "Warehouse" }
        val ts = storedMatch?.timestampMillis?.takeIf { it > 0L } ?: rootOrder.placedDateTimeMillis()
        val familyTotalAmt = members.sumOf { it.grandTotal }

        liveFamilyInfos.add(
            LiveFamilyInfo(
                rootOrder = rootOrder,
                familyOrders = members,
                warehouseGroup = whGroup,
                warehouseLabel = whLabel,
                liveStatus = liveStatus,
                liveStatusText = liveStatusText,
                timestampMillis = ts
            )
        )

        mergedEntries.add(
            EstimateSplitLogEntry(
                timestampMillis = ts,
                orderNumber = rootOrder.orderNumber,
                orderId = rootOrder.id,
                warehouseLabel = whLabel,
                warehouseGroup = whGroup,
                status = liveStatus,
                liveOrderStatusSummary = liveStatusText,
                qtySummary = formatQtyByUnitSummary(combinedQtyByUnit).ifBlank { storedMatch?.qtySummary.orEmpty() },
                itemsSummary = itemsText.ifBlank { storedMatch?.itemsSummary.orEmpty() },
                amount = familyTotalAmt,
                splitByName = storedMatch?.splitByName?.ifBlank { rootOrder.createdByName } ?: rootOrder.createdByName,
                linkedOrder = rootOrder
            )
        )
    }

    // 2. Include any historical split log entries whose order was later deleted
    storedLogs.forEach { log ->
        val key = log.orderNumber.trim().uppercase(Locale.ROOT)
        if (key.isNotBlank() && seenOrderNos.add(key)) {
            mergedEntries.add(
                log.copy(
                    liveOrderStatusSummary = log.liveOrderStatusSummary.ifBlank { log.status.label },
                    linkedOrder = linkedRootByOrderNo[key]
                )
            )
        }
    }

    val sortedEntries = mergedEntries.sortedBy { it.timestampMillis }

    // 3. Build per-item warehouse allocations & live Order Status tracking while keeping original Estimate items intact
    val itemTrackings = linkedMapOf<Int, EstimateItemTracking>()
    val totalByUnit = linkedMapOf<String, Double>()
    val convertedByUnit = linkedMapOf<String, Double>()
    val remainingByUnit = linkedMapOf<String, Double>()
    var remainingItemCount = 0
    var computedConvertedAmount = 0.0
    var computedRemainingAmount = 0.0

    estimate.items.forEachIndexed { idx, estItem ->
        val origQty = estItem.quantity.coerceAtLeast(0.0)
        val unit = estItem.unit.trim().ifBlank { "Pcs" }
        totalByUnit[unit] = (totalByUnit[unit] ?: 0.0) + origQty

        val itemAllocs = mutableListOf<EstimateItemWarehouseAllocation>()
        liveFamilyInfos.forEach { fam ->
            var matchedQty = 0.0
            var deliveredOrSentQty = 0.0
            var allDelivered = true
            var anyDispatched = false
            var anyNotStock = false
            var anyLine = false

            fam.familyOrders.forEach { ord ->
                ord.items.forEach { ordLine ->
                    if (estimateItemMatchesOrderLine(estItem, ordLine)) {
                        val lineQ = ordLine.quantity.coerceAtLeast(0.0)
                        if (lineQ > 0.0001) {
                            anyLine = true
                            matchedQty += lineQ
                            val isDel = ord.isItemDelivered(ordLine)
                            val isDisp = ord.isItemDispatched(ordLine)
                            val isPart = ord.isItemPartiallyDelivered(ordLine)
                            val isNs = ord.isItemNotStock(ordLine)
                            if (!isDel) allDelivered = false
                            if (isDisp || isPart) anyDispatched = true
                            if (isNs) anyNotStock = true
                            deliveredOrSentQty += when {
                                isDel || isDisp -> lineQ
                                isPart -> ord.itemDeliveredQty(ordLine)
                                else -> 0.0
                            }
                        }
                    }
                }
            }

            if (anyLine && matchedQty > 0.0001) {
                val (itemOrdStatus, itemLiveText) = when {
                    allDelivered -> OrderStatus.DELIVERED to "Delivered"
                    deliveredOrSentQty > 0.0001 && (matchedQty - deliveredOrSentQty) > 0.0001 ->
                        OrderStatus.DISPATCHED to "Sent ${BdEntFormatter.formatQty(deliveredOrSentQty)}/${BdEntFormatter.formatQty(matchedQty)}"
                    anyDispatched -> OrderStatus.DISPATCHED to "Dispatched"
                    anyNotStock -> OrderStatus.NOT_STOCK to "Not Stock"
                    else -> OrderStatus.PENDING to "Pending"
                }
                itemAllocs.add(
                    EstimateItemWarehouseAllocation(
                        warehouseLabel = fam.warehouseLabel,
                        warehouseGroup = fam.warehouseGroup,
                        orderNumber = fam.rootOrder.orderNumber,
                        orderId = fam.rootOrder.id,
                        quantity = matchedQty,
                        unit = unit,
                        orderStatus = itemOrdStatus,
                        liveStatusSummary = itemLiveText,
                        timestampMillis = fam.timestampMillis,
                        linkedOrder = fam.rootOrder
                    )
                )
            }
        }

        val liveUploadedQty = itemAllocs.sumOf { it.quantity }
        val persistedUploadedQty = estItem.deliveredQty.coerceIn(0.0, origQty)
        val uploadedQty = when {
            liveUploadedQty > 0.0001 -> maxOf(liveUploadedQty, persistedUploadedQty).coerceAtMost(origQty)
            persistedUploadedQty > 0.0001 -> persistedUploadedQty
            estimate.isEstimateFullyConverted() -> origQty
            else -> 0.0
        }
        val remQty = (origQty - uploadedQty).coerceAtLeast(0.0)
        if (remQty > 0.0001) {
            remainingItemCount++
        }
        convertedByUnit[unit] = (convertedByUnit[unit] ?: 0.0) + uploadedQty
        remainingByUnit[unit] = (remainingByUnit[unit] ?: 0.0) + remQty

        val itemFullVal = estItem.totalWithGst()
        val upRatio = if (origQty > 0.0001) (uploadedQty / origQty).coerceIn(0.0, 1.0) else 0.0
        computedConvertedAmount += itemFullVal * upRatio
        computedRemainingAmount += itemFullVal * (1.0 - upRatio)

        itemTrackings[idx] = EstimateItemTracking(
            itemIndex = idx,
            originalQty = origQty,
            uploadedQty = uploadedQty,
            remainingQty = remQty,
            allocations = itemAllocs.sortedBy { it.timestampMillis }
        )
    }

    val isFullyConverted = estimate.isEstimateFullyConverted() ||
        (estimate.items.isNotEmpty() && remainingItemCount == 0 && convertedByUnit.values.sum() > 0.0001)

    val convertedAmt = if (sortedEntries.isNotEmpty()) {
        sortedEntries.sumOf { it.amount }
    } else {
        computedConvertedAmount
    }
    val remainingAmt = if (isFullyConverted) 0.0 else computedRemainingAmount.coerceAtLeast(0.0)

    return EstimateStatusSummary(
        estimateId = estimate.id,
        estimateNumber = estimate.orderNumber,
        isFullyConverted = isFullyConverted,
        splitCount = sortedEntries.size,
        totalEstimateQtyLabel = formatQtyByUnitSummary(totalByUnit),
        convertedQtyLabel = formatQtyByUnitSummary(convertedByUnit),
        remainingQtyLabel = formatQtyByUnitSummary(remainingByUnit),
        remainingItemCount = if (isFullyConverted) 0 else remainingItemCount,
        convertedAmount = convertedAmt,
        remainingAmount = remainingAmt,
        entries = sortedEntries,
        itemTrackings = itemTrackings
    )
}

/**
 * Firestore document model stored under `/orders/{orderId}`.
 * Supports both confirmed Sales Orders (`ORDER`) and Sale Estimates (`ESTIMATE`),
 * optional GPS/manual location, and an optional compressed camera photo attachment.
 */
@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val createdByUid: String = "",
    val createdByName: String = "",
    val orderNumber: String = "",
    val documentType: String = OrderDocumentType.ORDER.name,
    val partyId: String = "",
    val partyName: String = "",
    val partyMobile: String = "",
    val partyGstOrAddress: String = "",
    val orderLocation: String = "",
    val transportName: String = "",
    val orderDateMillis: Long = 0L,
    val status: String = OrderStatus.PENDING.name,
    val items: List<OrderLineItem> = emptyList(),
    val subtotal: Double = 0.0,
    val taxPercent: Double = 0.0,
    val taxAmount: Double = 0.0,
    val gstInclusive: Boolean = false,
    val discountAmount: Double = 0.0,
    val grandTotal: Double = 0.0,
    val advancePaid: Double = 0.0,
    val notes: String = "",
    val photoBase64: String = "",
    val photoBase64List: List<String> = emptyList(),
    val deliveryBoyId: String = "",
    val deliveryBoyName: String = "",
    val deliveryBoyPhone: String = "",
    val deliveryAssignmentStatus: String = "",
    val deliveryAssignedAtMillis: Long = 0L,
    val deliveryNotes: String = "",
    val firmId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedFirmId(): String =
        firmId.trim().ifBlank {
            items.firstOrNull { it.firmId.isNotBlank() }?.firmId?.trim().orEmpty()
        }

    fun resolvedFirm(): BusinessFirm {
        val fromOrder = resolvedFirmId()
        if (fromOrder.isNotBlank()) return BusinessFirm.fromId(fromOrder)
        return BusinessFirm.fromOrderNumberPrefix(orderNumber) ?: BusinessFirm.BD_ENTERPRISES
    }

    fun resolvedFirm(context: android.content.Context): BusinessFirm {
        val fromOrder = resolvedFirmId()
        if (fromOrder.isNotBlank()) return BusinessFirm.fromId(fromOrder)
        return BusinessFirm.fromOrderNumberPrefix(orderNumber)
            ?: CompanyDetailsStore.getSavedOrderFirmOrNull(context, id)
            ?: BusinessFirm.BD_ENTERPRISES
    }

    fun firmShortCode(context: android.content.Context? = null): String =
        (if (context != null) resolvedFirm(context) else resolvedFirm()).shortCode

    fun resolvedDocumentType(): OrderDocumentType = OrderDocumentType.fromRaw(documentType)

    fun isSaleOrder(): Boolean = resolvedDocumentType() == OrderDocumentType.ORDER

    fun isEstimate(): Boolean = resolvedDocumentType() == OrderDocumentType.ESTIMATE

    fun isPurchaseOrder(): Boolean = resolvedDocumentType() == OrderDocumentType.PURCHASE_ORDER

    fun isDeliveryNote(): Boolean = resolvedDocumentType() == OrderDocumentType.DELIVERY_NOTE

    fun convertedSourceDocumentType(): OrderDocumentType? {
        val lower = notes.lowercase(Locale.ROOT)
        val estIdx = listOf(
            lower.indexOf("converted from estimate"),
            lower.indexOf("from estimate ")
        ).filter { it >= 0 }.minOrNull()
        val piIdx = listOf(
            lower.indexOf("converted from pi"),
            lower.indexOf("from pi ")
        ).filter { it >= 0 }.minOrNull()
        return when {
            estIdx != null && piIdx != null -> if (estIdx <= piIdx) OrderDocumentType.ESTIMATE else OrderDocumentType.PURCHASE_ORDER
            estIdx != null -> OrderDocumentType.ESTIMATE
            piIdx != null -> OrderDocumentType.PURCHASE_ORDER
            else -> null
        }
    }

    fun wasConvertedFromEstimate(): Boolean = convertedSourceDocumentType() == OrderDocumentType.ESTIMATE

    fun wasConvertedFromPi(): Boolean = convertedSourceDocumentType() == OrderDocumentType.PURCHASE_ORDER

    fun rootOrderNumber(): String {
        val clean = orderNumber.trim()
        val match = SPLIT_ORDER_SUFFIX_REGEX.matchEntire(clean)
        return match?.groupValues?.getOrNull(1)?.trim()?.ifBlank { clean } ?: clean
    }

    fun splitPartNumber(): Int? {
        val clean = orderNumber.trim()
        val match = SPLIT_ORDER_SUFFIX_REGEX.matchEntire(clean) ?: return null
        return match.groupValues.getOrNull(2)?.toIntOrNull()
    }

    fun isSplitChildOrder(): Boolean = splitPartNumber() != null

    fun isMainOrder(): Boolean = !isSplitChildOrder()

    fun splitFamilyKey(): String {
        val root = rootOrderNumber().uppercase(Locale.ROOT).ifBlank { id }
        return "${resolvedDocumentType().name}|$root"
    }

    fun hasAssignedDeliveryBoy(): Boolean =
        deliveryBoyId.isNotBlank() || deliveryBoyName.isNotBlank()

    fun deliveryProof(): DeliveryProofRecord? = DeliveryProofRecord.decode(deliveryNotes)

    fun isItemReturned(item: OrderLineItem): Boolean =
        item.returned || item.returnedQty > 0.0001

    fun itemReturnedQty(item: OrderLineItem): Double {
        val safeQty = maxOf(0.0, item.quantity)
        return when {
            item.returnedQty > 0.0001 -> item.returnedQty.coerceIn(0.0, safeQty)
            item.returned -> safeQty
            else -> 0.0
        }
    }

    fun returnedItemsWithIndex(): List<Pair<Int, OrderLineItem>> =
        items.mapIndexedNotNull { idx, item ->
            if (isItemReturned(item)) idx to item else null
        }

    fun returnedItemCount(): Int = returnedItemsWithIndex().size

    fun hasReturnedItems(): Boolean =
        items.any { isItemReturned(it) } || (deliveryProof()?.hasExtraReturnItems() == true)

    fun isOutsideOrder(): Boolean {
        val group = resolvedLocationGroup()
        return group == OrderLocationGroup.OUT_OF_INDORE || group == OrderLocationGroup.COUNTER_OUTSIDE
    }

    fun isFinalDeliveryDone(): Boolean {
        if (deliveryProof() != null) return true
        val st = deliveryAssignmentStatus.trim().uppercase(Locale.ROOT)
        return st == "DELIVERED" || st == "FAILED" || hasReturnedItems()
    }

    /**
     * Once a Delivery Boy completes delivery or records any returned item, the order is marked
     * Final Delivery and locked to view-only for everyone except Main Admin.
     */
    fun isFinalDeliveryLocked(): Boolean = isFinalDeliveryDone()

    fun hasDeliveryMetadata(): Boolean =
        deliveryBoyId.isNotBlank() ||
            deliveryBoyName.isNotBlank() ||
            deliveryBoyPhone.isNotBlank() ||
            deliveryAssignmentStatus.isNotBlank() ||
            deliveryAssignedAtMillis > 0L ||
            deliveryNotes.isNotBlank()

    fun allPhotosBase64(): List<String> {
        val list = photoBase64List.filter { it.isNotBlank() }.take(OrderPhotoHelper.MAX_ORDER_PHOTOS)
        return if (list.isNotEmpty()) {
            list
        } else if (photoBase64.isNotBlank()) {
            listOf(photoBase64)
        } else {
            emptyList()
        }
    }

    fun primaryPhotoBase64(): String = allPhotosBase64().firstOrNull().orEmpty()

    fun photoCount(): Int = allPhotosBase64().size

    fun hasPhoto(): Boolean = allPhotosBase64().isNotEmpty()

    fun resolvedStatus(): OrderStatus = OrderStatus.fromRaw(status)

    fun resolvedLocation(): String = orderLocation.trim().ifBlank { "Unassigned Area" }

    fun resolvedLocationGroup(): OrderLocationGroup? = OrderLocationGroup.fromLocationText(orderLocation)

    fun resolvedLocationGroupLabel(): String = resolvedLocationGroup()?.label ?: "Other Area"

    fun balanceAfterAdvance(): Double = maxOf(0.0, grandTotal - advancePaid)

    fun taxableAmount(): Double = maxOf(0.0, subtotal - discountAmount)

    fun hasItemWiseDiscount(): Boolean = items.any { it.hasDiscount() }

    fun grossSubtotal(): Double = items.sumOf { it.grossLineTotal() }

    fun totalItemDiscountAmount(): Double = items.sumOf { it.resolvedDiscountAmount() }

    fun hasItemWiseGst(): Boolean = items.any { it.gstPercent > 0.0 || it.gstAmount > 0.0 }

    fun effectiveItemGstPercent(item: OrderLineItem): Double = when {
        hasItemWiseGst() -> item.resolvedGstPercent()
        taxAmount > 0.0 && taxPercent > 0.0 -> taxPercent.coerceIn(0.0, 100.0)
        else -> 0.0
    }

    fun effectiveItemGstAmount(item: OrderLineItem): Double = when {
        hasItemWiseGst() -> item.resolvedGstAmount()
        taxAmount > 0.0 && taxPercent > 0.0 -> (item.lineTotal * taxPercent) / 100.0
        else -> 0.0
    }

    /**
     * Returns sorted (gstPercent, totalGstAmountForSlab) pairs for clean GST breakdown on invoices & PDFs.
     */
    fun gstSlabBreakdown(): List<Pair<Double, Double>> {
        if (taxAmount <= 0.0) return emptyList()
        if (!hasItemWiseGst()) {
            return if (taxPercent > 0.0) listOf(taxPercent to taxAmount) else listOf(0.0 to taxAmount)
        }
        val grouped = linkedMapOf<Double, Double>()
        items.forEach { item ->
            val pct = item.resolvedGstPercent()
            val amt = item.resolvedGstAmount()
            if (pct > 0.0 && amt > 0.0) {
                grouped[pct] = (grouped[pct] ?: 0.0) + amt
            }
        }
        return if (grouped.isEmpty()) {
            listOf(taxPercent to taxAmount)
        } else {
            grouped.entries
                .sortedBy { it.key }
                .map { it.key to it.value }
        }
    }

    fun totalItemQuantity(): Double = items.sumOf { maxOf(0.0, it.quantity) }

    /**
     * Resolves the accurate Order Date + Time timestamp.
     * If [orderDateMillis] has midnight (00:00:00) time from a date-only picker,
     * merges the actual [createdAt] clock time onto that date so users always see
     * both date and time of when the order was placed.
     */
    fun placedDateTimeMillis(): Long {
        val createdMs = createdAt?.toDate()?.time ?: 0L
        if (orderDateMillis <= 0L) {
            return createdMs.takeIf { it > 0L } ?: updatedAt?.toDate()?.time ?: 0L
        }
        val orderCal = java.util.Calendar.getInstance().apply { timeInMillis = orderDateMillis }
        val isMidnight = orderCal.get(java.util.Calendar.HOUR_OF_DAY) == 0 &&
            orderCal.get(java.util.Calendar.MINUTE) == 0 &&
            orderCal.get(java.util.Calendar.SECOND) == 0
        if (isMidnight && createdMs > 0L) {
            val createdCal = java.util.Calendar.getInstance().apply { timeInMillis = createdMs }
            orderCal.set(java.util.Calendar.HOUR_OF_DAY, createdCal.get(java.util.Calendar.HOUR_OF_DAY))
            orderCal.set(java.util.Calendar.MINUTE, createdCal.get(java.util.Calendar.MINUTE))
            orderCal.set(java.util.Calendar.SECOND, createdCal.get(java.util.Calendar.SECOND))
            return orderCal.timeInMillis
        }
        return orderDateMillis
    }

    /**
     * Resolves the exact timestamp when this order was marked Delivered:
     * 1. Delivery Boy final delivery proof completion timestamp (if completed via delivery flow)
     * 2. Server/monotonic [updatedAt] when Admin/staff marked it Delivered
     * 3. Latest item dispatch/delivery timestamp (for legacy delivered orders missing updatedAt)
     * 4. Fallback to [placedDateTimeMillis] / [orderDateMillis] / [createdAt] (never 0L)
     */
    fun deliveredTimestampMillis(): Long {
        deliveryProof()?.completedAtMillis?.takeIf { it > 0L }?.let { return it }
        updatedAt?.toDate()?.time?.takeIf { it > 0L }?.let { return it }
        items.mapNotNull { it.dispatchedAtMillis.takeIf { ms -> ms > 0L } }.maxOrNull()?.let { return it }
        return placedDateTimeMillis().takeIf { it > 0L }
            ?: orderDateMillis.takeIf { it > 0L }
            ?: createdAt?.toDate()?.time?.takeIf { it > 0L }
            ?: System.currentTimeMillis()
    }

    /**
     * Canonical live status across active (non-cancelled) items, so splitting + cancelling all
     * remaining items never leaves an order appearing as PENDING.
     */
    fun effectiveOrderStatus(): OrderStatus {
        if (isCancelled()) return OrderStatus.CANCELLED
        if (items.isEmpty()) return resolvedStatus()
        val activeItems = items.filterNot { isItemCancelled(it) }
        if (activeItems.isEmpty()) return OrderStatus.CANCELLED
        if (isDeliveredOrderRecord()) return OrderStatus.DELIVERED
        if (strictPendingItemCount() > 0) return OrderStatus.PENDING
        if (notStockItemCount() > 0 && dispatchedItemCount() == 0 && deliveredItemCount() == 0 && !hasPartiallyDeliveredItems()) {
            return OrderStatus.NOT_STOCK
        }
        if (dispatchedItemCount() > 0) return OrderStatus.DISPATCHED
        if (notStockItemCount() > 0) return OrderStatus.NOT_STOCK
        return resolvedStatus()
    }

    /**
     * True when this confirmed order (not Estimate / PI) is Delivered (including all legacy
     * delivered records across old dates). Pending, Dispatched, Not Stock, and Cancelled orders return false.
     */
    fun isDeliveredOrderRecord(): Boolean {
        if (isEstimate() || isPurchaseOrder()) return false
        if (isCancelled()) return false
        val nonCancelled = items.filterNot { isItemCancelled(it) }
        if (items.isNotEmpty() && nonCancelled.isEmpty()) return false
        if (resolvedStatus() == OrderStatus.DELIVERED) return true
        if (deliveryProof() != null) return true
        if (deliveryAssignmentStatus.trim().uppercase(Locale.ROOT) == "DELIVERED") return true
        return nonCancelled.any { !it.isFullyTrashed() && isItemDelivered(it) } &&
            nonCancelled.all { it.isFullyTrashed() || isItemDelivered(it) }
    }

    /**
     * True immediately as soon as this confirmed order is Delivered (no 24-hour wait),
     * moving it at the same time from active Orders into More -> Order Delivered under its
     * exact delivery date (Date -> Month -> Year).
     * Pending, Dispatched, and Not Stock orders are NEVER archived.
     */
    fun isArchivedDeliveredOrder(nowMillis: Long = System.currentTimeMillis()): Boolean {
        @Suppress("UNUSED_VARIABLE")
        val unusedNow = nowMillis
        return isDeliveredOrderRecord()
    }

    /**
     * True when this confirmed order is either fully Delivered OR has at least one delivered item
     * or partial delivered quantity (e.g., 1 Bag delivered out of 2 Bags ordered), so the delivered
     * entry immediately appears in More -> Order Delivered under its delivery date.
     */
    fun hasDeliveredPortion(): Boolean {
        if (isEstimate() || isPurchaseOrder()) return false
        if (isDeliveredOrderRecord()) return true
        return items.any { item ->
            !isItemCancelled(item) && !item.isFullyTrashed() && (isItemDelivered(item) || itemDeliveredQty(item) > 0.0001)
        }
    }

    /**
     * Exact timestamp for the delivered entry in More -> Order Delivered.
     * Uses full delivery completion time when fully delivered, or the latest delivered item's
     * timestamp when partially delivered. Never returns 0L.
     */
    fun deliveredPortionTimestampMillis(): Long {
        if (isDeliveredOrderRecord()) return deliveredTimestampMillis()
        val partialItemTs = items
            .filter { !isItemCancelled(it) && !it.isFullyTrashed() && (isItemDelivered(it) || itemDeliveredQty(it) > 0.0001) }
            .mapNotNull { it.dispatchedAtMillis.takeIf { ms -> ms > 0L } }
            .maxOrNull()
        if (partialItemTs != null && partialItemTs > 0L) return partialItemTs
        return updatedAt?.toDate()?.time?.takeIf { it > 0L }
            ?: placedDateTimeMillis().takeIf { it > 0L }
            ?: orderDateMillis.takeIf { it > 0L }
            ?: createdAt?.toDate()?.time?.takeIf { it > 0L }
            ?: System.currentTimeMillis()
    }

    /**
     * Count of items that have been delivered (fully or partially) on this order.
     */
    fun deliveredPortionItemCount(): Int {
        if (isDeliveredOrderRecord()) {
            val activeCount = items.count { !isItemCancelled(it) && !it.isFullyTrashed() }
            return if (activeCount > 0) activeCount else items.count { !isItemCancelled(it) }
        }
        return items.count { !isItemCancelled(it) && !it.isFullyTrashed() && (isItemDelivered(it) || itemDeliveredQty(it) > 0.0001) }
    }

    /**
     * Human-readable delivered quantity summary (e.g., "1 Bag", "2 Ctn") covering ONLY the
     * delivered portion of this order.
     */
    fun deliveredPortionQtyLabel(): String {
        val unitTotals = LinkedHashMap<String, Double>()
        items.forEach { item ->
            if (isItemCancelled(item) || item.isFullyTrashed()) return@forEach
            val delivQty = if (isDeliveredOrderRecord()) {
                val explicit = itemDeliveredQty(item)
                if (explicit > 0.0001) explicit else maxOf(0.0, item.quantity - item.resolvedTrashedQty())
            } else if (isItemDelivered(item) || itemDeliveredQty(item) > 0.0001) {
                itemDeliveredQty(item)
            } else {
                0.0
            }
            if (delivQty > 0.0001) {
                val unitKey = item.unit.trim().ifBlank { "Pcs" }
                unitTotals[unitKey] = (unitTotals[unitKey] ?: 0.0) + delivQty
            }
        }
        return formatQtyByUnitSummary(unitTotals)
    }

    /**
     * Concise preview lines of ONLY the delivered items/quantities for More -> Order Delivered.
     */
    fun deliveredPortionItemsPreview(): List<String> {
        return items.mapNotNull { item ->
            if (isItemCancelled(item) || item.isFullyTrashed()) return@mapNotNull null
            val delivQty = if (isDeliveredOrderRecord()) {
                val explicit = itemDeliveredQty(item)
                if (explicit > 0.0001) explicit else maxOf(0.0, item.quantity - item.resolvedTrashedQty())
            } else if (isItemDelivered(item) || itemDeliveredQty(item) > 0.0001) {
                itemDeliveredQty(item)
            } else {
                0.0
            }
            if (delivQty <= 0.0001) return@mapNotNull null
            val unitLabel = item.unit.trim().ifBlank { "Pcs" }
            "${item.productName.trim()} ×${BdEntFormatter.formatQty(delivQty)} $unitLabel"
        }
    }

    /**
     * Human-readable remaining Pending / Not Stock quantity summary (e.g., "1 Bag") for the
     * outer active Order card, excluding any already-delivered quantities.
     */
    fun activeRemainingQtyLabel(): String {
        val unitTotals = LinkedHashMap<String, Double>()
        pendingItemsWithIndex().forEach { (_, item) ->
            val remQty = itemPendingQty(item)
            if (remQty > 0.0001) {
                val unitKey = item.unit.trim().ifBlank { "Pcs" }
                unitTotals[unitKey] = (unitTotals[unitKey] ?: 0.0) + remQty
            }
        }
        return formatQtyByUnitSummary(unitTotals)
    }

    /**
     * Concise preview lines of ONLY remaining Pending / Not Stock items on this order
     * (never includes already-delivered items).
     */
    fun activeRemainingItemsPreview(): List<String> {
        return pendingItemsWithIndex().mapNotNull { (_, item) ->
            val remQty = itemPendingQty(item)
            if (remQty <= 0.0001) return@mapNotNull null
            val unitLabel = item.unit.trim().ifBlank { "Pcs" }
            val tag = if (isItemNotStock(item)) " (Not Stock)" else ""
            "${item.productName.trim()} ×${BdEntFormatter.formatQty(remQty)} $unitLabel$tag"
        }
    }

    /**
     * Extracts the party's GSTIN from [partyGstOrAddress] (or optional matched party fallback).
     * Returns empty string when no GST is uploaded/available.
     */
    fun extractedPartyGst(fallbackPartyGstOrAddress: String = ""): String {
        val direct = BdEntFormatter.extractGstNumber(partyGstOrAddress)
        if (direct.isNotEmpty()) return direct
        return BdEntFormatter.extractGstNumber(fallbackPartyGstOrAddress)
    }

    fun hasPartyGst(fallbackPartyGstOrAddress: String = ""): Boolean =
        extractedPartyGst(fallbackPartyGstOrAddress).isNotEmpty()

    fun isItemTrashed(item: OrderLineItem): Boolean = item.hasTrashedQty()

    fun itemTrashedQty(item: OrderLineItem): Double = item.resolvedTrashedQty()

    fun hasTrashedItems(): Boolean = items.any { it.hasTrashedQty() }

    fun isCancelled(): Boolean = resolvedStatus() == OrderStatus.CANCELLED

    fun isItemCancelled(item: OrderLineItem): Boolean =
        item.cancelled || isCancelled()

    fun hasCancelledItems(): Boolean = items.any { isItemCancelled(it) }

    fun cancelledItemsWithIndex(): List<Pair<Int, OrderLineItem>> =
        items.mapIndexedNotNull { idx, item -> if (isItemCancelled(item)) idx to item else null }

    fun cancelledItemCount(): Int = cancelledItemsWithIndex().size

    fun isItemDelivered(item: OrderLineItem): Boolean {
        if (isItemCancelled(item) || item.isFullyTrashed()) return false
        val total = maxOf(0.0, item.quantity)
        val trashedAmt = item.resolvedTrashedQty()
        return if (trashedAmt > 0.0001) {
            val sent = item.resolvedDeliveredQty(resolvedStatus() == OrderStatus.DELIVERED)
            sent > 0.0001 && (sent + trashedAmt) >= total - 0.0001
        } else {
            item.delivered || resolvedStatus() == OrderStatus.DELIVERED
        }
    }

    fun itemDeliveredQty(item: OrderLineItem): Double =
        if (isItemCancelled(item)) 0.0 else item.resolvedDeliveredQty(resolvedStatus() == OrderStatus.DELIVERED)

    fun itemPendingQty(item: OrderLineItem): Double =
        if (isItemCancelled(item)) 0.0 else item.pendingQty(resolvedStatus() == OrderStatus.DELIVERED)

    fun isItemPartiallyDelivered(item: OrderLineItem): Boolean =
        !isItemCancelled(item) && item.isPartiallyDelivered(resolvedStatus() == OrderStatus.DELIVERED)

    fun hasPartiallyDeliveredItems(): Boolean = items.any { isItemPartiallyDelivered(it) }

    fun isItemNotStock(item: OrderLineItem): Boolean =
        !isItemCancelled(item) &&
            !item.isFullyTrashed() &&
            itemPendingQty(item) > 0.0001 &&
            !isItemDelivered(item) &&
            (item.notStock || (resolvedStatus() == OrderStatus.NOT_STOCK && !item.dispatched))

    fun isItemDispatched(item: OrderLineItem): Boolean {
        if (isItemCancelled(item) || item.isFullyTrashed() || isItemDelivered(item) || isItemNotStock(item)) return false
        if (item.isPartiallyDelivered(false)) return false
        if (item.dispatched) return true
        return resolvedStatus() == OrderStatus.DISPATCHED && items.none { it.dispatched }
    }

    fun isItemPending(item: OrderLineItem): Boolean =
        !isItemCancelled(item) &&
            !item.isFullyTrashed() &&
            itemPendingQty(item) > 0.0001 &&
            !isItemDelivered(item) &&
            !isItemDispatched(item) &&
            !isItemNotStock(item)

    fun itemResolvedStatus(item: OrderLineItem): OrderStatus = when {
        isItemCancelled(item) -> OrderStatus.CANCELLED
        item.isFullyTrashed() || isItemDelivered(item) -> OrderStatus.DELIVERED
        isItemNotStock(item) -> OrderStatus.NOT_STOCK
        isItemDispatched(item) -> OrderStatus.DISPATCHED
        else -> OrderStatus.PENDING
    }

    fun pendingItemsWithIndex(): List<Pair<Int, OrderLineItem>> =
        items.mapIndexedNotNull { idx, item ->
            if (!isItemCancelled(item) && !item.isFullyTrashed() && itemPendingQty(item) > 0.0001 && !isItemDelivered(item) && !isItemDispatched(item)) idx to item else null
        }

    fun strictPendingItemsWithIndex(): List<Pair<Int, OrderLineItem>> =
        items.mapIndexedNotNull { idx, item ->
            if (isItemPending(item)) idx to item else null
        }

    fun dispatchedItemsWithIndex(): List<Pair<Int, OrderLineItem>> =
        items.mapIndexedNotNull { idx, item ->
            if (isItemDispatched(item)) idx to item else null
        }

    fun notStockItemsWithIndex(): List<Pair<Int, OrderLineItem>> =
        items.mapIndexedNotNull { idx, item ->
            if (isItemNotStock(item)) idx to item else null
        }

    fun pendingItemCount(): Int = pendingItemsWithIndex().size

    fun strictPendingItemCount(): Int = strictPendingItemsWithIndex().size

    fun dispatchedItemCount(): Int = dispatchedItemsWithIndex().size

    fun notStockItemCount(): Int = notStockItemsWithIndex().size

    fun deliveredItemCount(): Int = items.count { isItemDelivered(it) }

    fun hasPendingItems(): Boolean = pendingItemsWithIndex().isNotEmpty()

    fun hasNotStockItems(): Boolean = items.any { isItemNotStock(it) }

    /**
     * Builds an automatic split plan when an order has BOTH:
     * - Available items (marked Dispatch/Delivered, partial Sent qty, or plain Pending while other items are Not Stock)
     * - Unfulfilled items (Pending, remaining Less qty, or Not Stock)
     * Available items move to DISPATCHED in this order, while Pending/Less/Not Stock items go to an automatic
     * duplicate order for the same party.
     */
    fun buildAutoSplitPlan(): OrderSplitPlan? {
        if (isEstimate() || items.isEmpty()) return null
        val available = mutableListOf<OrderLineItem>()
        val duplicate = mutableListOf<OrderLineItem>()

        val hasExplicitAvailable = items.any {
            isItemDispatched(it) || isItemDelivered(it) || isItemPartiallyDelivered(it)
        }
        val treatPlainPendingAsAvailable = !hasExplicitAvailable &&
            items.any { isItemNotStock(it) } &&
            items.any { isItemPending(it) }

        fun scaleLine(
            item: OrderLineItem,
            targetQty: Double,
            forDispatch: Boolean,
            keepDelivered: Boolean,
            keepNotStock: Boolean
        ): OrderLineItem {
            val origQty = maxOf(0.0001, item.quantity)
            val safeQty = maxOf(0.0, targetQty)
            val ratio = (safeQty / origQty).coerceIn(0.0, 1.0)
            val gross = safeQty * item.unitPrice
            val discPct = item.resolvedDiscountPercent()
            val discAmt = if (item.discountAmount > 0.0 && discPct <= 0.0) {
                (item.discountAmount * ratio).coerceIn(0.0, gross)
            } else {
                (gross * discPct) / 100.0
            }
            val lineNet = maxOf(0.0, gross - discAmt)
            val gstPct = effectiveItemGstPercent(item)
            val gstAmt = (lineNet * gstPct) / 100.0
            return item.copy(
                quantity = safeQty,
                discountPercent = discPct,
                discountAmount = discAmt,
                lineTotal = lineNet,
                gstPercent = gstPct,
                gstAmount = gstAmt,
                delivered = keepDelivered,
                deliveredQty = if (keepDelivered) safeQty else 0.0,
                dispatched = forDispatch && !keepDelivered,
                notStock = keepNotStock
            )
        }

        for (item in items) {
            if (isItemCancelled(item)) continue
            when {
                isItemPartiallyDelivered(item) -> {
                    val sentQty = itemDeliveredQty(item)
                    val remQty = itemPendingQty(item)
                    if (sentQty > 0.0001) {
                        available.add(scaleLine(item, sentQty, forDispatch = true, keepDelivered = false, keepNotStock = false))
                    }
                    if (remQty > 0.0001) {
                        duplicate.add(scaleLine(item, remQty, forDispatch = false, keepDelivered = false, keepNotStock = false))
                    }
                }
                isItemDelivered(item) -> {
                    available.add(scaleLine(item, item.quantity, forDispatch = false, keepDelivered = true, keepNotStock = false))
                }
                isItemDispatched(item) -> {
                    available.add(scaleLine(item, item.quantity, forDispatch = true, keepDelivered = false, keepNotStock = false))
                }
                isItemNotStock(item) -> {
                    duplicate.add(scaleLine(item, item.quantity, forDispatch = false, keepDelivered = false, keepNotStock = true))
                }
                treatPlainPendingAsAvailable -> {
                    available.add(scaleLine(item, item.quantity, forDispatch = true, keepDelivered = false, keepNotStock = false))
                }
                else -> {
                    duplicate.add(scaleLine(item, item.quantity, forDispatch = false, keepDelivered = false, keepNotStock = false))
                }
            }
        }

        if (available.isEmpty() || duplicate.isEmpty()) return null
        return OrderSplitPlan(
            availableDispatchItems = available,
            duplicatePendingItems = duplicate
        )
    }

    /**
     * Builds an explicit whole-order split plan where the user specifies per-item dispatch quantity
     * (Full Dispatch, Partial/Less Qty, Full Pending, or Not Stock) across ALL items at once.
     * - All dispatched quantities stay together in the Dispatched order (ready for Delivery Boy).
     * - All remaining Pending / Less / Not Stock quantities move together into ONE duplicate order.
     */
    fun buildCustomSplitPlan(selections: List<OrderItemSplitSelection>): OrderSplitPlan? {
        if (isEstimate() || items.isEmpty()) return null
        val byIndex = selections.associateBy { it.itemIndex }
        val available = mutableListOf<OrderLineItem>()
        val duplicate = mutableListOf<OrderLineItem>()

        fun scaleLine(
            item: OrderLineItem,
            targetQty: Double,
            forDispatch: Boolean,
            keepNotStock: Boolean
        ): OrderLineItem {
            val origQty = maxOf(0.0001, item.quantity)
            val safeQty = maxOf(0.0, targetQty)
            val ratio = (safeQty / origQty).coerceIn(0.0, 1.0)
            val gross = safeQty * item.unitPrice
            val discPct = item.resolvedDiscountPercent()
            val discAmt = if (item.discountAmount > 0.0 && discPct <= 0.0) {
                (item.discountAmount * ratio).coerceIn(0.0, gross)
            } else {
                (gross * discPct) / 100.0
            }
            val lineNet = maxOf(0.0, gross - discAmt)
            val gstPct = effectiveItemGstPercent(item)
            val gstAmt = (lineNet * gstPct) / 100.0
            return item.copy(
                quantity = safeQty,
                discountPercent = discPct,
                discountAmount = discAmt,
                lineTotal = lineNet,
                gstPercent = gstPct,
                gstAmount = gstAmt,
                delivered = false,
                deliveredQty = 0.0,
                dispatched = forDispatch,
                notStock = keepNotStock
            )
        }

        items.forEachIndexed { idx, item ->
            if (isItemCancelled(item)) return@forEachIndexed
            val safeTotal = maxOf(0.0, item.quantity)
            if (safeTotal <= 0.0001) return@forEachIndexed
            val sel = byIndex[idx]
            val dispatchQty = (sel?.dispatchQty ?: 0.0).coerceIn(0.0, safeTotal)
            val remQty = maxOf(0.0, safeTotal - dispatchQty)
            val markRemNotStock = sel?.markRemainingNotStock ?: isItemNotStock(item)

            if (dispatchQty > 0.0001) {
                available.add(
                    scaleLine(
                        item = item,
                        targetQty = dispatchQty,
                        forDispatch = true,
                        keepNotStock = false
                    )
                )
            }
            if (remQty > 0.0001) {
                duplicate.add(
                    scaleLine(
                        item = item,
                        targetQty = remQty,
                        forDispatch = false,
                        keepNotStock = markRemNotStock
                    )
                )
            }
        }

        if (available.isEmpty() || duplicate.isEmpty()) return null
        return OrderSplitPlan(
            availableDispatchItems = available,
            duplicatePendingItems = duplicate
        )
    }

    fun toFirestoreCreateMap(
        uid: String,
        creatorName: String,
        resolvedOrderNumber: String,
        normalizedItems: List<OrderLineItem> = items
    ): Map<String, Any> = buildMap {
        put("createdByUid", uid)
        put("createdByName", creatorName.trim().take(120))
        put("orderNumber", resolvedOrderNumber.trim().take(40))
        put("documentType", resolvedDocumentType().name)
        put("partyId", partyId.trim())
        put("partyName", partyName.trim().take(120))
        put("partyMobile", partyMobile.trim().take(20))
        put("partyGstOrAddress", partyGstOrAddress.trim().take(300))
        put("orderLocation", orderLocation.trim().take(160))
        put("transportName", transportName.trim().take(120))
        put("orderDateMillis", maxOf(1L, orderDateMillis))
        put("status", resolvedStatus().name)
        val effectiveFirmId = resolvedFirmId().ifBlank { resolvedFirm().id }
        put(
            "items",
            normalizedItems.take(50).mapIndexed { idx, li ->
                li.toFirestoreMap(if (idx == 0) effectiveFirmId else "")
            }
        )
        put("subtotal", subtotal.coerceIn(0.0, 1_000_000_000.0))
        put("taxPercent", taxPercent.coerceIn(0.0, 100.0))
        put("taxAmount", taxAmount.coerceIn(0.0, 1_000_000_000.0))
        put("gstInclusive", false)
        put("discountAmount", discountAmount.coerceIn(0.0, 1_000_000_000.0))
        put("grandTotal", grandTotal.coerceIn(0.0, 1_000_000_000.0))
        put("advancePaid", advancePaid.coerceIn(0.0, 1_000_000_000.0))
        put("notes", notes.trim().take(500))
        val (safePrimaryPhoto, safePhotoList) = OrderPhotoHelper.fitPhotosForFirestore(allPhotosBase64())
        put("photoBase64", safePrimaryPhoto)
        put("photoBase64List", safePhotoList)
        put("deliveryBoyId", deliveryBoyId.trim().lowercase(Locale.ROOT).take(128))
        put("deliveryBoyName", deliveryBoyName.trim().take(120))
        put("deliveryBoyPhone", deliveryBoyPhone.trim().take(20))
        put("deliveryAssignmentStatus", deliveryAssignmentStatus.trim().uppercase(Locale.ROOT).take(30))
        put("deliveryAssignedAtMillis", maxOf(0L, deliveryAssignedAtMillis))
        put("deliveryNotes", deliveryNotes.trim().take(1500))
        if (effectiveFirmId.isNotBlank()) {
            put("firmId", effectiveFirmId.take(64))
        }
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    companion object {
        const val DELIVERED_ORDER_ARCHIVE_DELAY_MS: Long = 24L * 60L * 60L * 1000L

        private fun asString(raw: Any?, fallback: String = ""): String = when (raw) {
            is String -> raw
            is Number -> raw.toString()
            is Boolean -> raw.toString()
            else -> fallback
        }

        private fun asDouble(raw: Any?, fallback: Double = 0.0): Double = when (raw) {
            is Number -> raw.toDouble().takeIf { !it.isNaN() && !it.isInfinite() } ?: fallback
            is String -> raw.trim().toDoubleOrNull()?.takeIf { !it.isNaN() && !it.isInfinite() } ?: fallback
            else -> fallback
        }

        private fun asLong(raw: Any?, fallback: Long = 0L): Long = when (raw) {
            is Timestamp -> raw.toDate().time
            is Date -> raw.time
            is Number -> raw.toLong()
            is String -> raw.trim().toLongOrNull() ?: raw.trim().toDoubleOrNull()?.toLong() ?: fallback
            else -> fallback
        }

        private fun asBool(raw: Any?, fallback: Boolean = false): Boolean = when (raw) {
            is Boolean -> raw
            is Number -> raw.toInt() != 0
            is String -> when (raw.trim().lowercase(Locale.ROOT)) {
                "true", "1", "yes" -> true
                "false", "0", "no" -> false
                else -> fallback
            }
            else -> fallback
        }

        private fun asTimestamp(raw: Any?): Timestamp? = when (raw) {
            is Timestamp -> raw
            is Date -> Timestamp(raw)
            is Number -> raw.toLong().takeIf { it > 0L }?.let { Timestamp(Date(it)) }
            is Map<*, *> -> {
                val secs = asLong(raw["seconds"] ?: raw["_seconds"], -1L)
                val nanos = asLong(raw["nanoseconds"] ?: raw["_nanoseconds"], 0L).toInt().coerceIn(0, 999_999_999)
                if (secs >= 0L) Timestamp(secs, nanos) else null
            }
            else -> null
        }

        private fun parseLineItem(raw: Any?): OrderLineItem? {
            val m = raw as? Map<*, *> ?: return null
            val qty = asDouble(m["quantity"], 1.0).coerceAtLeast(0.0)
            val price = asDouble(m["unitPrice"], 0.0).coerceAtLeast(0.0)
            val lineTotal = asDouble(m["lineTotal"], qty * price).coerceAtLeast(0.0)
            return OrderLineItem(
                productId = asString(m["productId"]),
                productName = asString(m["productName"]),
                sku = asString(m["sku"]),
                description = asString(m["description"]),
                unit = asString(m["unit"], "Pcs").ifBlank { "Pcs" },
                quantity = qty,
                unitPrice = price,
                discountPercent = asDouble(m["discountPercent"], 0.0),
                discountAmount = asDouble(m["discountAmount"], 0.0),
                gstPercent = asDouble(m["gstPercent"], 0.0),
                gstAmount = asDouble(m["gstAmount"], 0.0),
                lineTotal = lineTotal,
                delivered = asBool(m["delivered"], false),
                deliveredQty = asDouble(m["deliveredQty"] ?: m["delivered_qty"], 0.0),
                dispatched = asBool(m["dispatched"], false),
                notStock = asBool(m["notStock"], false),
                dispatchedAtMillis = asLong(m["dispatchedAtMillis"] ?: m["dispatched_at_millis"], 0L),
                returned = asBool(m["returned"], false),
                returnedQty = asDouble(m["returnedQty"] ?: m["returned_qty"], 0.0),
                returnReason = asString(m["returnReason"] ?: m["return_reason"]),
                trashed = asBool(m["trashed"], false),
                trashedQty = asDouble(m["trashedQty"] ?: m["trashed_qty"], 0.0),
                trashedAtMillis = asLong(m["trashedAtMillis"] ?: m["trashed_at_millis"], 0L),
                cancelled = asBool(m["cancelled"], false),
                firmId = asString(m["firmId"] ?: m["firm_id"]).trim()
            )
        }

        /**
         * Crash-proof parser for Firestore `/orders/{id}` documents.
         * Tries standard Firestore deserialization first, and falls back to defensive manual
         * field-by-field parsing so legacy or schema-drifted old orders NEVER crash the
         * real-time listener or get silently skipped.
         */
        fun fromFirestoreDocument(doc: DocumentSnapshot): Order? {
            if (!doc.exists()) return null
            val direct = try {
                doc.toObject(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } catch (_: Exception) {
                null
            }
            if (direct != null) {
                val ensuredId = direct.id.ifBlank { doc.id }
                val ensuredFirm = direct.firmId.trim().ifBlank {
                    direct.items.firstOrNull { it.firmId.isNotBlank() }?.firmId?.trim().orEmpty()
                }
                return if (ensuredId != direct.id || ensuredFirm != direct.firmId) {
                    direct.copy(id = ensuredId, firmId = ensuredFirm)
                } else {
                    direct
                }
            }

            val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
            val rawItems = data["items"] as? List<*>
            val parsedItems = rawItems?.mapNotNull { parseLineItem(it) }.orEmpty()
            val rawPhotos = (data["photoBase64List"] as? List<*>)
                ?.mapNotNull { asString(it).takeIf(String::isNotBlank) }
                .orEmpty()
            val primaryPhoto = asString(data["photoBase64"])
            val mergedPhotos = if (rawPhotos.isNotEmpty()) rawPhotos else listOfNotNull(primaryPhoto.takeIf(String::isNotBlank))
            val createdTs = asTimestamp(data["createdAt"])
            val updatedTs = asTimestamp(data["updatedAt"]) ?: createdTs
            val orderDateMs = asLong(data["orderDateMillis"], 0L).takeIf { it > 0L }
                ?: createdTs?.toDate()?.time
                ?: updatedTs?.toDate()?.time
                ?: 0L
            val topFirmId = asString(data["firmId"]).trim().ifBlank {
                parsedItems.firstOrNull { it.firmId.isNotBlank() }?.firmId?.trim().orEmpty()
            }
            return Order(
                id = doc.id,
                createdByUid = asString(data["createdByUid"]),
                createdByName = asString(data["createdByName"]),
                orderNumber = asString(data["orderNumber"]).ifBlank { doc.id.take(24) },
                documentType = asString(data["documentType"], OrderDocumentType.ORDER.name).ifBlank { OrderDocumentType.ORDER.name },
                partyId = asString(data["partyId"]),
                partyName = asString(data["partyName"]),
                partyMobile = asString(data["partyMobile"]),
                partyGstOrAddress = asString(data["partyGstOrAddress"]),
                orderLocation = asString(data["orderLocation"]),
                transportName = asString(data["transportName"]),
                orderDateMillis = orderDateMs,
                status = asString(data["status"], OrderStatus.PENDING.name).ifBlank { OrderStatus.PENDING.name },
                items = parsedItems,
                subtotal = asDouble(data["subtotal"], parsedItems.sumOf { it.lineTotal }),
                taxPercent = asDouble(data["taxPercent"], 0.0),
                taxAmount = asDouble(data["taxAmount"], 0.0),
                gstInclusive = asBool(data["gstInclusive"], false),
                discountAmount = asDouble(data["discountAmount"], 0.0),
                grandTotal = asDouble(data["grandTotal"], parsedItems.sumOf { it.totalWithGst() }),
                advancePaid = asDouble(data["advancePaid"], 0.0),
                notes = asString(data["notes"]),
                photoBase64 = primaryPhoto.ifBlank { mergedPhotos.firstOrNull().orEmpty() },
                photoBase64List = mergedPhotos,
                deliveryBoyId = asString(data["deliveryBoyId"]),
                deliveryBoyName = asString(data["deliveryBoyName"]),
                deliveryBoyPhone = asString(data["deliveryBoyPhone"]),
                deliveryAssignmentStatus = asString(data["deliveryAssignmentStatus"]),
                deliveryAssignedAtMillis = asLong(data["deliveryAssignedAtMillis"], 0L),
                deliveryNotes = asString(data["deliveryNotes"]),
                firmId = topFirmId,
                createdAt = createdTs,
                updatedAt = updatedTs
            )
        }
    }
}

data class EstimateWarehouseItemSelection(
    val itemIndex: Int,
    val dispatchQty: Double,
    val warehouseGroup: OrderLocationGroup
)

data class EstimateWarehouseSplitResult(
    val createdOrders: List<Order>,
    val remainingEstimate: Order?
)

