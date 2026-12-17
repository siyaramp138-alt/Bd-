package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.viewmodel.BdEntUiState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class DayItemAnalyticsRow(
    val itemName: String,
    val unit: String,
    val orderCount: Int,
    val totalQty: Double,
    val deliveredQty: Double,
    val pendingQty: Double,
    val totalAmount: Double
)

data class DayLocationAnalyticsRow(
    val groupLabel: String,
    val orderCount: Int,
    val pendingOrderCount: Int,
    val pendingItemCount: Int,
    val totalAmount: Double
)

data class DayStaffAnalyticsRow(
    val staffName: String,
    val orderCount: Int,
    val piCount: Int,
    val deliveryNoteCount: Int,
    val estimateCount: Int,
    val deliveredCount: Int,
    val pendingItemCount: Int,
    val partiesAdded: Int,
    val totalValue: Double
)

data class DayGodownPendingReport(
    val group: OrderLocationGroup?,
    val godownLabel: String,
    val isWarehouseGodown: Boolean,
    val pendingOrders: List<Order>,
    val pendingItems: List<PendingOrderItem>,
    val pendingItemSummary: List<DayItemAnalyticsRow>,
    val totalPendingOrdersValue: Double,
    val totalPendingItemsValue: Double
)

enum class DayAnalystPeriodMode {
    DATE,
    MONTH,
    YEAR
}

data class DayStaffWorkingDetail(
    val staffName: String,
    val ordersPlaced: List<Order>,
    val pisCreated: List<Order>,
    val estimatesCreated: List<Order>,
    val deliveriesDone: List<Order>,
    val deletedEntries: List<DeletedEntry>,
    val partiesAdded: List<Party>
) {
    val pendingCount: Int get() = ordersPlaced.count { !it.isCancelled() && !it.isDeliveredOrderRecord() && (it.resolvedStatus() == OrderStatus.PENDING || it.strictPendingItemCount() > 0) }
    val dispatchedCount: Int get() = ordersPlaced.count { !it.isCancelled() && !it.isDeliveredOrderRecord() && (it.resolvedStatus() == OrderStatus.DISPATCHED || it.dispatchedItemCount() > 0) }
    val deliveredCount: Int get() = ordersPlaced.count { !it.isCancelled() && it.hasDeliveredPortion() }
    val notStockCount: Int get() = ordersPlaced.count { !it.isCancelled() && !it.isDeliveredOrderRecord() && (it.resolvedStatus() == OrderStatus.NOT_STOCK || it.notStockItemCount() > 0) }
    val totalWorkingEntries: Int get() = ordersPlaced.size + pisCreated.size + estimatesCreated.size + deliveriesDone.size + deletedEntries.size
}

data class DayGodownFullReport(
    val group: OrderLocationGroup?,
    val godownLabel: String,
    val isWarehouseGodown: Boolean,
    val pendingOrders: List<Order>,
    val dispatchedOrders: List<Order>,
    val deliveredOrders: List<Order>,
    val notStockOrders: List<Order>,
    val pendingItems: List<PendingOrderItem>,
    val pendingItemSummary: List<DayItemAnalyticsRow>
) {
    val totalCount: Int get() = pendingOrders.size + dispatchedOrders.size + deliveredOrders.size + notStockOrders.size
}

data class DayAnalystReportData(
    val periodMode: DayAnalystPeriodMode = DayAnalystPeriodMode.DATE,
    val year: Int,
    val month0: Int,
    val dayOfMonth: Int,
    val dateLabel: String,
    val dateFileTag: String,
    val allDayOrders: List<Order>,
    val saleOrders: List<Order>,
    val purchaseOrders: List<Order>,
    val deliveryNotes: List<Order>,
    val estimates: List<Order>,
    val dayTrackableOrders: List<Order>,
    val dayPendingOrders: List<Order>,
    val dayDispatchedOrders: List<Order>,
    val dayDeliveredOrders: List<Order>,
    val dayNotStockOrders: List<Order> = emptyList(),
    val dayPendingItems: List<PendingOrderItem>,
    val dayDeliveredItemsCount: Int,
    val dayTotalItemsOrderedCount: Int,
    val allActivePendingOrders: List<Order>,
    val allActiveDispatchedOrders: List<Order> = emptyList(),
    val allActiveNotStockOrders: List<Order> = emptyList(),
    val allActivePendingItems: List<PendingOrderItem>,
    val daySalesValue: Double,
    val dayEstimateValue: Double,
    val dayPendingValue: Double,
    val allActivePendingValue: Double,
    val dayPayments: List<Payment>,
    val dayPaymentsTotal: Double,
    val paymentModeTotals: Map<PaymentMode, Double>,
    val dayPartiesAdded: List<Party>,
    val dayProductsAdded: List<Product>,
    val dayStockMovements: List<StockMovement>,
    val itemAnalytics: List<DayItemAnalyticsRow>,
    val activePendingItemSummary: List<DayItemAnalyticsRow>,
    val dayPendingItemSummary: List<DayItemAnalyticsRow>,
    val locationBreakdown: List<DayLocationAnalyticsRow>,
    val activeGodownPendingReports: List<DayGodownPendingReport>,
    val dayGodownPendingReports: List<DayGodownPendingReport>,
    val godownFullReports: List<DayGodownFullReport> = emptyList(),
    val staffBreakdown: List<DayStaffAnalyticsRow>,
    val staffWorkingDetails: List<DayStaffWorkingDetail> = emptyList(),
    val periodDeletedEntries: List<DeletedEntry> = emptyList(),
    val parties: List<Party> = emptyList()
)

object DayAnalystExportHelper {

    private const val UTF8_BOM = "\uFEFF"

    fun dayBoundsMillis(year: Int, month0: Int, dayOfMonth: Int): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            set(year, month0, dayOfMonth, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = Calendar.getInstance().apply {
            set(year, month0, dayOfMonth, 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return start.timeInMillis to end.timeInMillis
    }

    fun periodBoundsMillis(
        mode: DayAnalystPeriodMode,
        year: Int,
        month0: Int,
        dayOfMonth: Int
    ): Pair<Long, Long> {
        return when (mode) {
            DayAnalystPeriodMode.DATE -> dayBoundsMillis(year, month0, dayOfMonth)
            DayAnalystPeriodMode.MONTH -> {
                val start = Calendar.getInstance().apply {
                    set(year, month0, 1, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val end = Calendar.getInstance().apply {
                    set(year, month0, 1, 23, 59, 59)
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                    set(Calendar.MILLISECOND, 999)
                }
                start.timeInMillis to end.timeInMillis
            }
            DayAnalystPeriodMode.YEAR -> {
                val start = Calendar.getInstance().apply {
                    set(year, Calendar.JANUARY, 1, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val end = Calendar.getInstance().apply {
                    set(year, Calendar.DECEMBER, 31, 23, 59, 59)
                    set(Calendar.MILLISECOND, 999)
                }
                start.timeInMillis to end.timeInMillis
            }
        }
    }

    private fun effectiveOrderMillis(order: Order): Long =
        if (order.orderDateMillis > 0L) order.orderDateMillis else (order.createdAt?.toDate()?.time ?: 0L)

    private fun effectivePaymentMillis(payment: Payment): Long =
        if (payment.paymentDateMillis > 0L) payment.paymentDateMillis else (payment.createdAt?.toDate()?.time ?: 0L)

    fun buildReportData(
        state: BdEntUiState.Ready,
        year: Int,
        month0: Int,
        dayOfMonth: Int,
        isAdmin: Boolean,
        displayLocale: Locale = Locale.ENGLISH,
        periodMode: DayAnalystPeriodMode = DayAnalystPeriodMode.DATE,
        deletedEntries: List<DeletedEntry> = emptyList()
    ): DayAnalystReportData {
        val (startMs, endMs) = periodBoundsMillis(periodMode, year, month0, dayOfMonth)
        val cal = Calendar.getInstance().apply { set(year, month0, dayOfMonth.coerceIn(1, 28)) }
        val dateLabel = when (periodMode) {
            DayAnalystPeriodMode.DATE -> SimpleDateFormat("EEE, dd MMM yyyy", displayLocale).format(
                Calendar.getInstance().apply { set(year, month0, dayOfMonth) }.time
            )
            DayAnalystPeriodMode.MONTH -> SimpleDateFormat("MMMM yyyy", displayLocale).format(cal.time)
            DayAnalystPeriodMode.YEAR -> "Year $year"
        }
        val dateFileTag = when (periodMode) {
            DayAnalystPeriodMode.DATE -> SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(
                Calendar.getInstance().apply { set(year, month0, dayOfMonth) }.time
            )
            DayAnalystPeriodMode.MONTH -> SimpleDateFormat("yyyy-MM", Locale.ENGLISH).format(cal.time)
            DayAnalystPeriodMode.YEAR -> "$year"
        }

        val allDayOrders = state.orders
            .filter { effectiveOrderMillis(it) in startMs..endMs }
            .sortedByDescending { effectiveOrderMillis(it) }

        val saleOrders = allDayOrders.filter { it.isSaleOrder() }
        val purchaseOrders = allDayOrders.filter { it.isPurchaseOrder() }
        val deliveryNotes = allDayOrders.filter { it.isDeliveryNote() }
        val estimates = allDayOrders.filter { it.isEstimate() }
        val dayConfirmedOrders = allDayOrders.filterNot { it.isEstimate() || it.isPurchaseOrder() }
        val dayTrackable = dayConfirmedOrders

        val dayPendingOrders = dayConfirmedOrders.filter {
            !it.isCancelled() && !it.isDeliveredOrderRecord() && (it.resolvedStatus() == OrderStatus.PENDING || it.strictPendingItemCount() > 0)
        }
        val dayDispatchedOrders = dayConfirmedOrders.filter {
            !it.isCancelled() && !it.isDeliveredOrderRecord() && (it.resolvedStatus() == OrderStatus.DISPATCHED || it.dispatchedItemCount() > 0)
        }
        val dayNotStockOrders = dayConfirmedOrders.filter {
            !it.isCancelled() && !it.isDeliveredOrderRecord() && (it.resolvedStatus() == OrderStatus.NOT_STOCK || it.notStockItemCount() > 0)
        }
        // Delivered orders / portions whose delivery date falls inside the selected Date / Month / Year
        val dayDeliveredOrders = state.orders
            .filter { !it.isEstimate() && !it.isPurchaseOrder() && !it.isCancelled() && it.hasDeliveredPortion() }
            .filter { it.deliveredPortionTimestampMillis() in startMs..endMs }
            .sortedByDescending { it.deliveredPortionTimestampMillis() }

        val dayPendingItems = dayConfirmedOrders.flatMap { order ->
            order.pendingItemsWithIndex().map { (idx, item) ->
                PendingOrderItem(order = order, itemIndex = idx, item = item)
            }
        }
        val dayDeliveredItemsCount = dayDeliveredOrders.sumOf { it.deliveredPortionItemCount() }
        val dayTotalItemsOrderedCount = dayConfirmedOrders.sumOf { it.items.size }

        // All active backlogs across all dates (confirmed orders only)
        val allConfirmedAcrossAllDates = state.orders.filterNot { it.isEstimate() || it.isPurchaseOrder() || it.isCancelled() }
        val allActivePendingOrders = allConfirmedAcrossAllDates
            .filter { !it.isDeliveredOrderRecord() && (it.resolvedStatus() == OrderStatus.PENDING || it.strictPendingItemCount() > 0) }
            .sortedByDescending { effectiveOrderMillis(it) }
        val allActiveDispatchedOrders = allConfirmedAcrossAllDates
            .filter { !it.isDeliveredOrderRecord() && (it.resolvedStatus() == OrderStatus.DISPATCHED || it.dispatchedItemCount() > 0) }
            .sortedByDescending { effectiveOrderMillis(it) }
        val allActiveNotStockOrders = allConfirmedAcrossAllDates
            .filter { !it.isDeliveredOrderRecord() && (it.resolvedStatus() == OrderStatus.NOT_STOCK || it.notStockItemCount() > 0) }
            .sortedByDescending { effectiveOrderMillis(it) }
        val allActivePendingItems = allConfirmedAcrossAllDates
            .filter { !it.isDeliveredOrderRecord() }
            .flatMap { order ->
                order.pendingItemsWithIndex().map { (idx, item) ->
                    PendingOrderItem(order = order, itemIndex = idx, item = item)
                }
            }

        val dayPayments = state.payments
            .filter { effectivePaymentMillis(it) in startMs..endMs }
            .sortedByDescending { effectivePaymentMillis(it) }
        val dayPaymentsTotal = dayPayments.sumOf { it.amount }
        val paymentModeTotals = PaymentMode.entries.associateWith { mode ->
            dayPayments.filter { it.resolvedMode() == mode }.sumOf { it.amount }
        }.filterValues { it > 0.0 }

        val dayPartiesAdded = state.parties.filter { (it.createdAt?.toDate()?.time ?: 0L) in startMs..endMs }
        val dayProductsAdded = state.products.filter { (it.createdAt?.toDate()?.time ?: 0L) in startMs..endMs }
        val dayStockMovements = state.stockMovements.filter { (it.createdAt?.toDate()?.time ?: 0L) in startMs..endMs }
        val periodDeletedEntries = deletedEntries
            .filter { it.effectiveDeletedMillis() in startMs..endMs }
            .sortedByDescending { it.effectiveDeletedMillis() }

        // Item-wise day breakdown across today's confirmed orders
        val itemAnalytics = buildItemAnalytics(dayConfirmedOrders)
        val activePendingItemSummary = buildPendingItemSummary(allActivePendingItems)
        val dayPendingItemSummary = buildPendingItemSummary(dayPendingItems)

        // Godown / Warehouse-wise pending orders & pending items breakdown
        val activeGodownPendingReports = buildGodownPendingReports(
            pendingOrders = allActivePendingOrders,
            pendingItems = allActivePendingItems
        )
        val dayGodownPendingReports = buildGodownPendingReports(
            pendingOrders = dayPendingOrders,
            pendingItems = dayPendingItems
        )

        // Complete Godown-wise status breakdown (Pending, Dispatched, Delivered, Not Stock)
        val godownFullReports = buildGodownFullReports(
            pendingOrders = dayPendingOrders,
            dispatchedOrders = dayDispatchedOrders,
            deliveredOrders = dayDeliveredOrders,
            notStockOrders = dayNotStockOrders,
            pendingItems = dayPendingItems
        )

        // Location-group breakdown for period's orders
        val locationBreakdown = buildList {
            OrderLocationGroup.entries.forEach { group ->
                val grpOrders = dayConfirmedOrders.filter { it.resolvedLocationGroup() == group }
                if (grpOrders.isNotEmpty()) {
                    add(
                        DayLocationAnalyticsRow(
                            groupLabel = group.label,
                            orderCount = grpOrders.size,
                            pendingOrderCount = grpOrders.count { !it.isCancelled() && !it.isDeliveredOrderRecord() && (it.resolvedStatus() == OrderStatus.PENDING || it.strictPendingItemCount() > 0) },
                            pendingItemCount = grpOrders.sumOf { it.pendingItemCount() },
                            totalAmount = grpOrders.sumOf { it.grandTotal }
                        )
                    )
                }
            }
            val otherOrders = dayConfirmedOrders.filter { it.resolvedLocationGroup() == null }
            if (otherOrders.isNotEmpty()) {
                add(
                    DayLocationAnalyticsRow(
                        groupLabel = "Other / Unassigned",
                        orderCount = otherOrders.size,
                        pendingOrderCount = otherOrders.count { !it.isCancelled() && !it.isDeliveredOrderRecord() && (it.resolvedStatus() == OrderStatus.PENDING || it.strictPendingItemCount() > 0) },
                        pendingItemCount = otherOrders.sumOf { it.pendingItemCount() },
                        totalAmount = otherOrders.sumOf { it.grandTotal }
                    )
                )
            }
        }

        // Full Staff Working Breakdown (Orders, PIs, Estimates, Deliveries Done, Deleted Entries, Parties Added)
        val staffWorkingDetails = if (!isAdmin) {
            emptyList()
        } else {
            val canonicalNameByKey = linkedMapOf<String, String>()
            fun registerName(raw: String): String {
                val clean = raw.trim().ifBlank { "Staff" }
                val key = clean.lowercase(Locale.ROOT)
                return canonicalNameByKey.getOrPut(key) { clean }
            }
            allDayOrders.forEach { registerName(it.createdByName) }
            dayDeliveredOrders.forEach { if (it.deliveryBoyName.isNotBlank()) registerName(it.deliveryBoyName) }
            periodDeletedEntries.forEach { registerName(it.deletedByName.ifBlank { it.deletedByEmail }) }
            dayPartiesAdded.forEach { registerName(it.createdByName) }

            canonicalNameByKey.entries.map { (key, displayName) ->
                val sAll = allDayOrders.filter { it.createdByName.trim().ifBlank { "Staff" }.lowercase(Locale.ROOT) == key }
                val sConfirmed = sAll.filterNot { it.isEstimate() || it.isPurchaseOrder() }
                val sPis = sAll.filter { it.isPurchaseOrder() }
                val sEst = sAll.filter { it.isEstimate() }
                val sDeliveredBy = dayDeliveredOrders.filter {
                    it.deliveryBoyName.trim().lowercase(Locale.ROOT) == key
                }
                val sDeleted = periodDeletedEntries.filter {
                    it.deletedByName.trim().ifBlank { it.deletedByEmail.trim() }.ifBlank { "Staff" }.lowercase(Locale.ROOT) == key
                }
                val sParties = dayPartiesAdded.filter {
                    it.createdByName.trim().ifBlank { "Staff" }.lowercase(Locale.ROOT) == key
                }
                DayStaffWorkingDetail(
                    staffName = displayName,
                    ordersPlaced = sConfirmed,
                    pisCreated = sPis,
                    estimatesCreated = sEst,
                    deliveriesDone = sDeliveredBy,
                    deletedEntries = sDeleted,
                    partiesAdded = sParties
                )
            }.filter { it.totalWorkingEntries > 0 || it.partiesAdded.isNotEmpty() }
                .sortedByDescending { it.totalWorkingEntries }
        }

        val staffBreakdown = staffWorkingDetails.map { d ->
            DayStaffAnalyticsRow(
                staffName = d.staffName,
                orderCount = d.ordersPlaced.size,
                piCount = d.pisCreated.size,
                deliveryNoteCount = d.ordersPlaced.count { it.isDeliveryNote() },
                estimateCount = d.estimatesCreated.size,
                deliveredCount = d.deliveredCount + d.deliveriesDone.size,
                pendingItemCount = d.ordersPlaced.sumOf { it.pendingItemCount() },
                partiesAdded = d.partiesAdded.size,
                totalValue = d.ordersPlaced.sumOf { it.grandTotal } + d.pisCreated.sumOf { it.grandTotal }
            )
        }

        return DayAnalystReportData(
            periodMode = periodMode,
            year = year,
            month0 = month0,
            dayOfMonth = dayOfMonth,
            dateLabel = dateLabel,
            dateFileTag = dateFileTag,
            allDayOrders = allDayOrders,
            saleOrders = saleOrders,
            purchaseOrders = purchaseOrders,
            deliveryNotes = deliveryNotes,
            estimates = estimates,
            dayTrackableOrders = dayTrackable,
            dayPendingOrders = dayPendingOrders,
            dayDispatchedOrders = dayDispatchedOrders,
            dayDeliveredOrders = dayDeliveredOrders,
            dayNotStockOrders = dayNotStockOrders,
            dayPendingItems = dayPendingItems,
            dayDeliveredItemsCount = dayDeliveredItemsCount,
            dayTotalItemsOrderedCount = dayTotalItemsOrderedCount,
            allActivePendingOrders = allActivePendingOrders,
            allActiveDispatchedOrders = allActiveDispatchedOrders,
            allActiveNotStockOrders = allActiveNotStockOrders,
            allActivePendingItems = allActivePendingItems,
            daySalesValue = dayConfirmedOrders.sumOf { it.grandTotal },
            dayEstimateValue = estimates.sumOf { it.grandTotal },
            dayPendingValue = dayPendingOrders.sumOf { it.grandTotal },
            allActivePendingValue = allActivePendingOrders.sumOf { it.grandTotal },
            dayPayments = dayPayments,
            dayPaymentsTotal = dayPaymentsTotal,
            paymentModeTotals = paymentModeTotals,
            dayPartiesAdded = dayPartiesAdded,
            dayProductsAdded = dayProductsAdded,
            dayStockMovements = dayStockMovements,
            itemAnalytics = itemAnalytics,
            activePendingItemSummary = activePendingItemSummary,
            dayPendingItemSummary = dayPendingItemSummary,
            locationBreakdown = locationBreakdown,
            activeGodownPendingReports = activeGodownPendingReports,
            dayGodownPendingReports = dayGodownPendingReports,
            godownFullReports = godownFullReports,
            staffBreakdown = staffBreakdown,
            staffWorkingDetails = staffWorkingDetails,
            periodDeletedEntries = periodDeletedEntries,
            parties = state.parties
        )
    }

    private fun buildGodownFullReports(
        pendingOrders: List<Order>,
        dispatchedOrders: List<Order>,
        deliveredOrders: List<Order>,
        notStockOrders: List<Order>,
        pendingItems: List<PendingOrderItem>
    ): List<DayGodownFullReport> {
        val result = mutableListOf<DayGodownFullReport>()
        OrderLocationGroup.entries.forEach { group ->
            val p = pendingOrders.filter { it.resolvedLocationGroup() == group }
            val d = dispatchedOrders.filter { it.resolvedLocationGroup() == group }
            val dv = deliveredOrders.filter { it.resolvedLocationGroup() == group }
            val ns = notStockOrders.filter { it.resolvedLocationGroup() == group }
            val pi = pendingItems.filter { it.order.resolvedLocationGroup() == group }
            if (p.isNotEmpty() || d.isNotEmpty() || dv.isNotEmpty() || ns.isNotEmpty()) {
                result.add(
                    DayGodownFullReport(
                        group = group,
                        godownLabel = group.label,
                        isWarehouseGodown = group == OrderLocationGroup.LOCAL_INDORE || group == OrderLocationGroup.OUT_OF_INDORE,
                        pendingOrders = p,
                        dispatchedOrders = d,
                        deliveredOrders = dv,
                        notStockOrders = ns,
                        pendingItems = pi,
                        pendingItemSummary = buildPendingItemSummary(pi)
                    )
                )
            }
        }
        val op = pendingOrders.filter { it.resolvedLocationGroup() == null }
        val od = dispatchedOrders.filter { it.resolvedLocationGroup() == null }
        val odv = deliveredOrders.filter { it.resolvedLocationGroup() == null }
        val ons = notStockOrders.filter { it.resolvedLocationGroup() == null }
        val opi = pendingItems.filter { it.order.resolvedLocationGroup() == null }
        if (op.isNotEmpty() || od.isNotEmpty() || odv.isNotEmpty() || ons.isNotEmpty()) {
            result.add(
                DayGodownFullReport(
                    group = null,
                    godownLabel = "Other / Unassigned Godown",
                    isWarehouseGodown = false,
                    pendingOrders = op,
                    dispatchedOrders = od,
                    deliveredOrders = odv,
                    notStockOrders = ons,
                    pendingItems = opi,
                    pendingItemSummary = buildPendingItemSummary(opi)
                )
            )
        }
        return result
    }

    private fun buildItemAnalytics(orders: List<Order>): List<DayItemAnalyticsRow> {
        data class Acc(
            val displayName: String,
            val unit: String,
            val orderIds: MutableSet<String> = mutableSetOf(),
            var totalQty: Double = 0.0,
            var deliveredQty: Double = 0.0,
            var pendingQty: Double = 0.0,
            var totalAmount: Double = 0.0
        )

        val map = linkedMapOf<String, Acc>()
        orders.forEach { order ->
            val orderFullyDelivered = order.resolvedStatus() == OrderStatus.DELIVERED
            order.items.forEach { line ->
                val cleanName = line.productName.trim().ifBlank { "Unnamed Item" }
                val key = cleanName.lowercase(Locale.ROOT)
                val acc = map.getOrPut(key) { Acc(displayName = cleanName, unit = line.unit.ifBlank { "Pcs" }) }
                acc.orderIds.add(order.id)
                acc.totalQty += line.quantity
                if (orderFullyDelivered || line.delivered) {
                    acc.deliveredQty += line.quantity
                } else {
                    acc.pendingQty += line.quantity
                }
                acc.totalAmount += line.lineTotal
            }
        }
        return map.values.map { acc ->
            DayItemAnalyticsRow(
                itemName = acc.displayName,
                unit = acc.unit,
                orderCount = acc.orderIds.size,
                totalQty = acc.totalQty,
                deliveredQty = acc.deliveredQty,
                pendingQty = acc.pendingQty,
                totalAmount = acc.totalAmount
            )
        }.sortedWith(compareByDescending<DayItemAnalyticsRow> { it.pendingQty }.thenByDescending { it.totalAmount })
    }

    private fun buildPendingItemSummary(pendingItems: List<PendingOrderItem>): List<DayItemAnalyticsRow> {
        data class Acc(
            val displayName: String,
            val unit: String,
            val orderIds: MutableSet<String> = mutableSetOf(),
            var pendingQty: Double = 0.0,
            var totalAmount: Double = 0.0
        )

        val map = linkedMapOf<String, Acc>()
        pendingItems.forEach { p ->
            val cleanName = p.item.productName.trim().ifBlank { "Unnamed Item" }
            val key = cleanName.lowercase(Locale.ROOT)
            val acc = map.getOrPut(key) { Acc(displayName = cleanName, unit = p.item.unit.ifBlank { "Pcs" }) }
            acc.orderIds.add(p.order.id)
            acc.pendingQty += p.item.quantity
            acc.totalAmount += p.item.lineTotal
        }
        return map.values.map { acc ->
            DayItemAnalyticsRow(
                itemName = acc.displayName,
                unit = acc.unit,
                orderCount = acc.orderIds.size,
                totalQty = acc.pendingQty,
                deliveredQty = 0.0,
                pendingQty = acc.pendingQty,
                totalAmount = acc.totalAmount
            )
        }.sortedWith(compareByDescending<DayItemAnalyticsRow> { it.pendingQty }.thenByDescending { it.totalAmount })
    }

    private fun buildGodownPendingReports(
        pendingOrders: List<Order>,
        pendingItems: List<PendingOrderItem>
    ): List<DayGodownPendingReport> {
        val result = mutableListOf<DayGodownPendingReport>()

        OrderLocationGroup.entries.forEach { group ->
            val grpOrders = pendingOrders.filter { it.resolvedLocationGroup() == group }
            val grpItems = pendingItems.filter { it.order.resolvedLocationGroup() == group }
            if (grpOrders.isNotEmpty() || grpItems.isNotEmpty()) {
                result.add(
                    DayGodownPendingReport(
                        group = group,
                        godownLabel = group.label,
                        isWarehouseGodown = group == OrderLocationGroup.LOCAL_INDORE || group == OrderLocationGroup.OUT_OF_INDORE,
                        pendingOrders = grpOrders,
                        pendingItems = grpItems,
                        pendingItemSummary = buildPendingItemSummary(grpItems),
                        totalPendingOrdersValue = grpOrders.sumOf { it.grandTotal },
                        totalPendingItemsValue = grpItems.sumOf { it.item.lineTotal }
                    )
                )
            }
        }

        val otherOrders = pendingOrders.filter { it.resolvedLocationGroup() == null }
        val otherItems = pendingItems.filter { it.order.resolvedLocationGroup() == null }
        if (otherOrders.isNotEmpty() || otherItems.isNotEmpty()) {
            result.add(
                DayGodownPendingReport(
                    group = null,
                    godownLabel = "Other / Unassigned Godown",
                    isWarehouseGodown = false,
                    pendingOrders = otherOrders,
                    pendingItems = otherItems,
                    pendingItemSummary = buildPendingItemSummary(otherItems),
                    totalPendingOrdersValue = otherOrders.sumOf { it.grandTotal },
                    totalPendingItemsValue = otherItems.sumOf { it.item.lineTotal }
                )
            )
        }

        return result
    }

    fun buildSingleGodownTextSummary(
        company: CompanyDetails,
        dateLabel: String,
        scopeLabel: String,
        godown: DayGodownPendingReport
    ): String = buildString {
        appendLine("*${company.companyName}*")
        appendLine("*GODOWN PENDING REPORT — ${godown.godownLabel}*")
        appendLine("Date: $dateLabel ($scopeLabel)")
        appendLine("━━━━━━━━━━━━━━━━━━━━━━")
        appendLine("• Pending Orders: *${godown.pendingOrders.size}* (${BdEntFormatter.formatInr(godown.totalPendingOrdersValue, showDecimals = false)})")
        appendLine("• Pending Items: *${godown.pendingItems.size}* (${godown.pendingItemSummary.size} unique items)")
        if (godown.pendingItemSummary.isNotEmpty()) {
            appendLine()
            appendLine("*Item-Wise Pending Qty:*")
            godown.pendingItemSummary.forEach { row ->
                appendLine("  - ${row.itemName}: *${BdEntFormatter.formatQty(row.pendingQty)} ${row.unit}* (${row.orderCount} orders)")
            }
        }
        if (godown.pendingOrders.isNotEmpty()) {
            appendLine()
            appendLine("*Pending Orders:*")
            godown.pendingOrders.take(25).forEach { o ->
                val area = OrderLocationGroup.extractAreaDetail(o.orderLocation, godown.group)
                val areaTag = if (area.isNotBlank()) " [$area]" else ""
                appendLine("  - ${o.orderNumber} • ${o.partyName}$areaTag • ${o.pendingItemCount()}/${o.items.size} items • ${BdEntFormatter.formatInr(o.grandTotal, showDecimals = false)}")
            }
        }
    }

    private fun csvEscape(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n') || escaped.contains('\r')) {
            "\"$escaped\""
        } else {
            escaped
        }
    }

    fun buildDayAnalystCsv(
        company: CompanyDetails,
        data: DayAnalystReportData
    ): String {
        val sb = StringBuilder(UTF8_BOM)
        sb.appendLine("DAY ANALYST REPORT,${csvEscape(company.companyName)},Date,${csvEscape(data.dateLabel)}")
        sb.appendLine()

        // Section 1: Summary KPIs
        sb.appendLine("SECTION 1: DAILY OVERVIEW SUMMARY")
        sb.appendLine("Metric,Value")
        sb.appendLine("Report Date,${csvEscape(data.dateLabel)}")
        sb.appendLine("Sale Orders (Day),${data.saleOrders.size}")
        sb.appendLine("PI / Proforma (Day),${data.purchaseOrders.size}")
        sb.appendLine("Delivery Notes (Day),${data.deliveryNotes.size}")
        sb.appendLine("Sale Estimates (Day),${data.estimates.size}")
        sb.appendLine("Pending Orders (Day),${data.dayPendingOrders.size}")
        sb.appendLine("Dispatched Orders (Day),${data.dayDispatchedOrders.size}")
        sb.appendLine("Delivered Orders (Day),${data.dayDeliveredOrders.size}")
        sb.appendLine("Total Active Pending Orders (All Dates),${data.allActivePendingOrders.size}")
        sb.appendLine("Pending Line Items (Day),${data.dayPendingItems.size}")
        sb.appendLine("Delivered Line Items (Day),${data.dayDeliveredItemsCount}")
        sb.appendLine("Total Active Pending Line Items (All Dates),${data.allActivePendingItems.size}")
        sb.appendLine("Day Orders Total Value (INR),${String.format(Locale.US, "%.2f", data.daySalesValue)}")
        sb.appendLine("Day Estimate Value (INR),${String.format(Locale.US, "%.2f", data.dayEstimateValue)}")
        sb.appendLine("Day Pending Orders Value (INR),${String.format(Locale.US, "%.2f", data.dayPendingValue)}")
        sb.appendLine("All Active Pending Value (INR),${String.format(Locale.US, "%.2f", data.allActivePendingValue)}")
        sb.appendLine("Collections / Payments Received (INR),${String.format(Locale.US, "%.2f", data.dayPaymentsTotal)}")
        sb.appendLine("New Parties Added (Day),${data.dayPartiesAdded.size}")
        sb.appendLine("New Items Added (Day),${data.dayProductsAdded.size}")
        sb.appendLine()

        // Section 2: Godown / Warehouse-Wise Pending Summary
        if (data.activeGodownPendingReports.isNotEmpty()) {
            sb.appendLine("SECTION 2A: GODOWN-WISE ACTIVE PENDING SUMMARY")
            sb.appendLine("Godown / Location,Category,Pending Orders,Pending Line Items,Unique Pending Items,Pending Orders Value (INR),Pending Items Value (INR)")
            data.activeGodownPendingReports.forEach { g ->
                sb.appendLine(
                    listOf(
                        csvEscape(g.godownLabel),
                        if (g.isWarehouseGodown) "Warehouse / Godown" else "Counter / Shop",
                        g.pendingOrders.size.toString(),
                        g.pendingItems.size.toString(),
                        g.pendingItemSummary.size.toString(),
                        String.format(Locale.US, "%.2f", g.totalPendingOrdersValue),
                        String.format(Locale.US, "%.2f", g.totalPendingItemsValue)
                    ).joinToString(",")
                )
            }
            sb.appendLine()

            sb.appendLine("SECTION 2B: GODOWN-WISE ITEM PENDING QTY BREAKDOWN")
            sb.appendLine("Godown / Location,Item Name,Unit,Orders Count,Pending Qty,Pending Value (INR)")
            data.activeGodownPendingReports.forEach { g ->
                g.pendingItemSummary.forEach { row ->
                    sb.appendLine(
                        listOf(
                            csvEscape(g.godownLabel),
                            csvEscape(row.itemName),
                            csvEscape(row.unit),
                            row.orderCount.toString(),
                            BdEntFormatter.formatQty(row.pendingQty),
                            String.format(Locale.US, "%.2f", row.totalAmount)
                        ).joinToString(",")
                    )
                }
            }
            sb.appendLine()
        }

        // Section 3: Pending Orders (All Active Pending)
        sb.appendLine("SECTION 3: ACTIVE PENDING ORDERS (${data.allActivePendingOrders.size})")
        sb.appendLine("Godown / Group,Order #,Type,Date,Party Name,Location Detail,Pending Items,Total Items,Grand Total (INR),Created By")
        data.allActivePendingOrders.forEach { o ->
            sb.appendLine(
                listOf(
                    csvEscape(o.resolvedLocationGroupLabel()),
                    csvEscape(o.orderNumber),
                    csvEscape(o.resolvedDocumentType().label),
                    csvEscape(BdEntFormatter.formatCsvDate(o.orderDateMillis)),
                    csvEscape(o.partyName),
                    csvEscape(o.orderLocation),
                    o.pendingItemCount().toString(),
                    o.items.size.toString(),
                    String.format(Locale.US, "%.2f", o.grandTotal),
                    csvEscape(o.createdByName)
                ).joinToString(",")
            )
        }
        sb.appendLine()

        // Section 4: Pending Items (Item-Wise Pending Backlog + Day)
        sb.appendLine("SECTION 4: ACTIVE PENDING ITEMS LIST (${data.allActivePendingItems.size})")
        sb.appendLine("Godown / Group,Order #,Order Date,Party Name,Item Name,Qty,Unit,Rate (INR),Line Total (INR),Order Status")
        data.allActivePendingItems.forEach { p ->
            sb.appendLine(
                listOf(
                    csvEscape(p.order.resolvedLocationGroupLabel()),
                    csvEscape(p.order.orderNumber),
                    csvEscape(BdEntFormatter.formatCsvDate(p.order.orderDateMillis)),
                    csvEscape(p.order.partyName),
                    csvEscape(p.item.productName),
                    BdEntFormatter.formatQty(p.item.quantity),
                    csvEscape(p.item.unit),
                    String.format(Locale.US, "%.2f", p.item.unitPrice),
                    String.format(Locale.US, "%.2f", p.item.lineTotal),
                    csvEscape(p.order.resolvedStatus().label)
                ).joinToString(",")
            )
        }
        sb.appendLine()

        // Section 4: Item-Wise Day Analysis
        sb.appendLine("SECTION 4: ITEM-WISE DAY ANALYSIS (${data.itemAnalytics.size} ITEMS)")
        sb.appendLine("Item Name,Unit,Orders Count,Total Qty Ordered,Delivered Qty,Pending Qty,Total Value (INR)")
        data.itemAnalytics.forEach { row ->
            sb.appendLine(
                listOf(
                    csvEscape(row.itemName),
                    csvEscape(row.unit),
                    row.orderCount.toString(),
                    BdEntFormatter.formatQty(row.totalQty),
                    BdEntFormatter.formatQty(row.deliveredQty),
                    BdEntFormatter.formatQty(row.pendingQty),
                    String.format(Locale.US, "%.2f", row.totalAmount)
                ).joinToString(",")
            )
        }
        sb.appendLine()

        // Section 5: All Day Orders, Estimates & PIs
        sb.appendLine("SECTION 5: ALL DAY ORDERS / ESTIMATES / PI (${data.allDayOrders.size})")
        sb.appendLine("Order #,Type,Party Name,Location,Transport,Status,Pending Items,Total Items,Grand Total (INR),Created By")
        data.allDayOrders.forEach { o ->
            sb.appendLine(
                listOf(
                    csvEscape(o.orderNumber),
                    csvEscape(o.resolvedDocumentType().label),
                    csvEscape(o.partyName),
                    csvEscape(o.orderLocation),
                    csvEscape(o.transportName),
                    csvEscape(if (o.isEstimate()) "Estimate" else o.resolvedStatus().label),
                    if (o.isEstimate()) "0" else o.pendingItemCount().toString(),
                    o.items.size.toString(),
                    String.format(Locale.US, "%.2f", o.grandTotal),
                    csvEscape(o.createdByName)
                ).joinToString(",")
            )
        }
        sb.appendLine()

        // Section 6: Payments Received
        if (data.dayPayments.isNotEmpty()) {
            sb.appendLine("SECTION 6: PAYMENTS RECEIVED TODAY (${data.dayPayments.size})")
            sb.appendLine("Party Name,Mode,Amount (INR),Reference / Notes")
            data.dayPayments.forEach { pay ->
                sb.appendLine(
                    listOf(
                        csvEscape(pay.partyName),
                        csvEscape(pay.resolvedMode().label),
                        String.format(Locale.US, "%.2f", pay.amount),
                        csvEscape(pay.referenceNote)
                    ).joinToString(",")
                )
            }
            sb.appendLine()
        }

        // Section 7: Staff Working Breakdown
        if (data.staffBreakdown.isNotEmpty()) {
            sb.appendLine("SECTION 7: STAFF DAY WORKING")
            sb.appendLine("Staff Name,Sale Orders,PI,Delivery Notes,Estimates,Delivered,Pending Items,Parties Added,Total Value (INR)")
            data.staffBreakdown.forEach { s ->
                sb.appendLine(
                    listOf(
                        csvEscape(s.staffName),
                        s.orderCount.toString(),
                        s.piCount.toString(),
                        s.deliveryNoteCount.toString(),
                        s.estimateCount.toString(),
                        s.deliveredCount.toString(),
                        s.pendingItemCount.toString(),
                        s.partiesAdded.toString(),
                        String.format(Locale.US, "%.2f", s.totalValue)
                    ).joinToString(",")
                )
            }
        }
        return sb.toString()
    }

    fun buildDayAnalystTextSummary(
        company: CompanyDetails,
        data: DayAnalystReportData
    ): String = buildString {
        appendLine("*${company.companyName}*")
        appendLine("*DAY ANALYST REPORT — ${data.dateLabel}*")
        appendLine("━━━━━━━━━━━━━━━━━━━━━━")
        appendLine("• Sale Orders: ${data.saleOrders.size} | PI: ${data.purchaseOrders.size} | DN: ${data.deliveryNotes.size}")
        appendLine("• Sale Estimates: ${data.estimates.size} (${BdEntFormatter.formatInr(data.dayEstimateValue, showDecimals = false)})")
        appendLine("• Day Sales Value: *${BdEntFormatter.formatInr(data.daySalesValue, showDecimals = false)}*")
        appendLine("• Pending Orders (Day / All Active): *${data.dayPendingOrders.size} / ${data.allActivePendingOrders.size}*")
        appendLine("• Pending Items (Day / All Active): *${data.dayPendingItems.size} / ${data.allActivePendingItems.size}*")
        appendLine("• Delivered Today: ${data.dayDeliveredOrders.size} Orders (${data.dayDeliveredItemsCount} Items)")
        if (data.dayPaymentsTotal > 0.0) {
            appendLine("• Payments Received: *${BdEntFormatter.formatInr(data.dayPaymentsTotal, showDecimals = false)}* (${data.dayPayments.size})")
        }
        if (data.dayPartiesAdded.isNotEmpty() || data.dayProductsAdded.isNotEmpty()) {
            appendLine("• Added Today: ${data.dayPartiesAdded.size} Parties, ${data.dayProductsAdded.size} Items")
        }

        if (data.activeGodownPendingReports.isNotEmpty()) {
            appendLine()
            appendLine("*Godown-Wise Pending (Orders & Items):*")
            data.activeGodownPendingReports.forEach { g ->
                appendLine("  • *${g.godownLabel}*: ${g.pendingOrders.size} Orders • ${g.pendingItems.size} Items (${BdEntFormatter.formatInr(g.totalPendingOrdersValue, showDecimals = false)})")
                g.pendingItemSummary.take(4).forEach { itemRow ->
                    appendLine("      - ${itemRow.itemName}: ${BdEntFormatter.formatQty(itemRow.pendingQty)} ${itemRow.unit}")
                }
            }
        }

        if (data.locationBreakdown.isNotEmpty()) {
            appendLine()
            appendLine("*Location-Wise Today:*")
            data.locationBreakdown.forEach { loc ->
                appendLine("  - ${loc.groupLabel}: ${loc.orderCount} orders (${loc.pendingOrderCount} pending) • ${BdEntFormatter.formatInr(loc.totalAmount, showDecimals = false)}")
            }
        }

        if (data.activePendingItemSummary.isNotEmpty()) {
            appendLine()
            appendLine("*Top Pending Items (Active):*")
            data.activePendingItemSummary.take(10).forEach { row ->
                appendLine("  - ${row.itemName}: ${BdEntFormatter.formatQty(row.pendingQty)} ${row.unit} (${row.orderCount} orders)")
            }
        }

        if (data.staffBreakdown.isNotEmpty()) {
            appendLine()
            appendLine("*Staff Working:*")
            data.staffBreakdown.forEach { s ->
                appendLine("  - ${s.staffName}: ${s.orderCount} Orders, ${s.estimateCount} Est., ${s.piCount} PI, ${s.pendingItemCount} Pending Items")
            }
        }
    }

    fun saveDayAnalystCsvToDownloads(
        context: Context,
        company: CompanyDetails,
        data: DayAnalystReportData
    ): Result<ExportImportUtils.SavedCsvResult> {
        val csv = buildDayAnalystCsv(company, data)
        val fileName = "BD_Ent_DayAnalyst_${data.dateFileTag}_${BdEntFormatter.fileTimestamp()}.csv"
        return ExportImportUtils.saveCsvToDownloads(context, fileName, csv)
    }

    fun shareDayAnalystCsv(
        context: Context,
        company: CompanyDetails,
        data: DayAnalystReportData
    ): Result<Unit> {
        val csv = buildDayAnalystCsv(company, data)
        val fileName = "BD_Ent_DayAnalyst_${data.dateFileTag}_${BdEntFormatter.fileTimestamp()}.csv"
        return ExportImportUtils.shareTextFile(
            context = context,
            fileName = fileName,
            mimeType = "text/csv",
            content = csv,
            chooserTitle = "Share Day Analyst CSV (${data.dateLabel})"
        )
    }

    fun saveDayAnalystPdfToDownloads(
        context: Context,
        company: CompanyDetails,
        data: DayAnalystReportData
    ): Result<ExportImportUtils.DownloadedPdfResult> {
        val fileName = "BD_Ent_Analyst_${data.dateFileTag}_${BdEntFormatter.fileTimestamp()}.pdf"
        val pdfDocument = DayAnalystPdfBuilder.buildExecutiveSummaryPdfDocument(context, company, data)
        return DayAnalystPdfBuilder.savePdfDocumentToDownloads(context, pdfDocument, fileName)
    }

    fun shareDayAnalystPdf(
        context: Context,
        company: CompanyDetails,
        data: DayAnalystReportData
    ): Result<Unit> {
        val fileName = "BD_Ent_Analyst_${data.dateFileTag}_${BdEntFormatter.fileTimestamp()}.pdf"
        val pdfDocument = DayAnalystPdfBuilder.buildExecutiveSummaryPdfDocument(context, company, data)
        return DayAnalystPdfBuilder.sharePdfDocument(
            context = context,
            pdfDocument = pdfDocument,
            fileName = fileName,
            subject = "${company.companyName} — Analyst Report (${data.dateLabel})",
            chooserTitle = "Share Analyst PDF"
        )
    }

    fun shareStatusReportPdf(
        context: Context,
        company: CompanyDetails,
        report: DayAnalystReportData,
        statusType: AnalystStatusPdfType,
        orders: List<Order>,
        godownLabel: String,
        scopeLabel: String
    ): Result<Unit> {
        val safeGodown = godownLabel.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').take(18).ifBlank { "All" }
        val fileName = "BD_Ent_${statusType.fileSlug}_${safeGodown}_${report.dateFileTag}_${BdEntFormatter.fileTimestamp()}.pdf"
        val pdfDocument = DayAnalystPdfBuilder.buildStatusOrdersPdfDocument(
            context = context,
            company = company,
            periodLabel = report.dateLabel,
            scopeLabel = scopeLabel,
            godownLabel = godownLabel,
            statusType = statusType,
            orders = orders,
            parties = report.parties
        )
        return DayAnalystPdfBuilder.sharePdfDocument(
            context = context,
            pdfDocument = pdfDocument,
            fileName = fileName,
            subject = "${company.companyName} — ${statusType.titleEn} ($godownLabel • ${report.dateLabel})",
            chooserTitle = "Share ${statusType.badgeLabel} PDF"
        )
    }

    fun saveStatusReportPdfToDownloads(
        context: Context,
        company: CompanyDetails,
        report: DayAnalystReportData,
        statusType: AnalystStatusPdfType,
        orders: List<Order>,
        godownLabel: String,
        scopeLabel: String
    ): Result<ExportImportUtils.DownloadedPdfResult> {
        val safeGodown = godownLabel.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').take(18).ifBlank { "All" }
        val fileName = "BD_Ent_${statusType.fileSlug}_${safeGodown}_${report.dateFileTag}_${BdEntFormatter.fileTimestamp()}.pdf"
        val pdfDocument = DayAnalystPdfBuilder.buildStatusOrdersPdfDocument(
            context = context,
            company = company,
            periodLabel = report.dateLabel,
            scopeLabel = scopeLabel,
            godownLabel = godownLabel,
            statusType = statusType,
            orders = orders,
            parties = report.parties
        )
        return DayAnalystPdfBuilder.savePdfDocumentToDownloads(context, pdfDocument, fileName)
    }

    fun shareStaffWorkingPdf(
        context: Context,
        company: CompanyDetails,
        report: DayAnalystReportData,
        staffList: List<DayStaffWorkingDetail>,
        singleStaffName: String? = null
    ): Result<Unit> {
        val slug = singleStaffName?.replace(Regex("[^A-Za-z0-9]+"), "_")?.trim('_')?.take(18) ?: "AllStaff"
        val fileName = "BD_Ent_StaffWork_${slug}_${report.dateFileTag}_${BdEntFormatter.fileTimestamp()}.pdf"
        val pdfDocument = DayAnalystPdfBuilder.buildStaffWorkingPdfDocument(
            context = context,
            company = company,
            periodLabel = report.dateLabel,
            staffList = staffList,
            parties = report.parties,
            singleStaffTitle = singleStaffName
        )
        return DayAnalystPdfBuilder.sharePdfDocument(
            context = context,
            pdfDocument = pdfDocument,
            fileName = fileName,
            subject = "${company.companyName} — Staff Working Report (${singleStaffName ?: "All Staff"} • ${report.dateLabel})",
            chooserTitle = "Share Staff Working PDF"
        )
    }

    fun saveStaffWorkingPdfToDownloads(
        context: Context,
        company: CompanyDetails,
        report: DayAnalystReportData,
        staffList: List<DayStaffWorkingDetail>,
        singleStaffName: String? = null
    ): Result<ExportImportUtils.DownloadedPdfResult> {
        val slug = singleStaffName?.replace(Regex("[^A-Za-z0-9]+"), "_")?.trim('_')?.take(18) ?: "AllStaff"
        val fileName = "BD_Ent_StaffWork_${slug}_${report.dateFileTag}_${BdEntFormatter.fileTimestamp()}.pdf"
        val pdfDocument = DayAnalystPdfBuilder.buildStaffWorkingPdfDocument(
            context = context,
            company = company,
            periodLabel = report.dateLabel,
            staffList = staffList,
            parties = report.parties,
            singleStaffTitle = singleStaffName
        )
        return DayAnalystPdfBuilder.savePdfDocumentToDownloads(context, pdfDocument, fileName)
    }

    fun shareGodownFullPdf(
        context: Context,
        company: CompanyDetails,
        report: DayAnalystReportData,
        godown: DayGodownFullReport
    ): Result<Unit> {
        val slug = godown.godownLabel.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').take(20).ifBlank { "Godown" }
        val fileName = "BD_Ent_Godown_${slug}_${report.dateFileTag}_${BdEntFormatter.fileTimestamp()}.pdf"
        val pdfDocument = DayAnalystPdfBuilder.buildGodownFullPdfDocument(
            context = context,
            company = company,
            periodLabel = report.dateLabel,
            godown = godown,
            parties = report.parties
        )
        return DayAnalystPdfBuilder.sharePdfDocument(
            context = context,
            pdfDocument = pdfDocument,
            fileName = fileName,
            subject = "${company.companyName} — Godown Report (${godown.godownLabel} • ${report.dateLabel})",
            chooserTitle = "Share Godown PDF"
        )
    }

    private fun buildDayAnalystPdfDocument(
        context: Context,
        company: CompanyDetails,
        data: DayAnalystReportData
    ): PdfDocument {
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val brandBlue = Color.parseColor("#0F3D91")
        val slateDark = Color.parseColor("#0F172A")
        val slateMuted = Color.parseColor("#475569")
        val borderLight = Color.parseColor("#CBD5E1")
        val lightBg = Color.parseColor("#F1F5F9")
        val sectionBg = Color.parseColor("#DBEAFE")
        val dangerBg = Color.parseColor("#FEE2E2")
        val dangerText = Color.parseColor("#B91C1C")
        val successText = Color.parseColor("#15803D")

        val headerFill = Paint().apply { color = brandBlue; style = Paint.Style.FILL }
        val sectionFill = Paint().apply { color = sectionBg; style = Paint.Style.FILL }
        val tableHeaderFill = Paint().apply { color = lightBg; style = Paint.Style.FILL }
        val cardFill = Paint().apply { color = Color.parseColor("#F8FAFC"); style = Paint.Style.FILL }
        val dangerCardFill = Paint().apply { color = dangerBg; style = Paint.Style.FILL }
        val linePaint = Paint().apply { color = borderLight; strokeWidth = 0.8f }

        val whiteTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DCEBFF")
            textSize = 9.5f
        }
        val whiteRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val sectionTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = brandBlue
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val boldBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 9.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 9f
        }
        val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateMuted
            textSize = 8.2f
        }
        val rightBold = Paint(boldBody).apply { textAlign = Paint.Align.RIGHT }
        val rightBody = Paint(body).apply { textAlign = Paint.Align.RIGHT }
        val rightMuted = Paint(muted).apply { textAlign = Paint.Align.RIGHT }
        val kpiValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 13.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val dangerKpiValue = Paint(kpiValuePaint).apply { color = dangerText }
        val successKpiValue = Paint(kpiValuePaint).apply { color = successText }

        val logoBitmap = CompanyDetailsStore.loadLogoBitmap(context, targetSizePx = 120)
        val generatedAt = BdEntFormatter.formatDateTime(System.currentTimeMillis())

        var pageNum = 1
        var currentPage = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas: Canvas = currentPage.canvas

        fun drawFooter(c: Canvas, page: Int) {
            c.drawLine(36f, 800f, 559f, 800f, linePaint)
            c.drawText("${company.companyName} • Day Analyst Report • Generated $generatedAt".take(85), 36f, 816f, muted)
            c.drawText("Page $page", 559f, 816f, rightMuted)
        }

        fun drawContinuationHeader(c: Canvas, page: Int): Float {
            c.drawRect(0f, 0f, 595f, 48f, headerFill)
            val compactTitle = Paint(whiteTitle).apply { textSize = 14f }
            c.drawText("${company.companyName.take(28)} — Day Analyst Report", 36f, 30f, compactTitle)
            c.drawText("${data.dateLabel}  •  Page $page", 559f, 30f, whiteRight)
            return 68f
        }

        var y = 104f
        val maxY = 784f

        fun ensureSpace(needed: Float) {
            if (y + needed > maxY) {
                drawFooter(canvas, pageNum)
                pdf.finishPage(currentPage)
                pageNum += 1
                currentPage = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = currentPage.canvas
                y = drawContinuationHeader(canvas, pageNum)
            }
        }

        fun drawSectionBanner(title: String, rightMeta: String = "") {
            ensureSpace(34f)
            canvas.drawRoundRect(RectF(36f, y - 13f, 559f, y + 9f), 4f, 4f, sectionFill)
            canvas.drawText(title, 44f, y + 2f, sectionTitle)
            if (rightMeta.isNotBlank()) {
                canvas.drawText(rightMeta, 551f, y + 2f, rightMuted)
            }
            y += 22f
        }

        // Page 1 Header Banner
        canvas.drawRect(0f, 0f, 595f, 86f, headerFill)
        var titleX = 36f
        if (logoBitmap != null) {
            val whiteFrame = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawRoundRect(RectF(32f, 14f, 86f, 68f), 8f, 8f, whiteFrame)
            canvas.drawBitmap(logoBitmap, null, RectF(35f, 17f, 83f, 65f), Paint(Paint.FILTER_BITMAP_FLAG))
            titleX = 98f
        }
        canvas.drawText(company.companyName.take(28), titleX, 36f, whiteTitle)
        canvas.drawText("DAILY REPORT ANALYST • COMPLETE DAY SUMMARY", titleX, 53f, whiteSub)
        if (company.officeAddress.isNotBlank() || company.contactNumber.isNotBlank()) {
            val info = listOfNotNull(
                company.contactNumber.takeIf { it.isNotBlank() },
                company.officeAddress.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            canvas.drawText(info.take(66), titleX, 69f, whiteSub)
        }
        canvas.drawText(data.dateLabel, 559f, 36f, whiteRight)
        canvas.drawText("Entries: ${data.allDayOrders.size}", 559f, 53f, whiteSub.apply { textAlign = Paint.Align.RIGHT })
        whiteSub.textAlign = Paint.Align.LEFT

        // KPI 4-Card Strip
        val boxW = 124f
        val gap = 9f
        val kpis = listOf(
            Triple("DAY SALES", BdEntFormatter.formatInr(data.daySalesValue, showDecimals = false), "${data.dayTrackableOrders.size} Orders/PI/DN"),
            Triple("PENDING ORDERS", "${data.dayPendingOrders.size} / ${data.allActivePendingOrders.size}", "Day / All Active"),
            Triple("PENDING ITEMS", "${data.dayPendingItems.size} / ${data.allActivePendingItems.size}", "Day / All Active"),
            Triple("COLLECTIONS", BdEntFormatter.formatInr(data.dayPaymentsTotal, showDecimals = false), "${data.dayPayments.size} Payments")
        )
        kpis.forEachIndexed { idx, (label, value, sub) ->
            val left = 36f + idx * (boxW + gap)
            val rect = RectF(left, y, left + boxW, y + 54f)
            val isDanger = idx == 1 || idx == 2
            canvas.drawRoundRect(rect, 6f, 6f, if (isDanger) dangerCardFill else cardFill)
            canvas.drawText(label, left + 8f, y + 14f, muted)
            canvas.drawText(
                value.take(15),
                left + 8f,
                y + 33f,
                when {
                    isDanger -> dangerKpiValue
                    idx == 3 -> successKpiValue
                    else -> kpiValuePaint
                }
            )
            canvas.drawText(sub.take(20), left + 8f, y + 46f, muted)
        }
        y += 68f

        // Document Counts Strip
        canvas.drawRoundRect(RectF(36f, y, 559f, y + 26f), 5f, 5f, tableHeaderFill)
        val summaryLine = "Sale Orders: ${data.saleOrders.size}   •   Estimates: ${data.estimates.size} (${BdEntFormatter.formatInr(data.dayEstimateValue, showDecimals = false)})   •   PI: ${data.purchaseOrders.size}   •   DN: ${data.deliveryNotes.size}   •   Delivered: ${data.dayDeliveredOrders.size}   •   New Parties: ${data.dayPartiesAdded.size}"
        canvas.drawText(summaryLine.take(102), 44f, y + 16f, boldBody)
        y += 40f

        // Section: Godown / Warehouse-Wise Pending Report
        if (data.activeGodownPendingReports.isNotEmpty()) {
            drawSectionBanner(
                "GODOWN-WISE PENDING ORDERS & ITEMS",
                "${data.activeGodownPendingReports.size} Godowns / Counters"
            )
            canvas.drawRect(36f, y - 11f, 559f, y + 7f, tableHeaderFill)
            canvas.drawText("Godown / Location", 42f, y + 1f, boldBody)
            canvas.drawText("Pend Orders", 340f, y + 1f, rightBold)
            canvas.drawText("Pend Items", 435f, y + 1f, rightBold)
            canvas.drawText("Pending Value (₹)", 553f, y + 1f, rightBold)
            y += 14f
            data.activeGodownPendingReports.forEach { g ->
                ensureSpace(18f)
                canvas.drawText(g.godownLabel.take(36), 42f, y + 10f, boldBody)
                canvas.drawText(g.pendingOrders.size.toString(), 340f, y + 10f, rightBody)
                canvas.drawText("${g.pendingItems.size} (${g.pendingItemSummary.size} unique)", 435f, y + 10f, rightBody)
                canvas.drawText(BdEntFormatter.formatInr(g.totalPendingOrdersValue, showDecimals = false), 553f, y + 10f, rightBold)
                y += 16f
                canvas.drawLine(36f, y, 559f, y, linePaint)
            }
            y += 12f

            // Godown-wise Pending Items Detail Table
            data.activeGodownPendingReports.forEach { g ->
                if (g.pendingItemSummary.isNotEmpty()) {
                    ensureSpace(34f)
                    canvas.drawRect(36f, y - 10f, 559f, y + 6f, dangerCardFill)
                    canvas.drawText(
                        "${g.godownLabel} — Pending Items (${g.pendingOrders.size} Orders • ${g.pendingItems.size} Entries)".take(80),
                        42f,
                        y + 1f,
                        boldBody
                    )
                    y += 13f
                    g.pendingItemSummary.take(15).forEach { row ->
                        ensureSpace(16f)
                        canvas.drawText("• ${row.itemName}".take(48), 48f, y + 9f, body)
                        canvas.drawText("${row.orderCount} ord", 370f, y + 9f, rightMuted)
                        canvas.drawText("${BdEntFormatter.formatQty(row.pendingQty)} ${row.unit}", 458f, y + 9f, rightBold)
                        canvas.drawText(BdEntFormatter.formatInr(row.totalAmount, showDecimals = false), 553f, y + 9f, rightBody)
                        y += 14f
                        canvas.drawLine(44f, y, 559f, y, linePaint)
                    }
                    y += 10f
                }
            }
            y += 8f
        }

        // Section: Active Pending Orders
        if (data.allActivePendingOrders.isNotEmpty()) {
            drawSectionBanner(
                "ACTIVE PENDING ORDERS",
                "${data.allActivePendingOrders.size} Orders • ${BdEntFormatter.formatInr(data.allActivePendingValue, showDecimals = false)}"
            )
            canvas.drawRect(36f, y - 11f, 559f, y + 7f, tableHeaderFill)
            canvas.drawText("Order #", 42f, y + 1f, boldBody)
            canvas.drawText("Date", 122f, y + 1f, boldBody)
            canvas.drawText("Party Name", 190f, y + 1f, boldBody)
            canvas.drawText("Pending", 448f, y + 1f, rightBold)
            canvas.drawText("Total (₹)", 553f, y + 1f, rightBold)
            y += 14f
            data.allActivePendingOrders.take(40).forEach { o ->
                ensureSpace(18f)
                canvas.drawText(o.orderNumber.take(14), 42f, y + 10f, boldBody)
                canvas.drawText(BdEntFormatter.formatDate(o.orderDateMillis), 122f, y + 10f, muted)
                canvas.drawText(o.partyName.take(36), 190f, y + 10f, body)
                canvas.drawText("${o.pendingItemCount()}/${o.items.size}", 448f, y + 10f, rightBody)
                canvas.drawText(BdEntFormatter.formatInr(o.grandTotal, showDecimals = false), 553f, y + 10f, rightBold)
                y += 16f
                canvas.drawLine(36f, y, 559f, y, linePaint)
            }
            y += 16f
        }

        // Section: Active Pending Items Summary (Grouped by Item)
        if (data.activePendingItemSummary.isNotEmpty()) {
            drawSectionBanner(
                "PENDING ITEMS SUMMARY (ALL ACTIVE)",
                "${data.activePendingItemSummary.size} Unique Items • ${data.allActivePendingItems.size} Entries"
            )
            canvas.drawRect(36f, y - 11f, 559f, y + 7f, tableHeaderFill)
            canvas.drawText("Item Name", 42f, y + 1f, boldBody)
            canvas.drawText("Orders", 365f, y + 1f, rightBold)
            canvas.drawText("Pending Qty", 455f, y + 1f, rightBold)
            canvas.drawText("Value (₹)", 553f, y + 1f, rightBold)
            y += 14f
            data.activePendingItemSummary.take(45).forEach { row ->
                ensureSpace(18f)
                canvas.drawText(row.itemName.take(46), 42f, y + 10f, boldBody)
                canvas.drawText(row.orderCount.toString(), 365f, y + 10f, rightBody)
                canvas.drawText("${BdEntFormatter.formatQty(row.pendingQty)} ${row.unit}", 455f, y + 10f, rightBold)
                canvas.drawText(BdEntFormatter.formatInr(row.totalAmount, showDecimals = false), 553f, y + 10f, rightBody)
                y += 16f
                canvas.drawLine(36f, y, 559f, y, linePaint)
            }
            y += 16f
        }

        // Section: Day Item-Wise Sales Analysis
        if (data.itemAnalytics.isNotEmpty()) {
            drawSectionBanner("DAY ITEM-WISE SALES & DELIVERY", "${data.itemAnalytics.size} Items Ordered on ${data.dateLabel}")
            canvas.drawRect(36f, y - 11f, 559f, y + 7f, tableHeaderFill)
            canvas.drawText("Item Name", 42f, y + 1f, boldBody)
            canvas.drawText("Total Qty", 355f, y + 1f, rightBold)
            canvas.drawText("Done / Pend", 452f, y + 1f, rightBold)
            canvas.drawText("Amount (₹)", 553f, y + 1f, rightBold)
            y += 14f
            data.itemAnalytics.take(40).forEach { row ->
                ensureSpace(18f)
                canvas.drawText(row.itemName.take(42), 42f, y + 10f, body)
                canvas.drawText("${BdEntFormatter.formatQty(row.totalQty)} ${row.unit}", 355f, y + 10f, rightBody)
                canvas.drawText("${BdEntFormatter.formatQty(row.deliveredQty)} / ${BdEntFormatter.formatQty(row.pendingQty)}", 452f, y + 10f, rightBody)
                canvas.drawText(BdEntFormatter.formatInr(row.totalAmount, showDecimals = false), 553f, y + 10f, rightBold)
                y += 16f
                canvas.drawLine(36f, y, 559f, y, linePaint)
            }
            y += 16f
        }

        // Section: Staff Working Summary
        if (data.staffBreakdown.isNotEmpty()) {
            drawSectionBanner("STAFF DAY WORKING SUMMARY", "${data.staffBreakdown.size} Active Staff")
            canvas.drawRect(36f, y - 11f, 559f, y + 7f, tableHeaderFill)
            canvas.drawText("Staff Name", 42f, y + 1f, boldBody)
            canvas.drawText("Orders / PI / Est", 330f, y + 1f, rightBold)
            canvas.drawText("Pend Items", 438f, y + 1f, rightBold)
            canvas.drawText("Value (₹)", 553f, y + 1f, rightBold)
            y += 14f
            data.staffBreakdown.forEach { s ->
                ensureSpace(18f)
                canvas.drawText(s.staffName.take(30), 42f, y + 10f, boldBody)
                canvas.drawText("${s.orderCount} / ${s.piCount} / ${s.estimateCount}", 330f, y + 10f, rightBody)
                canvas.drawText(s.pendingItemCount.toString(), 438f, y + 10f, rightBody)
                canvas.drawText(BdEntFormatter.formatInr(s.totalValue, showDecimals = false), 553f, y + 10f, rightBold)
                y += 16f
                canvas.drawLine(36f, y, 559f, y, linePaint)
            }
            y += 16f
        }

        // Section: All Day Orders Register
        if (data.allDayOrders.isNotEmpty()) {
            drawSectionBanner("ALL DAY ENTRIES (${data.dateLabel})", "${data.allDayOrders.size} Records")
            canvas.drawRect(36f, y - 11f, 559f, y + 7f, tableHeaderFill)
            canvas.drawText("Doc #", 42f, y + 1f, boldBody)
            canvas.drawText("Type", 122f, y + 1f, boldBody)
            canvas.drawText("Party Name", 198f, y + 1f, boldBody)
            canvas.drawText("Status", 455f, y + 1f, rightBold)
            canvas.drawText("Total (₹)", 553f, y + 1f, rightBold)
            y += 14f
            data.allDayOrders.forEach { o ->
                ensureSpace(18f)
                val statusStr = if (o.isEstimate()) "Estimate" else o.resolvedStatus().label
                canvas.drawText(o.orderNumber.take(14), 42f, y + 10f, boldBody)
                canvas.drawText(o.resolvedDocumentType().label.take(13), 122f, y + 10f, muted)
                canvas.drawText(o.partyName.take(34), 198f, y + 10f, body)
                canvas.drawText(statusStr, 455f, y + 10f, rightBody)
                canvas.drawText(BdEntFormatter.formatInr(o.grandTotal, showDecimals = false), 553f, y + 10f, rightBold)
                y += 16f
                canvas.drawLine(36f, y, 559f, y, linePaint)
            }
        }

        drawFooter(canvas, pageNum)
        pdf.finishPage(currentPage)
        return pdf
    }
}
