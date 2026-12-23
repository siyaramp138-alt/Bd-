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
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.data.BdEntFormatter
import com.example.data.BusinessFirm
import com.example.data.CompanyDetails
import com.example.data.EstimateItemTracking
import com.example.data.EstimateStatusSummary
import com.example.data.EstimateWarehouseItemSelection
import com.example.data.LocalAppLanguage
import com.example.data.Order
import com.example.data.OrderLocationGroup
import com.example.data.OrderStatus
import com.example.data.bi
import com.example.data.biText
import com.example.data.buildEstimateStatusSummary
import com.example.data.isEstimateFullyConverted
import com.example.data.localizedLabel
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalBdEntColors
import com.example.ui.theme.MonoCodeSmall
import com.example.ui.theme.MonoCurrencyLarge
import com.example.ui.theme.MonoCurrencyMedium
import com.example.viewmodel.BdEntUiState
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaleEstimatesScreen(
    state: BdEntUiState.Ready,
    companyDetails: CompanyDetails = CompanyDetails(),
    canCreateEstimate: Boolean,
    canDelete: Boolean,
    allowedLocationGroups: Set<OrderLocationGroup> = OrderLocationGroup.entries.toSet(),
    isBusy: Boolean = false,
    onCreateEstimate: () -> Unit,
    onOpenEstimateSlip: (Order) -> Unit,
    onEditEstimate: (Order) -> Unit,
    onDeleteEstimate: (Order) -> Unit,
    onSplitEstimateToWarehouses: (
        estimate: Order,
        selections: List<EstimateWarehouseItemSelection>,
        targetStatus: OrderStatus
    ) -> Unit,
    onSyncNow: () -> Unit = {}
) {
    val context = LocalContext.current
    val semantic = LocalBdEntColors.current
    val lang = LocalAppLanguage.current
    val activeFirm = companyDetails.resolvedFirm()

    var searchQuery by remember { mutableStateOf("") }
    var splittingEstimateId by remember { mutableStateOf<String?>(null) }
    var estimateToDelete by remember { mutableStateOf<Order?>(null) }
    var archiveClockMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var currentArchiveLevel by remember { mutableStateOf<RolloverArchiveLevel>(RolloverArchiveLevel.Root) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            archiveClockMillis = System.currentTimeMillis()
        }
    }

    fun navigateUpOneLevel() {
        currentArchiveLevel = when (val lvl = currentArchiveLevel) {
            is RolloverArchiveLevel.Root -> RolloverArchiveLevel.Root
            is RolloverArchiveLevel.YearFolder -> RolloverArchiveLevel.Root
            is RolloverArchiveLevel.MonthFolder -> {
                if (lvl.fromYearFolder) RolloverArchiveLevel.YearFolder(lvl.year)
                else RolloverArchiveLevel.Root
            }
            is RolloverArchiveLevel.DateFolder -> {
                if (lvl.fromMonthFolder) {
                    RolloverArchiveLevel.MonthFolder(
                        year = lvl.year,
                        month = lvl.month,
                        fromYearFolder = lvl.fromYearFolder
                    )
                } else {
                    RolloverArchiveLevel.Root
                }
            }
        }
    }

    BackHandler(enabled = currentArchiveLevel != RolloverArchiveLevel.Root && searchQuery.isBlank()) {
        navigateUpOneLevel()
    }

    val allEstimates = remember(state.orders, activeFirm) {
        state.orders.filter { it.isEstimate() && it.resolvedFirm(context) == activeFirm }
    }
    val estimateStatusMap = remember(allEstimates, state.orders) {
        allEstimates.associate { est ->
            est.id to buildEstimateStatusSummary(est, state.orders)
        }
    }
    val totalEstimateValue = remember(allEstimates) {
        allEstimates.sumOf { it.grandTotal }
    }
    val totalEstimateItemsCount = remember(allEstimates) {
        allEstimates.sumOf { it.items.size }
    }
    val filteredEstimates = remember(allEstimates, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) {
            allEstimates
        } else {
            allEstimates.filter { est ->
                est.orderNumber.lowercase(Locale.ROOT).contains(q) ||
                    est.partyName.lowercase(Locale.ROOT).contains(q) ||
                    est.orderLocation.lowercase(Locale.ROOT).contains(q) ||
                    est.transportName.lowercase(Locale.ROOT).contains(q) ||
                    est.items.any { it.productName.lowercase(Locale.ROOT).contains(q) }
            }
        }
    }
    val estimateTimeline = remember(allEstimates, archiveClockMillis) {
        buildAutoRolloverTimeline(allEstimates, archiveClockMillis)
    }

    val activeSplittingEstimate = splittingEstimateId?.let { id ->
        allEstimates.firstOrNull { it.id == id }
    }
    if (activeSplittingEstimate != null) {
        EstimateWarehouseSplitSheet(
            estimate = activeSplittingEstimate,
            statusSummary = estimateStatusMap[activeSplittingEstimate.id],
            allowedWarehouses = OrderLocationGroup.entries.filter { it in allowedLocationGroups }
                .ifEmpty { OrderLocationGroup.entries },
            isBusy = isBusy,
            onDismiss = { splittingEstimateId = null },
            onConfirmSplit = { selections, targetStatus ->
                val target = activeSplittingEstimate
                splittingEstimateId = null
                onSplitEstimateToWarehouses(target, selections, targetStatus)
            }
        )
    }

    estimateToDelete?.let { targetEst ->
        AlertDialog(
            onDismissRequest = { estimateToDelete = null },
            title = { Text(bi("Delete Sale Estimate?", "सेल एस्टीमेट हटाएं?")) },
            text = {
                Text(
                    bi(
                        "Permanently delete ${targetEst.orderNumber} (${targetEst.partyName})?",
                        "क्या आप ${targetEst.orderNumber} (${targetEst.partyName}) को हमेशा के लिए हटाना चाहते हैं?"
                    )
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        val toRemove = targetEst
                        estimateToDelete = null
                        onDeleteEstimate(toRemove)
                    },
                    modifier = Modifier.testTag("estimates_confirm_delete_btn")
                ) {
                    Text(bi("Delete", "हटाएं"))
                }
            },
            dismissButton = {
                TextButton(onClick = { estimateToDelete = null }) {
                    Text(bi("Cancel", "रद्द करें"))
                }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (canCreateEstimate) {
                ExtendedFloatingActionButton(
                    onClick = onCreateEstimate,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = {
                        Text(
                            text = bi("Sale Estimate", "सेल एस्टीमेट"),
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    containerColor = semantic.estimate,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("estimates_add_fab")
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("sale_estimates_lazy_column"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Dedicated Sale Estimates Total Banner (Completely Separate from Orders Total)
            item(key = "estimates_total_hero") {
                val theme = LocalAppThemePreset.current
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                colors = if (semantic.isDark) {
                                    listOf(theme.darkHeroStart, theme.darkHeroMid, theme.darkHeroEnd)
                                } else {
                                    listOf(theme.lightHeroStart, theme.lightHeroMid, theme.lightHeroEnd)
                                }
                            )
                        )
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.10f),
                                radius = size.height * 0.85f,
                                center = Offset(size.width * 0.92f, size.height * 0.14f)
                            )
                            drawCircle(
                                color = theme.paletteStop4.copy(alpha = 0.18f),
                                radius = size.height * 0.55f,
                                center = Offset(size.width * 0.14f, size.height * 0.96f)
                            )
                        }
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.RequestQuote,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.92f),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = bi("Sale Estimate Total", "सेल एस्टीमेट कुल"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.copy(alpha = 0.90f)
                                )
                            }
                            CloudSyncStatusPill(
                                syncState = state.syncState,
                                onDarkBackground = true,
                                onClick = onSyncNow
                            )
                        }
                        Text(
                            text = BdEntFormatter.formatInr(totalEstimateValue),
                            style = MonoCurrencyLarge,
                            color = Color.White,
                            modifier = Modifier.testTag("estimates_separate_total_value")
                        )
                        Text(
                            text = bi(
                                "Admin Only • Select estimate items & split dispatch by Warehouse",
                                "केवल एडमिन के लिए • एस्टीमेट आइटम चुनकर वेयरहाउस के अनुसार स्प्लिट और डिस्पैच करें"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.84f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = bi("${allEstimates.size} Estimates", "${allEstimates.size} एस्टीमेट"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = bi("$totalEstimateItemsCount Items", "$totalEstimateItemsCount आइटम"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Primary Create Button
            if (canCreateEstimate) {
                item(key = "estimates_create_button") {
                    Button(
                        onClick = onCreateEstimate,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = semantic.estimate,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 13.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("estimates_new_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = bi("+ New Sale Estimate", "+ नया सेल एस्टीमेट"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Search Bar
            item(key = "estimates_search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(bi("Search estimate #, party, item...", "एस्टीमेट #, पार्टी, आइटम खोजें..."))
                    },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = bi("Clear", "साफ़ करें"))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = semantic.estimate,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("estimates_search_input")
                )
            }

            if (filteredEstimates.isEmpty()) {
                item(key = "estimates_empty") {
                    EmptyStateCard(
                        icon = Icons.Filled.Description,
                        title = if (searchQuery.isNotBlank()) {
                            bi("No matching Sale Estimates", "कोई मिलता-जुलता सेल एस्टीमेट नहीं मिला")
                        } else {
                            bi("No Sale Estimates yet", "अभी कोई सेल एस्टीमेट नहीं है")
                        },
                        subtitle = bi(
                            "Create a Sale Estimate here, then select items and split dispatch across Warehouse Local, Warehouse Outstation, Counter Local, or Counter Outside.",
                            "यहाँ सेल एस्टीमेट बनाएँ, फिर आइटम चुनकर उन्हें वेयरहाउस लोकल, वेयरहाउस आउटस्टेशन, काउंटर लोकल या काउंटर आउटसाइड में स्प्लिट कर डिस्पैच करें।"
                        ),
                        ctaLabel = if (canCreateEstimate && searchQuery.isBlank()) bi("+ Create Sale Estimate", "+ सेल एस्टीमेट बनाएँ") else null,
                        onCtaClick = if (canCreateEstimate && searchQuery.isBlank()) onCreateEstimate else null,
                        ctaTag = "estimates_empty_create_btn"
                    )
                }
            } else if (searchQuery.isNotBlank()) {
                items(filteredEstimates, key = { "est_search_${it.id}" }) { estimate ->
                    val statusSummary = estimateStatusMap[estimate.id]
                    SaleEstimateCard(
                        estimate = estimate,
                        statusSummary = statusSummary,
                        canDelete = canDelete,
                        isBusy = isBusy,
                        onOpenSlip = { onOpenEstimateSlip(estimate) },
                        onOpenLinkedOrder = { linked -> onOpenEstimateSlip(linked) },
                        onSplitToWarehouse = { splittingEstimateId = estimate.id },
                        onEdit = { onEditEstimate(estimate) },
                        onDelete = { estimateToDelete = estimate }
                    )
                }
            } else {
                // Automatic Date -> Month -> Year folder navigation (mirrors Delivered Orders Archive)
                if (currentArchiveLevel != RolloverArchiveLevel.Root) {
                    item(key = "estimates_folder_breadcrumb") {
                        val headerTitle = when (val lvl = currentArchiveLevel) {
                            is RolloverArchiveLevel.YearFolder -> "${lvl.year}"
                            is RolloverArchiveLevel.MonthFolder -> formatRolloverMonthLabel(lvl.year, lvl.month)
                            is RolloverArchiveLevel.DateFolder -> formatRolloverDateLabel(lvl.year, lvl.month, lvl.day).first
                            RolloverArchiveLevel.Root -> ""
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = semantic.estimateContainer.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, semantic.estimate.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("estimates_folder_back_header")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IconButton(
                                    onClick = { navigateUpOneLevel() },
                                    modifier = Modifier.testTag("estimates_folder_back_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = bi("Back", "वापस जाएं"),
                                        tint = semantic.estimate
                                    )
                                }
                                Text(
                                    text = headerTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.estimate,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                when (val lvl = currentArchiveLevel) {
                    RolloverArchiveLevel.Root -> {
                        if (estimateTimeline.currentMonthDates.isNotEmpty()) {
                            item(key = "est_section_current_month") {
                                Text(
                                    text = bi(
                                        "${estimateTimeline.currentMonthLabel} (Date Folders)",
                                        "${estimateTimeline.currentMonthLabel} (तारीख फ़ोल्डर)"
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                            items(estimateTimeline.currentMonthDates, key = { "est_root_${it.key}" }) { bucket ->
                                EstimateArchiveFolderCard(
                                    title = bucket.dateLabel,
                                    subtitle = "${bucket.weekdayLabel} • ${bucket.orders.size} ${if (bucket.orders.size == 1) "estimate" else "estimates"}",
                                    amount = bucket.totalAmount,
                                    icon = Icons.Filled.CalendarToday,
                                    accentColor = semantic.estimate,
                                    containerColor = semantic.estimateContainer,
                                    tag = "est_folder_${bucket.key}",
                                    onClick = {
                                        currentArchiveLevel = RolloverArchiveLevel.DateFolder(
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
                        if (estimateTimeline.completedMonthsCurrentYear.isNotEmpty()) {
                            item(key = "est_section_completed_months") {
                                Text(
                                    text = bi(
                                        "Completed Months (${estimateTimeline.currentYear})",
                                        "पिछले महीने (${estimateTimeline.currentYear})"
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp)
                                )
                            }
                            items(estimateTimeline.completedMonthsCurrentYear, key = { "est_root_${it.key}" }) { mb ->
                                EstimateArchiveFolderCard(
                                    title = mb.monthLabel,
                                    subtitle = "${mb.orderCount} ${if (mb.orderCount == 1) "estimate" else "estimates"} • ${mb.dayCount} ${if (mb.dayCount == 1) "day" else "days"}",
                                    amount = mb.totalAmount,
                                    icon = Icons.Filled.CalendarMonth,
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    tag = "est_folder_${mb.key}",
                                    onClick = {
                                        currentArchiveLevel = RolloverArchiveLevel.MonthFolder(
                                            year = mb.year,
                                            month = mb.month,
                                            fromYearFolder = false
                                        )
                                    }
                                )
                            }
                        }
                        if (estimateTimeline.completedYears.isNotEmpty()) {
                            item(key = "est_section_completed_years") {
                                Text(
                                    text = bi("Previous Years", "पिछले साल"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp)
                                )
                            }
                            items(estimateTimeline.completedYears, key = { "est_root_${it.key}" }) { yb ->
                                EstimateArchiveFolderCard(
                                    title = "${yb.year}",
                                    subtitle = "${yb.orderCount} estimates • ${yb.monthCount} ${if (yb.monthCount == 1) "month" else "months"}",
                                    amount = yb.totalAmount,
                                    icon = Icons.Filled.Folder,
                                    accentColor = semantic.warning,
                                    containerColor = semantic.warningContainer,
                                    tag = "est_folder_${yb.key}",
                                    onClick = {
                                        currentArchiveLevel = RolloverArchiveLevel.YearFolder(yb.year)
                                    }
                                )
                            }
                        }
                    }

                    is RolloverArchiveLevel.YearFolder -> {
                        val yearBucket = estimateTimeline.completedYears.firstOrNull { it.year == lvl.year }
                        items(yearBucket?.monthBuckets.orEmpty(), key = { "est_yr_${it.key}" }) { mb ->
                            EstimateArchiveFolderCard(
                                title = mb.monthLabel,
                                subtitle = "${mb.orderCount} estimates • ${mb.dayCount} days",
                                amount = mb.totalAmount,
                                icon = Icons.Filled.CalendarMonth,
                                accentColor = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                tag = "est_folder_${mb.key}",
                                onClick = {
                                    currentArchiveLevel = RolloverArchiveLevel.MonthFolder(
                                        year = mb.year,
                                        month = mb.month,
                                        fromYearFolder = true
                                    )
                                }
                            )
                        }
                    }

                    is RolloverArchiveLevel.MonthFolder -> {
                        val monthBucket = if (lvl.fromYearFolder) {
                            estimateTimeline.completedYears.firstOrNull { it.year == lvl.year }
                                ?.monthBuckets?.firstOrNull { it.month == lvl.month }
                        } else {
                            estimateTimeline.completedMonthsCurrentYear.firstOrNull { it.month == lvl.month }
                        }
                        items(monthBucket?.dateBuckets.orEmpty(), key = { "est_mo_${it.key}" }) { db ->
                            EstimateArchiveFolderCard(
                                title = db.dateLabel,
                                subtitle = "${db.weekdayLabel} • ${db.orders.size} ${if (db.orders.size == 1) "estimate" else "estimates"}",
                                amount = db.totalAmount,
                                icon = Icons.Filled.CalendarToday,
                                accentColor = semantic.estimate,
                                containerColor = semantic.estimateContainer,
                                tag = "est_folder_${db.key}",
                                onClick = {
                                    currentArchiveLevel = RolloverArchiveLevel.DateFolder(
                                        year = db.year,
                                        month = db.month,
                                        day = db.day,
                                        fromMonthFolder = true,
                                        fromYearFolder = lvl.fromYearFolder
                                    )
                                }
                            )
                        }
                    }

                    is RolloverArchiveLevel.DateFolder -> {
                        val dayOrders = when {
                            lvl.fromYearFolder -> estimateTimeline.completedYears
                                .firstOrNull { it.year == lvl.year }
                                ?.monthBuckets?.firstOrNull { it.month == lvl.month }
                                ?.dateBuckets?.firstOrNull { it.day == lvl.day }
                                ?.orders.orEmpty()
                            lvl.fromMonthFolder -> estimateTimeline.completedMonthsCurrentYear
                                .firstOrNull { it.month == lvl.month }
                                ?.dateBuckets?.firstOrNull { it.day == lvl.day }
                                ?.orders.orEmpty()
                            else -> estimateTimeline.currentMonthDates
                                .firstOrNull { it.day == lvl.day }
                                ?.orders.orEmpty()
                        }.map { it.order }

                        items(dayOrders, key = { "est_card_${it.id}" }) { estimate ->
                            val statusSummary = estimateStatusMap[estimate.id]
                            SaleEstimateCard(
                                estimate = estimate,
                                statusSummary = statusSummary,
                                canDelete = canDelete,
                                isBusy = isBusy,
                                onOpenSlip = { onOpenEstimateSlip(estimate) },
                                onOpenLinkedOrder = { linked -> onOpenEstimateSlip(linked) },
                                onSplitToWarehouse = { splittingEstimateId = estimate.id },
                                onEdit = { onEditEstimate(estimate) },
                                onDelete = { estimateToDelete = estimate }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EstimateArchiveFolderCard(
    title: String,
    subtitle: String,
    amount: Double,
    icon: ImageVector,
    accentColor: Color,
    containerColor: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(containerColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = BdEntFormatter.formatInr(amount, showDecimals = false),
                    style = MonoCurrencyMedium,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SaleEstimateCard(
    estimate: Order,
    statusSummary: EstimateStatusSummary?,
    canDelete: Boolean,
    isBusy: Boolean,
    onOpenSlip: () -> Unit,
    onOpenLinkedOrder: (Order) -> Unit,
    onSplitToWarehouse: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalBdEntColors.current
    val lang = LocalAppLanguage.current
    val isConverted = estimate.isEstimateFullyConverted()
    val hasSplits = statusSummary?.hasSplits == true
    val orderFirm = estimate.resolvedFirm()
    val firmBadgeBg = when (orderFirm) {
        BusinessFirm.BD_ENTERPRISES -> Color(0xFFDBEAFE)
        BusinessFirm.SHARDA_SALES_CORPORATION -> Color(0xFFEDE9FE)
        BusinessFirm.SHREE_NARAYAN_GROUP -> Color(0xFFCCFBF1)
    }
    val firmBadgeFg = when (orderFirm) {
        BusinessFirm.BD_ENTERPRISES -> Color(0xFF1D4ED8)
        BusinessFirm.SHARDA_SALES_CORPORATION -> Color(0xFF6D28D9)
        BusinessFirm.SHREE_NARAYAN_GROUP -> Color(0xFF0F766E)
    }
    val cardAccent = when {
        isConverted -> semantic.success
        hasSplits -> semantic.warning
        else -> semantic.estimate
    }

    IosGlassCard(
        shape = RoundedCornerShape(20.dp),
        strong = true,
        accentBorderColor = cardAccent,
        onClick = onOpenSlip,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("estimate_card_${estimate.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        StatusPill(
                            text = orderFirm.shortCode,
                            containerColor = firmBadgeBg,
                            contentColor = firmBadgeFg
                        )
                        Text(
                            text = estimate.orderNumber,
                            style = MonoCodeSmall,
                            fontWeight = FontWeight.Bold,
                            color = cardAccent
                        )
                        StatusPill(
                            text = when {
                                isConverted -> bi("CONVERTED", "कन्वर्टेड")
                                hasSplits -> bi("PARTIAL SPLIT", "आंशिक स्प्लिट")
                                else -> bi("ESTIMATE", "एस्टीमेट")
                            },
                            containerColor = when {
                                isConverted -> semantic.successContainer
                                hasSplits -> semantic.warningContainer
                                else -> semantic.estimateContainer
                            },
                            contentColor = cardAccent
                        )
                        if (estimate.hasPhoto()) {
                            Icon(
                                imageVector = Icons.Filled.PhotoCamera,
                                contentDescription = bi("Has photo", "फोटो है"),
                                tint = cardAccent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Text(
                        text = estimate.partyName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(BdEntFormatter.formatDateTime(estimate.placedDateTimeMillis()))
                            append(" • ${estimate.items.size} ${biText(lang, "item(s)", "आइटम")}")
                            if (estimate.orderLocation.isNotBlank()) {
                                append(" • ${estimate.orderLocation}")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = BdEntFormatter.formatInr(estimate.grandTotal),
                        style = MonoCurrencyMedium,
                        fontWeight = FontWeight.Bold,
                        color = cardAccent
                    )
                    Text(
                        text = when {
                            isConverted -> bi("All Uploaded", "सभी अपलोड")
                            estimate.taxAmount > 0.0 -> bi("Incl. GST", "GST सहित")
                            else -> bi("Estimate Total", "एस्टीमेट कुल")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Original Estimate Items (Always kept intact) + Per-Item Warehouse Tags below each item
            if (estimate.items.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        estimate.items.take(4).forEachIndexed { itemIdx, item ->
                            val itemTrack = statusSummary?.trackingForItem(itemIdx)
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "• ${item.productName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${BdEntFormatter.formatQty(item.quantity)} ${item.unit}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (itemTrack != null && itemTrack.hasAllocations) {
                                    EstimateItemWarehouseTagsRow(
                                        tracking = itemTrack,
                                        unit = item.unit,
                                        compact = true,
                                        onOpenLinkedOrder = onOpenLinkedOrder
                                    )
                                }
                            }
                        }
                        if (estimate.items.size > 4) {
                            Text(
                                text = bi(
                                    "+ ${estimate.items.size - 4} more item(s) — tap Slip to view all",
                                    "+ ${estimate.items.size - 4} और आइटम — सभी देखने के लिए स्लिप खोलें"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = semantic.estimate
                            )
                        }
                    }
                }
            }

            // Estimate Status Section Below Estimate (mirrors Order Status with Split Date/Time & Warehouse History)
            if (statusSummary != null) {
                EstimateStatusSummaryBox(
                    summary = statusSummary,
                    onOpenLinkedOrder = onOpenLinkedOrder
                )
            }

            // Primary Action: Easy Item-Wise Select & Upload to Warehouse Order
            if (!isConverted) {
                Button(
                    enabled = !isBusy && estimate.items.isNotEmpty(),
                    onClick = onSplitToWarehouse,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = semantic.estimate,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("estimate_split_warehouse_btn_${estimate.id}")
                ) {
                    Icon(Icons.Filled.Warehouse, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = bi(
                            "Select Items & Upload to Warehouse Order",
                            "आइटम चुनें और वेयरहाउस ऑर्डर में अपलोड करें"
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Secondary row: View Slip, Edit, Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onOpenSlip,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(bi("Slip", "स्लिप"), style = MaterialTheme.typography.labelMedium)
                }
                if (!isConverted) {
                    OutlinedButton(
                        onClick = onEdit,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(bi("Edit", "बदलें"), style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (canDelete) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("estimate_delete_btn_${estimate.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = bi("Delete estimate", "एस्टीमेट हटाएं"),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

/**
 * Estimate Status box displayed below Sale Estimate cards and at the bottom of Estimate Slip.
 * Tracks total estimate qty, uploaded/split qty, remaining qty, and exact date/time + warehouse
 * for every split made from this estimate (just like Order Status).
 */
@Composable
internal fun EstimateStatusSummaryBox(
    summary: EstimateStatusSummary,
    onOpenLinkedOrder: (Order) -> Unit = {}
) {
    val semantic = LocalBdEntColors.current
    val lang = LocalAppLanguage.current
    val accentColor = when {
        summary.isFullyConverted -> semantic.success
        summary.hasSplits -> semantic.warning
        else -> semantic.estimate
    }
    val containerColor = when {
        summary.isFullyConverted -> semantic.successContainer.copy(alpha = 0.45f)
        summary.hasSplits -> semantic.warningContainer.copy(alpha = 0.45f)
        else -> semantic.estimateContainer.copy(alpha = 0.40f)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.40f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("estimate_status_summary_${summary.estimateId}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (summary.isFullyConverted) Icons.Filled.CheckCircle else Icons.Filled.CallSplit,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = bi("Estimate Status", "एस्टीमेट स्टेटस"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = if (summary.splitCount > 0) accentColor else accentColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = bi("Splits: ${summary.splitCount}", "स्प्लिट: ${summary.splitCount}"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (summary.splitCount > 0) Color.White else accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // 3-Column KPI Strip: Total Estimate | Uploaded to Order | Remaining
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                    border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = bi("Total Estimate", "कुल एस्टीमेट"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = summary.totalEstimateQtyLabel.ifBlank { "—" },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                    border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = bi("Uploaded", "ऑर्डर में गया"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = summary.convertedQtyLabel.ifBlank { "0" },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (summary.isFullyConverted) semantic.success else semantic.warning,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                    border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = bi("Remaining", "बाकी"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = if (summary.hasRemaining) summary.remainingQtyLabel else bi("0 (Done)", "0 (पूर्ण)"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (summary.hasRemaining) semantic.danger else semantic.success,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (summary.entries.isEmpty()) {
                Text(
                    text = bi(
                        "Not split to any warehouse order yet. Tap below to select items and upload.",
                        "अभी किसी वेयरहाउस ऑर्डर में स्प्लिट नहीं हुआ है। आइटम चुनकर अपलोड करने के लिए नीचे टैप करें।"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = bi("Split & Warehouse Upload History:", "स्प्लिट व वेयरहाउस अपलोड इतिहास:"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    summary.entries.forEachIndexed { idx, entry ->
                        val whGroup = entry.warehouseGroup
                        val (_, whColor, whBg) = if (whGroup != null) {
                            warehouseVisualStyle(whGroup)
                        } else {
                            Triple(Icons.Filled.Warehouse, semantic.estimate, semantic.estimateContainer)
                        }
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            border = BorderStroke(0.8.dp, whColor.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (entry.linkedOrder != null) {
                                        Modifier.clickable { onOpenLinkedOrder(entry.linkedOrder) }
                                    } else Modifier
                                )
                                .testTag("estimate_split_entry_${summary.estimateId}_$idx")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = whBg
                                        ) {
                                            Text(
                                                text = if (whGroup != null) shortWarehouseLabel(whGroup, lang) else entry.warehouseLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = whColor,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            text = entry.orderNumber,
                                            style = MonoCodeSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (entry.qtySummary.isNotBlank()) {
                                        Text(
                                            text = entry.qtySummary,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = accentColor
                                        )
                                    }
                                }
                                // Live Order Status tracking strip (Order Status se track hoga)
                                val entryStatusColor = when (entry.status) {
                                    OrderStatus.DELIVERED -> semantic.success
                                    OrderStatus.DISPATCHED -> semantic.warning
                                    OrderStatus.NOT_STOCK -> Color(0xFF7C3AED)
                                    OrderStatus.CANCELLED -> Color(0xFF475569)
                                    OrderStatus.PENDING -> semantic.danger
                                }
                                val entryStatusBg = when (entry.status) {
                                    OrderStatus.DELIVERED -> semantic.successContainer
                                    OrderStatus.DISPATCHED -> semantic.warningContainer
                                    OrderStatus.NOT_STOCK -> Color(0xFFEDE9FE)
                                    OrderStatus.CANCELLED -> Color(0xFFE2E8F0)
                                    OrderStatus.PENDING -> semantic.dangerContainer
                                }
                                val entryStatusLabel = entry.liveOrderStatusSummary.ifBlank {
                                    entry.status.localizedLabel(lang)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = entryStatusBg
                                    ) {
                                        Text(
                                            text = bi("Order Status: $entryStatusLabel", "ऑर्डर स्टेटस: $entryStatusLabel"),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = entryStatusColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (entry.linkedOrder != null) {
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = bi("Track →", "ट्रैक →"),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = buildString {
                                            append(entry.dateTimeLabel)
                                            if (entry.splitByName.isNotBlank()) append(" • ${entry.splitByName}")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (entry.amount > 0.0) {
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = BdEntFormatter.formatInr(entry.amount, showDecimals = false),
                                            style = MonoCodeSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                if (entry.itemsSummary.isNotBlank()) {
                                    Text(
                                        text = entry.itemsSummary,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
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

/**
 * Displays per-item Warehouse allocation tags + live Order Status directly below each Estimate item
 * so users can immediately see which warehouse(s) each item was put into and tap to track via Order Status.
 */
@Composable
internal fun EstimateItemWarehouseTagsRow(
    tracking: EstimateItemTracking,
    unit: String,
    compact: Boolean = false,
    onOpenLinkedOrder: (Order) -> Unit = {}
) {
    val semantic = LocalBdEntColors.current
    val lang = LocalAppLanguage.current
    val cleanUnit = unit.trim().ifBlank { "Pcs" }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp)
    ) {
        if (tracking.allocations.isEmpty()) {
            if (tracking.uploadedQty > 0.0001) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = semantic.successContainer.copy(alpha = 0.65f),
                    border = BorderStroke(0.8.dp, semantic.success.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = bi(
                            "Uploaded to Warehouse Order: ${BdEntFormatter.formatQty(tracking.uploadedQty)} $cleanUnit",
                            "वेयरहाउस ऑर्डर में डाला गया: ${BdEntFormatter.formatQty(tracking.uploadedQty)} $cleanUnit"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = semantic.success,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            } else if (!compact) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = bi(
                            "Not uploaded to any warehouse yet",
                            "अभी किसी वेयरहाउस में नहीं डाला गया है"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        } else {
            tracking.allocations.forEach { alloc ->
                val whGroup = alloc.warehouseGroup
                val (whIcon, whColor, whBg) = if (whGroup != null) {
                    warehouseVisualStyle(whGroup)
                } else {
                    Triple(Icons.Filled.Warehouse, semantic.estimate, semantic.estimateContainer)
                }
                val whName = if (whGroup != null) shortWarehouseLabel(whGroup, lang) else alloc.warehouseLabel
                val stColor = when (alloc.orderStatus) {
                    OrderStatus.DELIVERED -> semantic.success
                    OrderStatus.DISPATCHED -> semantic.warning
                    OrderStatus.NOT_STOCK -> Color(0xFF7C3AED)
                    OrderStatus.CANCELLED -> Color(0xFF475569)
                    OrderStatus.PENDING -> semantic.danger
                }
                val stBg = when (alloc.orderStatus) {
                    OrderStatus.DELIVERED -> semantic.successContainer
                    OrderStatus.DISPATCHED -> semantic.warningContainer
                    OrderStatus.NOT_STOCK -> Color(0xFFEDE9FE)
                    OrderStatus.CANCELLED -> Color(0xFFE2E8F0)
                    OrderStatus.PENDING -> semantic.dangerContainer
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = whBg.copy(alpha = if (compact) 0.55f else 0.72f),
                    border = BorderStroke(0.8.dp, whColor.copy(alpha = 0.42f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (alloc.linkedOrder != null) {
                                Modifier.clickable { onOpenLinkedOrder(alloc.linkedOrder) }
                            } else Modifier
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (compact) 7.dp else 9.dp,
                                vertical = if (compact) 4.dp else 6.dp
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = whIcon,
                                contentDescription = null,
                                tint = whColor,
                                modifier = Modifier.size(if (compact) 12.dp else 14.dp)
                            )
                            Text(
                                text = "$whName • ${BdEntFormatter.formatQty(alloc.quantity)} $cleanUnit (${alloc.orderNumber})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = whColor,
                                maxLines = if (compact) 1 else 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = stBg
                        ) {
                            Text(
                                text = alloc.liveStatusSummary,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = stColor,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        if (tracking.remainingQty > 0.0001 && tracking.hasAllocations) {
            Surface(
                shape = RoundedCornerShape(7.dp),
                color = semantic.warningContainer.copy(alpha = 0.55f),
                border = BorderStroke(0.7.dp, semantic.warning.copy(alpha = 0.35f))
            ) {
                Text(
                    text = bi(
                        "Remaining in Estimate: ${BdEntFormatter.formatQty(tracking.remainingQty)} $cleanUnit",
                        "एस्टीमेट में बाकी: ${BdEntFormatter.formatQty(tracking.remainingQty)} $cleanUnit"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFB45309),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EstimateWarehouseSplitSheet(
    estimate: Order,
    statusSummary: EstimateStatusSummary? = null,
    allowedWarehouses: List<OrderLocationGroup> = OrderLocationGroup.entries,
    isBusy: Boolean = false,
    onDismiss: () -> Unit,
    onConfirmSplit: (
        selections: List<EstimateWarehouseItemSelection>,
        targetStatus: OrderStatus
    ) -> Unit
) {
    val semantic = LocalBdEntColors.current
    val lang = LocalAppLanguage.current
    val warehouses = remember(allowedWarehouses) {
        allowedWarehouses.ifEmpty { OrderLocationGroup.entries }
    }
    val defaultWarehouse = remember(estimate.id, warehouses) {
        estimate.resolvedLocationGroup()?.takeIf { it in warehouses } ?: warehouses.first()
    }

    fun availableQtyFor(idx: Int): Double {
        val item = estimate.items.getOrNull(idx) ?: return 0.0
        val orig = item.quantity.coerceAtLeast(0.0)
        val already = maxOf(
            item.deliveredQty.coerceIn(0.0, orig),
            statusSummary?.trackingForItem(idx)?.uploadedQty ?: 0.0
        ).coerceAtMost(orig)
        return (orig - already).coerceAtLeast(0.0)
    }

    val selectedMap = remember(estimate.id, estimate.items.size, statusSummary?.splitCount) {
        mutableStateMapOf<Int, Boolean>().apply {
            estimate.items.indices.forEach { idx ->
                put(idx, availableQtyFor(idx) > 0.0001)
            }
        }
    }
    val qtyTextMap = remember(estimate.id, estimate.items.size, statusSummary?.splitCount) {
        mutableStateMapOf<Int, String>().apply {
            estimate.items.indices.forEach { idx ->
                put(idx, BdEntFormatter.formatQty(availableQtyFor(idx)))
            }
        }
    }
    val warehouseMap = remember(estimate.id, estimate.items.size, defaultWarehouse) {
        mutableStateMapOf<Int, OrderLocationGroup>().apply {
            estimate.items.indices.forEach { put(it, defaultWarehouse) }
        }
    }
    var targetStatus by remember(estimate.id) { mutableStateOf(OrderStatus.PENDING) }

    fun parsedQty(idx: Int): Double {
        val maxQty = availableQtyFor(idx)
        val raw = qtyTextMap[idx]?.trim()?.toDoubleOrNull() ?: 0.0
        return raw.coerceIn(0.0, maxQty)
    }

    val activeSelections = estimate.items.indices.mapNotNull { idx ->
        if (selectedMap[idx] == true) {
            val q = parsedQty(idx)
            if (q > 0.0001) {
                EstimateWarehouseItemSelection(
                    itemIndex = idx,
                    dispatchQty = q,
                    warehouseGroup = warehouseMap[idx] ?: defaultWarehouse
                )
            } else null
        } else null
    }

    val groupedPreview = activeSelections.groupBy { it.warehouseGroup }
    val remainingItemCount = estimate.items.indices.count { idx ->
        val avail = availableQtyFor(idx)
        val chosen = if (selectedMap[idx] == true) parsedQty(idx) else 0.0
        (avail - chosen) > 0.0001
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bi("Split Estimate by Warehouse", "एस्टीमेट को वेयरहाउस में स्प्लिट करें"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = semantic.estimate
                    )
                    Text(
                        text = "${estimate.orderNumber} • ${estimate.partyName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = bi("Close", "बंद करें"))
                }
            }

            // Bulk Selection & Assign All Warehouse Helpers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = {
                        estimate.items.indices.forEach { idx ->
                            val avail = availableQtyFor(idx)
                            if (avail > 0.0001) {
                                selectedMap[idx] = true
                                qtyTextMap[idx] = BdEntFormatter.formatQty(avail)
                            }
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("est_split_select_all")
                ) {
                    Text(bi("Select All", "सभी चुनें"), style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = {
                        estimate.items.indices.forEach { idx -> selectedMap[idx] = false }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("est_split_clear_all")
                ) {
                    Text(bi("Clear", "हटाएं"), style = MaterialTheme.typography.labelMedium)
                }
            }

            // Quick "Set All Selected Warehouse" strip
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = bi("Quick set warehouse for all selected items:", "सभी चुने गए आइटम का वेयरहाउस एक साथ चुनें:"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(warehouses, key = { "bulk_wh_${it.name}" }) { wh ->
                        val (_, whColor, whBg) = warehouseVisualStyle(wh)
                        Surface(
                            onClick = {
                                estimate.items.indices.forEach { idx ->
                                    if (selectedMap[idx] == true) {
                                        warehouseMap[idx] = wh
                                    }
                                }
                            },
                            shape = RoundedCornerShape(50),
                            color = whBg,
                            border = BorderStroke(1.dp, whColor.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = shortWarehouseLabel(wh, lang),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = whColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Target Status Selector (Pending in Warehouse vs Immediate Dispatch)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val isPendingMode = targetStatus == OrderStatus.PENDING
                Surface(
                    onClick = { targetStatus = OrderStatus.PENDING },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isPendingMode) semantic.dangerContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (isPendingMode) semantic.danger else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = bi("Send as Pending Order", "पेंडिंग ऑर्डर भेजें"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isPendingMode) FontWeight.Bold else FontWeight.Medium,
                        color = if (isPendingMode) semantic.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
                Surface(
                    onClick = { targetStatus = OrderStatus.DISPATCHED },
                    shape = RoundedCornerShape(10.dp),
                    color = if (!isPendingMode) semantic.warningContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (!isPendingMode) semantic.warning else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = bi("Send as Dispatched", "सीधा डिस्पैच भेजें"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (!isPendingMode) FontWeight.Bold else FontWeight.Medium,
                        color = if (!isPendingMode) semantic.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }

            HorizontalDivider()

            // Scrollable Per-Item Selection + Warehouse Picker
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                estimate.items.forEachIndexed { idx, item ->
                    val itemTrack = statusSummary?.trackingForItem(idx)
                    val availQty = availableQtyFor(idx)
                    val isAlreadyDone = availQty <= 0.0001
                    val isChecked = !isAlreadyDone && selectedMap[idx] == true
                    val chosenWh = warehouseMap[idx] ?: defaultWarehouse
                    val currentQty = parsedQty(idx)
                    val remainingQty = (availQty - if (isChecked) currentQty else 0.0).coerceAtLeast(0.0)

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            isAlreadyDone -> semantic.successContainer.copy(alpha = 0.25f)
                            isChecked -> MaterialTheme.colorScheme.surface
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                isAlreadyDone -> semantic.success.copy(alpha = 0.35f)
                                isChecked -> semantic.estimate.copy(alpha = 0.42f)
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    enabled = !isAlreadyDone,
                                    onCheckedChange = { checked ->
                                        selectedMap[idx] = checked
                                        if (checked && parsedQty(idx) <= 0.0001) {
                                            qtyTextMap[idx] = BdEntFormatter.formatQty(availQty)
                                        }
                                    },
                                    modifier = Modifier.testTag("estimate_split_item_check_$idx")
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.productName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append("${BdEntFormatter.formatQty(item.quantity)} ${item.unit} × ${BdEntFormatter.formatInr(item.unitPrice)}")
                                            if (!isAlreadyDone && availQty < item.quantity - 0.0001) {
                                                append(" • ${biText(lang, "Avail:", "बाकी:")} ${BdEntFormatter.formatQty(availQty)}")
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isAlreadyDone) {
                                    StatusPill(
                                        text = bi("Uploaded ✓", "अपलोड ✓"),
                                        containerColor = semantic.successContainer,
                                        contentColor = semantic.success
                                    )
                                } else if (isChecked && remainingQty > 0.0001) {
                                    StatusPill(
                                        text = bi(
                                            "Left: ${BdEntFormatter.formatQty(remainingQty)}",
                                            "बाकी: ${BdEntFormatter.formatQty(remainingQty)}"
                                        ),
                                        containerColor = semantic.estimateContainer,
                                        contentColor = semantic.estimate
                                    )
                                }
                            }

                            // Show existing warehouse tags right below the item if already partially/fully placed
                            if (itemTrack != null && itemTrack.allocations.isNotEmpty()) {
                                val alreadyText = itemTrack.allocations.joinToString(" • ") { alloc ->
                                    val wLabel = alloc.warehouseGroup?.let { shortWarehouseLabel(it, lang) } ?: alloc.warehouseLabel
                                    "$wLabel (${BdEntFormatter.formatQty(alloc.quantity)} ${item.unit})"
                                }
                                Text(
                                    text = bi("Already placed in: $alreadyText", "पहले से डाला गया: $alreadyText"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = semantic.estimate
                                )
                            }

                            if (isChecked) {
                                // Convert / Deliver Less Qty Stepper (Only shown when converting Estimate -> Order)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = bi("Order / Less Qty:", "ऑर्डर / कम मात्रा:"),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    IconButton(
                                        onClick = {
                                            val next = (currentQty - 1.0).coerceAtLeast(0.0)
                                            qtyTextMap[idx] = BdEntFormatter.formatQty(next)
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Filled.Remove, contentDescription = bi("Decrease", "कम करें"), modifier = Modifier.size(16.dp))
                                    }
                                    OutlinedTextField(
                                        value = qtyTextMap[idx].orEmpty(),
                                        onValueChange = { raw ->
                                            val cleaned = raw.filter { it.isDigit() || it == '.' }
                                            qtyTextMap[idx] = cleaned
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        textStyle = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.width(78.dp)
                                    )
                                    IconButton(
                                        onClick = {
                                            val next = (currentQty + 1.0).coerceAtMost(availQty)
                                            qtyTextMap[idx] = BdEntFormatter.formatQty(next)
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = bi("Increase", "बढ़ाएं"), modifier = Modifier.size(16.dp))
                                    }
                                    Text(
                                        text = "/ ${BdEntFormatter.formatQty(availQty)} ${item.unit}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                // Warehouse Selector Chips (4 Warehouses)
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    items(warehouses, key = { "item_${idx}_wh_${it.name}" }) { wh ->
                                        val isWhSelected = chosenWh == wh
                                        val (whIcon, whColor, whBg) = warehouseVisualStyle(wh)
                                        Surface(
                                            onClick = { warehouseMap[idx] = wh },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isWhSelected) whColor else whBg.copy(alpha = 0.65f),
                                            border = BorderStroke(
                                                width = if (isWhSelected) 1.4.dp else 1.dp,
                                                color = if (isWhSelected) whColor else whColor.copy(alpha = 0.35f)
                                            ),
                                            modifier = Modifier.testTag("estimate_item_${idx}_wh_${wh.name.lowercase(Locale.ROOT)}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = whIcon,
                                                    contentDescription = null,
                                                    tint = if (isWhSelected) Color.White else whColor,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = shortWarehouseLabel(wh, lang),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isWhSelected) Color.White else whColor,
                                                    maxLines = 1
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

            // Live Split Summary by Warehouse
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = semantic.estimateContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, semantic.estimate.copy(alpha = 0.30f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = bi(
                            "Dispatch Plan (${groupedPreview.size} Warehouse Order${if (groupedPreview.size == 1) "" else "s"})",
                            "डिस्पैच प्लान (${groupedPreview.size} वेयरहाउस ऑर्डर)"
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = semantic.estimate
                    )
                    if (groupedPreview.isEmpty()) {
                        Text(
                            text = bi("Select at least one item to dispatch.", "डिस्पैच के लिए कम से कम 1 आइटम चुनें।"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        warehouses.forEach { wh ->
                            val whSels = groupedPreview[wh].orEmpty()
                            if (whSels.isNotEmpty()) {
                                val approxAmt = whSels.sumOf { sel ->
                                    val line = estimate.items[sel.itemIndex]
                                    val base = sel.dispatchQty * line.unitPrice
                                    val disc = if (line.discountPercent > 0.0) base * (line.discountPercent / 100.0)
                                    else if (line.quantity > 0.0) line.discountAmount * (sel.dispatchQty / line.quantity)
                                    else 0.0
                                    val taxable = (base - disc).coerceAtLeast(0.0)
                                    val gstPct = if (line.gstPercent > 0.0) line.gstPercent else estimate.taxPercent
                                    taxable + (taxable * gstPct / 100.0)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "• ${shortWarehouseLabel(wh, lang)} (${whSels.size} ${biText(lang, "item(s)", "आइटम")})",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = BdEntFormatter.formatInr(approxAmt, showDecimals = false),
                                        style = MonoCodeSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.estimate
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (remainingItemCount > 0) {
                                bi(
                                    "Original Estimate stays unchanged — warehouse tags & Estimate Status will update ($remainingItemCount item(s) still remaining).",
                                    "मूल एस्टीमेट जैसा है वैसा ही रहेगा — हर आइटम के नीचे वेयरहाउस और एस्टीमेट स्टेटस अपडेट हो जाएगा ($remainingItemCount आइटम बाकी)।"
                                )
                            } else {
                                bi(
                                    "Original Estimate stays unchanged — all items uploaded & tracked live via Order Status.",
                                    "मूल एस्टीमेट जैसा है वैसा ही रहेगा — सभी आइटम अपलोड होकर ऑर्डर स्टेटस से ट्रैक होंगे।"
                                )
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Confirm CTA
            Button(
                enabled = !isBusy && activeSelections.isNotEmpty(),
                onClick = { onConfirmSplit(activeSelections, targetStatus) },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = semantic.estimate,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(vertical = 13.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("confirm_estimate_warehouse_split_btn")
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = bi(
                        "Create ${groupedPreview.size} Warehouse Order${if (groupedPreview.size == 1) "" else "s"}",
                        "${groupedPreview.size} वेयरहाउस ऑर्डर बनाएं"
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun shortWarehouseLabel(group: OrderLocationGroup, lang: AppLanguage): String = when (group) {
    OrderLocationGroup.LOCAL_INDORE -> biText(lang, "Warehouse Local", "वेयरहाउस लोकल")
    OrderLocationGroup.OUT_OF_INDORE -> biText(lang, "Warehouse Outside", "वेयरहाउस आउटसाइड")
    OrderLocationGroup.SHOP_ORDER -> biText(lang, "Counter Local", "काउंटर लोकल")
    OrderLocationGroup.COUNTER_OUTSIDE -> biText(lang, "Counter Outside", "काउंटर आउटसाइड")
}

private fun warehouseVisualStyle(group: OrderLocationGroup): Triple<ImageVector, Color, Color> = when (group) {
    OrderLocationGroup.LOCAL_INDORE -> Triple(Icons.Filled.Warehouse, Color(0xFF1D4ED8), Color(0xFFDBEAFE))
    OrderLocationGroup.OUT_OF_INDORE -> Triple(Icons.Filled.LocalShipping, Color(0xFFB45309), Color(0xFFFEF3C7))
    OrderLocationGroup.SHOP_ORDER -> Triple(Icons.Filled.Storefront, Color(0xFF6D28D9), Color(0xFFEDE9FE))
    OrderLocationGroup.COUNTER_OUTSIDE -> Triple(Icons.Filled.Public, Color(0xFF0F766E), Color(0xFFCCFBF1))
}
