package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppLanguage
import com.example.data.BdEntFormatter
import com.example.data.CatalogPdfShareHelper
import com.example.data.CompanyDetails
import com.example.data.ExportImportUtils
import com.example.data.LocalAppLanguage
import com.example.data.Order
import com.example.data.OrderLocationGroup
import com.example.data.OrderStatus
import com.example.data.Party
import com.example.data.Payment
import com.example.data.PendingOrderItem
import com.example.data.Product
import com.example.data.StockMovement
import com.example.data.bi
import com.example.data.biText
import com.example.data.localizedLabel
import com.example.ui.theme.LocalBdEntColors
import com.example.ui.theme.MonoCodeSmall
import com.example.ui.theme.MonoCurrencyMedium
import com.example.viewmodel.BdEntUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private enum class ReportScopeMode {
    DAY,
    MONTH
}

private enum class DayActivityFilter(val labelEn: String, val labelHi: String) {
    ALL("All", "सभी"),
    ORDERS("Orders", "ऑर्डर"),
    ESTIMATES("Estimates", "एस्टीमेट"),
    PURCHASE_ORDERS("PI", "PI"),
    PENDING_ITEMS("Pending Items", "पेंडिंग आइटम"),
    OTHER("Parties & Stock", "पार्टी व स्टॉक");

    fun localizedLabel(language: AppLanguage): String = biText(language, labelEn, labelHi)
}

private data class StaffWorkSummary(
    val staffName: String,
    val orderCount: Int,
    val purchaseOrderCount: Int,
    val deliveryNoteCount: Int = 0,
    val estimateCount: Int,
    val deliveredOrders: Int,
    val pendingItemCount: Int,
    val partiesAdded: Int,
    val activeDays: Int
)

private data class DailyBucketSummary(
    val year: Int,
    val month0: Int,
    val dayOfMonth: Int,
    val orders: List<Order>,
    val purchaseOrders: List<Order>,
    val deliveryNotes: List<Order> = emptyList(),
    val estimates: List<Order>,
    val pendingItemCount: Int,
    val partiesAdded: Int,
    val productsAdded: Int,
    val paymentsCount: Int,
    val stockMovementsCount: Int
) {
    val totalActivities: Int
        get() = orders.size + purchaseOrders.size + deliveryNotes.size + estimates.size + partiesAdded + productsAdded + paymentsCount + stockMovementsCount
    val estimateValue: Double
        get() = estimates.sumOf { it.grandTotal }
    val pendingOrders: Int
        get() = (orders + purchaseOrders + deliveryNotes).count { it.resolvedStatus() == OrderStatus.PENDING }
    val dispatchedOrders: Int
        get() = (orders + purchaseOrders + deliveryNotes).count { it.resolvedStatus() == OrderStatus.DISPATCHED }
    val deliveredOrders: Int
        get() = (orders + purchaseOrders + deliveryNotes).count { it.resolvedStatus() == OrderStatus.DELIVERED }
}

private fun dayBoundsMillis(year: Int, month0: Int, dayOfMonth: Int): Pair<Long, Long> {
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

private fun monthBoundsMillis(year: Int, month0: Int): Pair<Long, Long> {
    val start = Calendar.getInstance().apply {
        set(year, month0, 1, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val maxDay = start.getActualMaximum(Calendar.DAY_OF_MONTH)
    val end = Calendar.getInstance().apply {
        set(year, month0, maxDay, 23, 59, 59)
        set(Calendar.MILLISECOND, 999)
    }
    return start.timeInMillis to end.timeInMillis
}

private fun effectiveOrderMillis(order: Order): Long {
    return if (order.orderDateMillis > 0L) order.orderDateMillis else (order.createdAt?.toDate()?.time ?: 0L)
}

private fun effectivePaymentMillis(payment: Payment): Long {
    return if (payment.paymentDateMillis > 0L) payment.paymentDateMillis else (payment.createdAt?.toDate()?.time ?: 0L)
}

private fun dayKeyOf(millis: Long): Triple<Int, Int, Int>? {
    if (millis <= 0L) return null
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    return Triple(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    state: BdEntUiState.Ready,
    companyDetails: CompanyDetails,
    isAdmin: Boolean,
    allowedLocationGroups: Set<OrderLocationGroup> = OrderLocationGroup.entries.toSet(),
    onBack: () -> Unit,
    onOpenOrderInvoice: (Order) -> Unit,
    onOpenOrderPendingItems: (Order) -> Unit,
    onSnackbarMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val semantic = LocalBdEntColors.current
    val lang = LocalAppLanguage.current
    val coroutineScope = rememberCoroutineScope()
    val todayCal = remember { Calendar.getInstance() }
    var isGeneratingPdf by remember { mutableStateOf(false) }

    var scopeMode by rememberSaveable { mutableStateOf(ReportScopeMode.DAY) }
    var selectedYear by rememberSaveable { mutableIntStateOf(todayCal.get(Calendar.YEAR)) }
    var selectedMonth0 by rememberSaveable { mutableIntStateOf(todayCal.get(Calendar.MONTH)) }
    var selectedDay by rememberSaveable { mutableIntStateOf(todayCal.get(Calendar.DAY_OF_MONTH)) }
    var dayFilter by rememberSaveable { mutableStateOf(DayActivityFilter.ALL) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showMonthPicker by remember { mutableStateOf(false) }

    val selectedRange = remember(scopeMode, selectedYear, selectedMonth0, selectedDay) {
        if (scopeMode == ReportScopeMode.DAY) {
            dayBoundsMillis(selectedYear, selectedMonth0, selectedDay)
        } else {
            monthBoundsMillis(selectedYear, selectedMonth0)
        }
    }
    val rangeStart = selectedRange.first
    val rangeEnd = selectedRange.second

    var partySearchQuery by rememberSaveable { mutableStateOf("") }
    val trimmedReportQuery = partySearchQuery.trim().lowercase(Locale.ROOT)

    val periodAllOrders = remember(state.orders, isAdmin, rangeStart, rangeEnd, trimmedReportQuery) {
        state.orders.filter { o ->
            val visibleForRole = isAdmin || !o.isSplitChildOrder()
            val ts = effectiveOrderMillis(o)
            val inRange = ts in rangeStart..rangeEnd
            val matchesQuery = trimmedReportQuery.isEmpty() ||
                o.partyName.lowercase(Locale.ROOT).contains(trimmedReportQuery) ||
                o.orderNumber.lowercase(Locale.ROOT).contains(trimmedReportQuery) ||
                o.orderLocation.lowercase(Locale.ROOT).contains(trimmedReportQuery) ||
                o.items.any { it.productName.lowercase(Locale.ROOT).contains(trimmedReportQuery) }
            visibleForRole && inRange && matchesQuery
        }
    }
    val periodSaleOrders = remember(periodAllOrders) { periodAllOrders.filter { it.isSaleOrder() } }
    val periodPurchaseOrders = remember(periodAllOrders) { periodAllOrders.filter { it.isPurchaseOrder() } }
    val periodDeliveryNotes = remember(periodAllOrders) { periodAllOrders.filter { it.isDeliveryNote() } }
    val periodTrackableOrders = remember(periodAllOrders) { periodAllOrders.filterNot { it.isEstimate() } }
    val periodEstimates = remember(periodAllOrders) { periodAllOrders.filter { it.isEstimate() } }
    val periodPendingItems = remember(periodTrackableOrders) {
        periodTrackableOrders.flatMap { order ->
            order.pendingItemsWithIndex().map { (idx, item) ->
                PendingOrderItem(order = order, itemIndex = idx, item = item)
            }
        }
    }
    val periodDeliveredItemsCount = remember(periodTrackableOrders) {
        periodTrackableOrders.sumOf { it.deliveredItemCount() }
    }
    val periodParties = remember(state.parties, rangeStart, rangeEnd, trimmedReportQuery) {
        state.parties.filter { p ->
            val ts = p.createdAt?.toDate()?.time ?: 0L
            val inRange = ts in rangeStart..rangeEnd
            val matchesQuery = trimmedReportQuery.isEmpty() ||
                p.name.lowercase(Locale.ROOT).contains(trimmedReportQuery) ||
                p.mobile.lowercase(Locale.ROOT).contains(trimmedReportQuery) ||
                p.city.lowercase(Locale.ROOT).contains(trimmedReportQuery)
            inRange && matchesQuery
        }
    }
    val periodProducts = remember(state.products, rangeStart, rangeEnd) {
        state.products.filter { p ->
            val ts = p.createdAt?.toDate()?.time ?: 0L
            ts in rangeStart..rangeEnd
        }
    }
    val periodPayments = remember(state.payments, rangeStart, rangeEnd, trimmedReportQuery) {
        state.payments.filter { pay ->
            val ts = effectivePaymentMillis(pay)
            val inRange = ts in rangeStart..rangeEnd
            val matchesQuery = trimmedReportQuery.isEmpty() ||
                pay.partyName.lowercase(Locale.ROOT).contains(trimmedReportQuery) ||
                pay.orderNumber.lowercase(Locale.ROOT).contains(trimmedReportQuery)
            inRange && matchesQuery
        }
    }
    val periodMovements = remember(state.stockMovements, rangeStart, rangeEnd) {
        state.stockMovements.filter { m ->
            val ts = m.createdAt?.toDate()?.time ?: 0L
            ts in rangeStart..rangeEnd
        }
    }

    val pendingOrderCount = remember(periodTrackableOrders) {
        periodTrackableOrders.count { it.resolvedStatus() == OrderStatus.PENDING }
    }
    val dispatchedOrderCount = remember(periodTrackableOrders) {
        periodTrackableOrders.count { it.resolvedStatus() == OrderStatus.DISPATCHED }
    }
    val deliveredOrderCount = remember(periodTrackableOrders) {
        periodTrackableOrders.count { it.resolvedStatus() == OrderStatus.DELIVERED }
    }
    val periodEstimateValue = remember(periodEstimates) {
        periodEstimates.sumOf { it.grandTotal }
    }
    val periodPaymentsTotal = remember(periodPayments) {
        periodPayments.sumOf { it.amount }
    }

    // Staff Working Breakdown (Admin)
    val staffBreakdown = remember(periodAllOrders, periodParties, isAdmin) {
        if (!isAdmin) return@remember emptyList<StaffWorkSummary>()
        val names = (
            periodAllOrders.map { it.createdByName.trim().ifBlank { "Staff" } } +
                periodParties.map { it.createdByName.trim().ifBlank { "Staff" } }
            ).distinct()
        names.map { staffName ->
            val staffSaleOrders = periodAllOrders.filter {
                it.isSaleOrder() && it.createdByName.trim().ifBlank { "Staff" } == staffName
            }
            val staffPurchaseOrders = periodAllOrders.filter {
                it.isPurchaseOrder() && it.createdByName.trim().ifBlank { "Staff" } == staffName
            }
            val staffDeliveryNotes = periodAllOrders.filter {
                it.isDeliveryNote() && it.createdByName.trim().ifBlank { "Staff" } == staffName
            }
            val staffTrackable = staffSaleOrders + staffPurchaseOrders + staffDeliveryNotes
            val staffEstimates = periodAllOrders.filter {
                it.isEstimate() && it.createdByName.trim().ifBlank { "Staff" } == staffName
            }
            val staffParties = periodParties.filter {
                it.createdByName.trim().ifBlank { "Staff" } == staffName
            }
            val activeDayKeys = (
                (staffTrackable + staffEstimates).mapNotNull { dayKeyOf(effectiveOrderMillis(it)) } +
                    staffParties.mapNotNull { dayKeyOf(it.createdAt?.toDate()?.time ?: 0L) }
                ).toSet()
            StaffWorkSummary(
                staffName = staffName,
                orderCount = staffSaleOrders.size,
                purchaseOrderCount = staffPurchaseOrders.size,
                deliveryNoteCount = staffDeliveryNotes.size,
                estimateCount = staffEstimates.size,
                deliveredOrders = staffTrackable.count { it.resolvedStatus() == OrderStatus.DELIVERED },
                pendingItemCount = staffTrackable.sumOf { it.pendingItemCount() },
                partiesAdded = staffParties.size,
                activeDays = activeDayKeys.size
            )
        }.sortedByDescending { it.orderCount + it.purchaseOrderCount + it.deliveryNoteCount + it.estimateCount + it.partiesAdded }
    }

    // Month View: Day-by-Day Working Buckets
    val dailyBuckets = remember(
        scopeMode,
        periodAllOrders,
        periodParties,
        periodProducts,
        periodPayments,
        periodMovements
    ) {
        if (scopeMode != ReportScopeMode.MONTH) return@remember emptyList<DailyBucketSummary>()
        val allDays = buildSet {
            periodAllOrders.mapNotNullTo(this) { dayKeyOf(effectiveOrderMillis(it)) }
            periodParties.mapNotNullTo(this) { dayKeyOf(it.createdAt?.toDate()?.time ?: 0L) }
            periodProducts.mapNotNullTo(this) { dayKeyOf(it.createdAt?.toDate()?.time ?: 0L) }
            periodPayments.mapNotNullTo(this) { dayKeyOf(effectivePaymentMillis(it)) }
            periodMovements.mapNotNullTo(this) { dayKeyOf(it.createdAt?.toDate()?.time ?: 0L) }
        }
        allDays.map { (y, m, d) ->
            val (dStart, dEnd) = dayBoundsMillis(y, m, d)
            val dAll = periodAllOrders.filter { effectiveOrderMillis(it) in dStart..dEnd }
            val dSaleOrders = dAll.filter { it.isSaleOrder() }
            val dPurchaseOrders = dAll.filter { it.isPurchaseOrder() }
            val dDeliveryNotes = dAll.filter { it.isDeliveryNote() }
            val dEst = dAll.filter { it.isEstimate() }
            DailyBucketSummary(
                year = y,
                month0 = m,
                dayOfMonth = d,
                orders = dSaleOrders,
                purchaseOrders = dPurchaseOrders,
                deliveryNotes = dDeliveryNotes,
                estimates = dEst,
                pendingItemCount = (dSaleOrders + dPurchaseOrders + dDeliveryNotes).sumOf { it.pendingItemCount() },
                partiesAdded = periodParties.count { (it.createdAt?.toDate()?.time ?: 0L) in dStart..dEnd },
                productsAdded = periodProducts.count { (it.createdAt?.toDate()?.time ?: 0L) in dStart..dEnd },
                paymentsCount = periodPayments.count { effectivePaymentMillis(it) in dStart..dEnd },
                stockMovementsCount = periodMovements.count { (it.createdAt?.toDate()?.time ?: 0L) in dStart..dEnd }
            )
        }.sortedByDescending { it.dayOfMonth }
    }

    val displayLocale = remember(lang) {
        if (lang == AppLanguage.HINDI) Locale.Builder().setLanguage("hi").setRegion("IN").build() else Locale.ENGLISH
    }
    val dayDisplayLabel = remember(selectedYear, selectedMonth0, selectedDay, displayLocale) {
        val cal = Calendar.getInstance().apply { set(selectedYear, selectedMonth0, selectedDay) }
        SimpleDateFormat("EEE, dd MMM yyyy", displayLocale).format(cal.time)
    }
    val monthDisplayLabel = remember(selectedYear, selectedMonth0, displayLocale) {
        val cal = Calendar.getInstance().apply { set(selectedYear, selectedMonth0, 1) }
        SimpleDateFormat("MMMM yyyy", displayLocale).format(cal.time)
    }

    fun shiftDay(delta: Int) {
        val cal = Calendar.getInstance().apply {
            set(selectedYear, selectedMonth0, selectedDay)
            add(Calendar.DAY_OF_MONTH, delta)
        }
        selectedYear = cal.get(Calendar.YEAR)
        selectedMonth0 = cal.get(Calendar.MONTH)
        selectedDay = cal.get(Calendar.DAY_OF_MONTH)
    }

    fun shiftMonth(delta: Int) {
        val cal = Calendar.getInstance().apply {
            set(selectedYear, selectedMonth0, 1)
            add(Calendar.MONTH, delta)
        }
        selectedYear = cal.get(Calendar.YEAR)
        selectedMonth0 = cal.get(Calendar.MONTH)
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        selectedDay = selectedDay.coerceAtMost(maxDay)
    }

    fun jumpToToday() {
        val now = Calendar.getInstance()
        selectedYear = now.get(Calendar.YEAR)
        selectedMonth0 = now.get(Calendar.MONTH)
        selectedDay = now.get(Calendar.DAY_OF_MONTH)
    }

    fun buildShareReportText(): String = buildString {
        val heading = if (scopeMode == ReportScopeMode.DAY) {
            "DAY WORKING REPORT — $dayDisplayLabel"
        } else {
            "MONTHLY REPORT — $monthDisplayLabel"
        }
        appendLine(companyDetails.companyName)
        appendLine(heading)
        appendLine("--------------------------------")
        appendLine("Sale Orders: ${periodSaleOrders.size} | Delivery Notes: ${periodDeliveryNotes.size} | PI: ${periodPurchaseOrders.size} (Pending: $pendingOrderCount, Dispatched: $dispatchedOrderCount, Delivered: $deliveredOrderCount)")
        appendLine("Sale Estimates: ${periodEstimates.size} (${BdEntFormatter.formatInr(periodEstimateValue)})")
        appendLine("Items Status: ${periodPendingItems.size} Pending / $periodDeliveredItemsCount Delivered")
        if (periodParties.isNotEmpty()) appendLine("New Parties Added: ${periodParties.size}")
        if (periodProducts.isNotEmpty()) appendLine("New Items Added: ${periodProducts.size}")
        if (periodPayments.isNotEmpty()) {
            appendLine("Payments Received: ${periodPayments.size} (${BdEntFormatter.formatInr(periodPaymentsTotal)})")
        }
        if (staffBreakdown.isNotEmpty()) {
            appendLine()
            appendLine("Staff Working:")
            staffBreakdown.forEach { s ->
                val dnPart = if (s.deliveryNoteCount > 0) ", ${s.deliveryNoteCount} DN" else ""
                val piPart = if (s.purchaseOrderCount > 0) ", ${s.purchaseOrderCount} PI" else ""
                appendLine("• ${s.staffName}: ${s.orderCount} Orders$dnPart$piPart, ${s.estimateCount} Est., ${s.pendingItemCount} Pending Items")
            }
        }
        if (scopeMode == ReportScopeMode.DAY && periodAllOrders.isNotEmpty()) {
            appendLine()
            appendLine("Day Entries:")
            periodAllOrders.forEach { o ->
                val tag = when {
                    o.isEstimate() -> "ESTIMATE"
                    o.isPurchaseOrder() -> "PI - ${o.resolvedStatus().label.uppercase(Locale.ENGLISH)}"
                    o.isDeliveryNote() -> "DELIVERY NOTE - ${o.resolvedStatus().label.uppercase(Locale.ENGLISH)}"
                    else -> o.resolvedStatus().label.uppercase(Locale.ENGLISH)
                }
                val pendingTag = if (!o.isEstimate() && o.hasPendingItems()) " [${o.pendingItemCount()} pending items]" else ""
                appendLine("• ${o.orderNumber} ($tag) - ${o.partyName} - ${o.items.size} items$pendingTag")
            }
        } else if (scopeMode == ReportScopeMode.MONTH && dailyBuckets.isNotEmpty()) {
            appendLine()
            appendLine("Day-Wise Summary:")
            dailyBuckets.forEach { b ->
                val dnPart = if (b.deliveryNotes.isNotEmpty()) ", ${b.deliveryNotes.size} DN" else ""
                val piPart = if (b.purchaseOrders.isNotEmpty()) ", ${b.purchaseOrders.size} PI" else ""
                appendLine("• ${b.dayOfMonth} ${monthDisplayLabel.take(3)}: ${b.orders.size} Orders$dnPart$piPart, ${b.estimates.size} Est., ${b.pendingItemCount} Pending Items")
            }
        }
    }

    // Material 3 Calendar DatePicker Dialog
    if (showDatePicker) {
        val initialUtcMillis = remember(selectedYear, selectedMonth0, selectedDay) {
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(selectedYear, selectedMonth0, selectedDay)
            }.timeInMillis
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { utcMillis ->
                            val picked = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = utcMillis
                            }
                            selectedYear = picked.get(Calendar.YEAR)
                            selectedMonth0 = picked.get(Calendar.MONTH)
                            selectedDay = picked.get(Calendar.DAY_OF_MONTH)
                        }
                        showDatePicker = false
                    }
                ) { Text(bi("Select", "चुनें")) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(bi("Cancel", "रद्द करें")) }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Month & Year Picker Dialog
    if (showMonthPicker) {
        MonthYearPickerDialog(
            initialYear = selectedYear,
            initialMonth0 = selectedMonth0,
            onDismiss = { showMonthPicker = false },
            onSelect = { year, month0 ->
                selectedYear = year
                selectedMonth0 = month0
                val maxDay = Calendar.getInstance().apply { set(year, month0, 1) }
                    .getActualMaximum(Calendar.DAY_OF_MONTH)
                selectedDay = selectedDay.coerceAtMost(maxDay)
                showMonthPicker = false
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = semantic.glassFillStrong
                ),
                title = { Text(stringResource(R.string.reports_screen_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("reports_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = bi("Back", "वापस"))
                    }
                },
                actions = {
                    IconButton(
                        enabled = !isGeneratingPdf,
                        onClick = {
                            val title = if (scopeMode == ReportScopeMode.DAY) {
                                "DAY WORKING REPORT — $dayDisplayLabel"
                            } else {
                                "MONTHLY REPORT — $monthDisplayLabel"
                            }
                            val subtitle = if (scopeMode == ReportScopeMode.DAY) dayDisplayLabel else monthDisplayLabel
                            isGeneratingPdf = true
                            coroutineScope.launch {
                                val pdfRes = withContext(Dispatchers.IO) {
                                    CatalogPdfShareHelper.generateTextReportPdfFile(
                                        context = context,
                                        title = title,
                                        subtitle = subtitle,
                                        reportText = buildShareReportText(),
                                        filePrefix = if (scopeMode == ReportScopeMode.DAY) "BD_Ent_DayReport" else "BD_Ent_MonthReport",
                                        company = companyDetails
                                    )
                                }
                                isGeneratingPdf = false
                                pdfRes.onSuccess { file ->
                                    ExportImportUtils.sharePdfFile(
                                        context = context,
                                        pdfFile = file,
                                        subject = "${companyDetails.companyName} - $title",
                                        chooserTitle = biText(lang, "Share Report PDF", "रिपोर्ट PDF शेयर करें")
                                    ).onFailure {
                                        onSnackbarMessage(biText(lang, "Unable to share report PDF", "रिपोर्ट PDF शेयर नहीं हो सकी"))
                                    }
                                }.onFailure { err ->
                                    onSnackbarMessage(err.message ?: biText(lang, "Could not generate report PDF", "रिपोर्ट PDF नहीं बन सकी"))
                                }
                            }
                        },
                        modifier = Modifier.testTag("reports_share_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = bi("Share report PDF", "रिपोर्ट PDF शेयर करें"),
                            tint = IosPalette.SystemPink
                        )
                    }
                    IconButton(
                        onClick = {
                            val title = if (scopeMode == ReportScopeMode.DAY) {
                                biText(
                                    lang,
                                    "BD Enterprises Day Report ($dayDisplayLabel)",
                                    "बी डी एंटरप्राइजेज दैनिक रिपोर्ट ($dayDisplayLabel)"
                                )
                            } else {
                                biText(
                                    lang,
                                    "BD Enterprises Monthly Report ($monthDisplayLabel)",
                                    "बी डी एंटरप्राइजेज मासिक रिपोर्ट ($monthDisplayLabel)"
                                )
                            }
                            ExportImportUtils.sharePlainTextReport(context, title, buildShareReportText())
                                .onFailure { onSnackbarMessage(biText(lang, "Unable to share report", "रिपोर्ट शेयर नहीं हो सकी")) }
                        },
                        modifier = Modifier.testTag("reports_share_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = bi("Share report", "रिपोर्ट शेयर करें"))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Segmented Switch: Day Working vs Month Report
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReportModeButton(
                        label = stringResource(R.string.reports_tab_day),
                        selected = scopeMode == ReportScopeMode.DAY,
                        onClick = { scopeMode = ReportScopeMode.DAY },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reports_mode_day")
                    )
                    ReportModeButton(
                        label = stringResource(R.string.reports_tab_month),
                        selected = scopeMode == ReportScopeMode.MONTH,
                        onClick = { scopeMode = ReportScopeMode.MONTH },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reports_mode_month")
                    )
                }
            }

            // Interactive Date / Month Selector Bar
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    if (scopeMode == ReportScopeMode.DAY) shiftDay(-1) else shiftMonth(-1)
                                },
                                modifier = Modifier.testTag("reports_prev_period")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = bi("Previous", "पिछला"))
                            }

                            Surface(
                                onClick = {
                                    if (scopeMode == ReportScopeMode.DAY) showDatePicker = true else showMonthPicker = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 6.dp)
                                    .testTag("reports_pick_date_button")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CalendarMonth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (scopeMode == ReportScopeMode.DAY) dayDisplayLabel else monthDisplayLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    if (scopeMode == ReportScopeMode.DAY) shiftDay(1) else shiftMonth(1)
                                },
                                modifier = Modifier.testTag("reports_next_period")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = bi("Next", "अगला"))
                            }
                        }

                        // Quick Jump Chips
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = false,
                                onClick = { jumpToToday() },
                                leadingIcon = {
                                    Icon(Icons.Filled.Today, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = {
                                    Text(
                                        if (scopeMode == ReportScopeMode.DAY) {
                                            bi("Today", "आज")
                                        } else {
                                            bi("This Month", "इस माह")
                                        }
                                    )
                                },
                                modifier = Modifier.testTag("reports_jump_today")
                            )
                            if (scopeMode == ReportScopeMode.DAY) {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        val yest = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, -1) }
                                        selectedYear = yest.get(Calendar.YEAR)
                                        selectedMonth0 = yest.get(Calendar.MONTH)
                                        selectedDay = yest.get(Calendar.DAY_OF_MONTH)
                                    },
                                    label = { Text(bi("Yesterday", "कल")) },
                                    modifier = Modifier.testTag("reports_jump_yesterday")
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = bi("Tap date to pick", "तारीख चुनने हेतु टैप करें"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Party / Order Search Bar
            item(key = "reports_party_search") {
                OutlinedTextField(
                    value = partySearchQuery,
                    onValueChange = { partySearchQuery = it },
                    placeholder = {
                        Text(bi("Search party, order #, item...", "पार्टी, ऑर्डर #, आइटम खोजें..."))
                    },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (partySearchQuery.isNotEmpty()) {
                            IconButton(onClick = { partySearchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = bi("Clear", "साफ़ करें"))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reports_party_search_input")
                )
            }

            // Executive Period Summary Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(listOf(semantic.heroStart, semantic.heroEnd)))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (scopeMode == ReportScopeMode.DAY) {
                                        bi("Day Working Summary", "दैनिक कार्य सारांश")
                                    } else {
                                        bi("Monthly Working Summary", "मासिक कार्य सारांश")
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = bi(
                                        "${periodSaleOrders.size} Orders • ${periodDeliveryNotes.size} DN • ${periodEstimates.size} Est. • ${periodPurchaseOrders.size} PI",
                                        "${periodSaleOrders.size} ऑर्डर • ${periodDeliveryNotes.size} DN • ${periodEstimates.size} एस्टी. • ${periodPurchaseOrders.size} PI"
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (scopeMode == ReportScopeMode.MONTH) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = bi("${dailyBuckets.size} Active Days", "${dailyBuckets.size} सक्रिय दिन"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        // Color-Coded Status Counts (Pending = Red, Dispatched = Amber, Delivered = Green, Estimate = Blue)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReportHeroMetricPill(
                                label = OrderStatus.PENDING.localizedLabel(lang),
                                value = pendingOrderCount.toString(),
                                dotColor = semantic.danger,
                                modifier = Modifier.weight(1f)
                            )
                            ReportHeroMetricPill(
                                label = OrderStatus.DISPATCHED.localizedLabel(lang),
                                value = dispatchedOrderCount.toString(),
                                dotColor = semantic.warning,
                                modifier = Modifier.weight(1f)
                            )
                            ReportHeroMetricPill(
                                label = OrderStatus.DELIVERED.localizedLabel(lang),
                                value = deliveredOrderCount.toString(),
                                dotColor = semantic.success,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Pending Items + Estimate Value Strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = semantic.danger.copy(alpha = 0.25f),
                                border = BorderStroke(1.dp, semantic.danger.copy(alpha = 0.65f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = bi("Pending Items", "पेंडिंग आइटम"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                    Text(
                                        text = bi(
                                            "${periodPendingItems.size} pending / $periodDeliveredItemsCount done",
                                            "${periodPendingItems.size} बाकी / $periodDeliveredItemsCount पूरे"
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = semantic.estimate.copy(alpha = 0.28f),
                                border = BorderStroke(1.dp, Color(0xFF93C5FD).copy(alpha = 0.6f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = bi("Estimate Value", "एस्टीमेट राशि"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                    Text(
                                        text = BdEntFormatter.formatInr(periodEstimateValue, showDecimals = false),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Secondary Working Metrics Strip (Parties Added, Items Added, Payments, Stock Movements)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MiniWorkStatCard(
                        icon = Icons.Filled.Groups,
                        label = bi("Parties", "पार्टियां"),
                        value = periodParties.size.toString(),
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    MiniWorkStatCard(
                        icon = Icons.Filled.Inventory2,
                        label = bi("Items", "आइटम"),
                        value = periodProducts.size.toString(),
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    MiniWorkStatCard(
                        icon = Icons.Filled.Payments,
                        label = bi("Payments", "भुगतान"),
                        value = periodPayments.size.toString(),
                        accent = semantic.success,
                        modifier = Modifier.weight(1f)
                    )
                    if (isAdmin) {
                        MiniWorkStatCard(
                            icon = Icons.Filled.LocalShipping,
                            label = bi("Stock Log", "स्टॉक लॉग"),
                            value = periodMovements.size.toString(),
                            accent = semantic.warning,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Staff / Employee Working Breakdown Card (Admin)
            if (isAdmin && staffBreakdown.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (scopeMode == ReportScopeMode.DAY) {
                                    bi("Staff Day Working", "स्टाफ दैनिक कार्य")
                                } else {
                                    bi("Staff Monthly Working", "स्टाफ मासिक कार्य")
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            staffBreakdown.forEachIndexed { idx, s ->
                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Person,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text(
                                                text = s.staffName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = buildString {
                                                    append(
                                                        biText(
                                                            lang,
                                                            "${s.orderCount} Orders • ${s.estimateCount} Est.",
                                                            "${s.orderCount} ऑर्डर • ${s.estimateCount} एस्टी."
                                                        )
                                                    )
                                                    if (s.deliveryNoteCount > 0) append(biText(lang, " • ${s.deliveryNoteCount} DN", " • ${s.deliveryNoteCount} DN"))
                                                    if (s.purchaseOrderCount > 0) append(biText(lang, " • ${s.purchaseOrderCount} PI", " • ${s.purchaseOrderCount} PI"))
                                                    if (s.partiesAdded > 0) append(biText(lang, " • ${s.partiesAdded} Parties", " • ${s.partiesAdded} पार्टी"))
                                                    if (scopeMode == ReportScopeMode.MONTH) append(biText(lang, " • ${s.activeDays}d", " • ${s.activeDays} दिन"))
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (s.pendingItemCount > 0) {
                                        StatusPill(
                                            text = bi("${s.pendingItemCount} Pending", "${s.pendingItemCount} पेंडिंग"),
                                            containerColor = semantic.dangerContainer,
                                            contentColor = semantic.danger
                                        )
                                    } else {
                                        StatusPill(
                                            text = bi("${s.deliveredOrders} Done", "${s.deliveredOrders} पूरे"),
                                            containerColor = semantic.successContainer,
                                            contentColor = semantic.success
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (scopeMode == ReportScopeMode.MONTH) {
                // Location-Wise Monthly Breakdown
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = bi("Location-Wise Monthly Breakdown", "लोकेशन के अनुसार मासिक विवरण"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            val visibleReportGroups = OrderLocationGroup.entries.filter {
                                it in allowedLocationGroups
                            }
                            visibleReportGroups.forEach { group ->
                                val gOrders = periodSaleOrders.count { it.resolvedLocationGroup() == group }
                                val gDeliveryNotes = periodDeliveryNotes.count { it.resolvedLocationGroup() == group }
                                val gPurchase = periodPurchaseOrders.count { it.resolvedLocationGroup() == group }
                                val gEst = periodEstimates.count { it.resolvedLocationGroup() == group }
                                val gPendingItems = periodTrackableOrders
                                    .filter { it.resolvedLocationGroup() == group }
                                    .sumOf { it.pendingItemCount() }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = group.localizedLabel(lang),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = buildString {
                                                append(biText(lang, "$gOrders Ord • $gEst Est", "$gOrders ऑर्डर • $gEst एस्टी"))
                                                if (gDeliveryNotes > 0) append(biText(lang, " • $gDeliveryNotes DN", " • $gDeliveryNotes DN"))
                                                if (gPurchase > 0) append(biText(lang, " • $gPurchase PI", " • $gPurchase PI"))
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (gPendingItems > 0) {
                                            Text(
                                                text = bi("($gPendingItems pending)", "($gPendingItems पेंडिंग)"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = semantic.danger,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Day-Wise Breakdown Header
                item {
                    SectionHeader(
                        title = bi("Day-Wise Report ($monthDisplayLabel)", "दैनिक रिपोर्ट ($monthDisplayLabel)"),
                        actionLabel = if (dailyBuckets.isNotEmpty()) bi("${dailyBuckets.size} days", "${dailyBuckets.size} दिन") else null,
                        onActionClick = null
                    )
                }

                if (dailyBuckets.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.CalendarMonth,
                            title = bi("No working records in $monthDisplayLabel", "$monthDisplayLabel में कोई कार्य रिकॉर्ड नहीं"),
                            subtitle = bi(
                                "Select another month above to view orders, estimates, pending items, and daily working logs.",
                                "ऑर्डर, एस्टीमेट, पेंडिंग आइटम और दैनिक कार्य देखने के लिए ऊपर दूसरा महीना चुनें।"
                            )
                        )
                    }
                } else {
                    items(dailyBuckets, key = { "month_day_${it.year}_${it.month0}_${it.dayOfMonth}" }) { bucket ->
                        MonthDayRowCard(
                            bucket = bucket,
                            onClick = {
                                selectedYear = bucket.year
                                selectedMonth0 = bucket.month0
                                selectedDay = bucket.dayOfMonth
                                dayFilter = DayActivityFilter.ALL
                                scopeMode = ReportScopeMode.DAY
                            }
                        )
                    }
                }
            } else {
                // DAY WORKING MODE: Filter Chips + Full Activity Feed
                item {
                    val otherCount = periodParties.size + periodProducts.size + periodPayments.size + periodMovements.size
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(DayActivityFilter.entries) { filter ->
                            val count = when (filter) {
                                DayActivityFilter.ALL -> periodAllOrders.size + otherCount
                                DayActivityFilter.ORDERS -> periodSaleOrders.size
                                DayActivityFilter.ESTIMATES -> periodEstimates.size
                                DayActivityFilter.PURCHASE_ORDERS -> periodPurchaseOrders.size
                                DayActivityFilter.PENDING_ITEMS -> periodPendingItems.size
                                DayActivityFilter.OTHER -> otherCount
                            }
                            val isDanger = filter == DayActivityFilter.PENDING_ITEMS && count > 0
                            val isEstimate = filter == DayActivityFilter.ESTIMATES
                            val isPurchaseFilter = filter == DayActivityFilter.PURCHASE_ORDERS
                            FilterChip(
                                selected = dayFilter == filter,
                                onClick = { dayFilter = filter },
                                colors = when {
                                    isDanger -> FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = semantic.danger,
                                        selectedLabelColor = Color.White,
                                        containerColor = semantic.dangerContainer.copy(alpha = 0.55f),
                                        labelColor = semantic.danger
                                    )
                                    isEstimate -> FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = semantic.estimate,
                                        selectedLabelColor = Color.White,
                                        labelColor = semantic.estimate
                                    )
                                    isPurchaseFilter -> FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = semantic.purchase,
                                        selectedLabelColor = Color.White,
                                        labelColor = semantic.purchase
                                    )
                                    else -> FilterChipDefaults.filterChipColors()
                                },
                                label = { Text("${filter.localizedLabel(lang)} ($count)") },
                                modifier = Modifier.testTag("day_filter_${filter.name.lowercase(Locale.ROOT)}")
                            )
                        }
                    }
                }

                val hasAnyDayActivity = periodAllOrders.isNotEmpty() ||
                    periodParties.isNotEmpty() ||
                    periodProducts.isNotEmpty() ||
                    periodPayments.isNotEmpty() ||
                    periodMovements.isNotEmpty()

                if (!hasAnyDayActivity) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.CalendarMonth,
                            title = bi("No working recorded on $dayDisplayLabel", "$dayDisplayLabel को कोई कार्य रिकॉर्ड नहीं"),
                            subtitle = bi(
                                "Use the date picker above to select another date or switch to Month Report to see all active days.",
                                "दूसरी तारीख चुनने के लिए ऊपर डेट पिकर का उपयोग करें या सभी सक्रिय दिन देखने के लिए मासिक रिपोर्ट खोलें।"
                            )
                        )
                    }
                } else {
                    // Pending Items List (when Pending Items filter selected)
                    if (dayFilter == DayActivityFilter.PENDING_ITEMS) {
                        if (periodPendingItems.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.CheckCircle,
                                    title = bi("No pending items on $dayDisplayLabel", "$dayDisplayLabel को कोई पेंडिंग आइटम नहीं"),
                                    subtitle = bi(
                                        "All order items for this date have been delivered.",
                                        "इस तारीख के सभी ऑर्डर आइटम डिलीवर हो चुके हैं।"
                                    )
                                )
                            }
                        } else {
                            items(periodPendingItems, key = { "day_pi_${it.order.id}_${it.itemIndex}" }) { entry ->
                                ReportPendingItemRow(
                                    entry = entry,
                                    onClick = { onOpenOrderPendingItems(entry.order) }
                                )
                            }
                        }
                    }

                    // Orders, Sale Estimates & PI List
                    if (dayFilter == DayActivityFilter.ALL ||
                        dayFilter == DayActivityFilter.ORDERS ||
                        dayFilter == DayActivityFilter.ESTIMATES ||
                        dayFilter == DayActivityFilter.PURCHASE_ORDERS
                    ) {
                        val shownOrders = when (dayFilter) {
                            DayActivityFilter.ORDERS -> periodSaleOrders
                            DayActivityFilter.ESTIMATES -> periodEstimates
                            DayActivityFilter.PURCHASE_ORDERS -> periodPurchaseOrders
                            else -> periodAllOrders
                        }
                        if (shownOrders.isNotEmpty()) {
                            item {
                                SectionHeader(
                                    title = when (dayFilter) {
                                        DayActivityFilter.ORDERS -> bi("Sale Orders (${shownOrders.size})", "सेल ऑर्डर (${shownOrders.size})")
                                        DayActivityFilter.ESTIMATES -> bi("Sale Estimates (${shownOrders.size})", "सेल एस्टीमेट (${shownOrders.size})")
                                        DayActivityFilter.PURCHASE_ORDERS -> bi("PI (${shownOrders.size})", "PI (${shownOrders.size})")
                                        else -> bi("Orders, Estimates & PI (${shownOrders.size})", "ऑर्डर, एस्टीमेट व PI (${shownOrders.size})")
                                    }
                                )
                            }
                            items(shownOrders, key = { "day_ord_${it.id}" }) { order ->
                                ReportOrderCard(
                                    order = order,
                                    isAdmin = isAdmin,
                                    onClick = { onOpenOrderInvoice(order) },
                                    onClickPendingItems = { onOpenOrderPendingItems(order) }
                                )
                            }
                        } else if (dayFilter != DayActivityFilter.ALL) {
                            item {
                                EmptyStateCard(
                                    icon = when (dayFilter) {
                                        DayActivityFilter.ESTIMATES -> Icons.Filled.RequestQuote
                                        DayActivityFilter.PURCHASE_ORDERS -> Icons.Filled.ShoppingBag
                                        else -> Icons.Filled.ReceiptLong
                                    },
                                    title = bi(
                                        "No ${dayFilter.labelEn.lowercase(Locale.ROOT)} on $dayDisplayLabel",
                                        "$dayDisplayLabel को कोई ${dayFilter.labelHi} नहीं"
                                    ),
                                    subtitle = bi("Switch filters or select another date.", "फ़िल्टर बदलें या दूसरी तारीख चुनें।")
                                )
                            }
                        }
                    }

                    // Parties, Items, Payments & Stock Activity
                    if (dayFilter == DayActivityFilter.ALL || dayFilter == DayActivityFilter.OTHER) {
                        if (periodParties.isNotEmpty()) {
                            item { SectionHeader(title = bi("Parties Added (${periodParties.size})", "जोड़ी गई पार्टियां (${periodParties.size})")) }
                            items(periodParties, key = { "day_party_${it.id}" }) { party ->
                                ReportSimpleActivityCard(
                                    title = party.name,
                                    subtitle = buildString {
                                        append(party.resolvedType().localizedLabel(lang))
                                        if (party.mobile.isNotBlank()) append(" • ${party.mobile}")
                                        if (party.transportName.isNotBlank()) append(" • ${party.transportName}")
                                        if (isAdmin && party.createdByName.isNotBlank()) append(biText(lang, " • By ${party.createdByName}", " • द्वारा ${party.createdByName}"))
                                    },
                                    badgeText = bi("PARTY", "पार्टी"),
                                    badgeBg = MaterialTheme.colorScheme.primaryContainer,
                                    badgeFg = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (periodProducts.isNotEmpty()) {
                            item { SectionHeader(title = bi("Items Added (${periodProducts.size})", "जोड़े गए आइटम (${periodProducts.size})")) }
                            items(periodProducts, key = { "day_prod_${it.id}" }) { product ->
                                ReportSimpleActivityCard(
                                    title = product.name,
                                    subtitle = bi(
                                        "Rate: ${BdEntFormatter.formatInr(product.sellingRate)} / ${product.unit} • Stock: ${BdEntFormatter.formatQty(product.stockQty)} ${product.unit}",
                                        "दर: ${BdEntFormatter.formatInr(product.sellingRate)} / ${product.unit} • स्टॉक: ${BdEntFormatter.formatQty(product.stockQty)} ${product.unit}"
                                    ),
                                    badgeText = bi("ITEM", "आइटम"),
                                    badgeBg = MaterialTheme.colorScheme.secondaryContainer,
                                    badgeFg = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        if (periodPayments.isNotEmpty()) {
                            item { SectionHeader(title = bi("Payments Received (${periodPayments.size})", "प्राप्त भुगतान (${periodPayments.size})")) }
                            items(periodPayments, key = { "day_pay_${it.id}" }) { payment ->
                                ReportSimpleActivityCard(
                                    title = "${payment.partyName} — ${BdEntFormatter.formatInr(payment.amount)}",
                                    subtitle = buildString {
                                        append(payment.resolvedMode().localizedLabel(lang))
                                        if (payment.orderNumber.isNotBlank()) append(" • ${payment.orderNumber}")
                                        if (payment.referenceNote.isNotBlank()) append(" • ${payment.referenceNote}")
                                    },
                                    badgeText = bi("PAID", "प्राप्त"),
                                    badgeBg = semantic.successContainer,
                                    badgeFg = semantic.success
                                )
                            }
                        }
                        if (isAdmin && periodMovements.isNotEmpty()) {
                            item { SectionHeader(title = bi("Stock Activity (${periodMovements.size})", "स्टॉक गतिविधि (${periodMovements.size})")) }
                            items(periodMovements, key = { "day_mov_${it.id}" }) { movement ->
                                val isPositive = movement.changeQty >= 0
                                val sign = if (isPositive) "+" else ""
                                ReportSimpleActivityCard(
                                    title = "${movement.productName} ($sign${BdEntFormatter.formatQty(movement.changeQty)} ${movement.unit})",
                                    subtitle = buildString {
                                        append(movement.resolvedType().localizedLabel(lang))
                                        if (movement.reason.isNotBlank()) append(" • ${movement.reason}")
                                        if (movement.performedByName.isNotBlank()) append(biText(lang, " • By ${movement.performedByName}", " • द्वारा ${movement.performedByName}"))
                                    },
                                    badgeText = if (isPositive) bi("IN", "इन") else bi("OUT", "आउट"),
                                    badgeBg = if (isPositive) semantic.successContainer else semantic.warningContainer,
                                    badgeFg = if (isPositive) semantic.success else semantic.warning
                                )
                            }
                        }
                        if (dayFilter == DayActivityFilter.OTHER &&
                            periodParties.isEmpty() &&
                            periodProducts.isEmpty() &&
                            periodPayments.isEmpty() &&
                            periodMovements.isEmpty()
                        ) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.Inventory2,
                                    title = bi("No parties, items, or payments on $dayDisplayLabel", "$dayDisplayLabel को कोई पार्टी, आइटम या भुगतान नहीं"),
                                    subtitle = bi("Select All or Orders to view order activity for this date.", "इस तारीख के ऑर्डर देखने के लिए सभी या ऑर्डर चुनें।")
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun ReportModeButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
        )
    }
}

@Composable
private fun ReportHeroMetricPill(
    label: String,
    value: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MiniWorkStatCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MonthDayRowCard(
    bucket: DailyBucketSummary,
    onClick: () -> Unit
) {
    val semantic = LocalBdEntColors.current
    val lang = LocalAppLanguage.current
    val cal = remember(bucket.year, bucket.month0, bucket.dayOfMonth) {
        Calendar.getInstance().apply { set(bucket.year, bucket.month0, bucket.dayOfMonth) }
    }
    val loc = remember(lang) {
        if (lang == AppLanguage.HINDI) Locale.Builder().setLanguage("hi").setRegion("IN").build() else Locale.ENGLISH
    }
    val dayNum = remember(cal) { SimpleDateFormat("dd", Locale.ENGLISH).format(cal.time) }
    val dayWeek = remember(cal, loc) { SimpleDateFormat("EEE", loc).format(cal.time) }
    val monthShort = remember(cal, loc) { SimpleDateFormat("MMM", loc).format(cal.time) }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (bucket.pendingItemCount > 0) semantic.danger.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("month_day_card_${bucket.dayOfMonth}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(52.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = dayNum,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "$monthShort • $dayWeek",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bi(
                            "${bucket.orders.size} Order${if (bucket.orders.size == 1) "" else "s"}",
                            "${bucket.orders.size} ऑर्डर"
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (bucket.estimates.isNotEmpty()) {
                        StatusPill(
                            text = bi("${bucket.estimates.size} Est.", "${bucket.estimates.size} एस्टी."),
                            containerColor = semantic.estimateContainer,
                            contentColor = semantic.estimate
                        )
                    }
                    if (bucket.purchaseOrders.isNotEmpty()) {
                        StatusPill(
                            text = "${bucket.purchaseOrders.size} PI",
                            containerColor = semantic.purchaseContainer,
                            contentColor = semantic.purchase
                        )
                    }
                    if (bucket.pendingItemCount > 0) {
                        StatusPill(
                            text = bi("${bucket.pendingItemCount} Pending", "${bucket.pendingItemCount} पेंडिंग"),
                            containerColor = semantic.dangerContainer,
                            contentColor = semantic.danger
                        )
                    }
                }
                Text(
                    text = buildString {
                        val parts = mutableListOf<String>()
                        if (bucket.pendingOrders > 0) parts += biText(lang, "${bucket.pendingOrders} pending", "${bucket.pendingOrders} पेंडिंग")
                        if (bucket.dispatchedOrders > 0) parts += biText(lang, "${bucket.dispatchedOrders} dispatched", "${bucket.dispatchedOrders} डिस्पैच")
                        if (bucket.deliveredOrders > 0) parts += biText(lang, "${bucket.deliveredOrders} delivered", "${bucket.deliveredOrders} डिलीवर")
                        if (bucket.estimateValue > 0.0) parts += biText(lang, "Est ${BdEntFormatter.formatInr(bucket.estimateValue, showDecimals = false)}", "एस्टी. ${BdEntFormatter.formatInr(bucket.estimateValue, showDecimals = false)}")
                        if (bucket.partiesAdded > 0) parts += biText(lang, "${bucket.partiesAdded} parties", "${bucket.partiesAdded} पार्टी")
                        if (bucket.productsAdded > 0) parts += biText(lang, "${bucket.productsAdded} items", "${bucket.productsAdded} आइटम")
                        if (bucket.paymentsCount > 0) parts += biText(lang, "${bucket.paymentsCount} payments", "${bucket.paymentsCount} भुगतान")
                        append(parts.joinToString(" • ").ifBlank { biText(lang, "Tap to view details", "विवरण देखने हेतु टैप करें") })
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = bi("Open day working", "दैनिक कार्य खोलें"),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ReportOrderCard(
    order: Order,
    isAdmin: Boolean,
    onClick: () -> Unit,
    onClickPendingItems: () -> Unit
) {
    val semantic = LocalBdEntColors.current
    val lang = LocalAppLanguage.current
    val isEst = order.isEstimate()
    val isPurchase = order.isPurchaseOrder()
    val isDeliveryNote = order.isDeliveryNote()
    val status = order.resolvedStatus()
    val accent = orderRecordAccentColor(isEst, status)
    val pendingCount = order.pendingItemCount()

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(accent)
            )
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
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
                        Text(
                            text = order.orderNumber,
                            style = MonoCodeSmall,
                            color = if (isDeliveryNote) semantic.deliveryNote else accent,
                            fontWeight = FontWeight.Bold
                        )
                        if (isEst) {
                            StatusPill(
                                text = bi("ESTIMATE", "एस्टीमेट"),
                                containerColor = semantic.estimateContainer,
                                contentColor = semantic.estimate
                            )
                        } else {
                            if (isPurchase) {
                                StatusPill(
                                    text = "PI",
                                    containerColor = semantic.purchaseContainer,
                                    contentColor = semantic.purchase
                                )
                            }
                            if (isDeliveryNote) {
                                StatusPill(
                                    text = "DN",
                                    containerColor = semantic.deliveryNoteContainer,
                                    contentColor = semantic.deliveryNote
                                )
                            }
                            OrderStatusPill(status = status)
                        }
                    }
                    Text(
                        text = BdEntFormatter.formatInr(order.grandTotal),
                        style = MonoCurrencyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = order.partyName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(biText(lang, "${order.items.size} item(s)", "${order.items.size} आइटम"))
                        if (order.orderLocation.isNotBlank()) append(" • ${order.orderLocation}")
                        if (order.transportName.isNotBlank()) append(" • ${order.transportName}")
                        if (isAdmin && order.createdByName.isNotBlank()) append(biText(lang, " • By ${order.createdByName}", " • द्वारा ${order.createdByName}"))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!isEst && pendingCount > 0) {
                    Surface(
                        onClick = onClickPendingItems,
                        shape = RoundedCornerShape(8.dp),
                        color = semantic.dangerContainer.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, semantic.danger.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PendingActions,
                                contentDescription = null,
                                tint = semantic.danger,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = bi(
                                    "Pending Items ($pendingCount/${order.items.size}) — Tap to View",
                                    "पेंडिंग आइटम ($pendingCount/${order.items.size}) — देखने हेतु टैप करें"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.danger
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportPendingItemRow(
    entry: PendingOrderItem,
    onClick: () -> Unit
) {
    val semantic = LocalBdEntColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.danger.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = entry.item.productName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${BdEntFormatter.formatQty(entry.item.quantity)} ${entry.item.unit} • ${entry.order.orderNumber} • ${entry.order.partyName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(
                text = bi("PENDING", "पेंडिंग"),
                containerColor = semantic.dangerContainer,
                contentColor = semantic.danger
            )
        }
    }
}

@Composable
private fun ReportSimpleActivityCard(
    title: String,
    subtitle: String,
    badgeText: String,
    badgeBg: Color,
    badgeFg: Color
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(
                text = badgeText,
                containerColor = badgeBg,
                contentColor = badgeFg
            )
        }
    }
}

@Composable
private fun MonthYearPickerDialog(
    initialYear: Int,
    initialMonth0: Int,
    onDismiss: () -> Unit,
    onSelect: (year: Int, month0: Int) -> Unit
) {
    val lang = LocalAppLanguage.current
    var year by remember { mutableIntStateOf(initialYear) }
    val monthNames = remember(lang) {
        if (lang == AppLanguage.HINDI) {
            listOf("जन", "फ़र", "मार्च", "अप्रै", "मई", "जून", "जुला", "अग", "सित", "अक्टू", "नव", "दिस")
        } else {
            listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(bi("Select Month & Year", "महीना और वर्ष चुनें")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { year -= 1 }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = bi("Previous year", "पिछला वर्ष"))
                    }
                    Text(
                        text = year.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { year += 1 }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = bi("Next year", "अगला वर्ष"))
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    monthNames.chunked(3).forEachIndexed { rowIdx, rowMonths ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowMonths.forEachIndexed { colIdx, mName ->
                                val monthIdx = rowIdx * 3 + colIdx
                                val isSelected = year == initialYear && monthIdx == initialMonth0
                                Surface(
                                    onClick = { onSelect(year, monthIdx) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = mName,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(bi("Close", "बंद करें")) }
        }
    )
}
