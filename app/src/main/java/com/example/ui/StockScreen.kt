package com.example.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.ShoppingCartCheckout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BdEntFormatter
import com.example.data.CATALOG_FOLDER_SEP
import com.example.data.CompanyDetails
import com.example.data.EMPLOYEE_NEW_ITEMS_FOLDER
import com.example.data.LocalAppLanguage
import com.example.data.Product
import com.example.data.bi
import com.example.data.biText
import com.example.data.catalogFolderAncestors
import com.example.data.catalogFolderDepth
import com.example.data.catalogFolderLeafName
import com.example.data.catalogFolderParentPath
import com.example.data.isEmployeeNewItemFolder
import com.example.data.isSameOrDescendantFolder
import com.example.data.normalizeCatalogFolderPath
import com.example.ui.theme.LocalBdEntColors
import com.example.ui.theme.MonoCurrencyMedium
import com.example.viewmodel.BdEntUiState
import com.example.viewmodel.MasterImportProgress
import kotlinx.coroutines.launch
import java.util.Locale

private data class FolderNodeSummary(
    val fullPath: String,
    val leafName: String,
    val directItems: List<Product>,
    val recursiveItemCount: Int,
    val directSubFolderCount: Int
)

private data class CatalogFolderIndex(
    val safeProducts: List<Product>,
    val productGroupById: Map<String, String>,
    val allFolderPaths: List<String>,
    val directItemsByFolderLower: Map<String, List<Product>>,
    val recursiveCountByFolderLower: Map<String, Int>,
    val childFoldersByParentLower: Map<String?, List<String>>,
    val rootFolderCount: Int
)

/**
 * Clean Items Catalog screen with:
 * - Unlimited manual nested folders (folder inside folder)
 * - 3-dot action menu beside Search (Create Folder, Multi-Select Move, Order, Permanent Delete)
 * - Clean no-photo item & folder cards
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StockScreen(
    state: BdEntUiState.Ready,
    isAdmin: Boolean,
    canCreateItem: Boolean = isAdmin,
    canDelete: Boolean = isAdmin,
    canCreateOrder: Boolean = false,
    isBusy: Boolean = false,
    masterImportProgress: MasterImportProgress = MasterImportProgress(),
    onImportBundledMasterList: () -> Unit = {},
    onImportItemsFromUri: (Uri) -> Unit = {},
    onFillMissingDescriptions: () -> Unit = {},
    onAddProduct: (initialGroup: String, initialSubGroup: String) -> Unit,
    onEditProduct: (Product) -> Unit,
    onDeleteProduct: (Product) -> Unit,
    onDeleteProductsPermanently: (productIds: List<String>, onSuccess: () -> Unit) -> Unit = { _, _ -> },
    onCreateCatalogFolder: (parentPath: String?, folderName: String, onSuccess: (String) -> Unit) -> Unit = { _, _, _ -> },
    onMoveProductsToFolder: (products: List<Product>, targetFolderPath: String, onSuccess: () -> Unit) -> Unit = { _, _, _ -> },
    onRenameItemGroup: (oldGroupName: String, newGroupName: String, onSuccess: (String) -> Unit) -> Unit = { _, _, _ -> },
    onRenameItemSubGroup: (groupName: String, oldSubGroupName: String, newSubGroupName: String, onSuccess: (String) -> Unit) -> Unit = { _, _, _, _ -> },
    onChangeProductGroup: (product: Product, newGroupName: String, newSubGroupName: String, onSuccess: () -> Unit) -> Unit = { _, _, _, _ -> },
    onSaveGroupPhoto: (groupName: String, photoBase64: String, onSuccess: () -> Unit) -> Unit = { _, _, _ -> },
    onDeleteGroupPhoto: (groupName: String, onSuccess: () -> Unit) -> Unit = { _, _ -> },
    onCreateOrderWithProducts: (List<Product>) -> Unit = {},
    companyDetails: CompanyDetails = CompanyDetails(),
    onSyncNow: () -> Unit = {},
    onSnackbarMessage: (String) -> Unit = {}
) {
    val lang = LocalAppLanguage.current
    val semantic = LocalBdEntColors.current
    val coroutineScope = rememberCoroutineScope()
    val canManageFolders = canCreateItem
    val canEditGroups = isAdmin && canCreateItem

    var filterState by remember { mutableStateOf(CatalogFilterState()) }
    var viewGroupsMode by remember { mutableStateOf(true) }
    var currentFolderPath by remember { mutableStateOf<String?>(null) }
    var selectedGroupFilter by remember { mutableStateOf<String?>(null) }

    // Multi-select state
    var isMultiSelectMode by remember { mutableStateOf(false) }
    var selectedProductIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showThreeDotMenu by remember { mutableStateOf(false) }

    // Dialog states
    var productToDelete by remember { mutableStateOf<Product?>(null) }
    var showBulkDeleteDialog by remember { mutableStateOf(false) }
    var showBulkMoveDialog by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var editingGroupNameTarget by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var changingProductGroupTarget by remember { mutableStateOf<Product?>(null) }
    var expandedProductId by remember { mutableStateOf<String?>(null) }

    fun folderSortRank(path: String): Int = when {
        isEmployeeNewItemFolder(path) -> 0
        path.equals("General", ignoreCase = true) -> 2
        else -> 1
    }

    fun productTimestamp(p: Product): Long = maxOf(
        p.updatedAt?.toDate()?.time ?: 0L,
        p.createdAt?.toDate()?.time ?: 0L
    )

    // Precompute O(N) folder hierarchy, direct item lists, recursive counts, and deduplicated products once
    val folderIndex = remember(state.products, state.catalogFolders) {
        val seenIds = HashSet<String>(state.products.size * 2)
        val safeProducts = ArrayList<Product>(state.products.size)
        state.products.forEachIndexed { idx, prod ->
            val cleanId = prod.id.trim().ifBlank { "local_item_$idx" }
            val uniqueId = if (seenIds.add(cleanId)) cleanId else "${cleanId}_$idx"
            safeProducts.add(if (uniqueId == prod.id) prod else prod.copy(id = uniqueId))
        }
        safeProducts.sortBy { it.name.lowercase(Locale.ROOT) }

        val canonicalByLower = LinkedHashMap<String, String>()
        val parentLowerByFolderLower = HashMap<String, String?>()

        fun registerPath(raw: String) {
            val norm = normalizeCatalogFolderPath(raw)
            if (norm.isBlank()) return
            var prevLower: String? = null
            catalogFolderAncestors(norm).forEach { anc ->
                val lower = anc.lowercase(Locale.ROOT)
                if (lower !in canonicalByLower) {
                    canonicalByLower[lower] = anc
                    parentLowerByFolderLower[lower] = prevLower
                }
                prevLower = lower
            }
        }

        state.catalogFolders.forEach { folder ->
            registerPath(folder.path)
        }

        val productGroupById = HashMap<String, String>(safeProducts.size * 2)
        val directItemsByLower = HashMap<String, MutableList<Product>>()
        val recursiveCountByLower = HashMap<String, Int>()

        safeProducts.forEach { prod ->
            val eff = prod.effectiveGroup()
            productGroupById[prod.id] = eff
            if (eff.equals("General", ignoreCase = true)) {
                canonicalByLower.putIfAbsent("general", "General")
                parentLowerByFolderLower.putIfAbsent("general", null)
                directItemsByLower.getOrPut("general") { ArrayList() }.add(prod)
                recursiveCountByLower["general"] = (recursiveCountByLower["general"] ?: 0) + 1
            } else {
                registerPath(eff)
                val effLower = eff.lowercase(Locale.ROOT)
                directItemsByLower.getOrPut(effLower) { ArrayList() }.add(prod)
                catalogFolderAncestors(eff).forEach { anc ->
                    val ancLower = anc.lowercase(Locale.ROOT)
                    recursiveCountByLower[ancLower] = (recursiveCountByLower[ancLower] ?: 0) + 1
                }
            }
        }

        val allFolderPaths = canonicalByLower.values.sortedWith(
            compareBy<String> { folderSortRank(it) }
                .thenBy { it.lowercase(Locale.ROOT) }
        )

        val childFoldersByParent = HashMap<String?, MutableList<String>>()
        allFolderPaths.forEach { path ->
            val lower = path.lowercase(Locale.ROOT)
            val parentLower = if (lower == "general") null else parentLowerByFolderLower[lower]
            childFoldersByParent.getOrPut(parentLower) { ArrayList() }.add(path)
        }

        CatalogFolderIndex(
            safeProducts = safeProducts,
            productGroupById = productGroupById,
            allFolderPaths = allFolderPaths,
            directItemsByFolderLower = directItemsByLower,
            recursiveCountByFolderLower = recursiveCountByLower,
            childFoldersByParentLower = childFoldersByParent,
            rootFolderCount = childFoldersByParent[null]?.size ?: 0
        )
    }

    val sortedAllProducts = folderIndex.safeProducts
    val allFolderPaths = folderIndex.allFolderPaths
    val rootFolderCount = folderIndex.rootFolderCount

    val selectedProducts = remember(sortedAllProducts, selectedProductIds) {
        sortedAllProducts.filter { it.id in selectedProductIds }
    }

    // Active folder path (validated so renamed/deleted paths gracefully return to parent/root)
    val activeFolderPath = remember(currentFolderPath, allFolderPaths) {
        val raw = currentFolderPath ?: return@remember null
        if (raw.equals("General", ignoreCase = true)) {
            if (allFolderPaths.any { it.equals("General", ignoreCase = true) }) "General" else null
        } else {
            val norm = normalizeCatalogFolderPath(raw)
            allFolderPaths.firstOrNull { it.equals(norm, ignoreCase = true) }
        }
    }

    // Back handler: exit multi-select first, otherwise step up one folder level
    BackHandler(enabled = isMultiSelectMode || (viewGroupsMode && activeFolderPath != null)) {
        if (isMultiSelectMode) {
            isMultiSelectMode = false
            selectedProductIds = emptySet()
        } else if (activeFolderPath != null) {
            currentFolderPath = if (activeFolderPath.equals("General", ignoreCase = true)) {
                null
            } else {
                catalogFolderParentPath(activeFolderPath)
            }
            expandedProductId = null
        }
    }

    // Compute direct child folders for the current folder level (null = root) in O(children)
    val directChildFolders = remember(folderIndex, activeFolderPath) {
        val currentLower = activeFolderPath?.lowercase(Locale.ROOT)
        val children = folderIndex.childFoldersByParentLower[currentLower].orEmpty()
        children.map { folderPath ->
            val lower = folderPath.lowercase(Locale.ROOT)
            val isGeneral = lower == "general"
            val directItems = folderIndex.directItemsByFolderLower[lower].orEmpty()
            val recursiveCount = folderIndex.recursiveCountByFolderLower[lower] ?: directItems.size
            val directSubs = if (isGeneral) 0 else (folderIndex.childFoldersByParentLower[lower]?.size ?: 0)
            FolderNodeSummary(
                fullPath = folderPath,
                leafName = if (isGeneral) "General" else catalogFolderLeafName(folderPath),
                directItems = directItems,
                recursiveItemCount = recursiveCount,
                directSubFolderCount = directSubs
            )
        }.sortedWith(
            compareBy<FolderNodeSummary> { folderSortRank(it.fullPath) }
                .thenBy { it.leafName.lowercase(Locale.ROOT) }
        )
    }

    // Active group filter chip in All Items mode
    val activeAllItemsGroup = selectedGroupFilter?.takeIf { sel ->
        allFolderPaths.any { it.equals(sel, ignoreCase = true) }
    }

    val hasActiveSearch = filterState.query.isNotBlank()

    // Visible items at the current screen state
    val visibleItems = remember(
        folderIndex,
        filterState.query,
        viewGroupsMode,
        activeFolderPath,
        activeAllItemsGroup
    ) {
        val activeLower = activeFolderPath?.lowercase(Locale.ROOT)
        val activePrefix = activeLower?.let { "$it$CATALOG_FOLDER_SEP" }
        val chipLower = activeAllItemsGroup?.lowercase(Locale.ROOT)
        val chipPrefix = chipLower?.let { "$it$CATALOG_FOLDER_SEP" }

        sortedAllProducts.filter { p ->
            val effGroup = folderIndex.productGroupById[p.id] ?: "General"
            val effLower = effGroup.lowercase(Locale.ROOT)
            val scopeOk = when {
                hasActiveSearch -> {
                    if (viewGroupsMode && activeLower != null) {
                        effLower == activeLower || (activePrefix != null && effLower.startsWith(activePrefix))
                    } else if (!viewGroupsMode && chipLower != null) {
                        effLower == chipLower || (chipPrefix != null && effLower.startsWith(chipPrefix))
                    } else {
                        true
                    }
                }
                viewGroupsMode && activeLower != null -> effLower == activeLower
                !viewGroupsMode && chipLower != null ->
                    effLower == chipLower || (chipPrefix != null && effLower.startsWith(chipPrefix))
                !viewGroupsMode -> true
                else -> false
            }
            if (!scopeOk) return@filter false
            if (!hasActiveSearch) return@filter true
            val ts = productTimestamp(p)
            val fields = listOf(p.name, effGroup, p.subGroup, p.sku, p.unit, p.location, p.description)
            CatalogFilterEngine.matchesQuery(filterState.query, fields, ts)
        }
    }

    // Items available to select via "Select All"
    val selectableVisibleProducts = remember(visibleItems, sortedAllProducts, viewGroupsMode, activeFolderPath, hasActiveSearch) {
        if (viewGroupsMode && activeFolderPath == null && !hasActiveSearch) {
            sortedAllProducts
        } else {
            visibleItems
        }
    }

    val triggerAddProduct: () -> Unit = {
        val initGrp = (if (viewGroupsMode) activeFolderPath else activeAllItemsGroup)
            ?.takeUnless { it.equals("General", ignoreCase = true) }
            .orEmpty()
        onAddProduct(initGrp, "")
    }

    fun enterMultiSelectWithHint(hintEn: String, hintHi: String) {
        isMultiSelectMode = true
        if (viewGroupsMode && activeFolderPath == null && !hasActiveSearch) {
            // Switch to All Items so user can immediately tap checkboxes on any items
            viewGroupsMode = false
        }
        onSnackbarMessage(biText(lang, hintEn, hintHi))
    }

    // --- DIALOGS ---

    // 1. Single Permanent Delete Dialog
    if (canDelete) {
        productToDelete?.let { prod ->
            AlertDialog(
                onDismissRequest = { productToDelete = null },
                title = { Text(bi("Permanently Delete Item?", "आइटम स्थायी रूप से हटाएँ?")) },
                text = {
                    Text(
                        bi(
                            "Permanently delete \"${prod.name}\" from Items Catalog? It will never reappear even after app updates, and all existing orders and estimates remain completely safe.",
                            "\"${prod.name}\" को आइटम सूची से स्थायी रूप से हटाएँ? ऐप अपडेट के बाद भी यह वापस नहीं आएगा, और सभी मौजूदा ऑर्डर व एस्टीमेट बिल्कुल सुरक्षित रहेंगे।"
                        )
                    )
                },
                confirmButton = {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("confirm_delete_product_button"),
                        onClick = {
                            onDeleteProduct(prod)
                            selectedProductIds = selectedProductIds - prod.id
                            productToDelete = null
                        }
                    ) { Text(bi("Delete Permanently", "स्थायी हटाएँ")) }
                },
                dismissButton = {
                    TextButton(onClick = { productToDelete = null }) { Text(bi("Cancel", "रद्द करें")) }
                }
            )
        }
    }

    // 2. Bulk Permanent Delete Confirmation Dialog
    if (canDelete && showBulkDeleteDialog && selectedProducts.isNotEmpty()) {
        val count = selectedProducts.size
        AlertDialog(
            onDismissRequest = { showBulkDeleteDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    bi(
                        "Permanently Delete $count Item${if (count == 1) "" else "s"}?",
                        "$count आइटम स्थायी रूप से डिलीट करें?"
                    )
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = bi(
                            "All $count selected item${if (count == 1) "" else "s"} will be permanently deleted from this device and cloud. They will NEVER come back again. Existing orders & estimates stay safe.",
                            "चुने गए सभी $count आइटम इस डिवाइस और क्लाउड से स्थायी रूप से डिलीट हो जाएंगे और कभी वापस नहीं आएंगे। पुराने ऑर्डर और एस्टीमेट सुरक्षित रहेंगे।"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(10.dp)
                                .heightIn(max = 150.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            selectedProducts.take(15).forEachIndexed { idx, prod ->
                                Text(
                                    text = "${idx + 1}. ${prod.name}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (selectedProducts.size > 15) {
                                Text(
                                    text = bi(
                                        "+ ${selectedProducts.size - 15} more items...",
                                        "+ ${selectedProducts.size - 15} और आइटम..."
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_bulk_delete_products_button"),
                    onClick = {
                        val idsToDelete = selectedProducts.map { it.id }
                        onDeleteProductsPermanently(idsToDelete) {
                            selectedProductIds = emptySet()
                            isMultiSelectMode = false
                            showBulkDeleteDialog = false
                        }
                    }
                ) {
                    Text(bi("Delete Permanently ($count)", "स्थायी डिलीट ($count)"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteDialog = false }) {
                    Text(bi("Cancel", "रद्द करें"))
                }
            }
        )
    }

    // 3. Create New Folder (Unlimited Manual Nested Folder-Inside-Folder) Dialog
    if (showCreateFolderDialog) {
        val parentForCreate = if (viewGroupsMode && activeFolderPath != null && !activeFolderPath.equals("General", ignoreCase = true)) {
            activeFolderPath
        } else {
            null
        }
        var folderNameInput by remember(parentForCreate) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.CreateNewFolder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    if (parentForCreate == null) {
                        bi("Create New Folder", "नया फ़ोल्डर बनाएँ")
                    } else {
                        bi("Create Folder Inside", "फ़ोल्डर के अंदर फ़ोल्डर बनाएँ")
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (parentForCreate == null) {
                                    bi("Location: Root (Main Folders)", "स्थान: मुख्य फ़ोल्डर (Root)")
                                } else {
                                    bi("Inside: $parentForCreate", "इसके अंदर: $parentForCreate")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    OutlinedTextField(
                        value = folderNameInput,
                        onValueChange = { folderNameInput = it.take(120) },
                        label = { Text(bi("Folder Name *", "फ़ोल्डर का नाम *")) },
                        placeholder = {
                            Text(
                                bi(
                                    "e.g. Premix or Premix / Eggless",
                                    "जैसे: Premix या Premix / Eggless"
                                )
                            )
                        },
                        supportingText = {
                            Text(
                                bi(
                                    "Tip: Use / to create nested folders in one step",
                                    "टिप: एक साथ अंदर-अंदर फ़ोल्डर बनाने के लिए / लगाएँ"
                                )
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_catalog_folder_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy && normalizeCatalogFolderPath(folderNameInput).isNotEmpty(),
                    modifier = Modifier.testTag("confirm_create_catalog_folder_button"),
                    onClick = {
                        val cleanInput = folderNameInput.trim()
                        onCreateCatalogFolder(parentForCreate, cleanInput) { createdPath ->
                            viewGroupsMode = true
                            showCreateFolderDialog = false
                            // Keep current view at parent so user sees the newly created folder immediately,
                            // or if created from All Items mode, navigate to its parent
                            if (parentForCreate == null) {
                                currentFolderPath = catalogFolderParentPath(createdPath)
                            }
                        }
                    }
                ) {
                    Text(bi("Create Folder", "फ़ोल्डर बनाएँ"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) {
                    Text(bi("Cancel", "रद्द करें"))
                }
            }
        )
    }

    // 4. Bulk Move Selected Items to Any Folder / Nested Sub-Folder Dialog
    if (showBulkMoveDialog && selectedProducts.isNotEmpty()) {
        val moveTargetFolders = remember(allFolderPaths) {
            allFolderPaths.filterNot {
                it.equals("General", ignoreCase = true) || isEmployeeNewItemFolder(it)
            }
        }
        var folderSearchQuery by remember { mutableStateOf("") }
        var selectedDestination by remember { mutableStateOf<String?>(null) }
        var inlineNewFolderName by remember { mutableStateOf("") }
        var showInlineCreate by remember { mutableStateOf(false) }

        val visibleTargetFolders = remember(moveTargetFolders, folderSearchQuery) {
            val q = folderSearchQuery.trim().lowercase(Locale.ROOT)
            if (q.isBlank()) moveTargetFolders
            else moveTargetFolders.filter { it.lowercase(Locale.ROOT).contains(q) }
        }

        AlertDialog(
            onDismissRequest = { showBulkMoveDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.DriveFileMove,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    bi(
                        "Move ${selectedProducts.size} Item${if (selectedProducts.size == 1) "" else "s"}",
                        "${selectedProducts.size} आइटम मूव करें"
                    )
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = folderSearchQuery,
                        onValueChange = { folderSearchQuery = it },
                        placeholder = { Text(bi("Search folders...", "फ़ोल्डर खोजें...")) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bulk_move_folder_search")
                    )

                    // Inline Create New Folder right inside Move picker
                    if (showInlineCreate) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val parentHint = selectedDestination?.takeIf { it.isNotBlank() }
                                Text(
                                    text = if (parentHint == null) {
                                        bi("New folder at Root", "Root में नया फ़ोल्डर")
                                    } else {
                                        bi("New folder inside: $parentHint", "इसके अंदर नया फ़ोल्डर: $parentHint")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                OutlinedTextField(
                                    value = inlineNewFolderName,
                                    onValueChange = { inlineNewFolderName = it.take(120) },
                                    placeholder = { Text(bi("Folder name...", "फ़ोल्डर का नाम...")) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = {
                                        showInlineCreate = false
                                        inlineNewFolderName = ""
                                    }) {
                                        Text(bi("Cancel", "रद्द करें"))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    FilledTonalButton(
                                        enabled = !isBusy && normalizeCatalogFolderPath(inlineNewFolderName).isNotEmpty(),
                                        onClick = {
                                            val nameClean = inlineNewFolderName.trim()
                                            onCreateCatalogFolder(parentHint, nameClean) { createdPath ->
                                                selectedDestination = createdPath
                                                showInlineCreate = false
                                                inlineNewFolderName = ""
                                            }
                                        }
                                    ) {
                                        Text(bi("Create & Select", "बनाएँ और चुनें"))
                                    }
                                }
                            }
                        }
                    } else if (canManageFolders) {
                        OutlinedButton(
                            onClick = { showInlineCreate = true },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bulk_move_new_folder_button")
                        ) {
                            Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (selectedDestination.isNullOrBlank()) {
                                    bi("+ Create New Folder", "+ नया फ़ोल्डर बनाएँ")
                                } else {
                                    bi(
                                        "+ New Folder inside ${catalogFolderLeafName(selectedDestination!!)}",
                                        "+ ${catalogFolderLeafName(selectedDestination!!)} के अंदर फ़ोल्डर"
                                    )
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Folder Tree List
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // General (Root) option
                        val isGeneralSelected = selectedDestination == ""
                        Surface(
                            onClick = { selectedDestination = "" },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isGeneralSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = if (isGeneralSelected) 1.5.dp else 1.dp,
                                color = if (isGeneralSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bulk_move_target_general")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isGeneralSelected) Icons.Filled.CheckCircle else Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = if (isGeneralSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = bi("General (Root)", "सामान्य (General)"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isGeneralSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isGeneralSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        visibleTargetFolders.forEach { path ->
                            val depth = catalogFolderDepth(path).coerceAtMost(5)
                            val leaf = catalogFolderLeafName(path)
                            val isSelectedDest = selectedDestination?.equals(path, ignoreCase = true) == true
                            Surface(
                                onClick = { selectedDestination = path },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelectedDest) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (isSelectedDest) 1.5.dp else 1.dp,
                                    color = if (isSelectedDest) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = (depth * 14).dp)
                                    .testTag("bulk_move_target_${path.lowercase(Locale.ROOT)}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSelectedDest) Icons.Filled.CheckCircle else Icons.Filled.Folder,
                                        contentDescription = null,
                                        tint = if (isSelectedDest) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = leaf,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelectedDest) FontWeight.Bold else FontWeight.SemiBold,
                                            color = if (isSelectedDest) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (depth > 0) {
                                            Text(
                                                text = path,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy && selectedDestination != null,
                    modifier = Modifier.testTag("confirm_bulk_move_button"),
                    onClick = {
                        val dest = selectedDestination ?: return@Button
                        onMoveProductsToFolder(selectedProducts, dest) {
                            selectedProductIds = emptySet()
                            isMultiSelectMode = false
                            showBulkMoveDialog = false
                        }
                    }
                ) {
                    Text(bi("Move Here", "यहाँ मूव करें"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkMoveDialog = false }) {
                    Text(bi("Cancel", "रद्द करें"))
                }
            }
        )
    }

    // 5. Edit / Rename Folder Dialog (supports full nested folder path)
    editingGroupNameTarget?.let { (oldGroup, count) ->
        var newGroupText by remember(oldGroup) { mutableStateOf(oldGroup) }
        val suggestedTargets = remember(allFolderPaths, oldGroup) {
            allFolderPaths.filterNot {
                it.equals(oldGroup, ignoreCase = true) ||
                    it.equals("General", ignoreCase = true) ||
                    isEmployeeNewItemFolder(it)
            }.take(10)
        }
        AlertDialog(
            onDismissRequest = { editingGroupNameTarget = null },
            title = { Text(bi("Rename / Edit Folder", "फ़ोल्डर का नाम बदलें")) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = bi(
                            "Rename \"$oldGroup\" (updates $count item${if (count == 1) "" else "s"} & any sub-folders inside it).",
                            "\"$oldGroup\" का नाम बदलें ($count आइटम और इसके अंदर के सभी सब-फ़ोल्डर अपडेट होंगे)।"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newGroupText,
                        onValueChange = { newGroupText = it.take(240) },
                        label = { Text(bi("Folder Path / Name", "फ़ोल्डर का नाम")) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_item_group_name_input")
                    )
                    if (suggestedTargets.isNotEmpty()) {
                        Text(
                            text = bi("Or merge into existing folder:", "या मौजूदा फ़ोल्डर में मर्ज करें:"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            suggestedTargets.forEach { preset ->
                                FilterChip(
                                    selected = newGroupText.trim().equals(preset, ignoreCase = true),
                                    onClick = { newGroupText = preset },
                                    label = { Text(preset, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy && normalizeCatalogFolderPath(newGroupText).isNotEmpty(),
                    onClick = {
                        val trimmed = newGroupText.trim()
                        onRenameItemGroup(oldGroup, trimmed) { updatedName ->
                            if (currentFolderPath?.equals(oldGroup, ignoreCase = true) == true) {
                                currentFolderPath = updatedName
                            }
                            if (selectedGroupFilter?.equals(oldGroup, ignoreCase = true) == true) {
                                selectedGroupFilter = updatedName
                            }
                            editingGroupNameTarget = null
                        }
                    },
                    modifier = Modifier.testTag("confirm_edit_item_group_button")
                ) {
                    Text(bi("Update Folder", "फ़ोल्डर अपडेट करें"))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingGroupNameTarget = null }) {
                    Text(bi("Cancel", "रद्द करें"))
                }
            }
        )
    }

    // 6. Single Item Move / Change Folder Dialog
    changingProductGroupTarget?.let { targetProd ->
        val isFromNewItemFolder = isEmployeeNewItemFolder(targetProd.effectiveGroup())
        val destinationFolders = remember(allFolderPaths) {
            allFolderPaths.filterNot {
                it.equals("General", ignoreCase = true) || isEmployeeNewItemFolder(it)
            }
        }
        var newItemGroup by remember(targetProd.id) {
            mutableStateOf(if (isFromNewItemFolder) "" else targetProd.category)
        }
        AlertDialog(
            onDismissRequest = { changingProductGroupTarget = null },
            title = {
                Text(
                    if (isFromNewItemFolder) {
                        bi("Move to Main Folder", "मेन फ़ोल्डर में डालें")
                    } else {
                        bi("Move Item to Folder", "आइटम फ़ोल्डर में मूव करें")
                    }
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = targetProd.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = newItemGroup,
                        onValueChange = { newItemGroup = it.take(240) },
                        label = { Text(bi("Destination Folder (use / for sub-folder)", "फ़ोल्डर नाम (सब-फ़ोल्डर के लिए / लगाएँ)")) },
                        placeholder = { Text(bi("Type or pick folder below", "नाम लिखें या नीचे से चुनें")) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("change_item_group_input")
                    )
                    if (destinationFolders.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            destinationFolders.forEach { grp ->
                                FilterChip(
                                    selected = newItemGroup.trim().equals(grp, ignoreCase = true),
                                    onClick = { newItemGroup = grp },
                                    label = { Text(grp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy && (!isFromNewItemFolder || (newItemGroup.trim().isNotEmpty() && !isEmployeeNewItemFolder(newItemGroup))),
                    onClick = {
                        onChangeProductGroup(targetProd, newItemGroup, "") {
                            changingProductGroupTarget = null
                        }
                    },
                    modifier = Modifier.testTag("confirm_change_item_group_button")
                ) {
                    Text(bi("Move Item", "मूव करें"))
                }
            },
            dismissButton = {
                TextButton(onClick = { changingProductGroupTarget = null }) {
                    Text(bi("Cancel", "रद्द करें"))
                }
            }
        )
    }

    val listState = rememberLazyListState()
    val isRootFoldersOnly = viewGroupsMode && activeFolderPath == null && !hasActiveSearch
    val alphabetLabels = remember(isRootFoldersOnly, directChildFolders, visibleItems) {
        if (isRootFoldersOnly) directChildFolders.map { it.leafName }
        else visibleItems.map { it.name }
    }
    val availableAlphabetLetters = remember(alphabetLabels) {
        alphabetLabels.map(::alphabetBucketFor).toSet()
    }
    val showAlphabetRail = alphabetLabels.isNotEmpty()
    val alphabetHeaderOffset = 3 +
        (if (!viewGroupsMode && allFolderPaths.isNotEmpty()) 1 else 0) +
        (if (viewGroupsMode && activeFolderPath != null) 1 else 0) +
        (if (viewGroupsMode && activeFolderPath != null && !hasActiveSearch) directChildFolders.size else 0)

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
            // 1. Items Catalog Liquid Glass Header Summary Card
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
                                    text = bi("Items Catalog", "आइटम सूची"),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = bi(
                                        "${state.products.size} item${if (state.products.size == 1) "" else "s"} • ${allFolderPaths.size} folder${if (allFolderPaths.size == 1) "" else "s"} • Selling rates",
                                        "${state.products.size} आइटम • ${allFolderPaths.size} फ़ोल्डर • बिक्री दर"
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
                                        text = bi("${state.products.size} ITEMS", "${state.products.size} आइटम"),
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

                        if (canCreateItem) {
                            Button(
                                onClick = triggerAddProduct,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("add_stock_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(bi("Add New Item", "नया आइटम जोड़ें"), style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        if (masterImportProgress.isImporting) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("master_import_progress_card")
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
                                            text = masterImportProgress.statusLabel.ifBlank {
                                                bi("Importing item list...", "आइटम लिस्ट इम्पोर्ट हो रही है...")
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (masterImportProgress.totalCount > 0) {
                                            val pct = ((masterImportProgress.importedCount * 100) / masterImportProgress.totalCount)
                                                .coerceIn(0, 100)
                                            Text(
                                                text = "$pct%",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    if (masterImportProgress.totalCount > 0) {
                                        LinearProgressIndicator(
                                            progress = {
                                                (masterImportProgress.importedCount.toFloat() / masterImportProgress.totalCount.toFloat())
                                                    .coerceIn(0f, 1f)
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    } else {
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Search Bar + Restored Old Circular 3-Dot Action Menu Button
            item {
                CatalogSearchBar(
                    filterState = filterState,
                    onFilterChange = { filterState = it },
                    placeholder = bi("Search", "खोजें"),
                    suggestedSizes = emptyList(),
                    testTagPrefix = "stock",
                    viewControls = null,
                    showOptionsButton = false,
                    showFilterChips = false,
                    customTrailingButton = {
                        Box {
                            val highlight = isMultiSelectMode || selectedProductIds.isNotEmpty()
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
                                    .testTag("stock_three_dot_menu_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreHoriz,
                                        contentDescription = bi("Catalog actions", "कैटलॉग विकल्प"),
                                        tint = if (highlight) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.size(22.dp)
                                    )
                                    if (selectedProductIds.isNotEmpty()) {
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
                                // 1. Create New Folder (Unlimited nested folder-inside-folder)
                                if (canManageFolders) {
                                    val folderActionLabel = if (viewGroupsMode && activeFolderPath != null && !activeFolderPath.equals("General", ignoreCase = true)) {
                                        bi(
                                            "New Folder in \"${catalogFolderLeafName(activeFolderPath)}\"",
                                            "\"${catalogFolderLeafName(activeFolderPath)}\" के अंदर नया फ़ोल्डर"
                                        )
                                    } else {
                                        bi("Create New Folder", "नया फ़ोल्डर बनाएँ")
                                    }
                                    DropdownMenuItem(
                                        text = { Text(folderActionLabel) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Filled.CreateNewFolder,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        },
                                        onClick = {
                                            showThreeDotMenu = false
                                            showCreateFolderDialog = true
                                        },
                                        modifier = Modifier.testTag("menu_create_folder")
                                    )
                                    HorizontalDivider()
                                }

                                // 2. Toggle Multi-Select / Select All
                                if (!isMultiSelectMode) {
                                    DropdownMenuItem(
                                        text = { Text(bi("Select Multiple Items", "एक साथ कई आइटम चुनें")) },
                                        leadingIcon = { Icon(Icons.Filled.CheckBox, contentDescription = null) },
                                        onClick = {
                                            showThreeDotMenu = false
                                            enterMultiSelectWithHint(
                                                "Tap items to select for Move, Order, or Delete",
                                                "मूव, ऑर्डर या डिलीट के लिए आइटम चुनें"
                                            )
                                        },
                                        modifier = Modifier.testTag("menu_start_multi_select")
                                    )
                                } else {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                bi(
                                                    "Select All Visible (${selectableVisibleProducts.size})",
                                                    "सभी दिखने वाले चुनें (${selectableVisibleProducts.size})"
                                                )
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Filled.SelectAll, contentDescription = null) },
                                        onClick = {
                                            showThreeDotMenu = false
                                            selectedProductIds = selectedProductIds + selectableVisibleProducts.map { it.id }
                                        },
                                        modifier = Modifier.testTag("menu_select_all_visible")
                                    )
                                    DropdownMenuItem(
                                        text = { Text(bi("Exit Multi-Select", "मल्टी-सेलेक्ट बंद करें")) },
                                        leadingIcon = { Icon(Icons.Filled.Close, contentDescription = null) },
                                        onClick = {
                                            showThreeDotMenu = false
                                            isMultiSelectMode = false
                                            selectedProductIds = emptySet()
                                        },
                                        modifier = Modifier.testTag("menu_exit_multi_select")
                                    )
                                }

                                HorizontalDivider()

                                // 3. Multi-Select Move
                                if (canManageFolders) {
                                    val moveCountSuffix = if (selectedProducts.isNotEmpty()) " (${selectedProducts.size})" else ""
                                    DropdownMenuItem(
                                        text = { Text(bi("Move Selected$moveCountSuffix", "चुने हुए मूव करें$moveCountSuffix")) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.AutoMirrored.Filled.DriveFileMove,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        },
                                        onClick = {
                                            showThreeDotMenu = false
                                            if (selectedProducts.isEmpty()) {
                                                enterMultiSelectWithHint(
                                                    "Select items first, then tap Move",
                                                    "पहले आइटम चुनें, फिर मूव दबाएँ"
                                                )
                                            } else {
                                                showBulkMoveDialog = true
                                            }
                                        },
                                        modifier = Modifier.testTag("menu_move_selected")
                                    )
                                }

                                // 4. Multi-Select Order
                                if (canCreateOrder) {
                                    val orderCountSuffix = if (selectedProducts.isNotEmpty()) " (${selectedProducts.size})" else ""
                                    DropdownMenuItem(
                                        text = { Text(bi("Order Selected$orderCountSuffix", "चुने हुए का ऑर्डर बनाएँ$orderCountSuffix")) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Filled.ShoppingCartCheckout,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                        },
                                        onClick = {
                                            showThreeDotMenu = false
                                            if (selectedProducts.isEmpty()) {
                                                enterMultiSelectWithHint(
                                                    "Select items first, then tap Order",
                                                    "पहले आइटम चुनें, फिर ऑर्डर दबाएँ"
                                                )
                                            } else {
                                                val chosen = selectedProducts
                                                selectedProductIds = emptySet()
                                                isMultiSelectMode = false
                                                onCreateOrderWithProducts(chosen)
                                            }
                                        },
                                        modifier = Modifier.testTag("menu_order_selected")
                                    )
                                }

                                // 5. Multi-Select Permanent Delete
                                if (canDelete) {
                                    val delCountSuffix = if (selectedProducts.isNotEmpty()) " (${selectedProducts.size})" else ""
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = bi("Delete Permanently$delCountSuffix", "स्थायी डिलीट करें$delCountSuffix"),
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
                                            if (selectedProducts.isEmpty()) {
                                                enterMultiSelectWithHint(
                                                    "Select items first, then tap Delete",
                                                    "पहले आइटम चुनें, फिर डिलीट दबाएँ"
                                                )
                                            } else {
                                                showBulkDeleteDialog = true
                                            }
                                        },
                                        modifier = Modifier.testTag("menu_delete_selected")
                                    )
                                }
                            }
                        }
                    },
                    onVoiceUnavailable = onSnackbarMessage
                )
            }

            // 3. View Mode Switch: Item Groups (Folders) vs All Items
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
                                viewGroupsMode = true
                                currentFolderPath = null
                                expandedProductId = null
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (viewGroupsMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("stock_mode_groups_tab")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = if (viewGroupsMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = bi("Item Groups ($rootFolderCount)", "फ़ोल्डर ($rootFolderCount)"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (viewGroupsMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            onClick = {
                                viewGroupsMode = false
                                currentFolderPath = null
                                expandedProductId = null
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (!viewGroupsMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("stock_mode_all_items_tab")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Inventory2,
                                    contentDescription = null,
                                    tint = if (!viewGroupsMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = bi("All Items (${state.products.size})", "सभी आइटम (${state.products.size})"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (!viewGroupsMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // 4. Folder Filter Chips (only in All Items mode)
            if (!viewGroupsMode && allFolderPaths.isNotEmpty()) {
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            FilterChip(
                                selected = activeAllItemsGroup == null,
                                onClick = { selectedGroupFilter = null },
                                leadingIcon = {
                                    Icon(Icons.Filled.Category, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = { Text(bi("All (${state.products.size})", "सभी (${state.products.size})")) },
                                modifier = Modifier.testTag("item_group_filter_all")
                            )
                        }
                        itemsIndexed(allFolderPaths, key = { idx, grp -> "chip_${grp.lowercase(Locale.ROOT)}_$idx" }) { _, grp ->
                            val count = folderIndex.recursiveCountByFolderLower[grp.lowercase(Locale.ROOT)] ?: 0
                            FilterChip(
                                selected = activeAllItemsGroup != null && activeAllItemsGroup.equals(grp, ignoreCase = true),
                                onClick = {
                                    selectedGroupFilter = if (activeAllItemsGroup != null && activeAllItemsGroup.equals(grp, ignoreCase = true)) null else grp
                                },
                                label = { Text("$grp ($count)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("item_group_filter_${grp.lowercase(Locale.ROOT)}")
                            )
                        }
                    }
                }
            }

            // 5. Opened Folder Header + Interactive Nested Breadcrumb Trail
            if (viewGroupsMode && activeFolderPath != null) {
                item(key = "opened_folder_header") {
                    val isGeneral = activeFolderPath.equals("General", ignoreCase = true)
                    val leafTitle = if (isGeneral) "General" else catalogFolderLeafName(activeFolderPath)
                    val ancestors = remember(activeFolderPath) {
                        if (isGeneral) listOf("General") else catalogFolderAncestors(activeFolderPath)
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stock_opened_group_header")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        currentFolderPath = if (isGeneral) null else catalogFolderParentPath(activeFolderPath)
                                        expandedProductId = null
                                    },
                                    modifier = Modifier.testTag("stock_back_to_groups_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = bi("Back", "वापस जाएँ"),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                FolderIconBadge(
                                    isNewItemsFolder = isEmployeeNewItemFolder(activeFolderPath),
                                    size = 42.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = leafTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val subCount = directChildFolders.size
                                    val itemCount = visibleItems.size
                                    Text(
                                        text = buildString {
                                            if (subCount > 0) {
                                                append(bi("$subCount folder${if (subCount == 1) "" else "s"} • ", "$subCount फ़ोल्डर • "))
                                            }
                                            append(bi("$itemCount item${if (itemCount == 1) "" else "s"}", "$itemCount आइटम"))
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                if (canManageFolders && !isGeneral && !isEmployeeNewItemFolder(activeFolderPath)) {
                                    IconButton(
                                        onClick = { showCreateFolderDialog = true },
                                        modifier = Modifier.testTag("stock_opened_folder_create_sub_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CreateNewFolder,
                                            contentDescription = bi("Create sub-folder inside $leafTitle", "$leafTitle के अंदर फ़ोल्डर बनाएँ"),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                if (canEditGroups && !isGeneral && !isEmployeeNewItemFolder(activeFolderPath)) {
                                    IconButton(
                                        onClick = { editingGroupNameTarget = activeFolderPath to visibleItems.size },
                                        modifier = Modifier.testTag("stock_opened_group_edit_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = bi("Rename Folder", "फ़ोल्डर का नाम बदलें"),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            // Clickable Breadcrumb Trail: Home > Level 1 > Level 2 > ...
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Surface(
                                    onClick = {
                                        currentFolderPath = null
                                        expandedProductId = null
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Home,
                                            contentDescription = bi("Root folders", "मुख्य फ़ोल्डर"),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = bi("Folders", "फ़ोल्डर"),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                ancestors.forEachIndexed { idx, ancPath ->
                                    Icon(
                                        imageVector = Icons.Filled.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    val isCurrent = idx == ancestors.lastIndex
                                    val label = if (ancPath.equals("General", ignoreCase = true)) "General" else catalogFolderLeafName(ancPath)
                                    Surface(
                                        onClick = {
                                            if (!isCurrent) {
                                                currentFolderPath = ancPath
                                                expandedProductId = null
                                            }
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isCurrent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Folder Cards (at Root OR Child Folders inside an Opened Folder)
            if (viewGroupsMode && !hasActiveSearch) {
                if (directChildFolders.isEmpty() && activeFolderPath == null) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Folder,
                            title = bi("No folders yet", "अभी कोई फ़ोल्डर नहीं है"),
                            subtitle = bi(
                                "Tap the 3-dot button beside Search to create folders manually, or add your first item.",
                                "मैनुअल फ़ोल्डर बनाने के लिए सर्च के पास 3-डॉट बटन दबाएँ, या पहला आइटम जोड़ें।"
                            ),
                            ctaLabel = if (canManageFolders) bi("+ Create Folder", "+ नया फ़ोल्डर बनाएँ") else null,
                            onCtaClick = if (canManageFolders) ({ showCreateFolderDialog = true }) else null,
                            ctaTag = "empty_create_folder_button"
                        )
                    }
                } else {
                    itemsIndexed(directChildFolders, key = { idx, folder -> "folder_node_${folder.fullPath.lowercase(Locale.ROOT)}_$idx" }) { _, folder ->
                        val previewNames = folder.directItems.take(3).joinToString(", ") { it.name }
                        StockGroupFolderCard(
                            folderName = folder.leafName,
                            itemCount = folder.recursiveItemCount,
                            subFolderCount = folder.directSubFolderCount,
                            previewNames = previewNames,
                            isNewItemsFolder = isEmployeeNewItemFolder(folder.fullPath),
                            canEditGroupName = canEditGroups && !folder.fullPath.equals("General", ignoreCase = true) && !isEmployeeNewItemFolder(folder.fullPath),
                            onEditGroupName = { editingGroupNameTarget = folder.fullPath to folder.recursiveItemCount },
                            onOpen = {
                                currentFolderPath = folder.fullPath
                                expandedProductId = null
                            }
                        )
                    }
                }
            }

            // 7. Items List (inside Opened Folder, in All Items mode, or during Search)
            val showItemsSection = !isRootFoldersOnly
            if (showItemsSection) {
                if (visibleItems.isEmpty() && (!viewGroupsMode || directChildFolders.isEmpty() || hasActiveSearch)) {
                    item {
                        if (viewGroupsMode && activeFolderPath != null && !hasActiveSearch) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text(
                                        text = bi("This folder is empty", "यह फ़ोल्डर अभी खाली है"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = bi(
                                            "Create another folder inside this folder, add new items here, or multi-select items to move them in.",
                                            "इसके अंदर एक और फ़ोल्डर बनाएँ, नए आइटम जोड़ें, या कई आइटम चुनकर इसमें मूव करें।"
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (canManageFolders && !activeFolderPath.equals("General", ignoreCase = true)) {
                                            OutlinedButton(
                                                onClick = { showCreateFolderDialog = true },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(44.dp)
                                                    .testTag("empty_folder_create_subfolder_btn")
                                            ) {
                                                Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(bi("Sub-Folder", "सब-फ़ोल्डर"), maxLines = 1)
                                            }
                                        }
                                        if (canCreateItem) {
                                            Button(
                                                onClick = triggerAddProduct,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(44.dp)
                                                    .testTag("empty_folder_add_item_btn")
                                            ) {
                                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(bi("Add Item", "आइटम जोड़ें"), maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            EmptyStateCard(
                                icon = Icons.Filled.Inventory2,
                                title = if (state.products.isEmpty()) bi("No items added yet", "अभी कोई आइटम नहीं जोड़ा गया है") else bi("No matching items", "कोई मिलता आइटम नहीं मिला"),
                                subtitle = if (state.products.isEmpty()) {
                                    bi(
                                        "Add items with folder, unit, and selling rate for quick Order, Sale Estimate, and PI creation.",
                                        "तेज़ी से ऑर्डर, सेल एस्टीमेट और PI बनाने के लिए फ़ोल्डर, इकाई और दर के साथ आइटम जोड़ें।"
                                    )
                                } else {
                                    bi("Try a different search keyword or folder.", "कृपया दूसरा खोज शब्द या फ़ोल्डर चुनें।")
                                },
                                ctaLabel = when {
                                    state.products.isEmpty() && canCreateItem -> bi("+ Add First Item", "+ पहला आइटम जोड़ें")
                                    hasActiveSearch || activeAllItemsGroup != null -> bi("Reset Search", "खोज साफ़ करें")
                                    else -> null
                                },
                                onCtaClick = when {
                                    state.products.isEmpty() && canCreateItem -> triggerAddProduct
                                    hasActiveSearch || activeAllItemsGroup != null -> {
                                        {
                                            selectedGroupFilter = null
                                            filterState = CatalogFilterState()
                                        }
                                    }
                                    else -> null
                                },
                                ctaTag = "empty_add_stock_button"
                            )
                        }
                    }
                } else {
                    itemsIndexed(visibleItems, key = { idx, product -> "prod_${product.id}_$idx" }) { _, product ->
                        val isExpanded = expandedProductId == product.id
                        val isSelected = product.id in selectedProductIds
                        CatalogItemCard(
                            product = product,
                            isAdmin = isAdmin,
                            canEditGroup = canEditGroups,
                            canDelete = canDelete,
                            isMultiSelectMode = isMultiSelectMode,
                            isSelected = isSelected,
                            expanded = isExpanded && !isMultiSelectMode,
                            onToggleSelect = {
                                selectedProductIds = if (isSelected) {
                                    selectedProductIds - product.id
                                } else {
                                    selectedProductIds + product.id
                                }
                            },
                            onToggleExpand = {
                                expandedProductId = if (isExpanded) null else product.id
                            },
                            onChangeGroup = { changingProductGroupTarget = product },
                            onEdit = { onEditProduct(product) },
                            onDelete = { if (canDelete) productToDelete = product }
                        )
                    }
                }
            }
        }

        // Right-edge Alphabet Quick-Jump Rail
        if (showAlphabetRail) {
            AlphabetIndexRail(
                availableLetters = availableAlphabetLetters,
                onSelectLetter = { letter ->
                    val rawIndex = alphabetLabels.indexOfFirst { alphabetBucketFor(it) == letter }
                    if (rawIndex >= 0) {
                        val maxIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                        val targetIdx = (alphabetHeaderOffset + rawIndex).coerceIn(0, maxIdx)
                        coroutineScope.launch {
                            runCatching { listState.scrollToItem(targetIdx) }
                        }
                    }
                },
                modifier = Modifier.align(Alignment.CenterEnd),
                testTagPrefix = "stock_alphabet_rail"
            )
        }

        // Floating Multi-Select Bottom Action Bar (Move / Order / Permanent Delete)
        AnimatedVisibility(
            visible = isMultiSelectMode,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            val selectedCount = selectedProducts.size
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stock_multi_select_action_bar")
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
                                    if (selectedCount == 0) "Tap items to select" else "selected",
                                    if (selectedCount == 0) "आइटम चुनने के लिए टैप करें" else "चुने गए"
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
                            val allVisibleSelected = selectableVisibleProducts.isNotEmpty() &&
                                selectableVisibleProducts.all { it.id in selectedProductIds }
                            TextButton(
                                onClick = {
                                    selectedProductIds = if (allVisibleSelected) {
                                        selectedProductIds - selectableVisibleProducts.map { it.id }.toSet()
                                    } else {
                                        selectedProductIds + selectableVisibleProducts.map { it.id }
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("multi_select_toggle_all_button")
                            ) {
                                Text(
                                    text = if (allVisibleSelected) bi("Deselect", "हटाएँ") else bi("Select All", "सभी चुनें"),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            IconButton(
                                onClick = {
                                    isMultiSelectMode = false
                                    selectedProductIds = emptySet()
                                },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("multi_select_close_button")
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
                        if (canManageFolders) {
                            FilledTonalButton(
                                enabled = selectedCount > 0 && !isBusy,
                                onClick = { showBulkMoveDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("multi_select_move_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(bi("Move", "मूव"), maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        if (canCreateOrder) {
                            Button(
                                enabled = selectedCount > 0 && !isBusy,
                                onClick = {
                                    val chosen = selectedProducts
                                    selectedProductIds = emptySet()
                                    isMultiSelectMode = false
                                    onCreateOrderWithProducts(chosen)
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("multi_select_order_button")
                            ) {
                                Icon(Icons.Filled.ShoppingCartCheckout, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(bi("Order", "ऑर्डर"), maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        if (canDelete) {
                            Button(
                                enabled = selectedCount > 0 && !isBusy,
                                onClick = { showBulkDeleteDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("multi_select_delete_button")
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
private fun FolderIconBadge(
    isNewItemsFolder: Boolean,
    size: androidx.compose.ui.unit.Dp = 48.dp
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isNewItemsFolder) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
        },
        modifier = Modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Filled.Folder,
                contentDescription = null,
                tint = if (isNewItemsFolder) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(size * 0.54f)
            )
        }
    }
}

@Composable
private fun StockGroupFolderCard(
    folderName: String,
    itemCount: Int,
    subFolderCount: Int = 0,
    previewNames: String,
    isNewItemsFolder: Boolean = false,
    canEditGroupName: Boolean = false,
    onEditGroupName: () -> Unit = {},
    onOpen: () -> Unit
) {
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(16.dp),
        color = if (isNewItemsFolder) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isNewItemsFolder) 1.5.dp else 1.dp,
            color = if (isNewItemsFolder) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
        ),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stock_group_card_${folderName.lowercase(Locale.ROOT)}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FolderIconBadge(isNewItemsFolder = isNewItemsFolder, size = 46.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = folderName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isNewItemsFolder) {
                        StatusPill(
                            text = bi("NEW ITEM", "नया आइटम"),
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (subFolderCount > 0) {
                        StatusPill(
                            text = bi("$subFolderCount folder${if (subFolderCount == 1) "" else "s"}", "$subFolderCount फ़ोल्डर"),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    }
                    StatusPill(
                        text = bi("$itemCount item${if (itemCount == 1) "" else "s"}", "$itemCount आइटम"),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                if (previewNames.isNotBlank()) {
                    Text(
                        text = previewNames,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (canEditGroupName) {
                IconButton(
                    onClick = onEditGroupName,
                    modifier = Modifier.testTag("stock_group_edit_btn_${folderName.lowercase(Locale.ROOT)}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = bi("Edit folder $folderName", "$folderName फ़ोल्डर बदलें"),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            IconButton(
                onClick = onOpen,
                modifier = Modifier.testTag("stock_group_arrow_${folderName.lowercase(Locale.ROOT)}")
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = bi("Open $folderName folder", "$folderName फ़ोल्डर खोलें"),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CatalogItemCard(
    product: Product,
    isAdmin: Boolean,
    canEditGroup: Boolean = isAdmin,
    canDelete: Boolean = isAdmin,
    isMultiSelectMode: Boolean = false,
    isSelected: Boolean = false,
    expanded: Boolean,
    onToggleSelect: () -> Unit = {},
    onToggleExpand: () -> Unit,
    onChangeGroup: () -> Unit = {},
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        label = "catalog_item_arrow_rotation"
    )
    Surface(
        onClick = {
            if (isMultiSelectMode) onToggleSelect() else onToggleExpand()
        },
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isSelected || expanded) 1.5.dp else 1.dp,
            color = when {
                isSelected -> MaterialTheme.colorScheme.primary
                expanded -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        shadowElevation = if (expanded || isSelected) 2.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("product_card_${product.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isMultiSelectMode) {
                    IconButton(
                        onClick = onToggleSelect,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("product_select_checkbox_${product.id}")
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                            contentDescription = if (isSelected) bi("Selected", "चुना गया") else bi("Select item", "आइटम चुनें"),
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (product.category.isNotBlank()) {
                            StatusPill(
                                text = product.effectiveGroup(),
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        if (product.gstPercent > 0.0) {
                            StatusPill(
                                text = "GST ${BdEntFormatter.formatQty(product.gstPercent)}%",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "${bi("Unit", "इकाई")}: ${product.unit}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (product.description.isNotBlank()) {
                        Text(
                            text = product.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("item_description_preview_${product.id}")
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = bi("Rate", "दर"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = BdEntFormatter.formatInr(product.sellingRate),
                        style = MonoCurrencyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (!isMultiSelectMode) {
                    IconButton(
                        onClick = onToggleExpand,
                        modifier = Modifier.testTag("item_expand_arrow_${product.id}")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (expanded) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = if (expanded) {
                                        bi("Close ${product.name} details", "${product.name} विवरण बंद करें")
                                    } else {
                                        bi("Open ${product.name} details", "${product.name} विवरण खोलें")
                                    },
                                    tint = if (expanded) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier
                                        .size(19.dp)
                                        .rotate(arrowRotation)
                                )
                            }
                        }
                    }
                }
            }

            val isInNewItemFolder = isEmployeeNewItemFolder(product.effectiveGroup())
            if (canEditGroup && isInNewItemFolder && !expanded && !isMultiSelectMode) {
                FilledTonalButton(
                    onClick = onChangeGroup,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .testTag("quick_move_to_main_folder_${product.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = bi("Move to Main Folder", "मेन फ़ोल्डर में डालें"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = bi("Folder", "फ़ोल्डर"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (product.category.isBlank()) bi("General", "सामान्य") else product.effectiveGroup(),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = bi("Selling Rate", "बिक्री दर"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${BdEntFormatter.formatInr(product.sellingRate)} / ${product.unit}",
                                    style = MonoCurrencyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = bi("GST Rate", "GST दर"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${BdEntFormatter.formatQty(product.gstPercent)}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (product.gstPercent > 0.0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = bi("Rate Incl. GST", "GST सहित दर"),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = BdEntFormatter.formatInr(product.rateWithGst()),
                                        style = MonoCurrencyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            if (product.sku.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = bi("Item Code / SKU", "आइटम कोड"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = product.sku,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                            if (product.description.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = bi("Item Description", "आइटम विवरण"),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = product.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("item_description_full_${product.id}")
                                    )
                                }
                            }
                        }
                    }

                    if (canEditGroup) {
                        val isInNewItemInbox = isEmployeeNewItemFolder(product.effectiveGroup())
                        OutlinedButton(
                            onClick = onChangeGroup,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("change_group_product_${product.id}")
                        ) {
                            Icon(Icons.Filled.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (isInNewItemInbox) bi("Move to Main Folder", "मेन फ़ोल्डर में डालें")
                                else bi("Move Folder", "फ़ोल्डर बदलें"),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (isAdmin || canDelete) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isAdmin) {
                                OutlinedButton(
                                    onClick = onEdit,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("edit_product_${product.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(bi("Edit", "संपादित करें"))
                                }
                            }
                            if (canDelete) {
                                OutlinedButton(
                                    onClick = onDelete,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("delete_product_${product.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(bi("Delete", "डिलीट"))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
