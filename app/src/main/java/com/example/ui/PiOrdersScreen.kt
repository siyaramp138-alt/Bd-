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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BdEntFormatter
import com.example.data.CompanyDetails
import com.example.data.LocalAppLanguage
import com.example.data.Order
import com.example.data.bi
import com.example.data.localizedLabel
import com.example.data.sourcePiNumber
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalBdEntColors
import com.example.ui.theme.MonoCodeSmall
import com.example.ui.theme.MonoCurrencyLarge
import com.example.ui.theme.MonoCurrencyMedium
import com.example.viewmodel.BdEntUiState
import java.util.Locale

@Composable
fun PiOrdersScreen(
    state: BdEntUiState.Ready,
    companyDetails: CompanyDetails = CompanyDetails(),
    canCreatePi: Boolean,
    canConvertPiToOrder: Boolean,
    canDelete: Boolean,
    isMainAdmin: Boolean = false,
    currentUserUid: String = "",
    onCreatePi: () -> Unit,
    onOpenPiSlip: (Order) -> Unit,
    onEditPi: (Order) -> Unit,
    onDeletePi: (Order) -> Unit,
    onConvertPiToOrder: (Order) -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalBdEntColors.current
    val lang = LocalAppLanguage.current
    val activeFirm = companyDetails.resolvedFirm()

    var searchQuery by remember { mutableStateOf("") }
    var piToConvert by remember { mutableStateOf<Order?>(null) }
    var piToDelete by remember { mutableStateOf<Order?>(null) }

    val allPis = remember(state.orders, activeFirm) {
        state.orders.filter { it.isPurchaseOrder() && it.resolvedFirm(context) == activeFirm }
    }
    val linkedOrdersByPi = remember(state.orders, activeFirm) {
        state.orders
            .filter { !it.isPurchaseOrder() && !it.isEstimate() && it.resolvedFirm(context) == activeFirm }
            .mapNotNull { ord ->
                val piNum = ord.sourcePiNumber().uppercase(Locale.ROOT)
                if (piNum.isBlank()) null else piNum to ord
            }
            .groupBy({ it.first }, { it.second })
    }
    val totalPiValue = remember(allPis) {
        allPis.sumOf { it.grandTotal }
    }
    val filteredPis = remember(allPis, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) {
            allPis
        } else {
            allPis.filter { pi ->
                pi.orderNumber.lowercase(Locale.ROOT).contains(q) ||
                    pi.partyName.lowercase(Locale.ROOT).contains(q) ||
                    pi.orderLocation.lowercase(Locale.ROOT).contains(q) ||
                    pi.transportName.lowercase(Locale.ROOT).contains(q) ||
                    pi.items.any { it.productName.lowercase(Locale.ROOT).contains(q) }
            }
        }
    }

    piToConvert?.let { target ->
        AlertDialog(
            onDismissRequest = { piToConvert = null },
            title = { Text(bi("Convert PI to Sale Order?", "PI को सेल ऑर्डर में बदलें?")) },
            text = {
                Text(
                    bi(
                        "Create a new Sale Order from ${target.orderNumber} (${target.partyName})? The PI stays separate and can be permanently deleted anytime without deleting the order.",
                        "क्या ${target.orderNumber} (${target.partyName}) से नया सेल ऑर्डर बनाना है? PI अलग से रहेगा और बाद में ऑर्डर हटाए बिना केवल PI हमेशा के लिए डिलीट किया जा सकेगा।"
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        piToConvert = null
                        onConvertPiToOrder(target)
                    },
                    modifier = Modifier.testTag("pi_confirm_convert_button")
                ) {
                    Text(bi("Convert", "बदलें"))
                }
            },
            dismissButton = {
                TextButton(onClick = { piToConvert = null }) {
                    Text(bi("Cancel", "रद्द करें"))
                }
            }
        )
    }

    piToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { piToDelete = null },
            title = { Text(bi("Permanently Delete PI?", "PI हमेशा के लिए हटाएँ?")) },
            text = {
                Text(
                    bi(
                        "Permanently delete ${target.orderNumber} (${target.partyName})? Only this PI will be deleted — any Sale Order created from it will NOT be deleted.",
                        "क्या ${target.orderNumber} (${target.partyName}) को हमेशा के लिए हटाना है? केवल यही PI हटेगा — इससे बना हुआ ऑर्डर डिलीट नहीं होगा।"
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        piToDelete = null
                        onDeletePi(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.danger),
                    modifier = Modifier.testTag("pi_confirm_delete_button")
                ) {
                    Text(bi("Delete", "हटाएँ"))
                }
            },
            dismissButton = {
                TextButton(onClick = { piToDelete = null }) {
                    Text(bi("Cancel", "रद्द करें"))
                }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (canCreatePi) {
                ExtendedFloatingActionButton(
                    onClick = onCreatePi,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = {
                        Text(
                            text = bi("New PI", "नया PI"),
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    containerColor = semantic.purchase,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("pi_add_fab")
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("pi_lazy_column"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // PI Total Summary Banner
            item(key = "pi_summary_banner") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val theme = LocalAppThemePreset.current
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = if (semantic.isDark) {
                                        listOf(theme.darkHeroStart, theme.darkHeroMid, theme.darkHeroEnd)
                                    } else {
                                        listOf(theme.lightHeroStart, theme.lightHeroMid, theme.lightHeroEnd)
                                    }
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.White.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ShoppingBag,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = bi("Proforma Invoice (PI)", "प्रोफॉर्मा इनवॉइस (PI)"),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = bi("${allPis.size} PI records", "${allPis.size} PI रिकॉर्ड"),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White.copy(alpha = 0.88f)
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = bi("PI Total", "कुल PI राशि"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                    Text(
                                        text = BdEntFormatter.formatInr(totalPiValue, showDecimals = false),
                                        style = MonoCurrencyLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Search bar
            item(key = "pi_search_bar") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(bi("Search PI #, party, item...", "PI #, पार्टी, आइटम खोजें..."))
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = null,
                            tint = semantic.purchase
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = bi("Clear", "साफ़ करें"))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = semantic.purchase,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pi_search_input")
                )
            }

            if (filteredPis.isEmpty()) {
                item(key = "pi_empty_state") {
                    EmptyStateCard(
                        icon = Icons.Filled.ShoppingBag,
                        title = if (allPis.isEmpty()) {
                            bi("No PI records yet", "अभी कोई PI नहीं है")
                        } else {
                            bi("No matching PI found", "कोई मिलता-जुलता PI नहीं मिला")
                        },
                        subtitle = if (allPis.isEmpty()) {
                            bi("Tap + New PI below to create a Proforma Invoice.", "नया PI बनाने के लिए नीचे + नया PI पर टैप करें।")
                        } else {
                            bi("Try another search term.", "कोई अन्य शब्द खोजें।")
                        },
                        ctaLabel = if (allPis.isEmpty() && canCreatePi) bi("+ New PI", "+ नया PI") else if (searchQuery.isNotBlank()) bi("Clear Search", "खोज हटाएँ") else null,
                        onCtaClick = if (allPis.isEmpty() && canCreatePi) onCreatePi else if (searchQuery.isNotBlank()) { { searchQuery = "" } } else null,
                        ctaTag = "pi_empty_cta"
                    )
                }
            } else {
                items(filteredPis, key = { it.id }) { pi ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.purchase.copy(alpha = 0.28f)),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onOpenPiSlip(pi) }
                            .testTag("pi_card_${pi.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = semantic.purchaseContainer
                                        ) {
                                            Text(
                                                text = pi.orderNumber,
                                                style = MonoCodeSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = semantic.purchase,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Text(
                                            text = BdEntFormatter.formatDate(pi.placedDateTimeMillis()),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = pi.partyName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val linkedOrders = linkedOrdersByPi[pi.orderNumber.trim().uppercase(Locale.ROOT)].orEmpty()
                                    if (linkedOrders.isNotEmpty()) {
                                        val latestOrderNo = linkedOrders.last().orderNumber
                                        Spacer(Modifier.height(4.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = semantic.successContainer
                                        ) {
                                            Text(
                                                text = bi("Order Placed: $latestOrderNo", "ऑर्डर बन गया: $latestOrderNo"),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = semantic.success,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    val locLabel = pi.resolvedLocationGroup()?.localizedLabel(lang)
                                        ?: pi.orderLocation.takeIf { it.isNotBlank() }
                                    if (!locLabel.isNullOrBlank()) {
                                        Text(
                                            text = locLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = BdEntFormatter.formatInr(pi.grandTotal, showDecimals = false),
                                        style = MonoCurrencyMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = semantic.purchase
                                    )
                                    Text(
                                        text = bi("${pi.items.size} items", "${pi.items.size} आइटम"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (canConvertPiToOrder) {
                                    FilledTonalButton(
                                        onClick = { piToConvert = pi },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pi_convert_${pi.id}")
                                    ) {
                                        Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = bi("To Order", "ऑर्डर बनाएँ"),
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onEditPi(pi) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("pi_edit_${pi.id}")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(bi("Edit", "बदलें"), style = MaterialTheme.typography.labelMedium)
                                }
                                val canDeleteThisPi = isMainAdmin ||
                                    (currentUserUid.isNotBlank() && pi.createdByUid == currentUserUid)
                                if (canDeleteThisPi) {
                                    IconButton(
                                        onClick = { piToDelete = pi },
                                        modifier = Modifier.testTag("pi_delete_${pi.id}")
                                    ) {
                                        Icon(
                                            Icons.Filled.DeleteOutline,
                                            contentDescription = bi("Delete PI", "PI हटाएँ"),
                                            tint = semantic.danger
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "pi_bottom_spacer") {
                Spacer(Modifier.height(104.dp))
            }
        }
    }
}
