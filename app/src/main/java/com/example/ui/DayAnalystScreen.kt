package com.example.ui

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AnalystStatusPdfType
import com.example.data.AppLanguage
import com.example.data.BdEntFormatter
import com.example.data.CompanyDetails
import com.example.data.DayAnalystExportHelper
import com.example.data.DayAnalystPeriodMode
import com.example.data.DayAnalystPdfBuilder
import com.example.data.DayAnalystReportData
import com.example.data.DayGodownFullReport
import com.example.data.DayItemAnalyticsRow
import com.example.data.DeletedEntry
import com.example.data.ExportImportUtils
import com.example.data.LocalAppLanguage
import com.example.data.Order
import com.example.data.OrderLocationGroup
import com.example.data.PendingOrderItem
import com.example.viewmodel.BdEntUiState
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

private enum class DayAnalystSection(val en: String, val hi: String) {
    OVERVIEW("Overview", "सारांश"),
    PENDING("Pending", "पेंडिंग"),
    DISPATCH("Dispatch", "डिस्पैच"),
    DELIVERED("Delivered", "डिलीवर्ड"),
    NOT_STOCK("Not Stock", "नॉट स्टॉक"),
    STAFF_WORK("Staff Work", "स्टाफ रिपोर्ट"),
    GODOWN_WISE("Godown Wise", "गोदाम-वार")
}

private val ScreenBgLight = Color(0xFFF8FAFC)
private val BorderSlate = Color(0xFFE2E8F0)
private val TextDark = Color(0xFF0F172A)
private val TextMuted = Color(0xFF475569)
private val BrandBlue = Color(0xFF2563EB)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayAnalystScreen(
    state: BdEntUiState.Ready,
    companyDetails: CompanyDetails,
    isAdmin: Boolean,
    deletedEntries: List<DeletedEntry> = emptyList(),
    onOpenOrderInvoice: (Order) -> Unit,
    onOpenOrderPendingItems: (Order) -> Unit,
    onOpenFullMonthReport: () -> Unit,
    onSnackbarMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val todayCal = remember { Calendar.getInstance() }

    var periodMode by rememberSaveable { mutableStateOf(DayAnalystPeriodMode.DATE) }
    var selectedYear by rememberSaveable { mutableIntStateOf(todayCal.get(Calendar.YEAR)) }
    var selectedMonth0 by rememberSaveable { mutableIntStateOf(todayCal.get(Calendar.MONTH)) }
    var selectedDay by rememberSaveable { mutableIntStateOf(todayCal.get(Calendar.DAY_OF_MONTH)) }

    var activeSection by rememberSaveable { mutableStateOf(DayAnalystSection.OVERVIEW) }
    var showAllActiveForStatus by rememberSaveable { mutableStateOf(false) }
    var showAllActiveForGodown by rememberSaveable { mutableStateOf(true) }
    var selectedGodownFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    val displayLocale = remember(lang) {
        if (lang == AppLanguage.HINDI) Locale("hi", "IN") else Locale.ENGLISH
    }

    val report = remember(
        state.orders,
        state.payments,
        state.parties,
        state.products,
        state.stockMovements,
        deletedEntries,
        periodMode,
        selectedYear,
        selectedMonth0,
        selectedDay,
        isAdmin,
        displayLocale
    ) {
        DayAnalystExportHelper.buildReportData(
            state = state,
            year = selectedYear,
            month0 = selectedMonth0,
            dayOfMonth = selectedDay,
            isAdmin = isAdmin,
            displayLocale = displayLocale,
            periodMode = periodMode,
            deletedEntries = deletedEntries
        )
    }

    val normalizedQuery = remember(searchQuery) { searchQuery.trim().lowercase(Locale.ENGLISH) }

    fun matchesSearch(order: Order): Boolean {
        if (normalizedQuery.isBlank()) return true
        val cleanAddr = DayAnalystPdfBuilder.resolveCleanPartyAddress(order, report.parties)
        return order.partyName.lowercase(Locale.ENGLISH).contains(normalizedQuery) ||
            order.orderNumber.lowercase(Locale.ENGLISH).contains(normalizedQuery) ||
            cleanAddr.lowercase(Locale.ENGLISH).contains(normalizedQuery) ||
            order.orderLocation.lowercase(Locale.ENGLISH).contains(normalizedQuery) ||
            order.createdByName.lowercase(Locale.ENGLISH).contains(normalizedQuery) ||
            order.deliveryBoyName.lowercase(Locale.ENGLISH).contains(normalizedQuery) ||
            order.items.any { it.productName.lowercase(Locale.ENGLISH).contains(normalizedQuery) }
    }

    // Period stepper
    fun shiftPeriod(delta: Int) {
        val cal = Calendar.getInstance().apply {
            set(selectedYear, selectedMonth0, selectedDay.coerceIn(1, 28))
            when (periodMode) {
                DayAnalystPeriodMode.DATE -> add(Calendar.DAY_OF_MONTH, delta)
                DayAnalystPeriodMode.MONTH -> add(Calendar.MONTH, delta)
                DayAnalystPeriodMode.YEAR -> add(Calendar.YEAR, delta)
            }
        }
        selectedYear = cal.get(Calendar.YEAR)
        selectedMonth0 = cal.get(Calendar.MONTH)
        selectedDay = cal.get(Calendar.DAY_OF_MONTH)
    }

    fun jumpCurrentPeriod(offset: Int = 0) {
        val cal = Calendar.getInstance().apply {
            when (periodMode) {
                DayAnalystPeriodMode.DATE -> add(Calendar.DAY_OF_MONTH, offset)
                DayAnalystPeriodMode.MONTH -> add(Calendar.MONTH, offset)
                DayAnalystPeriodMode.YEAR -> add(Calendar.YEAR, offset)
            }
        }
        selectedYear = cal.get(Calendar.YEAR)
        selectedMonth0 = cal.get(Calendar.MONTH)
        selectedDay = cal.get(Calendar.DAY_OF_MONTH)
    }

    // Active-mode vs Period-mode Godown full reports
    val godownReportsToShow = remember(report, showAllActiveForGodown, normalizedQuery) {
        val base = if (showAllActiveForGodown) {
            report.godownFullReports
        } else {
            buildPeriodGodownReports(report)
        }
        if (normalizedQuery.isBlank()) {
            base
        } else {
            base.filter { g ->
                g.godownLabel.lowercase(Locale.ENGLISH).contains(normalizedQuery) ||
                    g.pendingOrders.any(::matchesSearch) ||
                    g.dispatchedOrders.any(::matchesSearch) ||
                    g.deliveredOrders.any(::matchesSearch) ||
                    g.notStockOrders.any(::matchesSearch)
            }
        }
    }

    val filteredStaffWorking = remember(report.staffWorkingDetails, normalizedQuery) {
        if (normalizedQuery.isBlank()) {
            report.staffWorkingDetails
        } else {
            report.staffWorkingDetails.filter { staff ->
                staff.staffName.lowercase(Locale.ENGLISH).contains(normalizedQuery) ||
                    staff.ordersPlaced.any(::matchesSearch) ||
                    staff.pisCreated.any(::matchesSearch) ||
                    staff.estimatesCreated.any(::matchesSearch) ||
                    staff.deliveriesDone.any(::matchesSearch) ||
                    staff.deletedEntries.any {
                        it.title.lowercase(Locale.ENGLISH).contains(normalizedQuery) ||
                            it.details.lowercase(Locale.ENGLISH).contains(normalizedQuery)
                    }
            }
        }
    }

    val visibleSections = remember(isAdmin) {
        buildList {
            add(DayAnalystSection.OVERVIEW)
            add(DayAnalystSection.PENDING)
            add(DayAnalystSection.DISPATCH)
            add(DayAnalystSection.DELIVERED)
            add(DayAnalystSection.NOT_STOCK)
            if (isAdmin) add(DayAnalystSection.STAFF_WORK)
            add(DayAnalystSection.GODOWN_WISE)
        }
    }

    // Safe PDF helpers
    fun shareExecutivePdf() {
        DayAnalystExportHelper.shareDayAnalystPdf(context, companyDetails, report)
            .onFailure { onSnackbarMessage(it.message ?: "PDF share failed") }
    }

    fun downloadExecutivePdf() {
        DayAnalystExportHelper.saveDayAnalystPdfToDownloads(context, companyDetails, report)
            .onSuccess { res ->
                onSnackbarMessage(lang.bi("Saved to Downloads: ${res.fileName}", "डाउनलोड में सेव हुआ: ${res.fileName}"))
            }
            .onFailure { onSnackbarMessage(it.message ?: "PDF save failed") }
    }

    fun shareStatusPdf(
        type: AnalystStatusPdfType,
        orders: List<Order>,
        godownLabel: String,
        scopeLabel: String
    ) {
        if (orders.isEmpty()) {
            onSnackbarMessage(lang.bi("No ${type.badgeLabel} orders to export", "एक्सपोर्ट करने के लिए कोई ऑर्डर नहीं है"))
            return
        }
        DayAnalystExportHelper.shareStatusReportPdf(
            context = context,
            company = companyDetails,
            report = report,
            statusType = type,
            orders = orders,
            godownLabel = godownLabel,
            scopeLabel = scopeLabel
        ).onFailure { onSnackbarMessage(it.message ?: "PDF share failed") }
    }

    fun downloadStatusPdf(
        type: AnalystStatusPdfType,
        orders: List<Order>,
        godownLabel: String,
        scopeLabel: String
    ) {
        if (orders.isEmpty()) {
            onSnackbarMessage(lang.bi("No ${type.badgeLabel} orders to save", "सेव करने के लिए कोई ऑर्डर नहीं है"))
            return
        }
        DayAnalystExportHelper.saveStatusReportPdfToDownloads(
            context = context,
            company = companyDetails,
            report = report,
            statusType = type,
            orders = orders,
            godownLabel = godownLabel,
            scopeLabel = scopeLabel
        ).onSuccess { res ->
            onSnackbarMessage(lang.bi("Saved PDF: ${res.fileName}", "PDF सेव हुआ: ${res.fileName}"))
        }.onFailure { onSnackbarMessage(it.message ?: "PDF save failed") }
    }

    fun shareStaffPdf(staffList: List<com.example.data.DayStaffWorkingDetail>, singleName: String?) {
        if (staffList.isEmpty()) {
            onSnackbarMessage(lang.bi("No staff activity in this period", "इस अवधि में कोई स्टाफ एंट्री नहीं है"))
            return
        }
        DayAnalystExportHelper.shareStaffWorkingPdf(
            context = context,
            company = companyDetails,
            report = report,
            staffList = staffList,
            singleStaffName = singleName
        ).onFailure { onSnackbarMessage(it.message ?: "Staff PDF failed") }
    }

    fun downloadStaffPdf(staffList: List<com.example.data.DayStaffWorkingDetail>, singleName: String?) {
        if (staffList.isEmpty()) {
            onSnackbarMessage(lang.bi("No staff activity in this period", "इस अवधि में कोई स्टाफ एंट्री नहीं है"))
            return
        }
        DayAnalystExportHelper.saveStaffWorkingPdfToDownloads(
            context = context,
            company = companyDetails,
            report = report,
            staffList = staffList,
            singleStaffName = singleName
        ).onSuccess { res ->
            onSnackbarMessage(lang.bi("Saved Staff PDF: ${res.fileName}", "स्टाफ PDF सेव हुआ: ${res.fileName}"))
        }.onFailure { onSnackbarMessage(it.message ?: "Staff PDF save failed") }
    }

    // Resolve status list + godown chips for Pending / Dispatch / Delivered / Not Stock tabs
    val currentStatusType: AnalystStatusPdfType? = when (activeSection) {
        DayAnalystSection.PENDING -> AnalystStatusPdfType.PENDING
        DayAnalystSection.DISPATCH -> AnalystStatusPdfType.DISPATCHED
        DayAnalystSection.DELIVERED -> AnalystStatusPdfType.DELIVERED
        DayAnalystSection.NOT_STOCK -> AnalystStatusPdfType.NOT_STOCK
        else -> null
    }

    val rawStatusOrders = remember(report, currentStatusType, showAllActiveForStatus) {
        when (currentStatusType) {
            AnalystStatusPdfType.PENDING -> if (showAllActiveForStatus) report.allActivePendingOrders else report.dayPendingOrders
            AnalystStatusPdfType.DISPATCHED -> if (showAllActiveForStatus) report.allActiveDispatchedOrders else report.dayDispatchedOrders
            AnalystStatusPdfType.DELIVERED -> report.dayDeliveredOrders
            AnalystStatusPdfType.NOT_STOCK -> if (showAllActiveForStatus) report.allActiveNotStockOrders else report.dayNotStockOrders
            null -> emptyList()
        }
    }

    val statusGodownOptions = remember(rawStatusOrders) {
        rawStatusOrders
            .map { DayAnalystPdfBuilder.resolveGodownLabel(it) }
            .distinct()
            .sorted()
    }

    val effectiveGodownFilter = remember(selectedGodownFilter, statusGodownOptions) {
        selectedGodownFilter?.takeIf { it in statusGodownOptions }
    }

    val filteredStatusOrders = remember(rawStatusOrders, effectiveGodownFilter, normalizedQuery) {
        rawStatusOrders.filter { order ->
            val godownOk = effectiveGodownFilter == null ||
                DayAnalystPdfBuilder.resolveGodownLabel(order) == effectiveGodownFilter
            godownOk && matchesSearch(order)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBgLight)
            .testTag("day_analyst_screen"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Date / Month / Year Period Switcher Card
        item(key = "period_selector") {
            PeriodModeSelectorCard(
                periodMode = periodMode,
                dateLabel = report.dateLabel,
                onModeChange = { periodMode = it },
                onPrev = { shiftPeriod(-1) },
                onNext = { shiftPeriod(1) },
                onOpenDatePicker = { if (periodMode == DayAnalystPeriodMode.DATE) showDatePicker = true },
                onJumpCurrent = { jumpCurrentPeriod(0) },
                onJumpPrevious = { jumpCurrentPeriod(-1) }
            )
        }

        // 2. Screenshot-Matched Colorful KPI Card (Row 1: Pending/Dispatch/Delivered/Not Stock, Row 2: Orders/Estimate/PI)
        item(key = "color_kpi_card") {
            DayAnalystColorKpiCard(
                periodTitle = report.dateLabel,
                pendingCount = report.dayPendingOrders.size,
                dispatchCount = report.dayDispatchedOrders.size,
                deliveredCount = report.dayDeliveredOrders.size,
                notStockCount = report.dayNotStockOrders.size,
                totalOrdersCount = report.dayTrackableOrders.size,
                estimateCount = report.estimates.size,
                piCount = report.purchaseOrders.size,
                onTapPending = {
                    showAllActiveForStatus = false
                    activeSection = DayAnalystSection.PENDING
                },
                onTapDispatch = {
                    showAllActiveForStatus = false
                    activeSection = DayAnalystSection.DISPATCH
                },
                onTapDelivered = {
                    activeSection = DayAnalystSection.DELIVERED
                },
                onTapNotStock = {
                    showAllActiveForStatus = false
                    activeSection = DayAnalystSection.NOT_STOCK
                },
                onTapOrders = {
                    activeSection = DayAnalystSection.OVERVIEW
                },
                onShareSummaryPdf = ::shareExecutivePdf,
                onDownloadSummaryPdf = ::downloadExecutivePdf
            )
        }

        // 3. Universal Search Bar
        item(key = "search_bar") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("day_analyst_search_input"),
                placeholder = {
                    Text(
                        text = lang.bi(
                            "Search party, order #, item, godown, staff...",
                            "पार्टी, ऑर्डर #, आइटम, गोदाम या स्टाफ खोजें..."
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted)
                },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = BrandBlue,
                    unfocusedBorderColor = BorderSlate
                )
            )
        }

        // 4. Section Navigation Tabs
        item(key = "section_tabs") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(visibleSections) { sec ->
                    val badgeCount = when (sec) {
                        DayAnalystSection.PENDING -> report.dayPendingOrders.size
                        DayAnalystSection.DISPATCH -> report.dayDispatchedOrders.size
                        DayAnalystSection.DELIVERED -> report.dayDeliveredOrders.size
                        DayAnalystSection.NOT_STOCK -> report.dayNotStockOrders.size
                        DayAnalystSection.STAFF_WORK -> report.staffWorkingDetails.size
                        DayAnalystSection.GODOWN_WISE -> godownReportsToShow.size
                        DayAnalystSection.OVERVIEW -> null
                    }
                    FilterChip(
                        selected = activeSection == sec,
                        onClick = {
                            activeSection = sec
                            selectedGodownFilter = null
                        },
                        label = {
                            val title = lang.bi(sec.en, sec.hi)
                            Text(
                                text = if (badgeCount != null) "$title ($badgeCount)" else title,
                                fontWeight = if (activeSection == sec) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.testTag("analyst_tab_${sec.name.lowercase()}")
                    )
                }
            }
        }

        // 5. Active Tab Content
        when (activeSection) {
            DayAnalystSection.OVERVIEW -> {
                item(key = "quick_pdf_center") {
                    QuickReportExportsCard(
                        report = report,
                        isAdmin = isAdmin,
                        onShareExecutivePdf = ::shareExecutivePdf,
                        onSharePendingPdf = {
                            shareStatusPdf(
                                AnalystStatusPdfType.PENDING,
                                report.allActivePendingOrders,
                                "All Godowns",
                                "All Active"
                            )
                        },
                        onShareDispatchPdf = {
                            shareStatusPdf(
                                AnalystStatusPdfType.DISPATCHED,
                                report.allActiveDispatchedOrders,
                                "All Godowns",
                                "All Active"
                            )
                        },
                        onShareDeliveredPdf = {
                            shareStatusPdf(
                                AnalystStatusPdfType.DELIVERED,
                                report.dayDeliveredOrders,
                                "All Godowns",
                                report.dateLabel
                            )
                        },
                        onShareNotStockPdf = {
                            shareStatusPdf(
                                AnalystStatusPdfType.NOT_STOCK,
                                report.allActiveNotStockOrders,
                                "All Godowns",
                                "All Active"
                            )
                        },
                        onShareAllStaffPdf = {
                            shareStaffPdf(report.staffWorkingDetails, null)
                        },
                        onShareCsv = {
                            DayAnalystExportHelper.shareDayAnalystCsv(context, companyDetails, report)
                                .onFailure { onSnackbarMessage(it.message ?: "CSV share failed") }
                        },
                        onShareWhatsApp = {
                            val summary = DayAnalystExportHelper.buildDayAnalystTextSummary(companyDetails, report)
                            ExportImportUtils.sharePlainTextReport(
                                context = context,
                                subject = "${companyDetails.companyName} — Day Analyst (${report.dateLabel})",
                                body = summary
                            ).onFailure { onSnackbarMessage(it.message ?: "Share failed") }
                        },
                        onOpenFullMonthReport = onOpenFullMonthReport
                    )
                }

                // Period Summary Stats Strip
                item(key = "overview_highlights") {
                    OverviewHighlightsCard(report = report)
                }

                // Top Items Ordered in Period
                if (report.itemAnalytics.isNotEmpty()) {
                    item(key = "overview_items_header") {
                        Text(
                            text = lang.bi(
                                "Item-Wise Summary (${report.itemAnalytics.size})",
                                "आइटम-वार सारांश (${report.itemAnalytics.size})"
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextDark,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    val filteredItems = report.itemAnalytics.filter {
                        normalizedQuery.isBlank() || it.itemName.lowercase(Locale.ENGLISH).contains(normalizedQuery)
                    }
                    items(filteredItems.take(25), key = { "item_${it.itemName}_${it.unit}" }) { row ->
                        OverviewItemRowCard(row = row)
                    }
                }

                // All Orders / Estimates / PI in Period
                val filteredPeriodOrders = report.allDayOrders.filter(::matchesSearch)
                item(key = "overview_orders_header") {
                    Text(
                        text = lang.bi(
                            "All Entries in ${report.dateLabel} (${filteredPeriodOrders.size})",
                            "${report.dateLabel} की सभी एंट्री (${filteredPeriodOrders.size})"
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextDark,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (filteredPeriodOrders.isEmpty()) {
                    item(key = "overview_empty") {
                        AnalystEmptyStateCard(
                            title = lang.bi("No orders recorded for ${report.dateLabel}", "${report.dateLabel} में कोई ऑर्डर नहीं मिला"),
                            subtitle = lang.bi("Switch Date, Month, or Year above to inspect other periods.", "दूसरी तारीख, महीना या साल देखने के लिए ऊपर बदलें।")
                        )
                    }
                } else {
                    items(filteredPeriodOrders, key = { "ov_ord_${it.id}" }) { ord ->
                        val type = when {
                            ord.isDeliveredOrderRecord() -> AnalystStatusPdfType.DELIVERED
                            ord.notStockItemCount() > 0 -> AnalystStatusPdfType.NOT_STOCK
                            ord.dispatchedItemCount() > 0 -> AnalystStatusPdfType.DISPATCHED
                            else -> AnalystStatusPdfType.PENDING
                        }
                        AnalystStatusOrderDetailCard(
                            order = ord,
                            statusType = type,
                            parties = report.parties,
                            onOpenOrder = onOpenOrderInvoice
                        )
                    }
                }
            }

            DayAnalystSection.PENDING,
            DayAnalystSection.DISPATCH,
            DayAnalystSection.DELIVERED,
            DayAnalystSection.NOT_STOCK -> {
                val statusType = currentStatusType ?: AnalystStatusPdfType.PENDING
                val showScopeToggle = statusType != AnalystStatusPdfType.DELIVERED
                val scopeLabel = if (showScopeToggle && showAllActiveForStatus) "All Active" else report.dateLabel
                val godownLabel = effectiveGodownFilter ?: "All Godowns"

                item(key = "status_action_bar_${statusType.name}") {
                    StatusPdfActionBar(
                        statusType = statusType,
                        orderCount = filteredStatusOrders.size,
                        showScopeToggle = showScopeToggle,
                        showAllActive = showAllActiveForStatus,
                        onScopeChange = {
                            showAllActiveForStatus = it
                            selectedGodownFilter = null
                        },
                        periodLabel = report.dateLabel,
                        availableGodowns = statusGodownOptions,
                        selectedGodown = effectiveGodownFilter,
                        onSelectGodown = { selectedGodownFilter = it },
                        onSharePdf = { shareStatusPdf(statusType, filteredStatusOrders, godownLabel, scopeLabel) },
                        onDownloadPdf = { downloadStatusPdf(statusType, filteredStatusOrders, godownLabel, scopeLabel) }
                    )
                }

                if (filteredStatusOrders.isEmpty()) {
                    item(key = "status_empty_${statusType.name}") {
                        AnalystEmptyStateCard(
                            title = lang.bi(
                                "No ${statusType.badgeLabel} orders found",
                                "कोई ${statusType.badgeLabel} ऑर्डर नहीं मिला"
                            ),
                            subtitle = lang.bi(
                                "Try switching between All Active & ${report.dateLabel} or clear filters.",
                                "All Active व ${report.dateLabel} बदलकर देखें या सर्च हटाएं।"
                            )
                        )
                    }
                } else {
                    items(filteredStatusOrders, key = { "st_${statusType.name}_${it.id}" }) { order ->
                        AnalystStatusOrderDetailCard(
                            order = order,
                            statusType = statusType,
                            parties = report.parties,
                            onOpenOrder = { ord ->
                                if (statusType == AnalystStatusPdfType.PENDING) {
                                    onOpenOrderPendingItems(ord)
                                } else {
                                    onOpenOrderInvoice(ord)
                                }
                            }
                        )
                    }
                }
            }

            DayAnalystSection.STAFF_WORK -> {
                item(key = "staff_header_card") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, BorderSlate),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Groups,
                                    contentDescription = null,
                                    tint = BrandBlue,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = lang.bi("Staff Working Full Report", "स्टाफ वर्किंग फुल रिपोर्ट"),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextDark
                                    )
                                    Text(
                                        text = lang.bi(
                                            "Orders, PI, Estimates, Deliveries & Deleted Entries • Clean Party Name & Address PDF",
                                            "ऑर्डर, PI, एस्टीमेट, डिलीवरी व डिलीट एंट्री • PDF में सिर्फ पार्टी नाम, पता व पूरा ऑर्डर"
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { shareStaffPdf(filteredStaffWorking, null) },
                                    enabled = filteredStaffWorking.isNotEmpty(),
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("staff_share_all_pdf_btn")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = lang.bi("Share All Staff PDF", "सभी स्टाफ PDF शेयर"),
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = { downloadStaffPdf(filteredStaffWorking, null) },
                                    enabled = filteredStaffWorking.isNotEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("staff_save_all_pdf_btn")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = "Save All Staff PDF", tint = BrandBlue, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(lang.bi("Save", "सेव"), color = BrandBlue, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                if (filteredStaffWorking.isEmpty()) {
                    item(key = "staff_empty") {
                        AnalystEmptyStateCard(
                            title = lang.bi("No staff activity in ${report.dateLabel}", "${report.dateLabel} में कोई स्टाफ एंट्री नहीं मिली"),
                            subtitle = lang.bi("Select Month or Year mode above to view complete staff working reports.", "पूरे महीने या साल की स्टाफ रिपोर्ट के लिए ऊपर Month या Year चुनें।")
                        )
                    }
                } else {
                    items(filteredStaffWorking, key = { "staff_${it.staffName}" }) { staff ->
                        StaffWorkingDetailCard(
                            staff = staff,
                            parties = report.parties,
                            onOpenOrder = onOpenOrderInvoice,
                            onShareStaffPdf = { s -> shareStaffPdf(listOf(s), s.staffName) },
                            onDownloadStaffPdf = { s -> downloadStaffPdf(listOf(s), s.staffName) }
                        )
                    }
                }
            }

            DayAnalystSection.GODOWN_WISE -> {
                item(key = "godown_header_card") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, BorderSlate),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = lang.bi("Godown-Wise Complete Reports", "गोदाम-वार पूरी रिपोर्ट"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextDark
                            )
                            Text(
                                text = lang.bi(
                                    "Share Full Godown PDF or individual Pending / Dispatch / Delivered / Not Stock PDFs for each godown.",
                                    "हर गोदाम का अलग-अलग Pending, Dispatch, Delivered, Not Stock या Full PDF शेयर करें।"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = showAllActiveForGodown,
                                    onClick = { showAllActiveForGodown = true },
                                    label = { Text(lang.bi("All Active Backlog", "सभी एक्टिव"), maxLines = 1) }
                                )
                                FilterChip(
                                    selected = !showAllActiveForGodown,
                                    onClick = { showAllActiveForGodown = false },
                                    label = { Text(report.dateLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }
                }

                if (godownReportsToShow.isEmpty()) {
                    item(key = "godown_empty") {
                        AnalystEmptyStateCard(
                            title = lang.bi("No godown records found", "कोई गोदाम रिकॉर्ड नहीं मिला"),
                            subtitle = lang.bi("Switch between All Active and ${report.dateLabel} to inspect godown activity.", "गोदाम की जानकारी के लिए ऊपर अवधि बदलें।")
                        )
                    }
                } else {
                    items(godownReportsToShow, key = { "gd_${it.godownLabel}" }) { godown ->
                        GodownFullStatusCard(
                            godown = godown,
                            onShareFullGodownPdf = { g ->
                                DayAnalystExportHelper.shareGodownFullPdf(
                                    context = context,
                                    company = companyDetails,
                                    report = report,
                                    godown = g
                                ).onFailure { onSnackbarMessage(it.message ?: "Godown PDF failed") }
                            },
                            onShareGodownStatusPdf = { g, statusType ->
                                val list = when (statusType) {
                                    AnalystStatusPdfType.PENDING -> g.pendingOrders
                                    AnalystStatusPdfType.DISPATCHED -> g.dispatchedOrders
                                    AnalystStatusPdfType.DELIVERED -> g.deliveredOrders
                                    AnalystStatusPdfType.NOT_STOCK -> g.notStockOrders
                                }
                                val scope = if (showAllActiveForGodown && statusType != AnalystStatusPdfType.DELIVERED) {
                                    "All Active"
                                } else {
                                    report.dateLabel
                                }
                                shareStatusPdf(statusType, list, g.godownLabel, scope)
                            },
                            onOpenOrder = onOpenOrderInvoice
                        )
                    }
                }
            }
        }
    }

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
                        datePickerState.selectedDateMillis?.let { millis ->
                            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = millis
                            }
                            selectedYear = utcCal.get(Calendar.YEAR)
                            selectedMonth0 = utcCal.get(Calendar.MONTH)
                            selectedDay = utcCal.get(Calendar.DAY_OF_MONTH)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(lang.bi("OK", "ठीक है"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(lang.bi("Cancel", "रद्द करें"))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun PeriodModeSelectorCard(
    periodMode: DayAnalystPeriodMode,
    dateLabel: String,
    onModeChange: (DayAnalystPeriodMode) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onOpenDatePicker: () -> Unit,
    onJumpCurrent: () -> Unit,
    onJumpPrevious: () -> Unit
) {
    val lang = LocalAppLanguage.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, BorderSlate),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 3-way Date / Month / Year segmented pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFF1F5F9))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    DayAnalystPeriodMode.DATE to lang.bi("Date Wise", "तारीख"),
                    DayAnalystPeriodMode.MONTH to lang.bi("Month Wise", "महीना"),
                    DayAnalystPeriodMode.YEAR to lang.bi("Year Wise", "साल")
                ).forEach { (mode, label) ->
                    val selected = periodMode == mode
                    Surface(
                        onClick = { onModeChange(mode) },
                        shape = RoundedCornerShape(9.dp),
                        color = if (selected) Color.White else Color.Transparent,
                        shadowElevation = if (selected) 1.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .testTag("period_mode_${mode.name.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) BrandBlue else TextMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // < Period Label > Stepper
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onPrev,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("period_prev_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous",
                        tint = TextDark
                    )
                }

                Surface(
                    onClick = onOpenDatePicker,
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFEFF6FF),
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .heightIn(min = 44.dp)
                        .testTag("period_picker_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (periodMode == DayAnalystPeriodMode.DATE) Icons.Default.Today else Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = BrandBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("period_next_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next",
                        tint = TextDark
                    )
                }
            }

            // Quick jump buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val (currentLbl, prevLbl) = when (periodMode) {
                    DayAnalystPeriodMode.DATE -> lang.bi("Today", "आज") to lang.bi("Yesterday", "कल")
                    DayAnalystPeriodMode.MONTH -> lang.bi("This Month", "इस महीने") to lang.bi("Last Month", "पिछला महीना")
                    DayAnalystPeriodMode.YEAR -> lang.bi("This Year", "इस साल") to lang.bi("Last Year", "पिछला साल")
                }
                OutlinedButton(
                    onClick = onJumpCurrent,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BorderSlate),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                ) {
                    Text(currentLbl, style = MaterialTheme.typography.labelMedium, color = TextDark)
                }
                OutlinedButton(
                    onClick = onJumpPrevious,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BorderSlate),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                ) {
                    Text(prevLbl, style = MaterialTheme.typography.labelMedium, color = TextMuted)
                }
            }
        }
    }
}

@Composable
private fun QuickReportExportsCard(
    report: DayAnalystReportData,
    isAdmin: Boolean,
    onShareExecutivePdf: () -> Unit,
    onSharePendingPdf: () -> Unit,
    onShareDispatchPdf: () -> Unit,
    onShareDeliveredPdf: () -> Unit,
    onShareNotStockPdf: () -> Unit,
    onShareAllStaffPdf: () -> Unit,
    onShareCsv: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onOpenFullMonthReport: () -> Unit
) {
    val lang = LocalAppLanguage.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, BorderSlate),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = lang.bi("One-Tap PDF & Report Share", "1-टैप PDF और रिपोर्ट शेयर"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = TextDark
            )

            // Status PDFs 2x2 grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickPdfPill(
                    title = "Pending PDF",
                    count = report.allActivePendingOrders.size,
                    accent = Color(0xFFDC2626),
                    softBg = Color(0xFFFEF2F2),
                    onClick = onSharePendingPdf,
                    modifier = Modifier.weight(1f)
                )
                QuickPdfPill(
                    title = "Dispatch PDF",
                    count = report.allActiveDispatchedOrders.size,
                    accent = Color(0xFFD97706),
                    softBg = Color(0xFFFFFBEB),
                    onClick = onShareDispatchPdf,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickPdfPill(
                    title = "Delivered PDF",
                    count = report.dayDeliveredOrders.size,
                    accent = Color(0xFF15803D),
                    softBg = Color(0xFFF0FDF4),
                    onClick = onShareDeliveredPdf,
                    modifier = Modifier.weight(1f)
                )
                QuickPdfPill(
                    title = "Not Stock PDF",
                    count = report.allActiveNotStockOrders.size,
                    accent = Color(0xFF7C3AED),
                    softBg = Color(0xFFF5F3FF),
                    onClick = onShareNotStockPdf,
                    modifier = Modifier.weight(1f)
                )
            }

            if (isAdmin) {
                QuickPdfPill(
                    title = lang.bi("Full Staff Working PDF (Clean Party & Address)", "स्टाफ वर्किंग फुल PDF"),
                    count = report.staffWorkingDetails.size,
                    accent = BrandBlue,
                    softBg = Color(0xFFEFF6FF),
                    onClick = onShareAllStaffPdf,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(color = BorderSlate)

            // Executive PDF / CSV / WhatsApp row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onShareExecutivePdf,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Summary", style = MaterialTheme.typography.labelMedium, color = BrandBlue, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onShareCsv,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                ) {
                    Icon(Icons.Default.TableChart, contentDescription = null, tint = Color(0xFF0D9488), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Excel/CSV", style = MaterialTheme.typography.labelMedium, color = Color(0xFF0D9488), maxLines = 1)
                }
                OutlinedButton(
                    onClick = onShareWhatsApp,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = Color(0xFF15803D), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Text", style = MaterialTheme.typography.labelMedium, color = Color(0xFF15803D), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun QuickPdfPill(
    title: String,
    count: Int,
    accent: Color,
    softBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        color = softBg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.PictureAsPdf,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(6.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = accent
            ) {
                Text(
                    text = count.toString(),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun OverviewHighlightsCard(report: DayAnalystReportData) {
    val lang = LocalAppLanguage.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, BorderSlate),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = lang.bi("Active Totals & Period Metrics", "एक्टिव टोटल व अवधि विवरण"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = TextDark
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricMiniColumn(
                    label = lang.bi("All Active Pending", "कुल एक्टिव पेंडिंग"),
                    value = "${report.allActivePendingOrders.size} Ord",
                    accent = Color(0xFFDC2626),
                    modifier = Modifier.weight(1f)
                )
                MetricMiniColumn(
                    label = lang.bi("All Active Dispatch", "कुल डिस्पैच"),
                    value = "${report.allActiveDispatchedOrders.size} Ord",
                    accent = Color(0xFFD97706),
                    modifier = Modifier.weight(1f)
                )
                MetricMiniColumn(
                    label = lang.bi("Period Deleted", "डिलीट एंट्री"),
                    value = "${report.periodDeletedEntries.size}",
                    accent = Color(0xFF7C3AED),
                    modifier = Modifier.weight(1f)
                )
            }
            if (report.dayPaymentsTotal > 0.0 || report.dayPartiesAdded.isNotEmpty()) {
                HorizontalDivider(color = BorderSlate)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${lang.bi("Payments", "पेमेंट")}: ${BdEntFormatter.formatInr(report.dayPaymentsTotal, showDecimals = false)} (${report.dayPayments.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF15803D),
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${lang.bi("New Parties", "नई पार्टी")}: ${report.dayPartiesAdded.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricMiniColumn(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OverviewItemRowCard(row: DayItemAnalyticsRow) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, BorderSlate),
        modifier = Modifier.fillMaxWidth()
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
                    text = row.itemName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextDark,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${row.orderCount} orders • Del: ${BdEntFormatter.formatQty(row.deliveredQty)} • Pend: ${BdEntFormatter.formatQty(row.pendingQty)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${BdEntFormatter.formatQty(row.totalQty)} ${row.unit}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = BrandBlue
            )
        }
    }
}

@Composable
private fun AnalystEmptyStateCard(
    title: String,
    subtitle: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, BorderSlate),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = TextDark
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
    }
}

private fun buildPeriodGodownReports(report: DayAnalystReportData): List<DayGodownFullReport> {
    val allOrders = (report.dayPendingOrders + report.dayDispatchedOrders + report.dayDeliveredOrders + report.dayNotStockOrders)
        .distinctBy { it.id }
    val pendingByG = report.dayPendingOrders.groupBy { DayAnalystPdfBuilder.resolveGodownLabel(it) }
    val dispByG = report.dayDispatchedOrders.groupBy { DayAnalystPdfBuilder.resolveGodownLabel(it) }
    val delByG = report.dayDeliveredOrders.groupBy { DayAnalystPdfBuilder.resolveGodownLabel(it) }
    val nsByG = report.dayNotStockOrders.groupBy { DayAnalystPdfBuilder.resolveGodownLabel(it) }

    val allLabels = (pendingByG.keys + dispByG.keys + delByG.keys + nsByG.keys).distinct()
    val ordered = OrderLocationGroup.entries.map { it.label }.filter { it in allLabels } +
        allLabels.filter { lbl -> OrderLocationGroup.entries.none { it.label == lbl } }.sorted()

    return ordered.mapNotNull { label ->
        val pend = pendingByG[label].orEmpty()
        val disp = dispByG[label].orEmpty()
        val del = delByG[label].orEmpty()
        val ns = nsByG[label].orEmpty()
        if (pend.isEmpty() && disp.isEmpty() && del.isEmpty() && ns.isEmpty()) return@mapNotNull null

        val pItems = pend.flatMap { order ->
            order.strictPendingItemsWithIndex().map { (idx, item) ->
                PendingOrderItem(order = order, itemIndex = idx, item = item)
            }
        }
        val itemSummary = pItems.groupBy {
            "${it.item.productName.trim().lowercase(Locale.ENGLISH)}|${it.item.unit.trim().lowercase(Locale.ENGLISH)}"
        }.values.map { list ->
            val first = list.first()
            DayItemAnalyticsRow(
                itemName = first.item.productName.trim(),
                unit = first.item.unit.trim(),
                orderCount = list.map { it.order.id }.distinct().size,
                totalQty = list.sumOf { it.item.quantity },
                deliveredQty = 0.0,
                pendingQty = list.sumOf { it.item.quantity },
                totalAmount = list.sumOf { it.item.lineTotal }
            )
        }.sortedByDescending { it.pendingQty }

        val group = OrderLocationGroup.entries.firstOrNull { it.label == label }
            ?: allOrders.firstOrNull { DayAnalystPdfBuilder.resolveGodownLabel(it) == label }?.resolvedLocationGroup()

        DayGodownFullReport(
            group = group,
            godownLabel = label,
            isWarehouseGodown = group == OrderLocationGroup.LOCAL_INDORE ||
                group == OrderLocationGroup.OUT_OF_INDORE ||
                label.contains("Godown", ignoreCase = true) ||
                label.contains("Warehouse", ignoreCase = true),
            pendingOrders = pend,
            dispatchedOrders = disp,
            deliveredOrders = del,
            notStockOrders = ns,
            pendingItems = pItems,
            pendingItemSummary = itemSummary
        )
    }
}
