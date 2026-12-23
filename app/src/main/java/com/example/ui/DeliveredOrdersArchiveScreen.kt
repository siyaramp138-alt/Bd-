package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BdEntFormatter
import com.example.data.BusinessFirm
import com.example.data.CompanyDetails
import com.example.data.CompanyDetailsStore
import com.example.data.Order
import com.example.data.OrderLocationGroup
import com.example.data.OrderSplitFamilySummary
import com.example.data.OrderStatus
import com.example.data.bi
import com.example.data.buildOrderSplitFamilyMap
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalBdEntColors
import com.example.viewmodel.BdEntUiState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private sealed interface DeliveredArchiveLevel {
    data object Root : DeliveredArchiveLevel
    data class YearFolder(val year: Int) : DeliveredArchiveLevel
    data class MonthFolder(val year: Int, val month: Int, val fromYearFolder: Boolean) : DeliveredArchiveLevel
    data class DateFolder(
        val year: Int,
        val month: Int,
        val day: Int,
        val fromMonthFolder: Boolean,
        val fromYearFolder: Boolean
    ) : DeliveredArchiveLevel
}

private data class DeliveredOrderWithDate(
    val order: Order,
    val deliveredAtMillis: Long,
    val year: Int,
    val month: Int, // Calendar.JANUARY (0) .. Calendar.DECEMBER (11)
    val day: Int
)

private data class DeliveredDateBucket(
    val year: Int,
    val month: Int,
    val day: Int,
    val dateLabel: String,
    val weekdayLabel: String,
    val orders: List<DeliveredOrderWithDate>
) {
    val sortKey: Int get() = year * 10000 + (month + 1) * 100 + day
    val totalItems: Int get() = orders.sumOf { it.order.deliveredPortionItemCount() }
}

private data class DeliveredMonthBucket(
    val year: Int,
    val month: Int,
    val monthLabel: String,
    val dateBuckets: List<DeliveredDateBucket>
) {
    val sortKey: Int get() = year * 100 + (month + 1)
    val orderCount: Int get() = dateBuckets.sumOf { it.orders.size }
    val dayCount: Int get() = dateBuckets.size
}

private data class DeliveredYearBucket(
    val year: Int,
    val monthBuckets: List<DeliveredMonthBucket>
) {
    val orderCount: Int get() = monthBuckets.sumOf { it.orderCount }
    val monthCount: Int get() = monthBuckets.size
}

private fun formatArchiveDateLabel(year: Int, month: Int, day: Int): Pair<String, String> {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month)
        set(Calendar.DAY_OF_MONTH, day)
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
    }
    val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
    val dayFmt = SimpleDateFormat("EEEE", Locale.ENGLISH)
    return dateFmt.format(cal.time) to dayFmt.format(cal.time)
}

private fun formatArchiveMonthLabel(year: Int, month: Int): String {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    return SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(cal.time)
}

@Composable
fun DeliveredOrdersArchiveScreen(
    state: BdEntUiState.Ready,
    isAdmin: Boolean,
    isMainAdmin: Boolean = isAdmin,
    currentUserUid: String = "",
    allowedLocationGroups: Set<OrderLocationGroup> = OrderLocationGroup.entries.toSet(),
    companyDetails: CompanyDetails = CompanyDetails(),
    onSelectFirm: (BusinessFirm) -> Unit = {},
    onOpenInvoice: (Order) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalBdEntColors.current
    val theme = LocalAppThemePreset.current
    val isDark = semantic.isDark
    val isPearlLight = !isDark && theme == AppThemePreset.SOFT_PEARL

    var archiveClockMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            archiveClockMillis = System.currentTimeMillis()
        }
    }

    var selectedFirmFilter by remember { mutableStateOf<BusinessFirm?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var currentLevel by remember { mutableStateOf<DeliveredArchiveLevel>(DeliveredArchiveLevel.Root) }

    fun navigateUpOneLevel() {
        currentLevel = when (val lvl = currentLevel) {
            is DeliveredArchiveLevel.Root -> {
                onBack()
                DeliveredArchiveLevel.Root
            }
            is DeliveredArchiveLevel.YearFolder -> DeliveredArchiveLevel.Root
            is DeliveredArchiveLevel.MonthFolder -> {
                if (lvl.fromYearFolder) DeliveredArchiveLevel.YearFolder(lvl.year)
                else DeliveredArchiveLevel.Root
            }
            is DeliveredArchiveLevel.DateFolder -> {
                if (lvl.fromMonthFolder) {
                    DeliveredArchiveLevel.MonthFolder(
                        year = lvl.year,
                        month = lvl.month,
                        fromYearFolder = lvl.fromYearFolder
                    )
                } else {
                    DeliveredArchiveLevel.Root
                }
            }
        }
    }

    BackHandler(enabled = true) {
        navigateUpOneLevel()
    }

    val allFirmDetails = remember(companyDetails.firmId) {
        CompanyDetailsStore.loadAllFirms(context)
    }

    val allConfirmedOrders = remember(state.orders) {
        state.orders.filterNot { it.isEstimate() || it.isPurchaseOrder() }
    }
    val splitFamilyMap = remember(allConfirmedOrders) {
        buildOrderSplitFamilyMap(allConfirmedOrders)
    }

    // Role-scoped delivered entries:
    // - Main Admin: ALL delivered orders & delivered portions across all firms & locations
    // - Second Admin: delivered orders & portions strictly inside their allowed Warehouse/Counter locations
    // - Employee: ONLY delivered orders & delivered split/partial entries from orders placed by this Employee
    val allArchivedDelivered = remember(allConfirmedOrders, isMainAdmin, isAdmin, allowedLocationGroups, currentUserUid) {
        when {
            isMainAdmin -> {
                allConfirmedOrders
                    .filter { it.hasDeliveredPortion() }
                    .sortedByDescending { it.deliveredPortionTimestampMillis() }
            }
            isAdmin -> {
                allConfirmedOrders
                    .filter { order ->
                        val grp = order.resolvedLocationGroup()
                        if (grp != null) {
                            grp in allowedLocationGroups
                        } else {
                            allowedLocationGroups.size >= OrderLocationGroup.entries.size
                        }
                    }
                    .filter { it.hasDeliveredPortion() }
                    .sortedByDescending { it.deliveredPortionTimestampMillis() }
            }
            else -> {
                val ownedFamilyKeys = allConfirmedOrders
                    .asSequence()
                    .filter { it.createdByUid == currentUserUid }
                    .map { it.splitFamilyKey() }
                    .toSet()
                allConfirmedOrders
                    .filter { order ->
                        currentUserUid.isBlank() ||
                            order.createdByUid == currentUserUid ||
                            (order.isSplitChildOrder() && order.splitFamilyKey() in ownedFamilyKeys)
                    }
                    .filter { it.hasDeliveredPortion() }
                    .sortedByDescending { it.deliveredPortionTimestampMillis() }
            }
        }
    }

    val firmCounts = remember(allArchivedDelivered) {
        BusinessFirm.entries.associateWith { firm ->
            allArchivedDelivered.count { CompanyDetailsStore.getOrderFirm(context, it) == firm }
        }
    }

    val firmFilteredArchived = remember(allArchivedDelivered, selectedFirmFilter) {
        if (selectedFirmFilter == null) {
            allArchivedDelivered
        } else {
            allArchivedDelivered.filter { CompanyDetailsStore.getOrderFirm(context, it) == selectedFirmFilter }
        }
    }

    val datedOrders = remember(firmFilteredArchived) {
        val cal = Calendar.getInstance()
        firmFilteredArchived.map { order ->
            val ts = order.deliveredPortionTimestampMillis()
            cal.timeInMillis = ts
            DeliveredOrderWithDate(
                order = order,
                deliveredAtMillis = ts,
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH),
                day = cal.get(Calendar.DAY_OF_MONTH)
            )
        }
    }

    // Current calendar year & month drive automatic rollover:
    // - Current month -> daily Date folders directly at Root
    // - Completed months of current year -> automatic Month folders at Root
    // - Completed previous years -> automatic Year folders at Root
    val nowCal = remember(archiveClockMillis) {
        Calendar.getInstance().apply { timeInMillis = archiveClockMillis }
    }
    val currentYear = nowCal.get(Calendar.YEAR)
    val currentMonth = nowCal.get(Calendar.MONTH)
    val currentMonthTitle = remember(currentYear, currentMonth) {
        formatArchiveMonthLabel(currentYear, currentMonth)
    }

    val currentMonthDateBuckets = remember(datedOrders, currentYear, currentMonth) {
        datedOrders
            .filter { it.year == currentYear && it.month == currentMonth }
            .groupBy { Triple(it.year, it.month, it.day) }
            .map { (key, list) ->
                val (dateLbl, weekdayLbl) = formatArchiveDateLabel(key.first, key.second, key.third)
                DeliveredDateBucket(
                    year = key.first,
                    month = key.second,
                    day = key.third,
                    dateLabel = dateLbl,
                    weekdayLabel = weekdayLbl,
                    orders = list.sortedByDescending { it.deliveredAtMillis }
                )
            }
            .sortedByDescending { it.sortKey }
    }

    val completedMonthsCurrentYear = remember(datedOrders, currentYear, currentMonth) {
        datedOrders
            .filter { it.year == currentYear && it.month != currentMonth }
            .groupBy { it.month }
            .map { (m, monthOrders) ->
                val days = monthOrders
                    .groupBy { it.day }
                    .map { (d, dayList) ->
                        val (dateLbl, weekdayLbl) = formatArchiveDateLabel(currentYear, m, d)
                        DeliveredDateBucket(
                            year = currentYear,
                            month = m,
                            day = d,
                            dateLabel = dateLbl,
                            weekdayLabel = weekdayLbl,
                            orders = dayList.sortedByDescending { it.deliveredAtMillis }
                        )
                    }
                    .sortedByDescending { it.sortKey }
                DeliveredMonthBucket(
                    year = currentYear,
                    month = m,
                    monthLabel = formatArchiveMonthLabel(currentYear, m),
                    dateBuckets = days
                )
            }
            .sortedByDescending { it.sortKey }
    }

    val completedPreviousYears = remember(datedOrders, currentYear) {
        datedOrders
            .filter { it.year != currentYear }
            .groupBy { it.year }
            .map { (yr, yearOrders) ->
                val months = yearOrders
                    .groupBy { it.month }
                    .map { (m, monthOrders) ->
                        val days = monthOrders
                            .groupBy { it.day }
                            .map { (d, dayList) ->
                                val (dateLbl, weekdayLbl) = formatArchiveDateLabel(yr, m, d)
                                DeliveredDateBucket(
                                    year = yr,
                                    month = m,
                                    day = d,
                                    dateLabel = dateLbl,
                                    weekdayLabel = weekdayLbl,
                                    orders = dayList.sortedByDescending { it.deliveredAtMillis }
                                )
                            }
                            .sortedByDescending { it.sortKey }
                        DeliveredMonthBucket(
                            year = yr,
                            month = m,
                            monthLabel = formatArchiveMonthLabel(yr, m),
                            dateBuckets = days
                        )
                    }
                    .sortedByDescending { it.sortKey }
                DeliveredYearBucket(
                    year = yr,
                    monthBuckets = months
                )
            }
            .sortedByDescending { it.year }
    }

    val searchMatches = remember(datedOrders, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) emptyList()
        else datedOrders.filter { entry ->
            val o = entry.order
            o.partyName.lowercase(Locale.ROOT).contains(q) ||
                o.orderNumber.lowercase(Locale.ROOT).contains(q) ||
                o.orderLocation.lowercase(Locale.ROOT).contains(q) ||
                o.partyGstOrAddress.lowercase(Locale.ROOT).contains(q) ||
                o.createdByName.lowercase(Locale.ROOT).contains(q) ||
                o.deliveryBoyName.lowercase(Locale.ROOT).contains(q) ||
                o.items.any { it.productName.lowercase(Locale.ROOT).contains(q) }
        }
    }

    val partyAddressFallbackById = remember(state.parties) {
        state.parties.associate { it.id to it.gstOrAddress }
    }
    val partyAddressFallbackByName = remember(state.parties) {
        state.parties.associate { it.name.trim().lowercase(Locale.ROOT) to it.gstOrAddress }
    }

    fun resolvePartyAddress(order: Order): String {
        val direct = order.partyGstOrAddress.trim()
        if (direct.isNotBlank()) return direct
        if (order.partyId.isNotBlank()) {
            partyAddressFallbackById[order.partyId]?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return partyAddressFallbackByName[order.partyName.trim().lowercase(Locale.ROOT)].orEmpty()
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(
                    if (isDark) {
                        Brush.verticalGradient(listOf(theme.darkCanvas, theme.darkSurface))
                    } else if (isPearlLight) {
                        Brush.verticalGradient(
                            0f to theme.lightBgTop,
                            0.48f to theme.lightBgMid,
                            1f to theme.lightBgBottom
                        )
                    } else {
                        Brush.verticalGradient(
                            0f to theme.lightBgTop,
                            0.32f to theme.lightSheetTop,
                            1f to theme.lightSheetBottom
                        )
                    }
                )
        ) {
            // Top Header
            Surface(
                color = if (isDark) theme.darkCardTop else Color.White,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { navigateUpOneLevel() },
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("delivered_archive_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = bi("Back", "वापस"),
                            tint = if (isDark) Color.White else Color(0xFF1A2538)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF16A34A).copy(alpha = if (isDark) 0.24f else 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TaskAlt,
                            contentDescription = null,
                            tint = Color(0xFF16A34A),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = bi("Order Delivered", "ऑर्डर डिलीवर रिकॉर्ड"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) Color.White else Color(0xFF142033),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isMainAdmin || isAdmin) {
                                bi(
                                    "All Deliveries • Instant Date → Month → Year",
                                    "सभी डिलीवरी • तारीख → महीना → साल"
                                )
                            } else {
                                bi(
                                    "My Orders Delivered • Date → Month → Year",
                                    "मेरे ऑर्डर की डिलीवरी • तारीख → महीना → साल"
                                )
                            },
                            fontSize = 11.sp,
                            color = if (isDark) Color(0xFF9EB0C8) else Color(0xFF607089),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF16A34A).copy(alpha = if (isDark) 0.26f else 0.12f),
                        border = BorderStroke(1.dp, Color(0xFF16A34A).copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "${firmFilteredArchived.size}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF16A34A),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("delivered_archive_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                // Compact Firm Row (same clean row-wise Dashboard style)
                item(key = "archive_firm_row") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delivered_archive_firm_row"),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        allFirmDetails.forEach { details ->
                            val firm = details.resolvedFirm()
                            val selected = selectedFirmFilter == firm
                            val countForFirm = firmCounts[firm] ?: 0
                            val accent = when (firm) {
                                BusinessFirm.BD_ENTERPRISES -> Color(0xFF1B8A3D)
                                BusinessFirm.SHARDA_SALES_CORPORATION -> Color(0xFFEA580C)
                                BusinessFirm.SHREE_NARAYAN_GROUP -> Color(0xFF1565C0)
                            }
                            Surface(
                                onClick = {
                                    selectedFirmFilter = if (selectedFirmFilter == firm) null else firm
                                    if (selectedFirmFilter != null) onSelectFirm(firm)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isDark) {
                                    if (selected) accent.copy(alpha = 0.22f) else theme.darkCardTop
                                } else {
                                    Color.White
                                },
                                shadowElevation = if (selected) 6.dp else 2.dp,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) accent else if (isDark) theme.darkCardBorder else Color(0xFFE3EAF4)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("delivered_archive_firm_${firm.id}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 5.dp, vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        FirmLogoAvatar(
                                            firm = firm,
                                            logoBase64 = details.logoBase64,
                                            size = 26.dp
                                        )
                                        Column {
                                            Text(
                                                text = firm.shortLabel,
                                                fontSize = 10.5.sp,
                                                lineHeight = 12.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (selected) accent else if (isDark) Color.White else Color(0xFF1A2538),
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "$countForFirm",
                                                fontSize = 10.5.sp,
                                                lineHeight = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) accent else if (isDark) Color(0xFFA0B0C8) else Color(0xFF5A6B82),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .height(2.5.dp)
                                            .width(if (selected) 24.dp else 0.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(accent)
                                    )
                                }
                            }
                        }

                        val allSelected = selectedFirmFilter == null
                        val allAccent = Color(0xFF16A34A)
                        Surface(
                            onClick = { selectedFirmFilter = null },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDark) {
                                if (allSelected) allAccent.copy(alpha = 0.24f) else theme.darkCardTop
                            } else {
                                if (allSelected) Color(0xFFECFDF5) else Color.White
                            },
                            shadowElevation = if (allSelected) 5.dp else 2.dp,
                            border = BorderStroke(
                                width = if (allSelected) 1.5.dp else 1.dp,
                                color = if (allSelected) allAccent else if (isDark) theme.darkCardBorder else Color(0xFFE3EAF4)
                            ),
                            modifier = Modifier
                                .width(56.dp)
                                .height(50.dp)
                                .testTag("delivered_archive_firm_all")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = bi("All", "सभी"),
                                    fontSize = 10.5.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (allSelected) allAccent else if (isDark) Color.White else Color(0xFF1A2538),
                                    maxLines = 1
                                )
                                Text(
                                    text = "${allArchivedDelivered.size}",
                                    fontSize = 11.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (allSelected) allAccent else if (isDark) Color(0xFFA0B0C8) else Color(0xFF5A6B82),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Search bar across all archived delivered orders
                item(key = "archive_search") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = bi("Search party, order #, item, city...", "पार्टी, ऑर्डर #, आइटम, शहर खोजें..."),
                                color = if (isDark) Color(0xFF9EB0C8) else Color(0xFF7B8CA3)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = Color(0xFF16A34A),
                                modifier = Modifier.size(21.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = bi("Clear", "साफ़ करें")
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(26.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF16A34A),
                            unfocusedBorderColor = if (isDark) theme.darkCardBorder else Color(0xFFD5DFEC),
                            focusedContainerColor = if (isDark) theme.darkCardTop else Color.White,
                            unfocusedContainerColor = if (isDark) theme.darkCardTop else Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delivered_archive_search")
                    )
                }

                // Breadcrumb trail when inside a folder
                if (searchQuery.isBlank() && currentLevel != DeliveredArchiveLevel.Root) {
                    item(key = "archive_breadcrumbs") {
                        ArchiveBreadcrumbStrip(
                            level = currentLevel,
                            isDark = isDark,
                            onJumpRoot = { currentLevel = DeliveredArchiveLevel.Root },
                            onJumpYear = { yr -> currentLevel = DeliveredArchiveLevel.YearFolder(yr) },
                            onJumpMonth = { yr, m, fromYr ->
                                currentLevel = DeliveredArchiveLevel.MonthFolder(yr, m, fromYr)
                            }
                        )
                    }
                }

                // Content Body: Search Results OR Automatic Date -> Month -> Year Folder Hierarchy
                if (searchQuery.isNotBlank()) {
                    if (searchMatches.isEmpty()) {
                        item(key = "archive_search_empty") {
                            ArchiveEmptyNotice(
                                title = bi("No matching delivered orders", "कोई मिलते-जुलते डिलीवर ऑर्डर नहीं मिले"),
                                subtitle = bi(
                                    "Try another party name, order number, city, or item.",
                                    "दूसरा पार्टी नाम, ऑर्डर नंबर, शहर या आइटम खोजें।"
                                ),
                                isDark = isDark
                            )
                        }
                    } else {
                        item(key = "archive_search_count") {
                            Text(
                                text = bi(
                                    "${searchMatches.size} Delivered Order${if (searchMatches.size == 1) "" else "s"} Found",
                                    "${searchMatches.size} डिलीवर ऑर्डर मिले"
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) Color(0xFF9EB0C8) else Color(0xFF475569)
                            )
                        }
                        items(searchMatches, key = { "search_${it.order.id}" }) { entry ->
                            ArchivedDeliveredOrderCard(
                                entry = entry,
                                splitFamilySummary = splitFamilyMap[entry.order.splitFamilyKey()],
                                partyAddress = resolvePartyAddress(entry.order),
                                isDark = isDark,
                                onClick = { onOpenInvoice(entry.order) }
                            )
                        }
                    }
                } else {
                    when (val lvl = currentLevel) {
                        is DeliveredArchiveLevel.Root -> {
                            if (datedOrders.isEmpty()) {
                                item(key = "archive_root_empty") {
                                    ArchiveEmptyNotice(
                                        title = bi("No delivered orders yet", "अभी कोई डिलीवर ऑर्डर नहीं है"),
                                        subtitle = bi(
                                            "As soon as an order is delivered, it moves here immediately under its delivery date (Date → Month → Year).",
                                            "ऑर्डर डिलीवर होते ही तुरंत उसकी तारीख के फोल्डर में यहाँ सेव हो जाएगा (तारीख → महीना → साल)।"
                                        ),
                                        isDark = isDark
                                    )
                                }
                            } else {
                                // 1. Current Month -> Direct Date Folders
                                if (currentMonthDateBuckets.isNotEmpty()) {
                                    item(key = "sec_cur_month_dates") {
                                        ArchiveSectionHeader(
                                            title = bi(
                                                "Daily Folders — $currentMonthTitle",
                                                "तारीख फोल्डर — $currentMonthTitle"
                                            ),
                                            subtitle = bi(
                                                "Auto-converts to Month folder when month completes",
                                                "महीना पूरा होने पर अपने आप Month फोल्डर में बदल जाएगा"
                                            ),
                                            accentColor = Color(0xFF16A34A),
                                            isDark = isDark
                                        )
                                    }
                                    items(
                                        currentMonthDateBuckets,
                                        key = { "root_date_${it.sortKey}" }
                                    ) { bucket ->
                                        ArchiveFolderRowCard(
                                            title = bucket.dateLabel,
                                            subtitle = "${bucket.weekdayLabel} • ${bucket.totalItems} ${bi("items", "आइटम")}",
                                            countLabel = "${bucket.orders.size} ${bi(if (bucket.orders.size == 1) "Order" else "Orders", "ऑर्डर")}",
                                            icon = Icons.Filled.CalendarToday,
                                            accentColor = Color(0xFF16A34A),
                                            isDark = isDark,
                                            testTag = "archive_date_folder_${bucket.sortKey}",
                                            onClick = {
                                                currentLevel = DeliveredArchiveLevel.DateFolder(
                                                    year = bucket.year,
                                                    month = bucket.month,
                                                    day = bucket.day,
                                                    fromMonthFolder = false,
                                                    fromYearFolder = false
                                                )
                                            }
                                        )
                                    }
                                }

                                // 2. Completed Months of Current Year -> Automatic Month Folders
                                if (completedMonthsCurrentYear.isNotEmpty()) {
                                    item(key = "sec_completed_months") {
                                        ArchiveSectionHeader(
                                            title = bi(
                                                "Month Folders — $currentYear",
                                                "महीना फोल्डर — $currentYear"
                                            ),
                                            subtitle = bi(
                                                "Completed months auto-grouped • converts to Year folder next year",
                                                "पूरे हो चुके महीने • साल पूरा होने पर Year फोल्डर में बदल जाएंगे"
                                            ),
                                            accentColor = Color(0xFF2563EB),
                                            isDark = isDark
                                        )
                                    }
                                    items(
                                        completedMonthsCurrentYear,
                                        key = { "root_month_${it.sortKey}" }
                                    ) { mBucket ->
                                        ArchiveFolderRowCard(
                                            title = mBucket.monthLabel,
                                            subtitle = "${mBucket.dayCount} ${bi(if (mBucket.dayCount == 1) "Date Folder" else "Date Folders", "तारीख फोल्डर")}",
                                            countLabel = "${mBucket.orderCount} ${bi(if (mBucket.orderCount == 1) "Order" else "Orders", "ऑर्डर")}",
                                            icon = Icons.Filled.CalendarMonth,
                                            accentColor = Color(0xFF2563EB),
                                            isDark = isDark,
                                            testTag = "archive_month_folder_${mBucket.sortKey}",
                                            onClick = {
                                                currentLevel = DeliveredArchiveLevel.MonthFolder(
                                                    year = mBucket.year,
                                                    month = mBucket.month,
                                                    fromYearFolder = false
                                                )
                                            }
                                        )
                                    }
                                }

                                // 3. Completed Previous Years -> Automatic Year Folders
                                if (completedPreviousYears.isNotEmpty()) {
                                    item(key = "sec_completed_years") {
                                        ArchiveSectionHeader(
                                            title = bi("Year Folders", "साल फोल्डर"),
                                            subtitle = bi(
                                                "Completed years auto-archived with Month & Date folders inside",
                                                "पूरे हो चुके साल — अंदर Month और Date फोल्डर सुरक्षित हैं"
                                            ),
                                            accentColor = Color(0xFF7C3AED),
                                            isDark = isDark
                                        )
                                    }
                                    items(
                                        completedPreviousYears,
                                        key = { "root_year_${it.year}" }
                                    ) { yBucket ->
                                        ArchiveFolderRowCard(
                                            title = yBucket.year.toString(),
                                            subtitle = "${yBucket.monthCount} ${bi(if (yBucket.monthCount == 1) "Month Folder" else "Month Folders", "महीना फोल्डर")}",
                                            countLabel = "${yBucket.orderCount} ${bi(if (yBucket.orderCount == 1) "Order" else "Orders", "ऑर्डर")}",
                                            icon = Icons.Filled.Folder,
                                            accentColor = Color(0xFF7C3AED),
                                            isDark = isDark,
                                            testTag = "archive_year_folder_${yBucket.year}",
                                            onClick = {
                                                currentLevel = DeliveredArchiveLevel.YearFolder(yBucket.year)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        is DeliveredArchiveLevel.YearFolder -> {
                            val yrBucket = completedPreviousYears.firstOrNull { it.year == lvl.year }
                            val months = yrBucket?.monthBuckets.orEmpty()
                            if (months.isEmpty()) {
                                item(key = "year_empty") {
                                    ArchiveEmptyNotice(
                                        title = bi("No delivered orders in ${lvl.year}", "${lvl.year} में कोई डिलीवर ऑर्डर नहीं"),
                                        subtitle = bi("Try changing the firm filter above.", "ऊपर फर्म फ़िल्टर बदलकर देखें।"),
                                        isDark = isDark
                                    )
                                }
                            } else {
                                items(months, key = { "yr_month_${it.sortKey}" }) { mBucket ->
                                    ArchiveFolderRowCard(
                                        title = mBucket.monthLabel,
                                        subtitle = "${mBucket.dayCount} ${bi(if (mBucket.dayCount == 1) "Date Folder" else "Date Folders", "तारीख फोल्डर")}",
                                        countLabel = "${mBucket.orderCount} ${bi(if (mBucket.orderCount == 1) "Order" else "Orders", "ऑर्डर")}",
                                        icon = Icons.Filled.CalendarMonth,
                                        accentColor = Color(0xFF2563EB),
                                        isDark = isDark,
                                        testTag = "archive_month_folder_${mBucket.sortKey}",
                                        onClick = {
                                            currentLevel = DeliveredArchiveLevel.MonthFolder(
                                                year = mBucket.year,
                                                month = mBucket.month,
                                                fromYearFolder = true
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        is DeliveredArchiveLevel.MonthFolder -> {
                            val daysInMonth = datedOrders
                                .filter { it.year == lvl.year && it.month == lvl.month }
                                .groupBy { it.day }
                                .map { (d, dayList) ->
                                    val (dateLbl, weekdayLbl) = formatArchiveDateLabel(lvl.year, lvl.month, d)
                                    DeliveredDateBucket(
                                        year = lvl.year,
                                        month = lvl.month,
                                        day = d,
                                        dateLabel = dateLbl,
                                        weekdayLabel = weekdayLbl,
                                        orders = dayList.sortedByDescending { it.deliveredAtMillis }
                                    )
                                }
                                .sortedByDescending { it.sortKey }
                            if (daysInMonth.isEmpty()) {
                                item(key = "month_empty") {
                                    ArchiveEmptyNotice(
                                        title = bi("No delivered orders in this month", "इस महीने में कोई डिलीवर ऑर्डर नहीं"),
                                        subtitle = bi("Try changing the firm filter above.", "ऊपर फर्म फ़िल्टर बदलकर देखें।"),
                                        isDark = isDark
                                    )
                                }
                            } else {
                                items(daysInMonth, key = { "m_day_${it.sortKey}" }) { bucket ->
                                    ArchiveFolderRowCard(
                                        title = bucket.dateLabel,
                                        subtitle = "${bucket.weekdayLabel} • ${bucket.totalItems} ${bi("items", "आइटम")}",
                                        countLabel = "${bucket.orders.size} ${bi(if (bucket.orders.size == 1) "Order" else "Orders", "ऑर्डर")}",
                                        icon = Icons.Filled.CalendarToday,
                                        accentColor = Color(0xFF16A34A),
                                        isDark = isDark,
                                        testTag = "archive_date_folder_${bucket.sortKey}",
                                        onClick = {
                                            currentLevel = DeliveredArchiveLevel.DateFolder(
                                                year = bucket.year,
                                                month = bucket.month,
                                                day = bucket.day,
                                                fromMonthFolder = true,
                                                fromYearFolder = lvl.fromYearFolder
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        is DeliveredArchiveLevel.DateFolder -> {
                            val ordersOnDate = datedOrders
                                .filter { it.year == lvl.year && it.month == lvl.month && it.day == lvl.day }
                                .sortedByDescending { it.deliveredAtMillis }
                            if (ordersOnDate.isEmpty()) {
                                item(key = "date_empty") {
                                    ArchiveEmptyNotice(
                                        title = bi("No delivered orders on this date", "इस तारीख में कोई डिलीवर ऑर्डर नहीं"),
                                        subtitle = bi("Try changing the firm filter above.", "ऊपर फर्म फ़िल्टर बदलकर देखें।"),
                                        isDark = isDark
                                    )
                                }
                            } else {
                                items(ordersOnDate, key = { "date_ord_${it.order.id}" }) { entry ->
                                    ArchivedDeliveredOrderCard(
                                        entry = entry,
                                        splitFamilySummary = splitFamilyMap[entry.order.splitFamilyKey()],
                                        partyAddress = resolvePartyAddress(entry.order),
                                        isDark = isDark,
                                        onClick = { onOpenInvoice(entry.order) }
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "archive_bottom_spacer") {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun ArchiveBreadcrumbStrip(
    level: DeliveredArchiveLevel,
    isDark: Boolean,
    onJumpRoot: () -> Unit,
    onJumpYear: (Int) -> Unit,
    onJumpMonth: (Int, Int, Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) Color(0xFF1A2232) else Color.White,
        border = BorderStroke(1.dp, if (isDark) Color(0xFF2B384F) else Color(0xFFE3EAF4)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = bi("Order Delivered", "ऑर्डर डिलीवर"),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF16A34A),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onJumpRoot)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )

            when (level) {
                is DeliveredArchiveLevel.Root -> Unit
                is DeliveredArchiveLevel.YearFolder -> {
                    BreadcrumbArrow(isDark)
                    Text(
                        text = level.year.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) Color.White else Color(0xFF1A2538)
                    )
                }
                is DeliveredArchiveLevel.MonthFolder -> {
                    if (level.fromYearFolder) {
                        BreadcrumbArrow(isDark)
                        Text(
                            text = level.year.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF7C3AED),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onJumpYear(level.year) }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    BreadcrumbArrow(isDark)
                    Text(
                        text = formatArchiveMonthLabel(level.year, level.month),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) Color.White else Color(0xFF1A2538)
                    )
                }
                is DeliveredArchiveLevel.DateFolder -> {
                    if (level.fromYearFolder) {
                        BreadcrumbArrow(isDark)
                        Text(
                            text = level.year.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF7C3AED),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onJumpYear(level.year) }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    if (level.fromMonthFolder) {
                        BreadcrumbArrow(isDark)
                        Text(
                            text = formatArchiveMonthLabel(level.year, level.month),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2563EB),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onJumpMonth(level.year, level.month, level.fromYearFolder) }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    BreadcrumbArrow(isDark)
                    val (dateLbl, _) = formatArchiveDateLabel(level.year, level.month, level.day)
                    Text(
                        text = dateLbl,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) Color.White else Color(0xFF1A2538)
                    )
                }
            }
        }
    }
}

@Composable
private fun BreadcrumbArrow(isDark: Boolean) {
    Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = if (isDark) Color(0xFF64748B) else Color(0xFF94A3B8),
        modifier = Modifier.size(16.dp)
    )
}

@Composable
private fun ArchiveSectionHeader(
    title: String,
    subtitle: String,
    accentColor: Color,
    isDark: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) Color.White else Color(0xFF1A2538)
            )
        }
        Text(
            text = subtitle,
            fontSize = 11.sp,
            color = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
        )
    }
}

@Composable
private fun ArchiveFolderRowCard(
    title: String,
    subtitle: String,
    countLabel: String,
    icon: ImageVector,
    accentColor: Color,
    isDark: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (isDark) Color(0xFF171F2E) else Color.White,
        shadowElevation = if (isDark) 2.dp else 4.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (isDark) accentColor.copy(alpha = 0.35f) else Color(0xFFE4ECF6)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accentColor.copy(alpha = if (isDark) 0.24f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) Color.White else Color(0xFF142033),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isDark) Color(0xFF9EB0C8) else Color(0xFF607089),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = accentColor.copy(alpha = if (isDark) 0.24f else 0.11f)
            ) {
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = if (isDark) Color(0xFF64748B) else Color(0xFF94A3B8),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ArchivedDeliveredOrderCard(
    entry: DeliveredOrderWithDate,
    splitFamilySummary: OrderSplitFamilySummary? = null,
    partyAddress: String,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val order = entry.order
    val firm = remember(order.id, order.items) { CompanyDetailsStore.getOrderFirm(context, order) }
    val firmDetails = remember(firm) { CompanyDetailsStore.loadFirm(context, firm) }
    val deliveredDateText = remember(entry.deliveredAtMillis) {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date(entry.deliveredAtMillis))
    }
    val partNumber = order.splitPartNumber()
    val hasSplits = (splitFamilySummary?.hasSplits == true) || order.isSplitChildOrder()
    val splitBadgeLabel = when {
        partNumber != null -> bi("SPLIT #$partNumber", "स्प्लिट #$partNumber")
        hasSplits -> bi("MAIN DELIVERY", "मेन डिलीवरी")
        else -> ""
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (isDark) Color(0xFF171F2E) else Color.White,
        shadowElevation = if (isDark) 2.dp else 4.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (isDark) Color(0xFF27344A) else Color(0xFFE4ECF6)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("archived_delivered_order_${order.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FirmLogoAvatar(
                        firm = firm,
                        logoBase64 = firmDetails.logoBase64,
                        size = 32.dp
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF16A34A).copy(alpha = if (isDark) 0.25f else 0.12f),
                        border = BorderStroke(1.dp, Color(0xFF16A34A).copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF16A34A),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = bi("DELIVERED", "डिलीवर"),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF16A34A)
                            )
                        }
                    }
                    if (splitBadgeLabel.isNotBlank()) {
                        val badgeFg = if (partNumber != null) Color(0xFF5B21B6) else Color(0xFF1D4ED8)
                        val badgeBg = if (partNumber != null) Color(0xFFEDE9FE) else Color(0xFFDBEAFE)
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = badgeBg
                        ) {
                            Text(
                                text = splitBadgeLabel,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = badgeFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Text(
                    text = order.orderNumber,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDark) Color(0xFF9EB0C8) else Color(0xFF64748B)
                )
            }

            Text(
                text = order.partyName.ifBlank { bi("Unnamed Party", "अनाम पार्टी") },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) Color.White else Color(0xFF142033),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            val cleanPartyAddress = partyAddress.trim()
            if (cleanPartyAddress.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = Color(0xFF2563EB),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = cleanPartyAddress,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isDark) Color(0xFFA9B9CF) else Color(0xFF52637B),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (order.orderLocation.isNotBlank() || order.createdByName.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (order.orderLocation.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF2563EB).copy(alpha = if (isDark) 0.20f else 0.08f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Store,
                                    contentDescription = null,
                                    tint = Color(0xFF2563EB),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = order.orderLocation.trim(),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (order.createdByName.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "By ${order.createdByName.trim()}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            val isPartialDelivery = !order.isDeliveredOrderRecord() && order.hasDeliveredPortion()
            val deliveredItemCnt = remember(order.items, order.status) { order.deliveredPortionItemCount() }
            val deliveredQtyText = remember(order.items, order.status) { order.deliveredPortionQtyLabel() }
            val deliveredPreview = remember(order.items, order.status) { order.deliveredPortionItemsPreview() }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Inventory2,
                        contentDescription = null,
                        tint = Color(0xFF16A34A),
                        modifier = Modifier.size(15.dp)
                    )
                    val qtySuffix = if (deliveredQtyText.isNotBlank()) " • $deliveredQtyText" else ""
                    val partialTag = if (isPartialDelivery) bi(" (Partial)", " (पार्शियल)") else ""
                    Text(
                        text = "$deliveredItemCnt ${bi(if (deliveredItemCnt == 1) "item delivered" else "items delivered", "आइटम डिलीवर")}$qtySuffix$partialTag",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF16A34A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (order.deliveryBoyName.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalShipping,
                            contentDescription = null,
                            tint = if (isDark) Color(0xFF93C5FD) else Color(0xFF2563EB),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = order.deliveryBoyName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDark) Color(0xFF93C5FD) else Color(0xFF2563EB),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if ((isPartialDelivery || hasSplits) && deliveredPreview.isNotEmpty()) {
                val previewLine = remember(deliveredPreview) {
                    val head = deliveredPreview.take(3).joinToString(", ")
                    if (deliveredPreview.size > 3) "$head +${deliveredPreview.size - 3}" else head
                }
                Text(
                    text = previewLine,
                    fontSize = 11.5.sp,
                    color = if (isDark) Color(0xFF86EFAC) else Color(0xFF15803D),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "${bi("Delivered:", "डिलीवर:")} $deliveredDateText",
                    fontSize = 11.sp,
                    color = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
                )
            }
        }
    }
}

@Composable
private fun ArchiveEmptyNotice(
    title: String,
    subtitle: String,
    isDark: Boolean
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isDark) Color(0xFF171F2E) else Color.White,
        border = BorderStroke(1.dp, if (isDark) Color(0xFF263348) else Color(0xFFE4ECF6)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF16A34A).copy(alpha = if (isDark) 0.22f else 0.11f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.TaskAlt,
                    contentDescription = null,
                    tint = Color(0xFF16A34A),
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color.White else Color(0xFF142033)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (isDark) Color(0xFF9EB0C8) else Color(0xFF607089),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}
