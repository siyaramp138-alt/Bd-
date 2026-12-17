package com.example.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccessResolution
import com.example.data.AppTermsPermissionsPdfHelper
import com.example.data.BOOTSTRAP_ADMIN_EMAIL
import com.example.data.BUILT_IN_SECOND_ADMIN_EMAIL
import com.example.data.BUILT_IN_SECOND_ADMIN_EMAILS
import com.example.data.BackupPayload
import com.example.data.BdEntFormatter
import com.example.data.BusinessFirm
import com.example.data.CompanyDetails
import com.example.data.CompanyDetailsStore
import com.example.data.DeletedEntry
import com.example.data.ExportImportUtils
import com.example.data.LocalAppLanguage
import com.example.data.OrderLocationGroup
import com.example.data.StaffMember
import com.example.data.StaffRole
import com.example.data.bi
import com.example.data.biText
import com.example.data.localizedLabel
import com.example.ui.theme.LocalBdEntColors
import com.example.viewmodel.BdEntUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class PendingFileExport(
    val content: String,
    val successMessage: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupScreen(
    state: BdEntUiState.Ready,
    access: AccessResolution.Authorized,
    companyDetails: CompanyDetails = CompanyDetails(),
    onSelectFirm: (BusinessFirm) -> Unit = {},
    onSaveCompanyDetails: (CompanyDetails) -> Unit = {},
    isBusy: Boolean,
    onSaveStaff: (
        email: String,
        name: String,
        role: StaffRole,
        active: Boolean,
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
        canAccessCounterOutside: Boolean,
        isUpdate: Boolean,
        onSuccess: () -> Unit
    ) -> Unit,
    onUpdateStaffPermissions: (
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
    ) -> Unit,
    onToggleStaffActive: (email: String, active: Boolean) -> Unit,
    onDeleteStaff: (email: String) -> Unit,
    onRestoreBackup: (BackupPayload) -> Unit,
    onSignOut: () -> Unit,
    onSnackbarMessage: (String) -> Unit,
    unreadChatCount: Int = 0,
    onOpenChatRoom: () -> Unit = {},
    deletedEntries: List<DeletedEntry> = emptyList(),
    onPermanentlyDeleteEntry: (String) -> Unit = {},
    onPermanentlyClearAllDeletedEntries: () -> Unit = {}
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val semantic = LocalBdEntColors.current
    val isAdmin = access.role == StaffRole.ADMIN

    val coroutineScope = rememberCoroutineScope()
    var pendingExport by remember { mutableStateOf<PendingFileExport?>(null) }
    var pendingRestorePreview by remember { mutableStateOf<BackupPayload?>(null) }
    var lastSavedCsv by remember { mutableStateOf<ExportImportUtils.SavedCsvResult?>(null) }
    var isExportingCsv by remember { mutableStateOf(false) }
    var isExportingTermsPdf by remember { mutableStateOf(false) }
    var lastSavedTermsPdf by remember { mutableStateOf<ExportImportUtils.DownloadedPdfResult?>(null) }

    fun saveCsvToDeviceDownloads(fileName: String, content: String, label: String) {
        if (isExportingCsv) return
        isExportingCsv = true
        coroutineScope.launch {
            val result = withContext(Dispatchers.IO) {
                ExportImportUtils.saveCsvToDownloads(context, fileName, content)
            }
            isExportingCsv = false
            result.onSuccess { saved ->
                lastSavedCsv = saved
                onSnackbarMessage(
                    biText(
                        lang,
                        "$label saved to ${saved.locationLabel}",
                        "$label सेव हो गई: ${saved.locationLabel}"
                    )
                )
            }.onFailure { err ->
                onSnackbarMessage(
                    biText(
                        lang,
                        "Failed to save CSV: ${err.message}",
                        "CSV सेव नहीं हो सकी: ${err.message}"
                    )
                )
            }
        }
    }

    // Admin Staff Management & Company Details Dialog States
    var showStaffDialog by remember { mutableStateOf(false) }
    var staffDialogInitialRole by remember { mutableStateOf(StaffRole.EMPLOYEE) }
    var editingStaff by remember { mutableStateOf<StaffMember?>(null) }
    var staffToDelete by remember { mutableStateOf<StaffMember?>(null) }
    var editingFirmDetails by remember { mutableStateOf<CompanyDetails?>(null) }
    var firmDetailsRefreshTick by remember { mutableStateOf(0) }
    var pendingLogoFirm by remember { mutableStateOf<CompanyDetails?>(null) }
    var showAllDeleteEntriesExpanded by remember { mutableStateOf(false) }
    var deletedEntryFilter by remember { mutableStateOf("ALL") }
    var deletedEntryToPurge by remember { mutableStateOf<DeletedEntry?>(null) }
    var showClearAllDeletedConfirm by remember { mutableStateOf(false) }

    val quickFirmLogoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val targetFirm = pendingLogoFirm
        pendingLogoFirm = null
        if (uri != null && targetFirm != null && access.isMainAdmin) {
            coroutineScope.launch {
                val encodedResult = withContext(Dispatchers.IO) {
                    CompanyDetailsStore.encodeLogoUriToBase64(context, uri)
                }
                encodedResult
                    .onSuccess { base64 ->
                        val updated = targetFirm.copy(logoBase64 = base64)
                        onSaveCompanyDetails(updated)
                        firmDetailsRefreshTick++
                        onSnackbarMessage(
                            biText(
                                lang,
                                "${updated.companyName} logo uploaded",
                                "${updated.companyName} का लोगो अपलोड हो गया"
                            )
                        )
                    }
                    .onFailure { err ->
                        onSnackbarMessage(
                            err.message ?: biText(lang, "Unable to read logo image", "लोगो इमेज पढ़ी नहीं जा सकी")
                        )
                    }
            }
        }
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        val export = pendingExport
        pendingExport = null
        if (uri != null && export != null) {
            coroutineScope.launch {
                val writeResult = withContext(Dispatchers.IO) {
                    ExportImportUtils.writeTextToUri(context, uri, export.content)
                }
                writeResult
                    .onSuccess { onSnackbarMessage(export.successMessage) }
                    .onFailure { onSnackbarMessage(biText(lang, "Failed to save CSV: ${it.message}", "CSV सेव नहीं हो सकी: ${it.message}")) }
            }
        }
    }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val export = pendingExport
        pendingExport = null
        if (uri != null && export != null) {
            ExportImportUtils.writeTextToUri(context, uri, export.content)
                .onSuccess { onSnackbarMessage(export.successMessage) }
                .onFailure { onSnackbarMessage(biText(lang, "Failed to save JSON backup: ${it.message}", "JSON बैकअप सेव नहीं हो सका: ${it.message}")) }
        }
    }

    val openJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            ExportImportUtils.readTextFromUri(context, uri)
                .onSuccess { rawJson ->
                    ExportImportUtils.parseJsonBackup(rawJson)
                        .onSuccess { parsed ->
                            pendingRestorePreview = parsed
                        }
                        .onFailure {
                            onSnackbarMessage(biText(lang, "Invalid BD Ent JSON backup file.", "अमान्य BD Ent JSON बैकअप फ़ाइल।"))
                        }
                }
                .onFailure {
                    onSnackbarMessage(biText(lang, "Could not read selected file.", "चयनित फ़ाइल पढ़ी नहीं जा सकी।"))
                }
        }
    }

    val targetEditingFirm = editingFirmDetails
    if (targetEditingFirm != null && access.isMainAdmin) {
        CompanyDetailsDialog(
            initial = targetEditingFirm,
            onDismiss = { editingFirmDetails = null },
            onSave = { updated ->
                onSaveCompanyDetails(updated)
                firmDetailsRefreshTick++
                editingFirmDetails = null
                onSnackbarMessage(
                    biText(
                        lang,
                        "${updated.companyName} details saved",
                        "${updated.companyName} का विवरण सेव हो गया"
                    )
                )
            }
        )
    }

    if (showStaffDialog && isAdmin) {
        StaffFormDialog(
            editingStaff = editingStaff,
            initialRole = staffDialogInitialRole,
            isBusy = isBusy,
            onDismiss = {
                showStaffDialog = false
                editingStaff = null
            },
            onSave = { email, name, role, active, canCreateOrder, canCreateEstimate, canCreatePurchaseOrder, canDeliverOrder, canCreateItem, canViewPriceList, canDelete, canLocal, canOut, canShop, canCounterOutside, isUpdate ->
                onSaveStaff(
                    email,
                    name,
                    role,
                    active,
                    canCreateOrder,
                    canCreateEstimate,
                    canCreatePurchaseOrder,
                    canDeliverOrder,
                    canCreateItem,
                    canViewPriceList,
                    canDelete,
                    canLocal,
                    canOut,
                    canShop,
                    canCounterOutside,
                    isUpdate
                ) {
                    showStaffDialog = false
                    editingStaff = null
                }
            }
        )
    }

    staffToDelete?.let { member ->
        AlertDialog(
            onDismissRequest = { staffToDelete = null },
            title = { Text(bi("Remove Staff Access?", "स्टाफ एक्सेस हटाएं?")) },
            text = {
                Text(
                    bi(
                        "Remove ${member.name} (${member.email}) from BD Enterprises Indore? They will lose access immediately.",
                        "क्या आप ${member.name} (${member.email}) को BD Enterprises Indore से हटाना चाहते हैं? उनका एक्सेस तुरंत बंद हो जाएगा।"
                    )
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onDeleteStaff(member.email)
                        staffToDelete = null
                    }
                ) { Text(bi("Remove", "हटाएं")) }
            },
            dismissButton = {
                TextButton(onClick = { staffToDelete = null }) { Text(bi("Cancel", "रद्द करें")) }
            }
        )
    }

    // Confirmation dialog before restoring JSON backup into Firestore
    pendingRestorePreview?.let { backup ->
        AlertDialog(
            onDismissRequest = { pendingRestorePreview = null },
            title = { Text(bi("Restore BD Ent Backup?", "BD Ent बैकअप रीस्टोर करें?")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = bi(
                            "This will merge and restore the following records into your BD Enterprises cloud ledger:",
                            "यह निम्नलिखित रिकॉर्ड्स को आपके BD Enterprises क्लाउड खाते में मर्ज और रीस्टोर करेगा:"
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(bi("• Parties: ${backup.parties.size}", "• पार्टियाँ: ${backup.parties.size}"), fontWeight = FontWeight.SemiBold)
                    Text(bi("• Items: ${backup.products.size}", "• आइटम: ${backup.products.size}"), fontWeight = FontWeight.SemiBold)
                    Text(bi("• Orders: ${backup.orders.size}", "• ऑर्डर: ${backup.orders.size}"), fontWeight = FontWeight.SemiBold)
                    Text(bi("• Payments: ${backup.payments.size}", "• पेमेंट: ${backup.payments.size}"), fontWeight = FontWeight.SemiBold)
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    onClick = {
                        val payload = backup
                        pendingRestorePreview = null
                        onRestoreBackup(payload)
                    }
                ) { Text(bi("Restore Now", "अभी रीस्टोर करें")) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestorePreview = null }) { Text(bi("Cancel", "रद्द करें")) }
            }
        )
    }

    if (access.isMainAdmin) {
        deletedEntryToPurge?.let { entry ->
            AlertDialog(
                onDismissRequest = { deletedEntryToPurge = null },
                title = { Text(bi("Permanent Delete?", "हमेशा के लिए डिलीट करें?")) },
                text = {
                    Text(
                        bi(
                            "Permanently delete \"${entry.title}\"? This record will be removed forever and cannot be recovered.",
                            "क्या आप \"${entry.title}\" को हमेशा के लिए डिलीट करना चाहते हैं? इसके बाद यह रिकॉर्ड वापस नहीं मिलेगा।"
                        )
                    )
                },
                confirmButton = {
                    Button(
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        onClick = {
                            val targetId = entry.id
                            deletedEntryToPurge = null
                            onPermanentlyDeleteEntry(targetId)
                        },
                        modifier = Modifier.testTag("confirm_permanent_delete_entry_btn")
                    ) { Text(bi("Permanent Delete", "हमेशा के लिए हटाएं")) }
                },
                dismissButton = {
                    TextButton(onClick = { deletedEntryToPurge = null }) { Text(bi("Cancel", "रद्द करें")) }
                }
            )
        }

        if (showClearAllDeletedConfirm) {
            AlertDialog(
                onDismissRequest = { showClearAllDeletedConfirm = false },
                title = { Text(bi("Permanent Delete All?", "सभी डिलीट एंट्री हमेशा के लिए हटाएं?")) },
                text = {
                    Text(
                        bi(
                            "Permanently delete all ${deletedEntries.size} record(s) from All Delete Entry? This cannot be undone.",
                            "क्या आप All Delete Entry के सभी ${deletedEntries.size} रिकॉर्ड हमेशा के लिए डिलीट करना चाहते हैं? यह वापस नहीं आएगा।"
                        )
                    )
                },
                confirmButton = {
                    Button(
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        onClick = {
                            showClearAllDeletedConfirm = false
                            onPermanentlyClearAllDeletedEntries()
                        },
                        modifier = Modifier.testTag("confirm_permanent_clear_all_deleted_btn")
                    ) { Text(bi("Delete All Permanently", "सभी हमेशा के लिए हटाएं")) }
                },
                dismissButton = {
                    TextButton(onClick = { showClearAllDeletedConfirm = false }) { Text(bi("Cancel", "रद्द करें")) }
                }
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // App Language Selector (English / Hindi)
        item(key = "app_language_card") {
            LanguageSelectionCard()
        }

        // Company Invoice Details & Logo Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("company_details_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.size(54.dp)
                            ) {
                                FirmLogoAvatar(
                                    firm = companyDetails.resolvedFirm(),
                                    logoBase64 = companyDetails.logoBase64,
                                    size = 54.dp
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = companyDetails.companyName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.company_details_title),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (isAdmin) {
                            FilledTonalButton(
                                onClick = { editingFirmDetails = companyDetails },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("edit_company_details_button")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.action_edit_company_details), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    // All 3 Firms Switcher & Individual Details Editor
                    val activeFirm = companyDetails.resolvedFirm()
                    val allFirmsDetails = remember(companyDetails, firmDetailsRefreshTick) {
                        CompanyDetailsStore.loadAllFirms(context)
                    }
                    val orderCountsByFirm = remember(state.orders) {
                        BusinessFirm.entries.associateWith { firm ->
                            state.orders.count { !it.isEstimate() && !it.isPurchaseOrder() && it.resolvedFirm(context) == firm }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = bi("My 3 Firms & Invoice Details", "मेरी 3 फर्म और इनवॉइस विवरण"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = bi(
                                "Each firm keeps its own separate orders & invoice details. Tap Edit Details on any firm to add its address, GSTIN, phone & bank info.",
                                "हर फर्म के ऑर्डर और इनवॉइस विवरण अलग रहते हैं। किसी भी फर्म का पता, GSTIN, नंबर और बैंक जानकारी जोड़ने के लिए 'विवरण डालें' पर टैप करें।"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        allFirmsDetails.forEach { firmDetails ->
                            val firm = firmDetails.resolvedFirm()
                            val isSelectedFirm = firm == activeFirm
                            val firmOrderCount = orderCountsByFirm[firm] ?: 0
                            val accentDot = when (firm) {
                                BusinessFirm.BD_ENTERPRISES -> Color(0xFFF26522)
                                BusinessFirm.SHARDA_SALES_CORPORATION -> Color(0xFF2563EB)
                                BusinessFirm.SHREE_NARAYAN_GROUP -> Color(0xFF0D9488)
                            }
                            val hasAnyDetail = firmDetails.officeAddress.isNotBlank() ||
                                firmDetails.godownAddress.isNotBlank() ||
                                firmDetails.msmeNumber.isNotBlank() ||
                                firmDetails.gstNumber.isNotBlank() ||
                                firmDetails.contactNumber.isNotBlank() ||
                                firmDetails.email.isNotBlank() ||
                                firmDetails.hasBankDetails()

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelectedFirm) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                },
                                border = BorderStroke(
                                    width = if (isSelectedFirm) 1.5.dp else 1.dp,
                                    color = if (isSelectedFirm) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_firm_card_${firm.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        val firmCardLogo = remember(firmDetails.firmId, firmDetails.logoBase64, firmDetailsRefreshTick) {
                                            if (firmDetails.logoBase64.isNotBlank()) {
                                                CompanyDetailsStore.decodeLogoBase64(firmDetails.logoBase64, targetSizePx = 140)
                                            } else {
                                                CompanyDetailsStore.loadLogoBitmap(context, targetSizePx = 140, firm = firm)
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color.White,
                                            border = BorderStroke(1.dp, accentDot.copy(alpha = 0.40f)),
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            if (firmCardLogo != null) {
                                                Image(
                                                    bitmap = firmCardLogo.asImageBitmap(),
                                                    contentDescription = "${firmDetails.companyName} Logo",
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(3.dp)
                                                        .clip(RoundedCornerShape(7.dp))
                                                )
                                            } else {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(accentDot.copy(alpha = 0.14f))
                                                ) {
                                                    Text(
                                                        text = firm.shortCode,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = accentDot
                                                    )
                                                }
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = firmDetails.companyName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = bi(
                                                    "$firmOrderCount orders • ${if (isSelectedFirm) "Active Firm" else "Tap Use to switch"}",
                                                    "$firmOrderCount ऑर्डर • ${if (isSelectedFirm) "सक्रिय फर्म" else "चुनने के लिए टैप करें"}"
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isSelectedFirm) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                        if (isSelectedFirm) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.testTag("settings_firm_chip_${firm.id}")
                                            ) {
                                                Text(
                                                    text = bi("Active", "सक्रिय"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        } else {
                                            OutlinedButton(
                                                onClick = { onSelectFirm(firm) },
                                                shape = RoundedCornerShape(50),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                modifier = Modifier.testTag("settings_firm_chip_${firm.id}")
                                            ) {
                                                Text(
                                                    text = bi("Use Firm", "चुनें"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }

                                    if (hasAnyDetail) {
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            if (firmDetails.officeAddress.isNotBlank()) {
                                                Text(
                                                    text = bi("Office: ${firmDetails.officeAddress}", "ऑफिस: ${firmDetails.officeAddress}"),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            if (firmDetails.godownAddress.isNotBlank()) {
                                                Text(
                                                    text = bi("Godown: ${firmDetails.godownAddress}", "गोदाम: ${firmDetails.godownAddress}"),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (firmDetails.msmeNumber.isNotBlank()) {
                                                Text(
                                                    text = bi("MSME Reg. No.: ${firmDetails.msmeNumber}", "MSME पंजीकरण क्र.: ${firmDetails.msmeNumber}"),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (firmDetails.gstNumber.isNotBlank()) {
                                                Text(
                                                    text = "GSTIN: ${firmDetails.gstNumber}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (firmDetails.contactNumber.isNotBlank()) {
                                                Text(
                                                    text = bi("Contact: ${firmDetails.contactNumber}", "संपर्क: ${firmDetails.contactNumber}"),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (firmDetails.email.isNotBlank()) {
                                                Text(
                                                    text = bi("E-Mail: ${firmDetails.email}", "ई-मेल: ${firmDetails.email}"),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (firmDetails.hasBankDetails()) {
                                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                                Text(
                                                    text = bi("Bank Details (PI & Sale Estimate)", "बैंक विवरण (PI और सेल एस्टीमेट)"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                val bankLine1 = listOfNotNull(
                                                    firmDetails.bankAccountName.takeIf { it.isNotBlank() },
                                                    firmDetails.bankName.takeIf { it.isNotBlank() }
                                                ).joinToString(" • ")
                                                if (bankLine1.isNotBlank()) {
                                                    Text(
                                                        text = bankLine1,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                                val bankLine2 = listOfNotNull(
                                                    firmDetails.bankAccountNumber.takeIf { it.isNotBlank() }?.let { "A/C: $it" },
                                                    firmDetails.bankIfsc.takeIf { it.isNotBlank() }?.let { "IFSC: $it" }
                                                ).joinToString(" • ")
                                                if (bankLine2.isNotBlank()) {
                                                    Text(
                                                        text = bankLine2,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (firmDetails.bankBranch.isNotBlank()) {
                                                    Text(
                                                        text = bi("Branch: ${firmDetails.bankBranch}", "शाखा: ${firmDetails.bankBranch}"),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = bi(
                                                "No details added yet — tap Add / Edit Details below to enter address, GSTIN, phone & bank info.",
                                                "अभी विवरण नहीं डाला गया है — पता, GSTIN, नंबर और बैंक जानकारी जोड़ने के लिए नीचे 'विवरण डालें' पर टैप करें।"
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    if (access.isMainAdmin) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    pendingLogoFirm = firmDetails
                                                    quickFirmLogoPickerLauncher.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                modifier = Modifier.testTag("upload_firm_logo_${firm.id}")
                                            ) {
                                                Icon(
                                                    Icons.Filled.AddPhotoAlternate,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(Modifier.width(5.dp))
                                                Text(
                                                    text = if (firmDetails.hasCustomLogo()) {
                                                        bi("Change Logo", "लोगो बदलें")
                                                    } else {
                                                        bi("Upload Logo", "लोगो अपलोड")
                                                    },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            FilledTonalButton(
                                                onClick = { editingFirmDetails = firmDetails },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier.testTag("edit_firm_details_${firm.id}")
                                            ) {
                                                Icon(
                                                    Icons.Filled.Edit,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = if (hasAnyDetail) {
                                                        bi("Edit Details", "विवरण संपादित करें")
                                                    } else {
                                                        bi("Add Firm Details", "फर्म विवरण डालें")
                                                    },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold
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
        }

        // Signed-in Google Account & Cloud Sync Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isAdmin) Icons.Filled.AdminPanelSettings else Icons.Filled.Badge,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (access.isMainAdmin) bi("Main Admin", "मुख्य एडमिन") else access.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (access.isMainAdmin) bi("Main Admin • ${access.email}", "मुख्य एडमिन • ${access.email}") else access.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        StatusPill(
                            text = when {
                                access.isMainAdmin -> bi("MAIN ADMIN", "मुख्य एडमिन")
                                isAdmin -> bi("2ND ADMIN", "सेकंड एडमिन")
                                else -> access.role.localizedLabel(lang).uppercase()
                            },
                            containerColor = if (isAdmin) MaterialTheme.colorScheme.primaryContainer else semantic.successContainer,
                            contentColor = if (isAdmin) MaterialTheme.colorScheme.primary else semantic.success
                        )
                    }
                    if (access.isMainAdmin) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Filled.CloudDone,
                                contentDescription = null,
                                tint = semantic.success,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = bi(
                                    "Cloud Synced • ${state.parties.size} Parties • ${state.products.size} Items • ${state.orders.size} Orders",
                                    "क्लाउड सिंक • ${state.parties.size} पार्टियाँ • ${state.products.size} आइटम • ${state.orders.size} ऑर्डर"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!access.isMainAdmin) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPill(
                                text = if (access.canCreateOrder) bi("Order: Allowed", "ऑर्डर: अनुमति है") else bi("Order: Locked", "ऑर्डर: लॉक"),
                                containerColor = if (access.canCreateOrder) semantic.successContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = if (access.canCreateOrder) semantic.success else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            StatusPill(
                                text = if (access.canCreateEstimate) bi("Estimate: Allowed", "एस्टीमेट: अनुमति है") else bi("Estimate: Locked", "एस्टीमेट: लॉक"),
                                containerColor = if (access.canCreateEstimate) semantic.estimateContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = if (access.canCreateEstimate) semantic.estimate else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            StatusPill(
                                text = if (access.canCreatePurchaseOrder) bi("PI: Allowed", "PI: अनुमति है") else bi("PI: Locked", "PI: लॉक"),
                                containerColor = if (access.canCreatePurchaseOrder) semantic.purchaseContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = if (access.canCreatePurchaseOrder) semantic.purchase else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            StatusPill(
                                text = if (access.canDeliverOrder) bi("Deliver: Allowed", "डिलीवरी: अनुमति है") else bi("Deliver: Locked", "डिलीवरी: लॉक"),
                                containerColor = if (access.canDeliverOrder) semantic.deliveryNoteContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = if (access.canDeliverOrder) semantic.deliveryNote else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            StatusPill(
                                text = if (access.canCreateItem) bi("Create Item: Allowed", "आइटम बनाएँ: अनुमति है") else bi("Create Item: Locked", "आइटम बनाएँ: लॉक"),
                                containerColor = if (access.canCreateItem) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = if (access.canCreateItem) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OrderLocationGroup.entries.forEach { group ->
                                val allowed = access.canAccessLocation(group)
                                StatusPill(
                                    text = "${group.localizedLabel(lang)}: ${if (allowed) bi("On", "चालू") else bi("Off", "बंद")}",
                                    containerColor = if (allowed) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = if (allowed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_sign_out))
                    }
                }
            }
        }

        // MAIN ADMIN ONLY: Supabase PostgreSQL & MySQL Cloud Sync & Backup Cards
        if (access.isMainAdmin) {
            item(key = "supabase_cloud_card_item") {
                SupabaseCloudCard(
                    state = state,
                    onPulledBackup = { payload -> pendingRestorePreview = payload },
                    onSnackbarMessage = onSnackbarMessage
                )
            }
            item(key = "mysql_cloud_card_item") {
                MysqlCloudCard(
                    onPulledBackup = { payload -> pendingRestorePreview = payload },
                    onSnackbarMessage = onSnackbarMessage
                )
            }
        }

        // ADMIN ONLY: Team & Staff Access Management (Second Admin / Employee Login Control)
        if (isAdmin) {
            // App Terms, Rules & Live Team Permissions PDF Summary Card
            item(key = "app_terms_permissions_pdf_card") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_terms_permissions_pdf_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PictureAsPdf,
                                    contentDescription = bi("Terms & Permissions PDF", "नियम और परमिशन PDF"),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bi(
                                        "App Terms, Rules & Permissions PDF",
                                        "ऐप नियम, शर्तें और टीम परमिशन PDF"
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = bi(
                                        "Full summary of who has which permissions (Main Admin, Admin, Employee, Delivery Boy), all active rules & 3-firm details.",
                                        "किस-किस को क्या परमिशन दी गई है, ऐप के सभी नियम/शर्तें और तीनों फर्म की पूरी जानकारी एक PDF में डाउनलोड या शेयर करें।"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                enabled = !isExportingTermsPdf,
                                onClick = {
                                    isExportingTermsPdf = true
                                    coroutineScope.launch {
                                        val res = withContext(Dispatchers.IO) {
                                            AppTermsPermissionsPdfHelper.saveTermsAndPermissionsPdfToDownloads(
                                                context = context,
                                                staffList = state.staff,
                                                allFirms = CompanyDetailsStore.loadAllFirms(context),
                                                activeCompany = companyDetails,
                                                generatedByName = access.displayName,
                                                generatedByEmail = access.email
                                            )
                                        }
                                        isExportingTermsPdf = false
                                        res.onSuccess { saved ->
                                            lastSavedTermsPdf = saved
                                            onSnackbarMessage(
                                                biText(
                                                    lang,
                                                    "PDF saved: ${saved.locationLabel}",
                                                    "PDF सेव हो गई: ${saved.locationLabel}"
                                                )
                                            )
                                        }.onFailure { err ->
                                            onSnackbarMessage(
                                                biText(
                                                    lang,
                                                    "Could not save PDF: ${err.message}",
                                                    "PDF सेव नहीं हो सकी: ${err.message}"
                                                )
                                            )
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("download_terms_permissions_pdf_btn")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isExportingTermsPdf) {
                                        bi("Creating...", "बन रही है...")
                                    } else {
                                        bi("Download PDF", "PDF डाउनलोड")
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            FilledTonalButton(
                                enabled = !isExportingTermsPdf,
                                onClick = {
                                    isExportingTermsPdf = true
                                    coroutineScope.launch {
                                        val res = withContext(Dispatchers.IO) {
                                            AppTermsPermissionsPdfHelper.shareTermsAndPermissionsPdf(
                                                context = context,
                                                staffList = state.staff,
                                                allFirms = CompanyDetailsStore.loadAllFirms(context),
                                                activeCompany = companyDetails,
                                                generatedByName = access.displayName,
                                                generatedByEmail = access.email
                                            )
                                        }
                                        isExportingTermsPdf = false
                                        res.onFailure { err ->
                                            onSnackbarMessage(
                                                biText(
                                                    lang,
                                                    "Could not share PDF: ${err.message}",
                                                    "PDF शेयर नहीं हो सकी: ${err.message}"
                                                )
                                            )
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("share_terms_permissions_pdf_btn")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = bi("Share / View", "शेयर / देखें"),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        lastSavedTermsPdf?.let { savedPdf ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = semantic.successContainer.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = savedPdf.locationLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.success,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = {
                                            AppTermsPermissionsPdfHelper.openPdfUri(context, savedPdf.uri)
                                                .onFailure { err ->
                                                    onSnackbarMessage(err.message ?: "No PDF viewer found")
                                                }
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("open_saved_terms_pdf_btn")
                                    ) {
                                        Text(
                                            text = bi("Open", "खोलें"),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = bi("Team & Login Access", "टीम और लॉगिन एक्सेस"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (access.isMainAdmin) {
                                bi(
                                    "Only Main Admin controls all Admin, Employee & Delivery Boy rights",
                                    "केवल मेन एडमिन ही सभी एडमिन, कर्मचारी और डिलीवरी बॉय के अधिकार (Rights) तय करते हैं"
                                )
                            } else {
                                bi(
                                    "View-only: Only Main Admin can add staff or change Admin/Employee rights",
                                    "केवल देखें: स्टाफ जोड़ने या एडमिन/कर्मचारी के अधिकार बदलने का हक सिर्फ मेन एडमिन के पास है"
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (access.isMainAdmin) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        editingStaff = null
                                        staffDialogInitialRole = StaffRole.ADMIN
                                        showStaffDialog = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("add_second_admin_button")
                                ) {
                                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = bi("Second Admin", "सेकंड एडमिन"),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                FilledTonalButton(
                                    onClick = {
                                        editingStaff = null
                                        staffDialogInitialRole = StaffRole.EMPLOYEE
                                        showStaffDialog = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("add_staff_button")
                                ) {
                                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = bi("Add Employee", "कर्मचारी जोड़ें"),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    editingStaff = null
                                    staffDialogInitialRole = StaffRole.DELIVERY_BOY
                                    showStaffDialog = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_delivery_boy_button")
                            ) {
                                Icon(Icons.Filled.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = bi("Add Delivery Boy (Gmail Login)", "डिलीवरी बॉय जोड़ें (Gmail लॉगिन)"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("main_admin_only_rights_notice")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = bi(
                                        "All Admin & Staff permissions are managed exclusively by Main Admin.",
                                        "सभी एडमिन और स्टाफ के अधिकार केवल मेन एडमिन द्वारा ही दिए और बदले जा सकते हैं।"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Pinned Full-Access Second Admin Card
            item(key = "built_in_second_admin_card") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("built_in_second_admin_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bi("Second Admin (Full Access)", "सेकंड एडमिन (फुल एक्सेस)"),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = BUILT_IN_SECOND_ADMIN_EMAIL,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        StatusPill(
                            text = bi("FULL ACCESS", "फुल एक्सेस"),
                            containerColor = semantic.successContainer,
                            contentColor = semantic.success
                        )
                    }
                }
            }

            val managedStaff = state.staff.filterNot {
                it.email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true) ||
                    it.email.lowercase() in BUILT_IN_SECOND_ADMIN_EMAILS
            }
            if (managedStaff.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = bi(
                                "No Second Admins or Employees added yet. Tap \"Second Admin\" or \"Add Employee\" and enter their Gmail address to grant access.",
                                "अभी कोई सेकंड एडमिन या कर्मचारी नहीं जोड़ा गया है। एक्सेस देने के लिए \"सेकंड एडमिन\" या \"कर्मचारी जोड़ें\" पर टैप करके उनका Gmail दर्ज करें।"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(managedStaff, key = { "staff_${it.email}" }) { member ->
                    val canManageMember = access.isMainAdmin
                    StaffMemberCard(
                        member = member,
                        isBusy = isBusy,
                        canManageMember = canManageMember,
                        onToggleActive = { active -> onToggleStaffActive(member.email, active) },
                        onUpdatePermissions = { allowOrder, allowEstimate, allowPurchase, allowDeliver, allowCreateItem, allowPriceList, allowDelete, allowLocal, allowOut, allowShop, allowCounterOutside ->
                            onUpdateStaffPermissions(
                                member.email,
                                allowOrder,
                                allowEstimate,
                                allowPurchase,
                                allowDeliver,
                                allowCreateItem,
                                allowPriceList,
                                allowDelete,
                                allowLocal,
                                allowOut,
                                allowShop,
                                allowCounterOutside
                            )
                        },
                        onEdit = {
                            editingStaff = member
                            showStaffDialog = true
                        },
                        onDelete = { staffToDelete = member }
                    )
                }
            }
        }

        // MAIN ADMIN ONLY: CSV / Excel Exports & Full JSON Backup / Restore Sections
        if (access.isMainAdmin) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = bi("Export CSV / Excel Reports", "CSV / Excel रिपोर्ट एक्सपोर्ट करें"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = bi(
                        "Save directly to Downloads/BD_Ent_Reports or pick any device storage folder",
                        "सीधे Downloads/BD_Ent_Reports में सेव करें या कोई भी फ़ोल्डर चुनें"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        lastSavedCsv?.let { savedCsv ->
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = semantic.successContainer,
                    border = BorderStroke(1.dp, semantic.success.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_csv_saved_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = semantic.success,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bi("CSV saved to device storage", "CSV डिवाइस स्टोरेज में सेव हो गई"),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = semantic.success
                            )
                            Text(
                                text = savedCsv.locationLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = {
                                ExportImportUtils.openCsvUri(context, savedCsv.uri).onFailure {
                                    onSnackbarMessage(
                                        biText(
                                            lang,
                                            "No CSV viewer installed. Find the file in ${savedCsv.locationLabel}",
                                            "कोई CSV व्यूअर ऐप नहीं मिला। फ़ाइल ${savedCsv.locationLabel} में सेव है"
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.testTag("backup_open_saved_csv_button")
                        ) {
                            Text(bi("Open", "खोलें"), fontWeight = FontWeight.Bold)
                        }
                        IconButton(
                            onClick = { lastSavedCsv = null },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = bi("Dismiss saved CSV banner", "बैनर बंद करें"),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            ExportCard(
                icon = Icons.Filled.TableView,
                title = bi("Inventory & Order History (Combined CSV)", "इन्वेंटरी और ऑर्डर हिस्ट्री (संयुक्त CSV)"),
                subtitle = bi(
                    "${state.products.size} inventory items & ${state.orders.size} orders in one Excel-ready CSV file",
                    "एक ही CSV फ़ाइल में ${state.products.size} इन्वेंटरी आइटम और ${state.orders.size} ऑर्डर"
                ),
                downloadTag = "export_combined_csv_download",
                saveTag = "export_combined_csv_save",
                shareTag = "export_combined_csv_share",
                enabled = !isExportingCsv,
                onDownloadToDevice = {
                    val csv = ExportImportUtils.buildInventoryAndOrdersCsv(state.products, state.orders)
                    saveCsvToDeviceDownloads(
                        fileName = "BD_Ent_Inventory_And_Orders_${BdEntFormatter.fileTimestamp()}.csv",
                        content = csv,
                        label = biText(lang, "Inventory & Orders CSV", "इन्वेंटरी और ऑर्डर CSV")
                    )
                },
                onSave = {
                    val csv = ExportImportUtils.buildInventoryAndOrdersCsv(state.products, state.orders)
                    pendingExport = PendingFileExport(
                        csv,
                        biText(lang, "Inventory & Order History CSV exported", "इन्वेंटरी और ऑर्डर हिस्ट्री CSV एक्सपोर्ट हो गई")
                    )
                    saveCsvLauncher.launch("BD_Ent_Inventory_And_Orders_${BdEntFormatter.fileTimestamp()}.csv")
                },
                onShare = {
                    val csv = ExportImportUtils.buildInventoryAndOrdersCsv(state.products, state.orders)
                    ExportImportUtils.shareTextFile(
                        context = context,
                        fileName = "BD_Ent_Inventory_And_Orders_${BdEntFormatter.fileTimestamp()}.csv",
                        mimeType = "text/csv",
                        content = csv,
                        chooserTitle = biText(lang, "Share Inventory & Order History CSV", "इन्वेंटरी और ऑर्डर हिस्ट्री CSV शेयर करें")
                    ).onFailure { onSnackbarMessage(biText(lang, "Unable to share CSV", "CSV शेयर नहीं हो सकी")) }
                }
            )
        }

        item {
            ExportCard(
                icon = Icons.Filled.ReceiptLong,
                title = bi("Order History Report (CSV)", "ऑर्डर हिस्ट्री रिपोर्ट (CSV)"),
                subtitle = bi(
                    "${state.orders.size} orders with items summary, GST, discount, grand total & advance",
                    "${state.orders.size} ऑर्डर — आइटम विवरण, GST, छूट, कुल राशि और एडवांस सहित"
                ),
                downloadTag = "export_orders_csv_download",
                saveTag = "export_orders_csv_save",
                shareTag = "export_orders_csv_share",
                enabled = !isExportingCsv,
                onDownloadToDevice = {
                    val csv = ExportImportUtils.buildOrdersCsv(state.orders)
                    saveCsvToDeviceDownloads(
                        fileName = "BD_Ent_Orders_${BdEntFormatter.fileTimestamp()}.csv",
                        content = csv,
                        label = biText(lang, "Order History CSV", "ऑर्डर हिस्ट्री CSV")
                    )
                },
                onSave = {
                    val csv = ExportImportUtils.buildOrdersCsv(state.orders)
                    pendingExport = PendingFileExport(csv, biText(lang, "Orders CSV exported", "ऑर्डर CSV एक्सपोर्ट हो गई"))
                    saveCsvLauncher.launch("BD_Ent_Orders_${BdEntFormatter.fileTimestamp()}.csv")
                },
                onShare = {
                    val csv = ExportImportUtils.buildOrdersCsv(state.orders)
                    ExportImportUtils.shareTextFile(
                        context = context,
                        fileName = "BD_Ent_Orders_${BdEntFormatter.fileTimestamp()}.csv",
                        mimeType = "text/csv",
                        content = csv,
                        chooserTitle = biText(lang, "Share BD Ent Orders CSV", "BD Ent ऑर्डर CSV शेयर करें")
                    ).onFailure { onSnackbarMessage(biText(lang, "Unable to share CSV", "CSV शेयर नहीं हो सकी")) }
                }
            )
        }

        item {
            ExportCard(
                icon = Icons.Filled.Inventory2,
                title = bi("Inventory List Report (CSV)", "इन्वेंटरी सूची रिपोर्ट (CSV)"),
                subtitle = bi(
                    "${state.products.size} items with SKU, group, unit, rates, GST & stock levels",
                    "${state.products.size} आइटम — SKU, ग्रुप, यूनिट, दर, GST और स्टॉक सहित"
                ),
                downloadTag = "export_stock_csv_download",
                saveTag = "export_stock_csv_save",
                shareTag = "export_stock_csv_share",
                enabled = !isExportingCsv,
                onDownloadToDevice = {
                    val csv = ExportImportUtils.buildStockCsv(state.products)
                    saveCsvToDeviceDownloads(
                        fileName = "BD_Ent_Inventory_${BdEntFormatter.fileTimestamp()}.csv",
                        content = csv,
                        label = biText(lang, "Inventory CSV", "इन्वेंटरी CSV")
                    )
                },
                onSave = {
                    val csv = ExportImportUtils.buildStockCsv(state.products)
                    pendingExport = PendingFileExport(csv, biText(lang, "Inventory CSV exported", "इन्वेंटरी CSV एक्सपोर्ट हो गई"))
                    saveCsvLauncher.launch("BD_Ent_Inventory_${BdEntFormatter.fileTimestamp()}.csv")
                },
                onShare = {
                    val csv = ExportImportUtils.buildStockCsv(state.products)
                    ExportImportUtils.shareTextFile(
                        context = context,
                        fileName = "BD_Ent_Inventory_${BdEntFormatter.fileTimestamp()}.csv",
                        mimeType = "text/csv",
                        content = csv,
                        chooserTitle = biText(lang, "Share BD Ent Inventory CSV", "BD Ent इन्वेंटरी CSV शेयर करें")
                    ).onFailure { onSnackbarMessage(biText(lang, "Unable to share CSV", "CSV शेयर नहीं हो सकी")) }
                }
            )
        }

        item {
            ExportCard(
                icon = Icons.Filled.Groups,
                title = bi("Party Dues Ledger (CSV)", "पार्टी बकाया खाता (CSV)"),
                subtitle = bi(
                    "${state.partySummaries.size} parties with opening balance, orders, paid & pending due",
                    "${state.partySummaries.size} पार्टियाँ — प्रारंभिक शेष, ऑर्डर, भुगतान और बकाया सहित"
                ),
                downloadTag = "export_dues_csv_download",
                saveTag = "export_dues_csv_save",
                shareTag = "export_dues_csv_share",
                enabled = !isExportingCsv,
                onDownloadToDevice = {
                    val csv = ExportImportUtils.buildPartyDuesCsv(state.partySummaries)
                    saveCsvToDeviceDownloads(
                        fileName = "BD_Ent_Party_Dues_${BdEntFormatter.fileTimestamp()}.csv",
                        content = csv,
                        label = biText(lang, "Party Dues CSV", "पार्टी बकाया CSV")
                    )
                },
                onSave = {
                    val csv = ExportImportUtils.buildPartyDuesCsv(state.partySummaries)
                    pendingExport = PendingFileExport(csv, biText(lang, "Party Dues CSV exported", "पार्टी बकाया CSV एक्सपोर्ट हो गई"))
                    saveCsvLauncher.launch("BD_Ent_Party_Dues_${BdEntFormatter.fileTimestamp()}.csv")
                },
                onShare = {
                    val csv = ExportImportUtils.buildPartyDuesCsv(state.partySummaries)
                    ExportImportUtils.shareTextFile(
                        context = context,
                        fileName = "BD_Ent_Party_Dues_${BdEntFormatter.fileTimestamp()}.csv",
                        mimeType = "text/csv",
                        content = csv,
                        chooserTitle = biText(lang, "Share BD Ent Party Dues CSV", "BD Ent पार्टी बकाया CSV शेयर करें")
                    ).onFailure { onSnackbarMessage(biText(lang, "Unable to share CSV", "CSV शेयर नहीं हो सकी")) }
                }
            )
        }

        // JSON Full Backup & Restore Section
        item {
            Text(
                text = if (isAdmin) bi("Full JSON Backup & Restore", "पूर्ण JSON बैकअप और रीस्टोर") else bi("Full JSON Backup", "पूर्ण JSON बैकअप"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isAdmin) {
                            bi(
                                "Download a complete JSON snapshot of all BD Enterprises parties, items, orders, and payments — or restore from a previous backup.",
                                "BD Enterprises की सभी पार्टियों, आइटम, ऑर्डर और पेमेंट का पूरा JSON बैकअप डाउनलोड करें — या पुराने बैकअप से रीस्टोर करें।"
                            )
                        } else {
                            bi(
                                "Download a complete JSON backup of BD Enterprises data. Only Admins can run JSON Restore.",
                                "BD Enterprises डेटा का पूरा JSON बैकअप डाउनलोड करें। JSON रीस्टोर केवल एडमिन कर सकते हैं।"
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val json = ExportImportUtils.buildJsonBackup(
                                    parties = state.parties,
                                    products = state.products,
                                    orders = state.orders,
                                    payments = state.payments
                                )
                                pendingExport = PendingFileExport(json, biText(lang, "BD Ent JSON backup saved", "BD Ent JSON बैकअप सेव हो गया"))
                                saveJsonLauncher.launch("BD_Ent_Backup_${BdEntFormatter.fileTimestamp()}.json")
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("backup_json_save_button")
                        ) {
                            Icon(Icons.Filled.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(bi("Backup JSON", "JSON बैकअप"))
                        }
                        FilledTonalButton(
                            onClick = {
                                val json = ExportImportUtils.buildJsonBackup(
                                    parties = state.parties,
                                    products = state.products,
                                    orders = state.orders,
                                    payments = state.payments
                                )
                                ExportImportUtils.shareTextFile(
                                    context = context,
                                    fileName = "BD_Ent_Backup_${BdEntFormatter.fileTimestamp()}.json",
                                    mimeType = "application/json",
                                    content = json,
                                    chooserTitle = biText(lang, "Share BD Ent JSON Backup", "BD Ent JSON बैकअप शेयर करें")
                                ).onFailure { onSnackbarMessage(biText(lang, "Unable to share JSON backup", "JSON बैकअप शेयर नहीं हो सका")) }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("backup_json_share_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = bi("Share JSON backup", "JSON बैकअप शेयर करें"), modifier = Modifier.size(18.dp))
                        }
                    }
                    if (isAdmin) {
                        OutlinedButton(
                            enabled = !isBusy,
                            onClick = { openJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("restore_json_button")
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBusy) bi("Restoring Backup...", "बैकअप रीस्टोर हो रहा है...") else bi("Restore from JSON Backup", "JSON बैकअप से रीस्टोर करें"))
                        }
                    }
                }
            }
        }
        } // end MAIN ADMIN ONLY: CSV & JSON Backup/Restore

        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun StaffMemberCard(
    member: StaffMember,
    isBusy: Boolean,
    canManageMember: Boolean = true,
    onToggleActive: (Boolean) -> Unit,
    onUpdatePermissions: (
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
    ) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalBdEntColors.current
    val lang = LocalAppLanguage.current
    val role = member.resolvedRole()
    val effectiveDeliver = member.effectiveCanDeliverOrder()
    val effectiveCreateItem = member.effectiveCanCreateItem()
    val effectiveViewPriceList = member.effectiveCanViewPriceList()
    val effectiveDelete = member.effectiveCanDelete()
    val controlsEnabled = !isBusy && canManageMember && member.active
    var expanded by rememberSaveable(member.email) { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = when {
                !member.active -> semantic.warning.copy(alpha = 0.6f)
                expanded -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("staff_card_${member.email}")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            // Compact Header: Shows ONLY Employee Name (tap to open permissions inside)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .testTag("staff_card_toggle_${member.email}"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                when (role) {
                                    StaffRole.ADMIN -> MaterialTheme.colorScheme.primaryContainer
                                    StaffRole.DELIVERY_BOY -> semantic.warningContainer
                                    StaffRole.EMPLOYEE -> MaterialTheme.colorScheme.secondaryContainer
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (role) {
                                StaffRole.ADMIN -> Icons.Filled.AdminPanelSettings
                                StaffRole.DELIVERY_BOY -> Icons.Filled.LocalShipping
                                StaffRole.EMPLOYEE -> Icons.Filled.Badge
                            },
                            contentDescription = null,
                            tint = when (role) {
                                StaffRole.ADMIN -> MaterialTheme.colorScheme.primary
                                StaffRole.DELIVERY_BOY -> semantic.warning
                                StaffRole.EMPLOYEE -> MaterialTheme.colorScheme.secondary
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = member.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) {
                        bi("Hide permissions", "अनुमतियाँ छुपाएँ")
                    } else {
                        bi("Show permissions", "अनुमतियाँ देखें")
                    },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            StatusPill(
                                text = role.localizedLabel(lang).uppercase(),
                                containerColor = when (role) {
                                    StaffRole.ADMIN -> MaterialTheme.colorScheme.primaryContainer
                                    StaffRole.DELIVERY_BOY -> semantic.warningContainer
                                    StaffRole.EMPLOYEE -> semantic.successContainer
                                },
                                contentColor = when (role) {
                                    StaffRole.ADMIN -> MaterialTheme.colorScheme.primary
                                    StaffRole.DELIVERY_BOY -> semantic.warning
                                    StaffRole.EMPLOYEE -> semantic.success
                                }
                            )
                            Text(
                                text = member.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = member.active,
                            enabled = !isBusy && canManageMember,
                            onCheckedChange = onToggleActive
                        )
                    }

            if (role == StaffRole.DELIVERY_BOY) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.warningContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = bi(
                            "Delivery Boy Access: Sees ONLY assigned orders (Party Name, Items & Qty — NO prices). Must capture GPS Location with Cash / Bill Sign / Return.",
                            "डिलीवरी बॉय एक्सेस: केवल असाइन ऑर्डर (पार्टी नाम, आइटम व मात्रा — कोई रेट नहीं)। कैश / बिल साइन / रिटर्न के साथ लोकेशन अनिवार्य।"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (role == StaffRole.ADMIN) {
                            bi("Second Admin Permissions", "सेकंड एडमिन अनुमतियाँ")
                        } else {
                            bi("Creation Permissions", "बनाने की अनुमतियाँ")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                                    imageVector = Icons.Filled.ReceiptLong,
                                    contentDescription = null,
                                    tint = if (member.canCreateOrder) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.perm_create_order),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Switch(
                                checked = member.canCreateOrder,
                                enabled = controlsEnabled,
                                onCheckedChange = { allowOrder ->
                                    onUpdatePermissions(
                                        allowOrder,
                                        member.canCreateEstimate,
                                        member.canCreatePurchaseOrder,
                                        effectiveDeliver,
                                        effectiveCreateItem,
                                        effectiveViewPriceList,
                                        effectiveDelete,
                                        member.canAccessLocalIndore,
                                        member.canAccessOutOfIndore,
                                        member.canAccessShopOrder,
                                        member.canAccessCounterOutside
                                    )
                                },
                                modifier = Modifier.testTag("staff_card_perm_order_${member.email}")
                            )
                        }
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
                                    imageVector = Icons.Filled.RequestQuote,
                                    contentDescription = null,
                                    tint = if (member.canCreateEstimate) semantic.estimate else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.perm_create_estimate),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Switch(
                                checked = member.canCreateEstimate,
                                enabled = controlsEnabled,
                                onCheckedChange = { allowEstimate ->
                                    onUpdatePermissions(
                                        member.canCreateOrder,
                                        allowEstimate,
                                        member.canCreatePurchaseOrder,
                                        effectiveDeliver,
                                        effectiveCreateItem,
                                        effectiveViewPriceList,
                                        effectiveDelete,
                                        member.canAccessLocalIndore,
                                        member.canAccessOutOfIndore,
                                        member.canAccessShopOrder,
                                        member.canAccessCounterOutside
                                    )
                                },
                                modifier = Modifier.testTag("staff_card_perm_estimate_${member.email}")
                            )
                        }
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
                                    imageVector = Icons.Filled.ShoppingBag,
                                    contentDescription = null,
                                    tint = if (member.canCreatePurchaseOrder) semantic.purchase else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.perm_create_purchase),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Switch(
                                checked = member.canCreatePurchaseOrder,
                                enabled = controlsEnabled,
                                onCheckedChange = { allowPurchase ->
                                    onUpdatePermissions(
                                        member.canCreateOrder,
                                        member.canCreateEstimate,
                                        allowPurchase,
                                        effectiveDeliver,
                                        effectiveCreateItem,
                                        effectiveViewPriceList,
                                        effectiveDelete,
                                        member.canAccessLocalIndore,
                                        member.canAccessOutOfIndore,
                                        member.canAccessShopOrder,
                                        member.canAccessCounterOutside
                                    )
                                },
                                modifier = Modifier.testTag("staff_card_perm_purchase_${member.email}")
                            )
                        }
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
                                    imageVector = Icons.Filled.LocalShipping,
                                    contentDescription = null,
                                    tint = if (effectiveDeliver) semantic.deliveryNote else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.perm_deliver_order),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Switch(
                                checked = effectiveDeliver,
                                enabled = controlsEnabled,
                                onCheckedChange = { allowDeliver ->
                                    onUpdatePermissions(
                                        member.canCreateOrder,
                                        member.canCreateEstimate,
                                        member.canCreatePurchaseOrder,
                                        allowDeliver,
                                        effectiveCreateItem,
                                        effectiveViewPriceList,
                                        effectiveDelete,
                                        member.canAccessLocalIndore,
                                        member.canAccessOutOfIndore,
                                        member.canAccessShopOrder,
                                        member.canAccessCounterOutside
                                    )
                                },
                                modifier = Modifier.testTag("staff_card_perm_deliver_${member.email}")
                            )
                        }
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
                                    imageVector = Icons.Filled.Inventory2,
                                    contentDescription = null,
                                    tint = if (effectiveCreateItem) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.perm_create_item),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Switch(
                                checked = effectiveCreateItem,
                                enabled = controlsEnabled,
                                onCheckedChange = { allowCreateItem ->
                                    onUpdatePermissions(
                                        member.canCreateOrder,
                                        member.canCreateEstimate,
                                        member.canCreatePurchaseOrder,
                                        effectiveDeliver,
                                        allowCreateItem,
                                        effectiveViewPriceList,
                                        effectiveDelete,
                                        member.canAccessLocalIndore,
                                        member.canAccessOutOfIndore,
                                        member.canAccessShopOrder,
                                        member.canAccessCounterOutside
                                    )
                                },
                                modifier = Modifier.testTag("staff_card_perm_create_item_${member.email}")
                            )
                        }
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
                                    imageVector = Icons.Filled.RequestQuote,
                                    contentDescription = null,
                                    tint = if (effectiveViewPriceList) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.perm_view_price_list),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Switch(
                                checked = effectiveViewPriceList,
                                enabled = controlsEnabled,
                                onCheckedChange = { allowPriceList ->
                                    onUpdatePermissions(
                                        member.canCreateOrder,
                                        member.canCreateEstimate,
                                        member.canCreatePurchaseOrder,
                                        effectiveDeliver,
                                        effectiveCreateItem,
                                        allowPriceList,
                                        effectiveDelete,
                                        member.canAccessLocalIndore,
                                        member.canAccessOutOfIndore,
                                        member.canAccessShopOrder,
                                        member.canAccessCounterOutside
                                    )
                                },
                                modifier = Modifier.testTag("staff_card_perm_price_list_${member.email}")
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = bi(
                                    "Permanent Delete: Main Admin Only (Personal PI delete allowed)",
                                    "स्थायी डिलीट: केवल मेन एडमिन (खुद की PI डिलीट कर सकते हैं)"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        Text(
                            text = bi("Location Access Permissions", "लोकेशन एक्सेस अनुमतियाँ"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                                    imageVector = Icons.Filled.Warehouse,
                                    contentDescription = null,
                                    tint = if (member.canAccessLocalIndore) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = OrderLocationGroup.LOCAL_INDORE.localizedLabel(lang),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Switch(
                                checked = member.canAccessLocalIndore,
                                enabled = controlsEnabled,
                                onCheckedChange = { allowLocal ->
                                    onUpdatePermissions(
                                        member.canCreateOrder,
                                        member.canCreateEstimate,
                                        member.canCreatePurchaseOrder,
                                        effectiveDeliver,
                                        effectiveCreateItem,
                                        effectiveViewPriceList,
                                        effectiveDelete,
                                        allowLocal,
                                        member.canAccessOutOfIndore,
                                        member.canAccessShopOrder,
                                        member.canAccessCounterOutside
                                    )
                                },
                                modifier = Modifier.testTag("staff_card_perm_loc_local_${member.email}")
                            )
                        }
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
                                    imageVector = Icons.Filled.LocalShipping,
                                    contentDescription = null,
                                    tint = if (member.canAccessOutOfIndore) semantic.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = OrderLocationGroup.OUT_OF_INDORE.localizedLabel(lang),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Switch(
                                checked = member.canAccessOutOfIndore,
                                enabled = controlsEnabled,
                                onCheckedChange = { allowOut ->
                                    onUpdatePermissions(
                                        member.canCreateOrder,
                                        member.canCreateEstimate,
                                        member.canCreatePurchaseOrder,
                                        effectiveDeliver,
                                        effectiveCreateItem,
                                        effectiveViewPriceList,
                                        effectiveDelete,
                                        member.canAccessLocalIndore,
                                        allowOut,
                                        member.canAccessShopOrder,
                                        member.canAccessCounterOutside
                                    )
                                },
                                modifier = Modifier.testTag("staff_card_perm_loc_out_${member.email}")
                            )
                        }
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
                                    imageVector = Icons.Filled.Storefront,
                                    contentDescription = null,
                                    tint = if (member.canAccessShopOrder) semantic.purchase else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = OrderLocationGroup.SHOP_ORDER.localizedLabel(lang),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Switch(
                                checked = member.canAccessShopOrder,
                                enabled = controlsEnabled,
                                onCheckedChange = { allowShop ->
                                    onUpdatePermissions(
                                        member.canCreateOrder,
                                        member.canCreateEstimate,
                                        member.canCreatePurchaseOrder,
                                        effectiveDeliver,
                                        effectiveCreateItem,
                                        effectiveViewPriceList,
                                        effectiveDelete,
                                        member.canAccessLocalIndore,
                                        member.canAccessOutOfIndore,
                                        allowShop,
                                        member.canAccessCounterOutside
                                    )
                                },
                                modifier = Modifier.testTag("staff_card_perm_loc_shop_${member.email}")
                            )
                        }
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
                                    imageVector = Icons.Filled.Public,
                                    contentDescription = null,
                                    tint = if (member.canAccessCounterOutside) Color(0xFF0F766E) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = OrderLocationGroup.COUNTER_OUTSIDE.localizedLabel(lang),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Switch(
                                checked = member.canAccessCounterOutside,
                                enabled = controlsEnabled,
                                onCheckedChange = { allowCounterOutside ->
                                    onUpdatePermissions(
                                        member.canCreateOrder,
                                        member.canCreateEstimate,
                                        member.canCreatePurchaseOrder,
                                        effectiveDeliver,
                                        effectiveCreateItem,
                                        effectiveViewPriceList,
                                        effectiveDelete,
                                        member.canAccessLocalIndore,
                                        member.canAccessOutOfIndore,
                                        member.canAccessShopOrder,
                                        allowCounterOutside
                                    )
                                },
                                modifier = Modifier.testTag("staff_card_perm_loc_counter_outside_${member.email}")
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (member.active) bi("Active — Can sign in with Gmail", "सक्रिय — Gmail से साइन इन कर सकते हैं") else bi("Suspended — Access blocked", "निलंबित — एक्सेस बंद है"),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (member.active) semantic.success else semantic.danger
                )
                if (canManageMember) {
                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Edit ${member.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Remove ${member.name}",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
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

@Composable
private fun StaffFormDialog(
    editingStaff: StaffMember?,
    initialRole: StaffRole = StaffRole.EMPLOYEE,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        email: String,
        name: String,
        role: StaffRole,
        active: Boolean,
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
        canAccessCounterOutside: Boolean,
        isUpdate: Boolean
    ) -> Unit
) {
    val lang = LocalAppLanguage.current
    val isUpdate = editingStaff != null
    val defaultIsAdmin = (editingStaff?.resolvedRole() ?: initialRole) == StaffRole.ADMIN
    var name by remember(editingStaff, initialRole) { mutableStateOf(editingStaff?.name.orEmpty()) }
    var email by remember(editingStaff, initialRole) { mutableStateOf(editingStaff?.email.orEmpty()) }
    var role by remember(editingStaff, initialRole) { mutableStateOf(editingStaff?.resolvedRole() ?: initialRole) }
    var active by remember(editingStaff, initialRole) { mutableStateOf(editingStaff?.active ?: true) }
    var canCreateOrder by remember(editingStaff, initialRole) { mutableStateOf(editingStaff?.canCreateOrder ?: defaultIsAdmin) }
    var canCreateEstimate by remember(editingStaff, initialRole) { mutableStateOf(editingStaff?.canCreateEstimate ?: defaultIsAdmin) }
    var canCreatePurchaseOrder by remember(editingStaff, initialRole) { mutableStateOf(editingStaff?.canCreatePurchaseOrder ?: defaultIsAdmin) }
    var canDeliverOrder by remember(editingStaff, initialRole) { mutableStateOf(editingStaff?.effectiveCanDeliverOrder() ?: defaultIsAdmin) }
    var canCreateItem by remember(editingStaff, initialRole) { mutableStateOf(editingStaff?.effectiveCanCreateItem() ?: defaultIsAdmin) }
    var canViewPriceList by remember(editingStaff, initialRole) { mutableStateOf(editingStaff?.effectiveCanViewPriceList() ?: defaultIsAdmin) }
    var canDelete by remember(editingStaff, initialRole) { mutableStateOf(editingStaff?.effectiveCanDelete() ?: defaultIsAdmin) }
    var canAccessLocalIndore by remember(editingStaff, initialRole) { mutableStateOf(editingStaff?.canAccessLocalIndore ?: true) }
    var canAccessOutOfIndore by remember(editingStaff, initialRole) { mutableStateOf(editingStaff?.canAccessOutOfIndore ?: true) }
    var canAccessShopOrder by remember(editingStaff, initialRole) { mutableStateOf(editingStaff?.canAccessShopOrder ?: true) }
    var canAccessCounterOutside by remember(editingStaff, initialRole) { mutableStateOf(editingStaff?.canAccessCounterOutside ?: true) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    isUpdate -> bi("Edit Staff Access", "स्टाफ एक्सेस संपादित करें")
                    role == StaffRole.ADMIN -> bi("Add Second Admin", "सेकंड एडमिन जोड़ें")
                    role == StaffRole.DELIVERY_BOY -> bi("Add Delivery Boy", "डिलीवरी बॉय जोड़ें")
                    else -> bi("Add Employee", "कर्मचारी जोड़ें")
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text(bi("Full Name", "पूरा नाम")) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_name_input")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; error = null },
                    label = { Text(bi("Gmail Address", "Gmail पता")) },
                    placeholder = {
                        Text(
                            when (role) {
                                StaffRole.ADMIN -> "secondadmin@gmail.com"
                                StaffRole.DELIVERY_BOY -> "deliveryboy@gmail.com"
                                StaffRole.EMPLOYEE -> "employee@gmail.com"
                            }
                        )
                    },
                    enabled = !isUpdate,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_email_input")
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = bi("Login Role", "लॉगिन भूमिका"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = role == StaffRole.EMPLOYEE,
                            onClick = {
                                role = StaffRole.EMPLOYEE
                                if (!isUpdate) {
                                    canDeliverOrder = false
                                    canCreateItem = false
                                    canViewPriceList = false
                                    canDelete = false
                                }
                            },
                            leadingIcon = { Icon(Icons.Filled.Badge, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(StaffRole.EMPLOYEE.localizedLabel(lang)) },
                            modifier = Modifier.testTag("staff_role_employee")
                        )
                        FilterChip(
                            selected = role == StaffRole.ADMIN,
                            onClick = {
                                role = StaffRole.ADMIN
                                if (!isUpdate) {
                                    canCreateOrder = true
                                    canCreateEstimate = true
                                    canCreatePurchaseOrder = true
                                    canDeliverOrder = true
                                    canCreateItem = true
                                    canViewPriceList = true
                                    canDelete = true
                                }
                            },
                            leadingIcon = { Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(bi("Second Admin", "सेकंड एडमिन")) },
                            modifier = Modifier.testTag("staff_role_admin")
                        )
                    }
                    FilterChip(
                        selected = role == StaffRole.DELIVERY_BOY,
                        onClick = {
                            role = StaffRole.DELIVERY_BOY
                            canCreateOrder = false
                            canCreateEstimate = false
                            canCreatePurchaseOrder = false
                            canDeliverOrder = false
                            canCreateItem = false
                            canViewPriceList = false
                            canDelete = false
                        },
                        leadingIcon = { Icon(Icons.Filled.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(StaffRole.DELIVERY_BOY.localizedLabel(lang)) },
                        modifier = Modifier.testTag("staff_role_delivery_boy")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(bi("Account Active", "खाता सक्रिय"), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                if (role == StaffRole.DELIVERY_BOY) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = bi(
                                "Delivery Boy signs in with this Gmail and sees ONLY assigned deliveries (Party Name, Items & Quantity — ZERO prices, NO other app options). GPS Location is mandatory for Cash / Bill Sign / Return.",
                                "डिलीवरी बॉय इस Gmail से लॉगिन करेंगे और उन्हें केवल असाइन ऑर्डर (पार्टी नाम, आइटम व मात्रा — कोई कीमत या अन्य विकल्प नहीं) दिखेंगे। कैश / बिल साइन / रिटर्न के लिए लोकेशन अनिवार्य है।"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (role == StaffRole.ADMIN) {
                                bi("Second Admin Permissions", "सेकंड एडमिन अनुमतियाँ")
                            } else {
                                bi("Employee Permissions", "कर्मचारी अनुमतियाँ")
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.perm_create_order),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = canCreateOrder,
                                    onCheckedChange = { canCreateOrder = it },
                                    modifier = Modifier.testTag("staff_perm_order_switch")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.perm_create_estimate),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = canCreateEstimate,
                                    onCheckedChange = { canCreateEstimate = it },
                                    modifier = Modifier.testTag("staff_perm_estimate_switch")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.perm_create_purchase),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = canCreatePurchaseOrder,
                                    onCheckedChange = { canCreatePurchaseOrder = it },
                                    modifier = Modifier.testTag("staff_perm_purchase_switch")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.perm_deliver_order),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = canDeliverOrder,
                                    onCheckedChange = { canDeliverOrder = it },
                                    modifier = Modifier.testTag("staff_perm_deliver_switch")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.perm_create_item),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = canCreateItem,
                                    onCheckedChange = { canCreateItem = it },
                                    modifier = Modifier.testTag("staff_perm_create_item_switch")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.perm_view_price_list),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = canViewPriceList,
                                    onCheckedChange = { canViewPriceList = it },
                                    modifier = Modifier.testTag("staff_perm_price_list_switch")
                                )
                            }
                            Text(
                                text = bi(
                                    "Note: Permanent Delete is reserved for Main Admin only. Admin & Employee can cancel orders/items and delete their own PI.",
                                    "नोट: स्थायी डिलीट केवल मेन एडमिन के पास है। एडमिन और कर्मचारी ऑर्डर/आइटम कैंसल कर सकते हैं और अपनी PI डिलीट कर सकते हैं।"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text(
                                text = bi("Location Access Permissions", "लोकेशन एक्सेस अनुमतियाँ"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = OrderLocationGroup.LOCAL_INDORE.localizedLabel(lang),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = canAccessLocalIndore,
                                    onCheckedChange = { canAccessLocalIndore = it },
                                    modifier = Modifier.testTag("staff_perm_loc_local_switch")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = OrderLocationGroup.OUT_OF_INDORE.localizedLabel(lang),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = canAccessOutOfIndore,
                                    onCheckedChange = { canAccessOutOfIndore = it },
                                    modifier = Modifier.testTag("staff_perm_loc_out_switch")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = OrderLocationGroup.SHOP_ORDER.localizedLabel(lang),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = canAccessShopOrder,
                                    onCheckedChange = { canAccessShopOrder = it },
                                    modifier = Modifier.testTag("staff_perm_loc_shop_switch")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = OrderLocationGroup.COUNTER_OUTSIDE.localizedLabel(lang),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = canAccessCounterOutside,
                                    onCheckedChange = { canAccessCounterOutside = it },
                                    modifier = Modifier.testTag("staff_perm_loc_counter_outside_switch")
                                )
                            }
                        }
                    }
                }
                if (error != null) {
                    Text(error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    val cleanName = name.trim()
                    val cleanEmail = email.trim().lowercase()
                    if (cleanName.isBlank()) {
                        error = biText(lang, "Enter staff name.", "स्टाफ का नाम दर्ज करें।")
                        return@Button
                    }
                    if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
                        error = biText(lang, "Enter a valid Gmail address.", "सही Gmail पता दर्ज करें।")
                        return@Button
                    }
                    onSave(
                        cleanEmail,
                        cleanName,
                        role,
                        active,
                        canCreateOrder,
                        canCreateEstimate,
                        canCreatePurchaseOrder,
                        canDeliverOrder,
                        canCreateItem,
                        canViewPriceList,
                        canDelete,
                        canAccessLocalIndore,
                        canAccessOutOfIndore,
                        canAccessShopOrder,
                        canAccessCounterOutside,
                        isUpdate
                    )
                },
                modifier = Modifier.testTag("save_staff_button")
            ) {
                Text(if (isUpdate) bi("Save Changes", "बदलाव सेव करें") else bi("Grant Access", "एक्सेस दें"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(bi("Cancel", "रद्द करें")) }
        }
    )
}

@Composable
private fun ExportCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    downloadTag: String,
    saveTag: String,
    shareTag: String,
    enabled: Boolean = true,
    onDownloadToDevice: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit
) {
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onDownloadToDevice,
                    enabled = enabled,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .testTag(downloadTag)
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        bi("Download", "डाउनलोड"),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalButton(
                    onClick = onSave,
                    enabled = enabled,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1.1f)
                        .testTag(saveTag)
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        bi("Save As", "फ़ोल्डर चुनें"),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onShare,
                    enabled = enabled,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.testTag(shareTag)
                ) {
                    Icon(
                        Icons.Filled.Share,
                        contentDescription = bi("Share CSV", "CSV शेयर करें"),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompanyDetailsDialog(
    initial: CompanyDetails,
    onDismiss: () -> Unit,
    onSave: (CompanyDetails) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val firm = initial.resolvedFirm()
    var companyName by remember(initial.firmId, initial) { mutableStateOf(initial.companyName) }
    var officeAddress by remember(initial.firmId, initial) { mutableStateOf(initial.officeAddress) }
    var godownAddress by remember(initial.firmId, initial) { mutableStateOf(initial.godownAddress) }
    var msmeNumber by remember(initial.firmId, initial) { mutableStateOf(initial.msmeNumber) }
    var contactNumber by remember(initial.firmId, initial) { mutableStateOf(initial.contactNumber) }
    var email by remember(initial.firmId, initial) { mutableStateOf(initial.email) }
    var gstNumber by remember(initial.firmId, initial) { mutableStateOf(initial.gstNumber) }
    var bankAccountName by remember(initial.firmId, initial) { mutableStateOf(initial.bankAccountName) }
    var bankName by remember(initial.firmId, initial) { mutableStateOf(initial.bankName) }
    var bankAccountNumber by remember(initial.firmId, initial) { mutableStateOf(initial.bankAccountNumber) }
    var bankIfsc by remember(initial.firmId, initial) { mutableStateOf(initial.bankIfsc) }
    var bankBranch by remember(initial.firmId, initial) { mutableStateOf(initial.bankBranch) }
    var logoBase64 by remember(initial.firmId, initial) { mutableStateOf(initial.logoBase64) }
    var logoError by remember { mutableStateOf<String?>(null) }

    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val res = withContext(Dispatchers.IO) {
                    CompanyDetailsStore.encodeLogoUriToBase64(context, uri)
                }
                res.onSuccess { encoded ->
                    logoBase64 = encoded
                    logoError = null
                }.onFailure { err ->
                    logoError = err.message ?: "Unable to load selected logo."
                }
            }
        }
    }

    val previewBitmap = remember(logoBase64, firm) {
        if (logoBase64.isNotBlank()) {
            CompanyDetailsStore.decodeLogoBase64(logoBase64, targetSizePx = 180)
        } else {
            CompanyDetailsStore.loadLogoBitmap(context, targetSizePx = 180, firm = firm)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(bi("Edit Firm Details", "फर्म विवरण संपादित करें"))
                Text(
                    text = "${firm.shortCode} • ${firm.defaultName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Firm Logo Upload / Preview Box (Main Admin Only)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.size(56.dp)
                        ) {
                            if (previewBitmap != null) {
                                Image(
                                    bitmap = previewBitmap.asImageBitmap(),
                                    contentDescription = bi("Firm Logo", "फर्म लोगो"),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(4.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                )
                            } else {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Text(
                                        text = firm.shortCode,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = bi("Firm Logo (Invoice & PDF)", "फर्म लोगो (इनवॉइस व PDF)"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        logoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("dialog_upload_firm_logo_btn")
                                ) {
                                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (logoBase64.isNotBlank()) bi("Change", "बदलें") else bi("Upload", "अपलोड"),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (logoBase64.isNotBlank()) {
                                    TextButton(
                                        onClick = { logoBase64 = "" },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("dialog_remove_firm_logo_btn")
                                    ) {
                                        Text(
                                            text = bi("Remove", "हटाएं"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                            if (logoError != null) {
                                Text(
                                    text = logoError.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = companyName,
                    onValueChange = { companyName = it },
                    label = { Text(bi("Company Name", "कंपनी का नाम")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = officeAddress,
                    onValueChange = { officeAddress = it },
                    label = { Text(bi("Office Address", "ऑफिस का पता")) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = godownAddress,
                    onValueChange = { godownAddress = it },
                    label = { Text(bi("Godown Address", "गोदाम का पता")) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = msmeNumber,
                    onValueChange = { msmeNumber = it },
                    label = { Text(bi("MSME Registration No.", "MSME पंजीकरण क्र.")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contactNumber,
                    onValueChange = { contactNumber = it },
                    label = { Text(bi("Contact Number", "संपर्क नंबर")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(bi("E-Mail", "ई-मेल")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = gstNumber,
                    onValueChange = { gstNumber = it },
                    label = { Text(bi("GSTIN (Optional)", "GSTIN (वैकल्पिक)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = bi("Bank Details (PI & Sale Estimate)", "बैंक विवरण (PI और सेल एस्टीमेट)"),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = bankAccountName,
                    onValueChange = { bankAccountName = it },
                    label = { Text(bi("Account Holder Name", "खाताधारक का नाम")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bankName,
                    onValueChange = { bankName = it },
                    label = { Text(bi("Bank Name", "बैंक का नाम")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bankAccountNumber,
                    onValueChange = { bankAccountNumber = it },
                    label = { Text(bi("Account Number", "खाता संख्या")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bankIfsc,
                    onValueChange = { bankIfsc = it },
                    label = { Text(bi("IFSC Code", "IFSC कोड")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bankBranch,
                    onValueChange = { bankBranch = it },
                    label = { Text(bi("Branch", "शाखा")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        CompanyDetails(
                            firmId = initial.firmId,
                            companyName = companyName,
                            officeAddress = officeAddress,
                            godownAddress = godownAddress,
                            msmeNumber = msmeNumber,
                            contactNumber = contactNumber,
                            email = email,
                            gstNumber = gstNumber,
                            bankAccountName = bankAccountName,
                            bankName = bankName,
                            bankAccountNumber = bankAccountNumber,
                            bankIfsc = bankIfsc,
                            bankBranch = bankBranch,
                            logoBase64 = logoBase64
                        )
                    )
                }
            ) { Text(bi("Save", "सेव करें")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(bi("Cancel", "रद्द करें")) }
        }
    )
}
