package com.example.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BdEntFormatter
import com.example.data.CatalogPdfShareHelper
import com.example.data.CompanyDetails
import com.example.data.ExportImportUtils
import com.example.data.LocalAppLanguage
import com.example.data.MasterPartyListImporter
import com.example.data.Order
import com.example.data.Party
import com.example.data.PartyCityResolver
import com.example.data.PartyLedgerSummary
import com.example.data.bi
import com.example.data.biText
import com.example.data.localizedLabel
import com.example.ui.theme.LocalBdEntColors
import com.example.ui.theme.MonoCodeSmall
import com.example.ui.theme.MonoCurrencyMedium
import com.example.viewmodel.BdEntUiState
import com.example.viewmodel.MasterImportProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private data class PartyCityFolder(
    val cityName: String,
    val summaries: List<PartyLedgerSummary>,
    val totalOrderAmount: Double,
    val totalOrderCount: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartiesScreen(
    state: BdEntUiState.Ready,
    isAdmin: Boolean,
    canCreateParty: Boolean = true,
    currentUserUid: String = "",
    canDelete: Boolean = isAdmin,
    isBusy: Boolean = false,
    partyImportProgress: MasterImportProgress = MasterImportProgress(),
    onImportBundledMasterParties: () -> Unit = {},
    onImportPartiesFromUri: (Uri) -> Unit = {},
    onAddParty: (initialCity: String) -> Unit,
    onEditParty: (Party) -> Unit,
    onDeleteParty: (Party) -> Unit,
    onAutoDefineMissingCities: (Map<String, String>) -> Unit = {},
    onOpenOrderInvoice: (Order) -> Unit,
    companyDetails: CompanyDetails = CompanyDetails(),
    onSyncNow: () -> Unit = {},
    onSnackbarMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val semantic = LocalBdEntColors.current
    var filterState by remember { mutableStateOf(CatalogFilterState()) }
    var viewSettings by remember { mutableStateOf(CatalogViewSettings()) }
    var viewCityWiseMode by rememberSaveable { mutableStateOf(true) }
    var openedCityName by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedCityFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedLedgerPartyId by remember { mutableStateOf<String?>(null) }
    var partyToDelete by remember { mutableStateOf<Party?>(null) }
    var isExportingPdf by remember { mutableStateOf(false) }

    // StockScreen-style multi-select & circular 3-dot action menu state
    var showThreeDotMenu by remember { mutableStateOf(false) }
    var isMultiSelectMode by remember { mutableStateOf(false) }
    var selectedPartyIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBulkDeleteDialog by remember { mutableStateOf(false) }
    var showBulkMoveCityDialog by remember { mutableStateOf(false) }
    var moveCityInput by remember { mutableStateOf("") }

    val openPartyFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportPartiesFromUri(uri)
        }
    }

    val enterMultiSelectWithHint: (String, String) -> Unit = { en, hi ->
        if (viewCityWiseMode && openedCityName == null && !filterState.hasActiveFilter) {
            viewCityWiseMode = false
        }
        isMultiSelectMode = true
        onSnackbarMessage(biText(lang, en, hi))
    }

    BackHandler(enabled = isMultiSelectMode || (viewCityWiseMode && openedCityName != null)) {
        if (isMultiSelectMode) {
            isMultiSelectMode = false
            selectedPartyIds = emptySet()
        } else {
            openedCityName = null
        }
    }

    // Latest order location per party (helps auto-detect city even when party address is brief)
    val latestOrderLocationByParty = remember(state.orders) {
        val map = mutableMapOf<String, String>()
        state.orders.forEach { order ->
            if (order.partyId.isNotBlank() && order.orderLocation.isNotBlank() && order.partyId !in map) {
                map[order.partyId] = order.orderLocation
            }
        }
        map
    }

    // Automatic city resolution for every party
    val resolvedCityByPartyId = remember(state.partySummaries, latestOrderLocationByParty) {
        state.partySummaries.associate { summary ->
            val fallbackLoc = latestOrderLocationByParty[summary.party.id].orEmpty()
            summary.party.id to summary.party.effectiveCity(fallbackLoc)
        }
    }

    // Detect parties whose stored `city` field is blank but can be auto-saved now
    val pendingAutoCityUpdates = remember(state.parties, resolvedCityByPartyId) {
        buildMap<String, String> {
            state.parties.forEach { party ->
                if (party.city.isBlank()) {
                    val detected = resolvedCityByPartyId[party.id].orEmpty()
                    if (detected.isNotBlank() && !detected.equals(PartyCityResolver.OTHER_CITY, ignoreCase = true)) {
                        put(party.id, detected)
                    }
                }
            }
        }
    }

    val allCityCounts = remember(state.partySummaries, resolvedCityByPartyId) {
        state.partySummaries
            .groupingBy { resolvedCityByPartyId[it.party.id].orEmpty().ifBlank { PartyCityResolver.OTHER_CITY } }
            .eachCount()
            .entries
            .sortedWith(
                compareBy<Map.Entry<String, Int>> { it.key.equals(PartyCityResolver.OTHER_CITY, ignoreCase = true) }
                    .thenByDescending { it.value }
                    .thenBy { it.key.lowercase(Locale.ROOT) }
            )
    }

    val suggestedCities = remember(allCityCounts) {
        allCityCounts.take(10).map { it.key }
    }

    // Filtered & sorted list matching CatalogSearchBar filterState (query, sort mode, date range, size/city tag)
    val searchMatched = remember(state.partySummaries, filterState, resolvedCityByPartyId) {
        val q = filterState.query.trim().lowercase(Locale.ROOT)
        val tagFilter = filterState.sizeQuery.trim().lowercase(Locale.ROOT)
        val matched = state.partySummaries.filter { summary ->
            val city = resolvedCityByPartyId[summary.party.id].orEmpty()
            val matchesQ = q.isEmpty() ||
                summary.party.name.lowercase(Locale.ROOT).contains(q) ||
                city.lowercase(Locale.ROOT).contains(q) ||
                summary.party.mobile.lowercase(Locale.ROOT).contains(q) ||
                summary.party.transportName.lowercase(Locale.ROOT).contains(q) ||
                summary.party.gstOrAddress.lowercase(Locale.ROOT).contains(q)
            val matchesTag = tagFilter.isEmpty() ||
                city.lowercase(Locale.ROOT).contains(tagFilter) ||
                summary.party.transportName.lowercase(Locale.ROOT).contains(tagFilter) ||
                summary.party.partyType.lowercase(Locale.ROOT).contains(tagFilter)
            val tsMillis = summary.party.updatedAt?.toDate()?.time
                ?: summary.party.createdAt?.toDate()?.time
            val matchesDate = filterState.dateRange == CatalogDateRange.ALL ||
                CatalogFilterEngine.matchesDateRange(tsMillis, filterState.dateRange, filterState.customDateMillis)
            matchesQ && matchesTag && matchesDate
        }
        when (filterState.sortMode) {
            CatalogSortMode.NAME_DESC -> matched.sortedByDescending { it.party.name.lowercase(Locale.ROOT) }
            CatalogSortMode.DATE_DESC -> matched.sortedByDescending {
                it.party.updatedAt?.toDate()?.time ?: it.party.createdAt?.toDate()?.time ?: 0L
            }
            CatalogSortMode.DATE_ASC -> matched.sortedBy {
                it.party.updatedAt?.toDate()?.time ?: it.party.createdAt?.toDate()?.time ?: 0L
            }
            CatalogSortMode.SIZE_DESC -> matched.sortedByDescending { it.totalOrderAmount }
            CatalogSortMode.SIZE_ASC -> matched.sortedBy { it.totalOrderAmount }
            CatalogSortMode.NAME_ASC -> matched.sortedBy { it.party.name.lowercase(Locale.ROOT) }
        }
    }

    // City-wise grouped folders (A-Z or Z-A, with "Other City" placed last)
    val cityFolders = remember(searchMatched, resolvedCityByPartyId, filterState.sortMode) {
        val grouped = searchMatched
            .groupBy { summary ->
                resolvedCityByPartyId[summary.party.id].orEmpty().ifBlank { PartyCityResolver.OTHER_CITY }
            }
            .map { (cityName, list) ->
                PartyCityFolder(
                    cityName = cityName,
                    summaries = list,
                    totalOrderAmount = list.sumOf { it.totalOrderAmount },
                    totalOrderCount = list.sumOf { it.orderCount }
                )
            }
        if (filterState.sortMode == CatalogSortMode.NAME_DESC) {
            grouped.sortedWith(
                compareBy<PartyCityFolder> { it.cityName.equals(PartyCityResolver.OTHER_CITY, ignoreCase = true) }
                    .thenByDescending { it.cityName.lowercase(Locale.ROOT) }
            )
        } else {
            grouped.sortedWith(
                compareBy<PartyCityFolder> { it.cityName.equals(PartyCityResolver.OTHER_CITY, ignoreCase = true) }
                    .thenBy { it.cityName.lowercase(Locale.ROOT) }
            )
        }
    }

    // Parties shown in All Parties mode (optionally filtered by City chip)
    val allModeParties = remember(searchMatched, selectedCityFilter, resolvedCityByPartyId) {
        val filter = selectedCityFilter
        if (filter == null) {
            searchMatched
        } else {
            searchMatched.filter { summary ->
                resolvedCityByPartyId[summary.party.id].equals(filter, ignoreCase = true)
            }
        }
    }

    // Parties shown inside an opened City folder
    val openedCityFolder = remember(cityFolders, openedCityName) {
        openedCityName?.let { target ->
            cityFolders.firstOrNull { it.cityName.equals(target, ignoreCase = true) }
        }
    }

    val ordersByPartyId = remember(state.orders) {
        state.orders.groupBy { it.partyId }
    }

    val selectedParties = remember(state.parties, selectedPartyIds) {
        state.parties.filter { it.id in selectedPartyIds }
    }

    // Confirm Delete Party Dialog (Permanent, Main Admin only)
    partyToDelete?.let { party ->
        AlertDialog(
            onDismissRequest = { partyToDelete = null },
            title = { Text(bi("Delete Party Permanently?", "पार्टी स्थायी डिलीट करें?")) },
            text = {
                Text(
                    bi(
                        "Permanently remove \"${party.name}\" from your BD Ent directory? Existing orders will retain their party name snapshot.",
                        "\"${party.name}\" को BD Ent डायरेक्टरी से स्थायी रूप से हटाएँ? पुराने ऑर्डर में पार्टी का नाम सुरक्षित रहेगा।"
                    )
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onDeleteParty(party)
                        selectedPartyIds = selectedPartyIds - party.id
                        partyToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_party_button")
                ) { Text(bi("Delete", "हटाएँ")) }
            },
            dismissButton = {
                TextButton(onClick = { partyToDelete = null }) { Text(bi("Cancel", "रद्द करें")) }
            }
        )
    }

    // Bulk Delete Parties Permanently Dialog (Main Admin only)
    if (showBulkDeleteDialog && selectedParties.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteDialog = false },
            title = {
                Text(
                    bi(
                        "Delete ${selectedParties.size} Parties Permanently?",
                        "${selectedParties.size} पार्टियाँ स्थायी डिलीट करें?"
                    )
                )
            },
            text = {
                Text(
                    bi(
                        "These selected parties will be permanently deleted from the directory. Existing orders keep their saved party name.",
                        "चुनी हुई सभी पार्टियाँ डायरेक्टरी से स्थायी रूप से डिलीट हो जाएँगी। पुराने ऑर्डर सुरक्षित रहेंगे।"
                    )
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        selectedParties.forEach { onDeleteParty(it) }
                        showBulkDeleteDialog = false
                        selectedPartyIds = emptySet()
                        isMultiSelectMode = false
                    },
                    modifier = Modifier.testTag("confirm_bulk_delete_parties_button")
                ) { Text(bi("Delete Permanently", "स्थायी डिलीट करें")) }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteDialog = false }) {
                    Text(bi("Cancel", "रद्द करें"))
                }
            }
        )
    }

    // Bulk Move Selected Parties to City Dialog (Admin only)
    if (showBulkMoveCityDialog && selectedParties.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showBulkMoveCityDialog = false },
            title = {
                Text(
                    bi(
                        "Move ${selectedParties.size} Parties to City",
                        "${selectedParties.size} पार्टियों को शहर में मूव करें"
                    )
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = moveCityInput,
                        onValueChange = { moveCityInput = it },
                        label = { Text(bi("Target City Name", "नया शहर नाम")) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bulk_move_party_city_input")
                    )
                    if (suggestedCities.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(suggestedCities, key = { "mv_$it" }) { city ->
                                FilterChip(
                                    selected = moveCityInput.equals(city, ignoreCase = true),
                                    onClick = { moveCityInput = city },
                                    label = { Text(city, maxLines = 1) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = moveCityInput.isNotBlank() && !isBusy,
                    onClick = {
                        val cleanCity = PartyCityResolver.normalizeCity(moveCityInput)
                        if (cleanCity.isNotBlank()) {
                            val updates = selectedParties.associate { it.id to cleanCity }
                            onAutoDefineMissingCities(updates)
                            showBulkMoveCityDialog = false
                            moveCityInput = ""
                            selectedPartyIds = emptySet()
                            isMultiSelectMode = false
                        }
                    },
                    modifier = Modifier.testTag("confirm_bulk_move_party_city_button")
                ) { Text(bi("Move", "मूव करें")) }
            },
            dismissButton = {
                TextButton(onClick = { showBulkMoveCityDialog = false }) {
                    Text(bi("Cancel", "रद्द करें"))
                }
            }
        )
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    fun triggerPartiesPdf(targetSummaries: List<PartyLedgerSummary>, cityTitle: String?, saveOnly: Boolean = false) {
        if (targetSummaries.isEmpty()) {
            onSnackbarMessage(biText(lang, "No parties available to export", "एक्सपोर्ट करने के लिए कोई पार्टी नहीं है"))
            return
        }
        if (isExportingPdf) return
        isExportingPdf = true
        coroutineScope.launch {
            val pdfRes = withContext(Dispatchers.IO) {
                CatalogPdfShareHelper.generatePartiesDirectoryPdfFile(
                    context = context,
                    summaries = targetSummaries,
                    resolvedCities = resolvedCityByPartyId,
                    cityTitle = cityTitle,
                    company = companyDetails
                )
            }
            if (saveOnly) {
                val saveRes = pdfRes.mapCatching { file ->
                    withContext(Dispatchers.IO) {
                        CatalogPdfShareHelper.savePdfFileToDownloads(context, file).getOrThrow()
                    }
                }
                isExportingPdf = false
                saveRes.onSuccess { saved ->
                    onSnackbarMessage(biText(lang, "Parties PDF saved: ${saved.locationLabel}", "पार्टी PDF सेव हो गई: ${saved.locationLabel}"))
                }.onFailure { err ->
                    onSnackbarMessage(err.message ?: biText(lang, "Could not save Parties PDF", "पार्टी PDF सेव नहीं हो सकी"))
                }
            } else {
                isExportingPdf = false
                pdfRes.onSuccess { file ->
                    ExportImportUtils.sharePdfFile(
                        context = context,
                        pdfFile = file,
                        subject = if (cityTitle.isNullOrBlank()) "${companyDetails.companyName} - Party Directory" else "${companyDetails.companyName} - Parties ($cityTitle)",
                        chooserTitle = biText(lang, "Share Party Directory PDF", "पार्टी लिस्ट PDF शेयर करें")
                    ).onFailure {
                        onSnackbarMessage(biText(lang, "Unable to share Parties PDF", "पार्टी PDF शेयर नहीं हो सकी"))
                    }
                }.onFailure { err ->
                    onSnackbarMessage(err.message ?: biText(lang, "Could not generate Parties PDF", "पार्टी PDF नहीं बन सकी"))
                }
            }
        }
    }

    fun sharePartyStatementPdf(summary: PartyLedgerSummary, resolvedCity: String, orders: List<Order>) {
        if (isExportingPdf) return
        isExportingPdf = true
        coroutineScope.launch {
            val pdfRes = withContext(Dispatchers.IO) {
                CatalogPdfShareHelper.generatePartyStatementPdfFile(
                    context = context,
                    summary = summary,
                    resolvedCity = resolvedCity,
                    orders = orders,
                    company = companyDetails
                )
            }
            isExportingPdf = false
            pdfRes.onSuccess { file ->
                ExportImportUtils.sharePdfFile(
                    context = context,
                    pdfFile = file,
                    subject = "${companyDetails.companyName} - ${summary.party.name}",
                    chooserTitle = biText(lang, "Share Party PDF", "पार्टी PDF शेयर करें")
                ).onFailure {
                    onSnackbarMessage(biText(lang, "Unable to share Party PDF", "पार्टी PDF शेयर नहीं हो सकी"))
                }
            }.onFailure { err ->
                onSnackbarMessage(err.message ?: biText(lang, "Could not generate Party PDF", "पार्टी PDF नहीं बन सकी"))
            }
        }
    }

    fun sharePartyInfo(summary: PartyLedgerSummary, resolvedCity: String) {
        val text = buildString {
            appendLine("*${summary.party.name}*")
            if (resolvedCity.isNotBlank()) appendLine("City: $resolvedCity")
            if (summary.party.mobile.isNotBlank()) appendLine("Mobile: ${summary.party.mobile}")
            if (summary.party.transportName.isNotBlank()) appendLine("Transport: ${summary.party.transportName}")
            if (summary.party.gstOrAddress.isNotBlank()) appendLine("Address / GST: ${summary.party.gstOrAddress}")
            if (summary.orderCount > 0) {
                appendLine("Orders: ${summary.orderCount} (${BdEntFormatter.formatInr(summary.totalOrderAmount)})")
            }
        }
        ExportImportUtils.sharePlainTextReport(context, summary.party.name, text)
            .onFailure { onSnackbarMessage(biText(lang, "Unable to share party details", "पार्टी विवरण शेयर नहीं हो सका")) }
    }

    val triggerAddParty: () -> Unit = {
        val prefillCity = openedCityName
            ?.takeUnless { it.equals(PartyCityResolver.OTHER_CITY, ignoreCase = true) }
            ?: selectedCityFilter
                ?.takeUnless { it.equals(PartyCityResolver.OTHER_CITY, ignoreCase = true) }
            ?: ""
        onAddParty(prefillCity)
    }

    // Party Order History Sheet
    selectedLedgerPartyId?.let { pid ->
        val summary = state.partySummaries.firstOrNull { it.party.id == pid }
        if (summary != null) {
            val partyOrders = ordersByPartyId[pid].orEmpty()
            val resolvedCity = resolvedCityByPartyId[pid].orEmpty()
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { selectedLedgerPartyId = null },
                sheetState = sheetState
            ) {
                PartyOrdersDetailContent(
                    summary = summary,
                    resolvedCity = resolvedCity,
                    orders = partyOrders,
                    onWhatsApp = {
                        ExportImportUtils.launchWhatsAppReminder(context, summary)
                            .onFailure { onSnackbarMessage(biText(lang, "Unable to open WhatsApp", "व्हाट्सऐप नहीं खुल सका")) }
                    },
                    onShareParty = { sharePartyInfo(summary, resolvedCity) },
                    onSharePartyPdf = { sharePartyStatementPdf(summary, resolvedCity, partyOrders) },
                    onOpenOrder = { order ->
                        selectedLedgerPartyId = null
                        onOpenOrderInvoice(order)
                    }
                )
            }
        }
    }

    val hasActiveFilter = filterState.hasActiveFilter
    val showingCityFolders = viewCityWiseMode && openedCityName == null && !hasActiveFilter
    val activePartiesList = when {
        viewCityWiseMode && openedCityName != null -> openedCityFolder?.summaries.orEmpty()
        else -> allModeParties
    }

    val availableAlphabetLetters = remember(showingCityFolders, cityFolders, activePartiesList) {
        if (showingCityFolders) {
            cityFolders.map { alphabetBucketFor(it.cityName) }.toSet()
        } else {
            activePartiesList.map { alphabetBucketFor(it.party.name) }.toSet()
        }
    }
    val showAlphabetRail = if (showingCityFolders) cityFolders.isNotEmpty() else activePartiesList.isNotEmpty()

    val cols = viewSettings.layout.columns
    // Calculate header items count before main list for accurate A-Z scroll offset
    // 1 (header card) + 1 (search bar) + 1 (mode switch) + optional city chips + optional opened city header
    val listHeaderOffset = 3 +
        (if (!viewCityWiseMode && allCityCounts.size > 1) 1 else 0) +
        (if (viewCityWiseMode && openedCityName != null) 1 else 0)

    val exportList = when {
        viewCityWiseMode && openedCityName != null -> openedCityFolder?.summaries.orEmpty()
        !viewCityWiseMode && selectedCityFilter != null -> allModeParties
        else -> searchMatched
    }
    val exportCityTitle = openedCityName ?: selectedCityFilter

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = 14.dp,
                end = if (showAlphabetRail) 36.dp else 16.dp,
                bottom = if (isMultiSelectMode) 128.dp else 72.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Party Directory Liquid Glass Header Card — Exact StockScreen format
            item {
                IosGlassCard(
                    shape = RoundedCornerShape(24.dp),
                    strong = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = bi("Party Directory", "पार्टी डायरेक्टरी"),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = bi(
                                        "${state.parties.size} ${if (state.parties.size == 1) "party" else "parties"} • ${allCityCounts.size} ${if (allCityCounts.size == 1) "city" else "cities"}",
                                        "${state.parties.size} पार्टियाँ • ${allCityCounts.size} शहर"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = bi(
                                            "${state.parties.size} PARTIES",
                                            "${state.parties.size} पार्टियाँ"
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                                CloudSyncStatusPill(
                                    syncState = state.syncState,
                                    onDarkBackground = false,
                                    onClick = onSyncNow
                                )
                            }
                        }

                        // Primary Full-Width Add New Party Button (same permission gating as StockScreen)
                        if (canCreateParty) {
                            Button(
                                onClick = triggerAddParty,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("add_party_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = bi("Add New Party", "नई पार्टी जोड़ें"),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        // Master Party Import Progress / Ready Banner
                        if (partyImportProgress.isImporting) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("party_master_import_progress_card")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = partyImportProgress.statusLabel.ifBlank {
                                                bi("Importing party list...", "पार्टी लिस्ट इम्पोर्ट हो रही है...")
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (partyImportProgress.totalCount > 0) {
                                            val pct = ((partyImportProgress.importedCount * 100) / partyImportProgress.totalCount)
                                                .coerceIn(0, 100)
                                            Text(
                                                text = "$pct%",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    if (partyImportProgress.totalCount > 0) {
                                        LinearProgressIndicator(
                                            progress = {
                                                (partyImportProgress.importedCount.toFloat() / partyImportProgress.totalCount.toFloat())
                                                    .coerceIn(0f, 1f)
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    } else {
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        } else if (isAdmin && state.parties.size < MasterPartyListImporter.BUNDLED_PARTY_COUNT_HINT) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("party_master_import_ready_banner")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bi(
                                                "Master Party List Ready (5,571 Parties)",
                                                "मास्टर पार्टी लिस्ट तैयार (5,571 पार्टियाँ)"
                                            ),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            text = bi(
                                                "Import all uploaded party names with automatic city grouping",
                                                "अपलोड की गई सभी पार्टियाँ ऑटो शहर ग्रुपिंग के साथ डालें"
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                    Button(
                                        onClick = onImportBundledMasterParties,
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("import_bundled_master_parties_button")
                                    ) {
                                        Text(bi("Import All", "सब डालें"), style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }

                        // Auto-Save Detected Cities Banner (inside glass header card)
                        if (pendingAutoCityUpdates.isNotEmpty() && isAdmin) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bi(
                                                "${pendingAutoCityUpdates.size} parties auto-matched to cities",
                                                "${pendingAutoCityUpdates.size} पार्टियों का शहर ऑटो-डिटेक्ट हुआ"
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    FilledTonalButton(
                                        enabled = !isBusy,
                                        onClick = { onAutoDefineMissingCities(pendingAutoCityUpdates) },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("auto_save_party_cities_button")
                                    ) {
                                        Text(bi("Save", "सेव करें"), style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Search Bar + Circular 3-Dot Action Menu Button (Exact StockScreen format)
            item {
                CatalogSearchBar(
                    filterState = filterState,
                    onFilterChange = { filterState = it },
                    placeholder = bi("Search", "खोजें"),
                    suggestedSizes = emptyList(),
                    testTagPrefix = "parties",
                    viewControls = null,
                    showOptionsButton = false,
                    showFilterChips = false,
                    customTrailingButton = {
                        Box {
                            val highlight = isMultiSelectMode || selectedPartyIds.isNotEmpty()
                            Surface(
                                onClick = { showThreeDotMenu = true },
                                shape = CircleShape,
                                color = if (highlight) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    semantic.glassFillStrong
                                },
                                border = iosGlassBorderStroke(
                                    width = 1.1.dp,
                                    accentColor = if (highlight) IosPalette.SystemBlue else null
                                ),
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("parties_three_dot_menu_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreHoriz,
                                        contentDescription = bi("Party actions", "पार्टी विकल्प"),
                                        tint = if (highlight) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.size(22.dp)
                                    )
                                    if (selectedPartyIds.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(8.dp)
                                                .size(8.dp)
                                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                                        )
                                    }
                                }
                            }

                            DropdownMenu(
                                expanded = showThreeDotMenu,
                                onDismissRequest = { showThreeDotMenu = false }
                            ) {
                                // 1. Add New Party / New Party in City
                                if (canCreateParty) {
                                    val addLabel = if (viewCityWiseMode && openedCityName != null && !openedCityName.equals(PartyCityResolver.OTHER_CITY, ignoreCase = true)) {
                                        bi(
                                            "New Party in \"$openedCityName\"",
                                            "\"$openedCityName\" में नई पार्टी जोड़ें"
                                        )
                                    } else {
                                        bi("Add New Party / City", "नई पार्टी / शहर जोड़ें")
                                    }
                                    DropdownMenuItem(
                                        text = { Text(addLabel) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Filled.CreateNewFolder,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        },
                                        onClick = {
                                            showThreeDotMenu = false
                                            triggerAddParty()
                                        },
                                        modifier = Modifier.testTag("parties_menu_add_party")
                                    )
                                    HorizontalDivider()
                                }

                                // 2. Toggle Multi-Select / Select All Visible
                                if (!isMultiSelectMode) {
                                    DropdownMenuItem(
                                        text = { Text(bi("Select Multiple Parties", "एक साथ कई पार्टियाँ चुनें")) },
                                        leadingIcon = { Icon(Icons.Filled.CheckBox, contentDescription = null) },
                                        onClick = {
                                            showThreeDotMenu = false
                                            enterMultiSelectWithHint(
                                                "Tap parties to select for Move City or Delete",
                                                "शहर मूव या डिलीट करने के लिए पार्टियाँ चुनें"
                                            )
                                        },
                                        modifier = Modifier.testTag("parties_menu_start_multi_select")
                                    )
                                } else {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                bi(
                                                    "Select All Visible (${activePartiesList.size})",
                                                    "सभी दिखने वाली चुनें (${activePartiesList.size})"
                                                )
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Filled.SelectAll, contentDescription = null) },
                                        onClick = {
                                            showThreeDotMenu = false
                                            selectedPartyIds = selectedPartyIds + activePartiesList.map { it.party.id }
                                        },
                                        modifier = Modifier.testTag("parties_menu_select_all_visible")
                                    )
                                    DropdownMenuItem(
                                        text = { Text(bi("Exit Multi-Select", "मल्टी-सेलेक्ट बंद करें")) },
                                        leadingIcon = { Icon(Icons.Filled.Close, contentDescription = null) },
                                        onClick = {
                                            showThreeDotMenu = false
                                            isMultiSelectMode = false
                                            selectedPartyIds = emptySet()
                                        },
                                        modifier = Modifier.testTag("parties_menu_exit_multi_select")
                                    )
                                }

                                // 3. Move Selected to City (Admin only)
                                if (isAdmin) {
                                    val moveSuffix = if (selectedParties.isNotEmpty()) " (${selectedParties.size})" else ""
                                    DropdownMenuItem(
                                        text = { Text(bi("Move to City$moveSuffix", "शहर में मूव करें$moveSuffix")) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.AutoMirrored.Filled.DriveFileMove,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        },
                                        onClick = {
                                            showThreeDotMenu = false
                                            if (selectedParties.isEmpty()) {
                                                enterMultiSelectWithHint(
                                                    "Select parties first, then tap Move to City",
                                                    "पहले पार्टियाँ चुनें, फिर शहर में मूव दबाएँ"
                                                )
                                            } else {
                                                moveCityInput = openedCityName
                                                    ?.takeUnless { it.equals(PartyCityResolver.OTHER_CITY, ignoreCase = true) }
                                                    ?: ""
                                                showBulkMoveCityDialog = true
                                            }
                                        },
                                        modifier = Modifier.testTag("parties_menu_move_city")
                                    )
                                }

                                HorizontalDivider()

                                // 4. Import Parties (Admin only)
                                if (isAdmin) {
                                    DropdownMenuItem(
                                        text = { Text(bi("Import Parties (CSV/TXT)", "पार्टियाँ इम्पोर्ट करें (CSV/TXT)")) },
                                        leadingIcon = { Icon(Icons.Filled.UploadFile, contentDescription = null) },
                                        enabled = !partyImportProgress.isImporting,
                                        onClick = {
                                            showThreeDotMenu = false
                                            openPartyFileLauncher.launch(
                                                arrayOf("text/*", "text/plain", "text/csv", "application/octet-stream")
                                            )
                                        },
                                        modifier = Modifier.testTag("parties_menu_import_file")
                                    )
                                }

                                // 5. Share PDF & Save PDF
                                DropdownMenuItem(
                                    text = { Text(bi("Share PDF", "PDF शेयर करें")) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.PictureAsPdf,
                                            contentDescription = null,
                                            tint = IosPalette.SystemPink
                                        )
                                    },
                                    enabled = !isExportingPdf && exportList.isNotEmpty(),
                                    onClick = {
                                        showThreeDotMenu = false
                                        triggerPartiesPdf(exportList, exportCityTitle, saveOnly = false)
                                    },
                                    modifier = Modifier.testTag("parties_menu_share_pdf")
                                )
                                DropdownMenuItem(
                                    text = { Text(bi("Save PDF", "PDF सेव करें")) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.Download,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    enabled = !isExportingPdf && exportList.isNotEmpty(),
                                    onClick = {
                                        showThreeDotMenu = false
                                        triggerPartiesPdf(exportList, exportCityTitle, saveOnly = true)
                                    },
                                    modifier = Modifier.testTag("parties_menu_save_pdf")
                                )

                                // 6. Permanent Delete (Main Admin only)
                                if (canDelete) {
                                    HorizontalDivider()
                                    val delSuffix = if (selectedParties.isNotEmpty()) " (${selectedParties.size})" else ""
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = bi("Delete Permanently$delSuffix", "स्थायी डिलीट करें$delSuffix"),
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Filled.DeleteForever,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            showThreeDotMenu = false
                                            if (selectedParties.isEmpty()) {
                                                enterMultiSelectWithHint(
                                                    "Select parties first, then tap Delete",
                                                    "पहले पार्टियाँ चुनें, फिर डिलीट दबाएँ"
                                                )
                                            } else {
                                                showBulkDeleteDialog = true
                                            }
                                        },
                                        modifier = Modifier.testTag("parties_menu_delete_selected")
                                    )
                                }
                            }
                        }
                    },
                    onVoiceUnavailable = onSnackbarMessage
                )
            }

            // 3. Dedicated Segmented View Mode Switch: City Wise (N) vs All Parties (M) — same as Item Groups vs All Items
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = {
                                viewCityWiseMode = true
                                openedCityName = null
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (viewCityWiseMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("parties_city_wise_toggle")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = if (viewCityWiseMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = bi("City Groups (${allCityCounts.size})", "शहर ग्रुप (${allCityCounts.size})"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (viewCityWiseMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            onClick = {
                                viewCityWiseMode = false
                                openedCityName = null
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (!viewCityWiseMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("parties_all_toggle")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Groups,
                                    contentDescription = null,
                                    tint = if (!viewCityWiseMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = bi("All Parties (${state.parties.size})", "सभी पार्टियाँ (${state.parties.size})"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (!viewCityWiseMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // All Parties Mode: Quick City Filter Chips (same as Item Group Filter Chips in StockScreen)
            if (!viewCityWiseMode && allCityCounts.size > 1) {
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            FilterChip(
                                selected = selectedCityFilter == null,
                                onClick = { selectedCityFilter = null },
                                leadingIcon = {
                                    Icon(Icons.Filled.LocationCity, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = { Text(bi("All Cities (${state.parties.size})", "सभी शहर (${state.parties.size})")) },
                                modifier = Modifier.testTag("party_city_chip_all")
                            )
                        }
                        items(allCityCounts, key = { it.key }) { (cityName, count) ->
                            FilterChip(
                                selected = selectedCityFilter.equals(cityName, ignoreCase = true),
                                onClick = {
                                    selectedCityFilter = if (selectedCityFilter.equals(cityName, ignoreCase = true)) null else cityName
                                },
                                label = { Text("$cityName ($count)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("party_city_chip_${cityName.lowercase(Locale.ROOT).replace(" ", "_")}")
                            )
                        }
                    }
                }
            }

            // Opened City Back Header (matching StockScreen opened_group_header)
            if (viewCityWiseMode && openedCityName != null) {
                item {
                    val activeCity = openedCityName ?: ""
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = { openedCityName = null },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("parties_city_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = bi("Back to Cities", "शहरों की सूची पर वापस जाएं"),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IosSquircleIconBadge(
                                icon = Icons.Rounded.LocationCity,
                                contentDescription = activeCity,
                                size = 40.dp,
                                topColor = IosPalette.SystemBlue,
                                bottomColor = IosPalette.SystemBlueDark
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeCity,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = bi(
                                        "${activePartiesList.size} ${if (activePartiesList.size == 1) "party" else "parties"} in $activeCity",
                                        "$activeCity में ${activePartiesList.size} पार्टियाँ"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            IconButton(
                                onClick = { triggerPartiesPdf(activePartiesList, activeCity, saveOnly = false) },
                                modifier = Modifier.testTag("parties_city_share_pdf_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureAsPdf,
                                    contentDescription = bi("Share $activeCity PDF", "$activeCity PDF शेयर करें"),
                                    tint = IosPalette.SystemPink
                                )
                            }
                        }
                    }
                }
            }

            // Main List Content (All 8 View Layouts — exact parity with StockScreen)
            if (showingCityFolders) {
                if (cityFolders.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.LocationCity,
                            title = if (state.parties.isEmpty()) bi("No parties added yet", "अभी कोई पार्टी नहीं जोड़ी गई है") else bi("No matching cities or parties", "कोई शहर या पार्टी नहीं मिली"),
                            subtitle = if (state.parties.isEmpty()) {
                                bi(
                                    "Add customers and suppliers—their city is automatically detected and organized city-wise.",
                                    "ग्राहक और सप्लायर जोड़ें—उनका शहर अपने आप पहचान कर शहर-वार व्यवस्थित हो जाएगा।"
                                )
                            } else {
                                bi("Try clearing your search query.", "कृपया खोज शब्द बदलें या साफ़ करें।")
                            },
                            ctaLabel = if (state.parties.isEmpty()) bi("+ Add First Party", "+ पहली पार्टी जोड़ें") else null,
                            onCtaClick = if (state.parties.isEmpty()) triggerAddParty else null
                        )
                    }
                } else if (viewSettings.layout == CatalogViewLayout.CONTENT) {
                    items(cityFolders, key = { "city_${it.cityName}" }) { folder ->
                        PartyCityFolderCard(
                            folder = folder,
                            onShareCityPdf = { triggerPartiesPdf(folder.summaries, folder.cityName, saveOnly = false) },
                            onOpenCity = { openedCityName = folder.cityName }
                        )
                    }
                } else {
                    val rows = cityFolders.chunked(cols)
                    items(rows, key = { row -> "city_row_${row.first().cityName}" }) { rowFolders ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(if (cols >= 3) 8.dp else 10.dp)
                        ) {
                            rowFolders.forEach { folder ->
                                PartyCityFolderLayoutCell(
                                    layout = viewSettings.layout,
                                    folder = folder,
                                    onOpenCity = { openedCityName = folder.cityName },
                                    onShareCityPdf = { triggerPartiesPdf(folder.summaries, folder.cityName, saveOnly = false) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(cols - rowFolders.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                if (activePartiesList.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Groups,
                            title = if (state.parties.isEmpty()) bi("No parties added yet", "अभी कोई पार्टी नहीं जोड़ी गई है") else bi("No matching parties", "कोई मिलती पार्टी नहीं मिली"),
                            subtitle = if (state.parties.isEmpty()) {
                                bi(
                                    "Add customers and suppliers to quickly create orders and sale estimates.",
                                    "ऑर्डर और सेल एस्टीमेट तुरंत बनाने के लिए ग्राहक और सप्लायर जोड़ें।"
                                )
                            } else {
                                bi("Try clearing your search or city filter.", "कृपया खोज या शहर फ़िल्टर साफ़ करें।")
                            },
                            ctaLabel = if (state.parties.isEmpty()) bi("+ Add First Party", "+ पहली पार्टी जोड़ें") else null,
                            onCtaClick = if (state.parties.isEmpty()) triggerAddParty else null
                        )
                    }
                } else if (viewSettings.layout == CatalogViewLayout.CONTENT) {
                    items(activePartiesList, key = { it.party.id }) { summary ->
                        val resolvedCity = resolvedCityByPartyId[summary.party.id].orEmpty()
                        val partyOrders = ordersByPartyId[summary.party.id].orEmpty()
                        val isSelected = summary.party.id in selectedPartyIds
                        val canEditThisParty = isAdmin || (currentUserUid.isNotBlank() && summary.party.createdByUid == currentUserUid)
                        PartyCard(
                            summary = summary,
                            resolvedCity = resolvedCity,
                            isAutoDetectedCity = summary.party.city.isBlank() && resolvedCity != PartyCityResolver.OTHER_CITY,
                            canEdit = canEditThisParty,
                            canDelete = canDelete,
                            isMultiSelectMode = isMultiSelectMode,
                            isSelected = isSelected,
                            onToggleSelect = {
                                selectedPartyIds = if (isSelected) {
                                    selectedPartyIds - summary.party.id
                                } else {
                                    selectedPartyIds + summary.party.id
                                }
                            },
                            onOpenDetails = { selectedLedgerPartyId = summary.party.id },
                            onWhatsApp = {
                                ExportImportUtils.launchWhatsAppReminder(context, summary)
                                    .onFailure { onSnackbarMessage(biText(lang, "Unable to open WhatsApp", "व्हाट्सऐप नहीं खुल सका")) }
                            },
                            onShareParty = { sharePartyInfo(summary, resolvedCity) },
                            onSharePartyPdf = { sharePartyStatementPdf(summary, resolvedCity, partyOrders) },
                            onEdit = { onEditParty(summary.party) },
                            onDelete = { partyToDelete = summary.party }
                        )
                    }
                } else {
                    val rows = activePartiesList.chunked(cols)
                    items(rows, key = { row -> "party_row_${row.first().party.id}" }) { rowParties ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(if (cols >= 3) 8.dp else 10.dp)
                        ) {
                            rowParties.forEach { summary ->
                                val resolvedCity = resolvedCityByPartyId[summary.party.id].orEmpty()
                                val partyOrders = ordersByPartyId[summary.party.id].orEmpty()
                                PartyLayoutCell(
                                    layout = viewSettings.layout,
                                    summary = summary,
                                    resolvedCity = resolvedCity,
                                    canDelete = canDelete,
                                    onOpenDetails = { selectedLedgerPartyId = summary.party.id },
                                    onWhatsApp = {
                                        ExportImportUtils.launchWhatsAppReminder(context, summary)
                                            .onFailure { onSnackbarMessage(biText(lang, "Unable to open WhatsApp", "व्हाट्सऐप नहीं खुल सका")) }
                                    },
                                    onSharePartyPdf = { sharePartyStatementPdf(summary, resolvedCity, partyOrders) },
                                    onEdit = { onEditParty(summary.party) },
                                    onDelete = { partyToDelete = summary.party },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(cols - rowParties.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }

        if (showAlphabetRail) {
            AlphabetIndexRail(
                availableLetters = availableAlphabetLetters,
                onSelectLetter = { letter ->
                    val rawIdx = if (showingCityFolders) {
                        cityFolders.indexOfFirst { alphabetBucketFor(it.cityName) == letter }
                    } else {
                        activePartiesList.indexOfFirst { alphabetBucketFor(it.party.name) == letter }
                    }
                    if (rawIdx >= 0) {
                        val targetRow = if (viewSettings.layout == CatalogViewLayout.CONTENT) rawIdx else rawIdx / cols
                        coroutineScope.launch {
                            listState.scrollToItem(listHeaderOffset + targetRow)
                        }
                    }
                },
                modifier = Modifier.align(Alignment.CenterEnd),
                testTagPrefix = "parties_alphabet_rail"
            )
        }

        // Floating Multi-Select Bottom Action Bar (Exact StockScreen format)
        AnimatedVisibility(
            visible = isMultiSelectMode,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            val selectedCount = selectedParties.size
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("parties_multi_select_action_bar")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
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
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "$selectedCount",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = bi(
                                    if (selectedCount == 0) "Tap parties to select" else "selected",
                                    if (selectedCount == 0) "पार्टी चुनने के लिए टैप करें" else "चुनी गई"
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val allVisibleSelected = activePartiesList.isNotEmpty() &&
                                activePartiesList.all { it.party.id in selectedPartyIds }
                            TextButton(
                                onClick = {
                                    selectedPartyIds = if (allVisibleSelected) {
                                        selectedPartyIds - activePartiesList.map { it.party.id }.toSet()
                                    } else {
                                        selectedPartyIds + activePartiesList.map { it.party.id }
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("parties_multi_select_toggle_all_button")
                            ) {
                                Text(
                                    text = if (allVisibleSelected) bi("Deselect", "हटाएँ") else bi("Select All", "सभी चुनें"),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            IconButton(
                                onClick = {
                                    isMultiSelectMode = false
                                    selectedPartyIds = emptySet()
                                },
                                modifier = Modifier.testTag("parties_multi_select_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = bi("Close multi-select", "बंद करें"),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isAdmin) {
                            FilledTonalButton(
                                enabled = selectedCount > 0 && !isBusy,
                                onClick = {
                                    moveCityInput = openedCityName
                                        ?.takeUnless { it.equals(PartyCityResolver.OTHER_CITY, ignoreCase = true) }
                                        ?: ""
                                    showBulkMoveCityDialog = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("parties_multi_select_move_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(bi("Move City", "शहर मूव"), maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        if (canDelete) {
                            Button(
                                enabled = selectedCount > 0 && !isBusy,
                                onClick = { showBulkDeleteDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("parties_multi_select_delete_button")
                            ) {
                                Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(bi("Delete", "डिलीट"), maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PartyCityFolderCard(
    folder: PartyCityFolder,
    onShareCityPdf: () -> Unit = {},
    onOpenCity: () -> Unit
) {
    val previewParties = remember(folder.summaries) {
        folder.summaries.take(3).joinToString(" • ") { it.party.name }
    }
    val extraCount = (folder.summaries.size - 3).coerceAtLeast(0)

    IosGlassCard(
        shape = RoundedCornerShape(20.dp),
        strong = true,
        onClick = onOpenCity,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("party_city_folder_${folder.cityName.lowercase(Locale.ROOT).replace(" ", "_")}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IosSquircleIconBadge(
                icon = Icons.Rounded.LocationCity,
                contentDescription = folder.cityName,
                size = 46.dp,
                topColor = IosPalette.SystemBlue,
                bottomColor = IosPalette.SystemBlueDark
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = folder.cityName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusPill(
                        text = bi(
                            "${folder.summaries.size} ${if (folder.summaries.size == 1) "Party" else "Parties"}",
                            "${folder.summaries.size} पार्टी"
                        ),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                }
                if (previewParties.isNotBlank()) {
                    Text(
                        text = if (extraCount > 0) "$previewParties +$extraCount" else previewParties,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (folder.totalOrderCount > 0) {
                    Text(
                        text = "${bi("Orders", "ऑर्डर")}: ${folder.totalOrderCount} • ${BdEntFormatter.formatInr(folder.totalOrderAmount, showDecimals = false)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            IconButton(
                onClick = onShareCityPdf,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PictureAsPdf,
                    contentDescription = bi("Share ${folder.cityName} PDF", "${folder.cityName} PDF शेयर करें"),
                    tint = IosPalette.SystemPink,
                    modifier = Modifier.size(20.dp)
                )
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = bi("Open ${folder.cityName}", "${folder.cityName} खोलें"),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PartyCityFolderLayoutCell(
    layout: CatalogViewLayout,
    folder: PartyCityFolder,
    onOpenCity: () -> Unit,
    onShareCityPdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCompactList = layout == CatalogViewLayout.LIST || layout == CatalogViewLayout.DETAILS
    val isSmallGrid = layout == CatalogViewLayout.SMALL_ICONS || layout == CatalogViewLayout.MEDIUM_ICONS
    IosGlassCard(
        shape = RoundedCornerShape(if (isSmallGrid) 16.dp else 20.dp),
        strong = true,
        onClick = onOpenCity,
        modifier = modifier
            .testTag("party_city_folder_${folder.cityName.lowercase(Locale.ROOT).replace(" ", "_")}")
    ) {
        if (isCompactList) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IosSquircleIconBadge(
                    icon = Icons.Rounded.LocationCity,
                    contentDescription = folder.cityName,
                    size = 34.dp,
                    topColor = IosPalette.SystemBlue,
                    bottomColor = IosPalette.SystemBlueDark
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folder.cityName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (layout == CatalogViewLayout.DETAILS && folder.totalOrderCount > 0) {
                        Text(
                            text = "${bi("Orders", "ऑर्डर")}: ${folder.totalOrderCount} • ${BdEntFormatter.formatInr(folder.totalOrderAmount, showDecimals = false)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                StatusPill(
                    text = "${folder.summaries.size}",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary
                )
            }
        } else {
            val iconSize = when (layout) {
                CatalogViewLayout.EXTRA_LARGE_ICONS -> 64.dp
                CatalogViewLayout.LARGE_ICONS, CatalogViewLayout.TILES -> 48.dp
                CatalogViewLayout.MEDIUM_ICONS -> 40.dp
                else -> 34.dp
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(if (isSmallGrid) 10.dp else 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IosSquircleIconBadge(
                    icon = Icons.Rounded.LocationCity,
                    contentDescription = folder.cityName,
                    size = iconSize,
                    topColor = IosPalette.SystemBlue,
                    bottomColor = IosPalette.SystemBlueDark
                )
                Text(
                    text = folder.cityName,
                    style = if (isSmallGrid) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = if (isSmallGrid) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
                StatusPill(
                    text = bi("${folder.summaries.size}", "${folder.summaries.size}"),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary
                )
                if (layout == CatalogViewLayout.EXTRA_LARGE_ICONS || layout == CatalogViewLayout.TILES) {
                    IconButton(
                        onClick = onShareCityPdf,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = bi("Share PDF", "PDF शेयर करें"),
                            tint = IosPalette.SystemPink,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PartyCard(
    summary: PartyLedgerSummary,
    resolvedCity: String,
    isAutoDetectedCity: Boolean,
    canEdit: Boolean = true,
    canDelete: Boolean,
    isMultiSelectMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onOpenDetails: () -> Unit,
    onWhatsApp: () -> Unit,
    onShareParty: () -> Unit = {},
    onSharePartyPdf: () -> Unit = {},
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalBdEntColors.current
    val lang = LocalAppLanguage.current

    IosGlassCard(
        shape = RoundedCornerShape(20.dp),
        strong = true,
        accentBorderColor = if (isMultiSelectMode && isSelected) MaterialTheme.colorScheme.primary else null,
        tintOverlay = if (isMultiSelectMode && isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else Color.Transparent,
        onClick = if (isMultiSelectMode) onToggleSelect else onOpenDetails,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("party_card_${summary.party.id}")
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
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    if (isMultiSelectMode) {
                        Icon(
                            imageVector = if (isSelected) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                            contentDescription = if (isSelected) bi("Selected", "चुना गया") else bi("Not selected", "चुना नहीं गया"),
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .size(24.dp)
                        )
                    } else {
                        IosSquircleIconBadge(
                            icon = Icons.Rounded.Groups,
                            contentDescription = summary.party.name,
                            size = 44.dp,
                            topColor = IosPalette.SystemIndigo,
                            bottomColor = IosPalette.SystemIndigoDark
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = summary.party.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            StatusPill(
                                text = summary.party.resolvedType().localizedLabel(lang),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        }
                        // City Pill (Auto-Defined or Explicit)
                        if (resolvedCity.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (isAutoDetectedCity) {
                                        "$resolvedCity (${bi("Auto", "ऑटो")})"
                                    } else {
                                        resolvedCity
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.secondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (summary.party.mobile.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Phone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = summary.party.mobile,
                                    style = MonoCodeSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (summary.party.transportName.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocalShipping,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "${bi("Transport", "ट्रांसपोर्ट")}: ${summary.party.transportName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (summary.party.gstOrAddress.isNotBlank()) {
                            Text(
                                text = summary.party.gstOrAddress,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (!isMultiSelectMode) {
                    Row {
                        if (canEdit) {
                            IconButton(
                                onClick = onEdit,
                                modifier = Modifier.testTag("edit_party_${summary.party.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = bi("Edit ${summary.party.name}", "${summary.party.name} संपादित करें"),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (canDelete) {
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier.testTag("delete_party_${summary.party.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = bi("Delete ${summary.party.name}", "${summary.party.name} हटाएँ"),
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Orders Summary + Share / PDF / WhatsApp Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = bi("Orders (${summary.orderCount})", "ऑर्डर (${summary.orderCount})"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = BdEntFormatter.formatInr(summary.totalOrderAmount, showDecimals = false),
                        style = MonoCurrencyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onShareParty,
                        modifier = Modifier.testTag("party_share_${summary.party.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = bi("Share ${summary.party.name}", "${summary.party.name} शेयर करें"),
                            tint = IosPalette.SystemBlue,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = onSharePartyPdf,
                        modifier = Modifier.testTag("party_pdf_${summary.party.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = bi("Share ${summary.party.name} PDF", "${summary.party.name} PDF शेयर करें"),
                            tint = IosPalette.SystemPink,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    FilledTonalButton(
                        onClick = onWhatsApp,
                        shape = RoundedCornerShape(11.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = semantic.whatsAppContainer,
                            contentColor = semantic.whatsApp
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("whatsapp_remind_btn_${summary.party.id}")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.action_whatsapp_remind),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PartyLayoutCell(
    layout: CatalogViewLayout,
    summary: PartyLedgerSummary,
    resolvedCity: String,
    canDelete: Boolean,
    onOpenDetails: () -> Unit,
    onWhatsApp: () -> Unit,
    onSharePartyPdf: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCompactList = layout == CatalogViewLayout.LIST || layout == CatalogViewLayout.DETAILS
    val isSmallGrid = layout == CatalogViewLayout.SMALL_ICONS || layout == CatalogViewLayout.MEDIUM_ICONS
    IosGlassCard(
        shape = RoundedCornerShape(if (isSmallGrid) 16.dp else 20.dp),
        strong = true,
        onClick = onOpenDetails,
        modifier = modifier.testTag("party_card_${summary.party.id}")
    ) {
        if (isCompactList) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IosSquircleIconBadge(
                    icon = Icons.Rounded.Groups,
                    contentDescription = summary.party.name,
                    size = 34.dp,
                    topColor = IosPalette.SystemIndigo,
                    bottomColor = IosPalette.SystemIndigoDark
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.party.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = buildString {
                        if (resolvedCity.isNotBlank()) append(resolvedCity)
                        if (summary.party.mobile.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(summary.party.mobile)
                        }
                        if (layout == CatalogViewLayout.DETAILS && summary.orderCount > 0) {
                            if (isNotEmpty()) append(" • ")
                            append("${summary.orderCount} orders")
                        }
                    }
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = bi("Edit ${summary.party.name}", "${summary.party.name} संपादित करें"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (canDelete) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = bi("Delete ${summary.party.name}", "${summary.party.name} हटाएँ"),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        } else {
            val iconSize = when (layout) {
                CatalogViewLayout.EXTRA_LARGE_ICONS -> 60.dp
                CatalogViewLayout.LARGE_ICONS, CatalogViewLayout.TILES -> 44.dp
                CatalogViewLayout.MEDIUM_ICONS -> 38.dp
                else -> 32.dp
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(if (isSmallGrid) 9.dp else 13.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                IosSquircleIconBadge(
                    icon = Icons.Rounded.Groups,
                    contentDescription = summary.party.name,
                    size = iconSize,
                    topColor = IosPalette.SystemIndigo,
                    bottomColor = IosPalette.SystemIndigoDark
                )
                Text(
                    text = summary.party.name,
                    style = if (isSmallGrid) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = if (isSmallGrid) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (resolvedCity.isNotBlank()) {
                    Text(
                        text = resolvedCity,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!isSmallGrid) {
                    Text(
                        text = BdEntFormatter.formatInr(summary.totalOrderAmount, showDecimals = false),
                        style = MonoCurrencyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onSharePartyPdf, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = bi("Share PDF", "PDF शेयर करें"),
                                tint = IosPalette.SystemPink,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = onWhatsApp, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Chat,
                                contentDescription = bi("WhatsApp", "व्हाट्सऐप"),
                                tint = IosPalette.SystemGreen,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = bi("Edit", "संपादित करें"),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PartyOrderRowItem(
    order: Order,
    onOpenOrder: (Order) -> Unit
) {
    val semantic = LocalBdEntColors.current
    val isEst = order.isEstimate()
    val status = order.resolvedStatus()
    val rowAccent = orderRecordAccentColor(isEst, status)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, rowAccent.copy(alpha = 0.32f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenOrder(order) }
            .testTag("party_order_row_${order.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = order.orderNumber,
                    style = MonoCodeSmall,
                    color = rowAccent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = buildString {
                        append(BdEntFormatter.formatFullDateTime(order.placedDateTimeMillis()))
                        if (order.orderLocation.isNotBlank()) append(" • ${order.orderLocation}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isEst) {
                    StatusPill(
                        text = bi("ESTIMATE", "एस्टीमेट"),
                        containerColor = semantic.estimateContainer,
                        contentColor = semantic.estimate
                    )
                } else {
                    OrderStatusPill(status = status)
                }
                Text(
                    text = BdEntFormatter.formatInr(order.grandTotal),
                    style = MonoCurrencyMedium
                )
            }
        }
    }
}

@Composable
private fun PartyOrdersDetailContent(
    summary: PartyLedgerSummary,
    resolvedCity: String,
    orders: List<Order>,
    onWhatsApp: () -> Unit,
    onShareParty: () -> Unit = {},
    onSharePartyPdf: () -> Unit = {},
    onOpenOrder: (Order) -> Unit
) {
    val semantic = LocalBdEntColors.current
    var clockMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            clockMillis = System.currentTimeMillis()
        }
    }
    val timeline = remember(orders, clockMillis) {
        buildAutoRolloverTimeline(orders = orders, clockMillis = clockMillis)
    }
    val expandedDateKeys = remember { mutableStateMapOf<String, Boolean>() }
    val expandedMonthKeys = remember { mutableStateMapOf<String, Boolean>() }
    val expandedYearKeys = remember { mutableStateMapOf<String, Boolean>() }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = summary.party.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (resolvedCity.isNotBlank()) {
                        StatusPill(
                            text = resolvedCity,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                if (summary.party.mobile.isNotBlank() || summary.party.gstOrAddress.isNotBlank()) {
                    Text(
                        text = listOf(summary.party.mobile, summary.party.gstOrAddress)
                            .filter { it.isNotBlank() }
                            .joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (summary.party.transportName.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalShipping,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${bi("Transport", "ट्रांसपोर्ट")}: ${summary.party.transportName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onShareParty,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = IosPalette.SystemBlue, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(bi("Share", "शेयर"), style = MaterialTheme.typography.labelMedium)
                    }
                    FilledTonalButton(
                        onClick = onSharePartyPdf,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = IosPalette.SystemPink, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(bi("Share PDF", "PDF शेयर"), style = MaterialTheme.typography.labelMedium)
                    }
                }
                FilledTonalButton(
                    onClick = onWhatsApp,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = semantic.whatsAppContainer,
                        contentColor = semantic.whatsApp
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(bi("Message on WhatsApp", "व्हाट्सऐप पर संदेश भेजें"))
                }
            }
        }

        item { HorizontalDivider() }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = bi("Orders & Estimates (${orders.size})", "ऑर्डर और एस्टीमेट (${orders.size})"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (orders.isNotEmpty()) {
                    Text(
                        text = bi(
                            "Auto-sorted: Dates → Months → Years",
                            "ऑटो-सॉर्ट: तारीख → महीना → साल"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (timeline.isEmpty) {
            item {
                Text(
                    text = bi(
                        "No orders or estimates placed for this party yet.",
                        "इस पार्टी के लिए अभी कोई ऑर्डर या एस्टीमेट नहीं बना है।"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            // 1. Current Month — Date-wise expandable rows (newest date open by default)
            if (timeline.currentMonthDates.isNotEmpty()) {
                item(key = "hdr_curr_month") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${timeline.currentMonthLabel} (${bi("Date-wise", "तारीख-वार")})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                timeline.currentMonthDates.forEachIndexed { idx, dayBucket ->
                    val isOpen = expandedDateKeys[dayBucket.key] ?: (idx == 0)
                    item(key = "party_dt_${dayBucket.key}") {
                        Surface(
                            onClick = { expandedDateKeys[dayBucket.key] = !isOpen },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("party_detail_date_${dayBucket.key}")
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
                                        text = "${dayBucket.dateLabel} • ${dayBucket.weekdayLabel}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = bi(
                                            "${dayBucket.orders.size} ${if (dayBucket.orders.size == 1) "entry" else "entries"} • ${BdEntFormatter.formatInr(dayBucket.totalAmount, showDecimals = false)}",
                                            "${dayBucket.orders.size} रिकॉर्ड • ${BdEntFormatter.formatInr(dayBucket.totalAmount, showDecimals = false)}"
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (isOpen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = if (isOpen) bi("Collapse", "बंद करें") else bi("Expand", "खोलें"),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    if (isOpen) {
                        items(dayBucket.orders, key = { "ord_${dayBucket.key}_${it.order.id}" }) { dated ->
                            PartyOrderRowItem(order = dated.order, onOpenOrder = onOpenOrder)
                        }
                    }
                }
            }

            // 2. Completed Months of Current Year — Automatically converted into Month folders
            if (timeline.completedMonthsCurrentYear.isNotEmpty()) {
                item(key = "hdr_completed_months") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = bi("Completed Months (${timeline.currentYear})", "पूरे हो चुके महीने (${timeline.currentYear})"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                timeline.completedMonthsCurrentYear.forEach { monthBucket ->
                    val isMonthOpen = expandedMonthKeys[monthBucket.key] ?: false
                    item(key = "party_mo_${monthBucket.key}") {
                        Surface(
                            onClick = { expandedMonthKeys[monthBucket.key] = !isMonthOpen },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("party_detail_month_${monthBucket.key}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = monthBucket.monthLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = bi(
                                            "${monthBucket.dayCount} days • ${monthBucket.orderCount} entries • ${BdEntFormatter.formatInr(monthBucket.totalAmount, showDecimals = false)}",
                                            "${monthBucket.dayCount} दिन • ${monthBucket.orderCount} रिकॉर्ड • ${BdEntFormatter.formatInr(monthBucket.totalAmount, showDecimals = false)}"
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                                Icon(
                                    imageVector = if (isMonthOpen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = if (isMonthOpen) bi("Collapse", "बंद करें") else bi("Expand", "खोलें"),
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                    if (isMonthOpen) {
                        monthBucket.dateBuckets.forEach { dayBucket ->
                            item(key = "party_mo_dt_${monthBucket.key}_${dayBucket.key}") {
                                Text(
                                    text = "${dayBucket.dateLabel} (${dayBucket.orders.size}) • ${BdEntFormatter.formatInr(dayBucket.totalAmount, showDecimals = false)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 10.dp, top = 4.dp)
                                )
                            }
                            items(dayBucket.orders, key = { "ord_${monthBucket.key}_${dayBucket.key}_${it.order.id}" }) { dated ->
                                PartyOrderRowItem(order = dated.order, onOpenOrder = onOpenOrder)
                            }
                        }
                    }
                }
            }

            // 3. Completed Previous Years — Automatically converted into Year folders -> Month folders
            if (timeline.completedYears.isNotEmpty()) {
                item(key = "hdr_completed_years") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = bi("Previous Years", "पिछले साल"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
                timeline.completedYears.forEach { yearBucket ->
                    val isYearOpen = expandedYearKeys[yearBucket.key] ?: false
                    item(key = "party_yr_${yearBucket.key}") {
                        Surface(
                            onClick = { expandedYearKeys[yearBucket.key] = !isYearOpen },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("party_detail_year_${yearBucket.key}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${yearBucket.year}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Text(
                                        text = bi(
                                            "${yearBucket.monthCount} months • ${yearBucket.orderCount} entries • ${BdEntFormatter.formatInr(yearBucket.totalAmount, showDecimals = false)}",
                                            "${yearBucket.monthCount} महीने • ${yearBucket.orderCount} रिकॉर्ड • ${BdEntFormatter.formatInr(yearBucket.totalAmount, showDecimals = false)}"
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                                Icon(
                                    imageVector = if (isYearOpen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = if (isYearOpen) bi("Collapse", "बंद करें") else bi("Expand", "खोलें"),
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    }
                    if (isYearOpen) {
                        yearBucket.monthBuckets.forEach { monthBucket ->
                            val isMonthOpen = expandedMonthKeys[monthBucket.key] ?: false
                            item(key = "party_yr_mo_${monthBucket.key}") {
                                Surface(
                                    onClick = { expandedMonthKeys[monthBucket.key] = !isMonthOpen },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CalendarMonth,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = monthBucket.monthLabel,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "${monthBucket.orderCount} • ${BdEntFormatter.formatInr(monthBucket.totalAmount, showDecimals = false)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Icon(
                                            imageVector = if (isMonthOpen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                            if (isMonthOpen) {
                                monthBucket.dateBuckets.forEach { dayBucket ->
                                    item(key = "party_yr_mo_dt_${monthBucket.key}_${dayBucket.key}") {
                                        Text(
                                            text = "${dayBucket.dateLabel} (${dayBucket.orders.size}) • ${BdEntFormatter.formatInr(dayBucket.totalAmount, showDecimals = false)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(start = 20.dp, top = 4.dp)
                                        )
                                    }
                                    items(dayBucket.orders, key = { "ord_${yearBucket.key}_${monthBucket.key}_${dayBucket.key}_${it.order.id}" }) { dated ->
                                        PartyOrderRowItem(order = dated.order, onOpenOrder = onOpenOrder)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
