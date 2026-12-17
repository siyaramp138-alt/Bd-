package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.AppLanguage
import com.example.data.BdEntFormatter
import com.example.data.CloudSyncState
import com.example.data.CloudSyncStatus
import com.example.data.EMPLOYEE_NEW_ITEMS_FOLDER
import com.example.data.ITEM_UNIT_PRESETS
import com.example.data.LocalAppLanguage
import com.example.data.PartyCityResolver
import com.example.data.LocalOnLanguageSelected
import com.example.data.OrderPhotoHelper
import com.example.data.OrderStatus
import com.example.data.Party
import com.example.data.PartyLedgerSummary
import com.example.data.PartyType
import com.example.data.PaymentMode
import com.example.data.Product
import com.example.data.bi
import com.example.data.biText
import com.example.data.localizedLabel
import com.example.ui.theme.LocalBdEntColors
import com.example.ui.theme.MonoCurrencyMedium
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LanguageSwitcherPill(
    onDarkBackground: Boolean = false,
    modifier: Modifier = Modifier
) {
    val currentLang = LocalAppLanguage.current
    val onSelect = LocalOnLanguageSelected.current
    val semantic = LocalBdEntColors.current
    val trackBg = if (onDarkBackground) Color.White.copy(alpha = 0.20f) else semantic.glassFillStrong
    val trackBorder = if (onDarkBackground) Color.White.copy(alpha = 0.42f) else semantic.glassBorderTop

    Surface(
        shape = RoundedCornerShape(50),
        color = trackBg,
        border = BorderStroke(1.dp, trackBorder),
        modifier = modifier.testTag("language_switcher_pill")
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            AppLanguage.entries.forEach { lang ->
                val selected = currentLang == lang
                val chipBg = when {
                    selected && onDarkBackground -> Color.White.copy(alpha = 0.94f)
                    selected -> IosPalette.SystemBlue
                    else -> Color.Transparent
                }
                val chipFg = when {
                    selected && onDarkBackground -> IosPalette.SystemBlueDark
                    selected -> Color.White
                    onDarkBackground -> Color.White.copy(alpha = 0.92f)
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    onClick = { onSelect(lang) },
                    shape = RoundedCornerShape(50),
                    color = chipBg,
                    modifier = Modifier.testTag("lang_pill_${lang.code}")
                ) {
                    Text(
                        text = lang.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = chipFg,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun LanguageSelectionCard(
    modifier: Modifier = Modifier
) {
    val currentLang = LocalAppLanguage.current
    val onSelect = LocalOnLanguageSelected.current

    IosGlassCard(
        shape = RoundedCornerShape(22.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("language_selection_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IosSquircleIconBadge(
                    icon = Icons.Filled.Translate,
                    contentDescription = null,
                    size = 40.dp,
                    topColor = IosPalette.SystemBlue,
                    bottomColor = IosPalette.SystemIndigo
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bi("App Language / ऐप की भाषा", "ऐप की भाषा / App Language"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = bi(
                            "Switch the app between English and Hindi anytime",
                            "ऐप को कभी भी इंग्लिश या हिन्दी में बदलें"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppLanguage.entries.forEach { lang ->
                    val selected = currentLang == lang
                    Surface(
                        onClick = { onSelect(lang) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("lang_option_${lang.code}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = lang.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (lang == AppLanguage.ENGLISH) "English UI" else "हिन्दी इंटरफ़ेस",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CloudSyncStatusPill(
    syncState: CloudSyncState,
    onDarkBackground: Boolean = false,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Hidden from UI as requested; cloud sync continues seamlessly in the background.
}

private data class CloudSyncPillStyle(
    val icon: ImageVector,
    val label: String,
    val accent: Color,
    val bg: Color,
    val border: Color
)

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.8.dp, contentColor.copy(alpha = 0.24f)),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun orderRecordAccentColor(isEstimate: Boolean, status: OrderStatus): Color {
    val semantic = LocalBdEntColors.current
    return if (isEstimate) {
        semantic.estimate
    } else {
        when (status) {
            OrderStatus.PENDING -> semantic.danger
            OrderStatus.DISPATCHED -> semantic.warning
            OrderStatus.DELIVERED -> semantic.success
            OrderStatus.NOT_STOCK -> IosPalette.SystemPurple
            OrderStatus.CANCELLED -> Color(0xFF475569)
        }
    }
}

@Composable
fun OrderStatusPill(status: OrderStatus, modifier: Modifier = Modifier) {
    val semantic = LocalBdEntColors.current
    val lang = LocalAppLanguage.current
    val (bg, fg) = when (status) {
        OrderStatus.PENDING -> semantic.dangerContainer to semantic.danger
        OrderStatus.DISPATCHED -> semantic.warningContainer to semantic.warning
        OrderStatus.DELIVERED -> semantic.successContainer to semantic.success
        OrderStatus.NOT_STOCK -> IosPalette.SystemPurple.copy(alpha = 0.16f) to IosPalette.SystemPurple
        OrderStatus.CANCELLED -> Color(0xFFE2E8F0) to Color(0xFF475569)
    }
    val text = if (lang == AppLanguage.HINDI) status.localizedLabel(lang) else status.label.uppercase()
    val infiniteTransition = rememberInfiniteTransition(label = "order_status_pill_blink_${status.name}")
    val blinkAlpha = infiniteTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 580, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pill_dot_alpha"
    ).value

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.28f + 0.42f * blinkAlpha)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(fg.copy(alpha = blinkAlpha))
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        if (actionLabel != null && onActionClick != null) {
            TextButton(
                onClick = onActionClick,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    ctaLabel: String? = null,
    onCtaClick: (() -> Unit)? = null,
    ctaTag: String? = null,
    modifier: Modifier = Modifier
) {
    IosGlassCard(
        shape = RoundedCornerShape(24.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IosSquircleIconBadge(
                icon = icon,
                contentDescription = null,
                size = 58.dp,
                topColor = IosPalette.SystemBlue,
                bottomColor = IosPalette.SystemTealDark
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (ctaLabel != null && onCtaClick != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onCtaClick,
                    shape = RoundedCornerShape(16.dp),
                    modifier = if (ctaTag != null) Modifier.testTag(ctaTag) else Modifier
                ) {
                    Text(ctaLabel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BdEntDatePickerDialog(
    initialMillis: Long,
    onDismiss: () -> Unit,
    onDateSelected: (Long) -> Unit
) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val selected = state.selectedDateMillis ?: initialMillis
                    onDateSelected(selected)
                }
            ) {
                Text(bi("Select", "चुनें"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(bi("Cancel", "रद्द करें")) }
        }
    ) {
        DatePicker(state = state)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PartyFormDialog(
    editingParty: Party?,
    existingParties: List<Party> = emptyList(),
    existingTransports: List<String> = emptyList(),
    existingCities: List<String> = emptyList(),
    initialCity: String = "",
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSelectExistingParty: ((Party) -> Unit)? = null,
    onSave: (
        existingId: String?,
        name: String,
        mobile: String,
        gstOrAddress: String,
        city: String,
        transportName: String,
        partyType: PartyType,
        openingBalance: Double
    ) -> Unit
) {
    var name by remember(editingParty) { mutableStateOf(editingParty?.name ?: "") }
    var mobile by remember(editingParty) { mutableStateOf(editingParty?.mobile ?: "") }
    var gstOrAddress by remember(editingParty) { mutableStateOf(editingParty?.gstOrAddress ?: "") }
    var city by remember(editingParty, initialCity) {
        val seed = editingParty?.city?.trim().orEmpty().ifBlank {
            initialCity.trim().takeUnless { it.equals(PartyCityResolver.OTHER_CITY, ignoreCase = true) }.orEmpty()
        }
        mutableStateOf(seed)
    }
    var cityManuallyEdited by remember(editingParty, initialCity) {
        mutableStateOf(
            !editingParty?.city.isNullOrBlank() ||
                (initialCity.isNotBlank() && !initialCity.equals(PartyCityResolver.OTHER_CITY, ignoreCase = true))
        )
    }
    var transportName by remember(editingParty) { mutableStateOf(editingParty?.transportName ?: "") }
    var partyType by remember(editingParty) { mutableStateOf(editingParty?.resolvedType() ?: PartyType.CUSTOMER) }
    var openingBalanceText by remember(editingParty) {
        mutableStateOf(
            if (editingParty != null && editingParty.openingBalance != 0.0) {
                editingParty.openingBalance.toString()
            } else {
                ""
            }
        )
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val autoDetectedCity = remember(gstOrAddress, name, transportName) {
        PartyCityResolver.detectCity(
            address = gstOrAddress,
            partyName = name,
            transportName = transportName
        )
    }

    LaunchedEffect(autoDetectedCity, cityManuallyEdited) {
        if (!cityManuallyEdited && autoDetectedCity.isNotBlank()) {
            city = autoDetectedCity
        }
    }

    val matchingExistingParties = remember(existingParties, name, mobile, editingParty?.id) {
        val nameQ = name.trim().lowercase()
        val mobileQ = mobile.trim().lowercase()
        if (nameQ.isEmpty() && mobileQ.isEmpty()) {
            emptyList()
        } else {
            existingParties.filter { p ->
                p.id != editingParty?.id && (
                    (nameQ.isNotEmpty() && (
                        p.name.lowercase().contains(nameQ) ||
                            p.city.lowercase().contains(nameQ) ||
                            p.transportName.lowercase().contains(nameQ) ||
                            p.gstOrAddress.lowercase().contains(nameQ)
                        )) ||
                        (mobileQ.isNotEmpty() && p.mobile.lowercase().contains(mobileQ))
                    )
            }.take(4)
        }
    }

    val citySuggestions = remember(existingCities) {
        (existingCities + listOf("Indore", "Pithampur", "Dewas", "Ujjain", "Bhopal", "Ratlam", "Dhar", "Khandwa"))
            .map { PartyCityResolver.normalizeCity(it) }
            .filter { it.isNotEmpty() && !it.equals(PartyCityResolver.OTHER_CITY, ignoreCase = true) }
            .distinctBy { it.lowercase() }
            .take(10)
    }

    val transportSuggestions = remember(existingTransports) {
        existingTransports
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .take(8)
    }

    val lang = LocalAppLanguage.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (editingParty == null) bi("Add New Party", "नई पार्टी जोड़ें") else bi("Edit Party", "पार्टी संपादित करें"),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; validationError = null },
                    label = { Text(bi("Party / Company Name *", "पार्टी / कंपनी का नाम *")) },
                    placeholder = { Text(bi("Type to create or search existing party...", "नई पार्टी लिखें या पुरानी खोजें...")) },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (name.isNotEmpty()) {
                            IconButton(onClick = { name = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = bi("Clear party name", "नाम साफ़ करें"))
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("party_name_input")
                )

                // Live matching existing parties preview (search during party creation)
                if (matchingExistingParties.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("party_existing_matches_box")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (onSelectExistingParty != null) {
                                    bi(
                                        "Existing party match (${matchingExistingParties.size}) — tap to select:",
                                        "मौजूदा पार्टी मिली (${matchingExistingParties.size}) — चुनने के लिए टैप करें:"
                                    )
                                } else {
                                    bi(
                                        "Already in Party list (${matchingExistingParties.size}):",
                                        "पार्टी लिस्ट में पहले से है (${matchingExistingParties.size}):"
                                    )
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            matchingExistingParties.forEach { matched ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (onSelectExistingParty != null) {
                                                Modifier.clickable { onSelectExistingParty(matched) }
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .testTag("party_existing_match_${matched.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = matched.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val meta = listOfNotNull(
                                            matched.mobile.takeIf { it.isNotBlank() },
                                            matched.transportName.takeIf { it.isNotBlank() }?.let { "${biText(lang, "Transport", "ट्रांसपोर्ट")}: $it" }
                                        ).joinToString(" • ")
                                        if (meta.isNotBlank()) {
                                            Text(
                                                text = meta,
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

                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it.take(20) },
                    label = { Text(bi("Mobile / WhatsApp Number", "मोबाइल / व्हाट्सऐप नंबर")) },
                    placeholder = { Text("e.g. 9876543210") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("party_mobile_input")
                )
                OutlinedTextField(
                    value = gstOrAddress,
                    onValueChange = { gstOrAddress = it.take(300) },
                    label = { Text(bi("GSTIN / Billing Address", "GSTIN / बिलिंग पता")) },
                    placeholder = { Text(bi("e.g. New Siyaganj, Indore 452007", "जैसे नया सियागंज, इंदौर 452007")) },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("party_gst_input")
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = {
                            city = it.take(60)
                            cityManuallyEdited = it.isNotBlank()
                        },
                        label = {
                            Text(
                                if (!cityManuallyEdited && autoDetectedCity.isNotBlank()) {
                                    bi("City (Auto-detected)", "शहर (ऑटो-डिटेक्टेड)")
                                } else {
                                    bi("City (Auto-defined from Address)", "शहर (पते से ऑटो-डिफाइन)")
                                }
                            )
                        },
                        placeholder = { Text(bi("e.g. Indore, Ujjain, Dewas, Bhopal", "जैसे इंदौर, उज्जैन, देवास, भोपाल")) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.LocationCity,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingIcon = {
                            if (city.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        city = ""
                                        cityManuallyEdited = false
                                    }
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = bi("Clear city", "शहर साफ़ करें"))
                                }
                            }
                        },
                        supportingText = {
                            val hint = if (autoDetectedCity.isNotBlank() && !cityManuallyEdited) {
                                bi("Auto-defined from address/name: $autoDetectedCity", "पते/नाम से ऑटो-डिफाइन: $autoDetectedCity")
                            } else {
                                bi("Type city or leave blank to auto-detect from address", "शहर लिखें या पते से ऑटो-डिफाइन होने दें")
                            }
                            Text(hint, style = MaterialTheme.typography.labelSmall)
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("party_city_input")
                    )
                    if (citySuggestions.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(citySuggestions) { suggestion ->
                                FilterChip(
                                    selected = city.trim().equals(suggestion, ignoreCase = true),
                                    onClick = {
                                        city = suggestion
                                        cityManuallyEdited = true
                                    },
                                    label = { Text(suggestion, maxLines = 1) }
                                )
                            }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = transportName,
                        onValueChange = { transportName = it.take(120) },
                        label = { Text(bi("Transport Name (Optional)", "ट्रांसपोर्ट का नाम (वैकल्पिक)")) },
                        placeholder = { Text(bi("e.g. VRL Logistics, Malwa Roadlines", "जैसे VRL लॉजिस्टिक्स, मालवा रोडलाइंस")) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.LocalShipping,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingIcon = {
                            if (transportName.isNotEmpty()) {
                                IconButton(onClick = { transportName = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = bi("Clear transport", "ट्रांसपोर्ट साफ़ करें"))
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("party_transport_input")
                    )
                    if (transportSuggestions.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(transportSuggestions) { suggestion ->
                                FilterChip(
                                    selected = transportName.trim().equals(suggestion, ignoreCase = true),
                                    onClick = { transportName = suggestion },
                                    label = { Text(suggestion, maxLines = 1) }
                                )
                            }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = bi("Party Type", "पार्टी का प्रकार"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PartyType.entries.forEach { type ->
                            FilterChip(
                                selected = partyType == type,
                                onClick = { partyType = type },
                                label = { Text(type.localizedLabel(lang)) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = openingBalanceText,
                    onValueChange = { openingBalanceText = it },
                    label = { Text(bi("Opening Balance (₹ Receivable)", "ओपनिंग बैलेंस (₹ बकाया)")) },
                    placeholder = { Text("0.00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("party_opening_balance_input")
                )
                if (validationError != null) {
                    Text(
                        text = validationError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                modifier = Modifier.testTag("save_party_button"),
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        validationError = biText(lang, "Please enter the party name.", "कृपया पार्टी का नाम दर्ज करें।")
                        return@Button
                    }
                    val balance = openingBalanceText.trim().toDoubleOrNull()
                    if (openingBalanceText.isNotBlank() && balance == null) {
                        validationError = biText(lang, "Enter a valid number for opening balance.", "ओपनिंग बैलेंस के लिए सही संख्या दर्ज करें।")
                        return@Button
                    }
                    val finalCity = PartyCityResolver.normalizeCity(city).ifBlank {
                        autoDetectedCity
                    }
                    onSave(
                        editingParty?.id,
                        trimmed,
                        mobile.trim(),
                        gstOrAddress.trim(),
                        finalCity,
                        transportName.trim(),
                        partyType,
                        balance ?: 0.0
                    )
                }
            ) {
                Text(if (editingParty == null) bi("Save Party", "पार्टी सहेजें") else bi("Update", "अपडेट करें"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(bi("Cancel", "रद्द करें")) }
        }
    )
}

@Composable
fun ProductPhotoThumbnail(
    photoBase64: String,
    productName: String,
    size: Dp = 56.dp,
    category: String = "",
    onClick: (() -> Unit)? = null
) {
    IosProductIcon(
        photoBase64 = photoBase64,
        productName = productName,
        category = category,
        size = size,
        onClick = onClick
    )
}

@Composable
fun FullScreenProductPhotoDialog(
    photoBase64: String,
    title: String,
    onDismiss: () -> Unit
) {
    val imageBitmap = remember(photoBase64) {
        OrderPhotoHelper.decodeBase64ToBitmap(photoBase64)?.asImageBitmap()
    }
    if (imageBitmap == null) {
        onDismiss()
        return
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color.Black.copy(alpha = 0.94f),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = bi("Full photo of $title", "$title की पूरी फ़ोटो"),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 64.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_product_photo_preview")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = bi("Close photo", "फ़ोटो बंद करें"),
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductFormDialog(
    editingProduct: Product?,
    existingGroups: List<String> = emptyList(),
    existingSubGroupsByGroup: Map<String, List<String>> = emptyMap(),
    allExistingSubGroups: List<String> = emptyList(),
    initialCategory: String = "",
    initialSubGroup: String = "",
    isAdmin: Boolean = false,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        name: String,
        sku: String,
        unit: String,
        category: String,
        subGroup: String,
        location: String,
        purchaseRate: Double,
        sellingRate: Double,
        gstPercent: Double,
        stockQty: Double,
        minAlertLevel: Double,
        description: String,
        photoBase64: String
    ) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val unitPresets = remember(editingProduct) {
        val current = editingProduct?.unit?.trim().orEmpty()
        if (current.isNotEmpty() && ITEM_UNIT_PRESETS.none { it.equals(current, ignoreCase = true) }) {
            ITEM_UNIT_PRESETS + current
        } else {
            ITEM_UNIT_PRESETS
        }
    }
    val groupPresets = remember(existingGroups, editingProduct, initialCategory) {
        (existingGroups + listOfNotNull(editingProduct?.category, initialCategory.takeIf { it.isNotBlank() }))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
            .take(12)
    }
    val gstSlabs = remember { listOf(0, 5, 12, 18, 28) }
    var name by remember(editingProduct) { mutableStateOf(editingProduct?.name ?: "") }
    var itemGroup by remember(editingProduct, initialCategory, isAdmin) {
        mutableStateOf(
            when {
                editingProduct != null -> editingProduct.category
                else -> EMPLOYEE_NEW_ITEMS_FOLDER
            }
        )
    }
    var itemSubGroup by remember(editingProduct, initialSubGroup) {
        mutableStateOf(editingProduct?.subGroup ?: initialSubGroup)
    }
    val subGroupPresets = remember(itemGroup, existingSubGroupsByGroup, allExistingSubGroups, editingProduct, initialSubGroup) {
        val groupKey = itemGroup.trim().lowercase()
        val scoped = existingSubGroupsByGroup.entries
            .firstOrNull { it.key.equals(groupKey, ignoreCase = true) }
            ?.value
            .orEmpty()
        val source = if (scoped.isNotEmpty()) scoped else allExistingSubGroups
        (source + listOfNotNull(editingProduct?.subGroup, initialSubGroup.takeIf { it.isNotBlank() }))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
            .take(12)
    }
    var unit by remember(editingProduct) { mutableStateOf(editingProduct?.unit ?: "Pcs") }
    var sellingRateText by remember(editingProduct) {
        mutableStateOf(editingProduct?.sellingRate?.let { if (it > 0.0) it.toString() else "" } ?: "")
    }
    var gstPercentText by remember(editingProduct) {
        mutableStateOf(
            editingProduct?.gstPercent?.takeIf { it > 0.0 }?.let { BdEntFormatter.formatQty(it) } ?: ""
        )
    }
    var description by remember(editingProduct) { mutableStateOf(editingProduct?.description ?: "") }
    val photoBase64 = editingProduct?.photoBase64 ?: ""

    val parsedGst = (gstPercentText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
    val lang = LocalAppLanguage.current
    val isEmployeeNewItem = editingProduct == null || (!isAdmin && com.example.data.isEmployeeNewItemFolder(editingProduct.category))
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (editingProduct == null) bi("Add Item", "आइटम जोड़ें") else bi("Edit Item", "आइटम संपादित करें"),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; validationError = null },
                    label = { Text(bi("Item Name *", "आइटम का नाम *")) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("product_name_input")
                )
                if (isEmployeeNewItem) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_employee_new_folder_note")
                    ) {
                        Text(
                            text = bi(
                                "Every newly created item is saved in the \"$EMPLOYEE_NEW_ITEMS_FOLDER\" folder at the top of Items Catalog. Main Admin or Admin can move it to any main folder anytime.",
                                "हर नया आइटम अपने आप आइटम लिस्ट के सबसे ऊपर \"$EMPLOYEE_NEW_ITEMS_FOLDER\" फ़ोल्डर में सेव होगा। मेन एडमिन या एडमिन इसे किसी भी मेन फ़ोल्डर में डाल सकते हैं।"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = if (isEmployeeNewItem) EMPLOYEE_NEW_ITEMS_FOLDER else itemGroup,
                        onValueChange = { if (!isEmployeeNewItem) { itemGroup = it.take(240); validationError = null } },
                        readOnly = isEmployeeNewItem,
                        label = {
                            Text(
                                if (isEmployeeNewItem) {
                                    bi("Item Folder (Auto)", "आइटम फ़ोल्डर (ऑटो)")
                                } else {
                                    bi("Item Group (Optional)", "आइटम ग्रुप (वैकल्पिक)")
                                }
                            )
                        },
                        placeholder = { Text(bi("e.g. Hardware, Plumbing, Electrical", "जैसे: हार्डवेयर, प्लंबिंग, इलेक्ट्रिकल")) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_group_input")
                    )
                    if (!isEmployeeNewItem && groupPresets.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            groupPresets.forEach { preset ->
                                FilterChip(
                                    selected = itemGroup.trim().equals(preset, ignoreCase = true),
                                    onClick = { itemGroup = preset },
                                    label = { Text(preset, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag("group_chip_${preset.lowercase()}")
                                )
                            }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = itemSubGroup,
                        onValueChange = { itemSubGroup = it.take(60); validationError = null },
                        label = { Text(bi("Item Sub Group (Optional)", "आइटम सब-ग्रुप (वैकल्पिक)")) },
                        placeholder = { Text(bi("e.g. PVC, CPVC, Heavy Duty, 1 Inch", "जैसे: PVC, CPVC, हेवी ड्यूटी")) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_subgroup_input")
                    )
                    if (subGroupPresets.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            subGroupPresets.forEach { preset ->
                                FilterChip(
                                    selected = itemSubGroup.trim().equals(preset, ignoreCase = true),
                                    onClick = { itemSubGroup = preset },
                                    label = { Text(preset, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag("subgroup_chip_${preset.lowercase()}")
                                )
                            }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = bi("Unit", "इकाई (यूनिट)"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        unitPresets.forEach { preset ->
                            FilterChip(
                                selected = unit.equals(preset, ignoreCase = true),
                                onClick = { unit = preset },
                                label = { Text(preset) },
                                modifier = Modifier.testTag("unit_chip_${preset.lowercase()}")
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = sellingRateText,
                    onValueChange = { sellingRateText = it; validationError = null },
                    label = { Text(bi("Selling Rate (₹) *", "बिक्री दर (₹) *")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("product_selling_rate_input")
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = bi("Default GST % (Optional)", "डिफ़ॉल्ट GST % (वैकल्पिक)"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        gstSlabs.forEach { slab ->
                            val selected = (slab == 0 && parsedGst == 0.0) ||
                                (slab > 0 && kotlin.math.abs(parsedGst - slab.toDouble()) < 0.001)
                            FilterChip(
                                selected = selected,
                                onClick = { gstPercentText = if (slab == 0) "" else slab.toString() },
                                label = { Text("$slab%") },
                                modifier = Modifier.testTag("product_gst_chip_$slab")
                            )
                        }
                    }
                    OutlinedTextField(
                        value = gstPercentText,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() || it == '.' }
                            val p = filtered.toDoubleOrNull()
                            if (filtered.isEmpty() || (p != null && p in 0.0..100.0)) {
                                gstPercentText = filtered.take(6)
                                validationError = null
                            }
                        },
                        label = { Text(bi("GST Rate (%)", "GST दर (%)")) },
                        placeholder = { Text("0") },
                        suffix = { Text("%") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_gst_input")
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = bi("Item Description (Manual)", "आइटम विवरण (मैनुअल)"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(500); validationError = null },
                        placeholder = {
                            Text(
                                bi(
                                    "Enter description manually (optional)...",
                                    "आइटम विवरण मैनुअल लिखें (वैकल्पिक)..."
                                )
                            )
                        },
                        minLines = 2,
                        maxLines = 4,
                        supportingText = {
                            Text("${description.length}/500")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_description_input")
                    )
                }
                if (validationError != null) {
                    Text(
                        text = validationError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                modifier = Modifier.testTag("save_product_button"),
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        validationError = biText(lang, "Please enter the item name.", "कृपया आइटम का नाम दर्ज करें।")
                        return@Button
                    }
                    val selling = sellingRateText.trim().toDoubleOrNull()
                    if (selling == null || selling < 0.0) {
                        validationError = biText(lang, "Enter a valid selling rate (₹).", "कृपया सही बिक्री दर (₹) दर्ज करें।")
                        return@Button
                    }
                    val finalGroup = if (isEmployeeNewItem) {
                        EMPLOYEE_NEW_ITEMS_FOLDER
                    } else {
                        com.example.data.normalizeCatalogFolderPath(itemGroup)
                    }
                    onSave(
                        editingProduct?.id,
                        trimmed,
                        editingProduct?.sku ?: "",
                        unit.trim().ifBlank { "Pcs" },
                        finalGroup,
                        itemSubGroup.trim().take(60),
                        editingProduct?.location ?: "",
                        editingProduct?.purchaseRate ?: 0.0,
                        selling,
                        parsedGst,
                        editingProduct?.stockQty ?: 0.0,
                        editingProduct?.minAlertLevel ?: 0.0,
                        description.trim().take(500),
                        photoBase64
                    )
                }
            ) {
                Text(if (editingProduct == null) bi("Save Item", "आइटम सहेजें") else bi("Update", "अपडेट करें"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(bi("Cancel", "रद्द करें")) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReceivePaymentDialog(
    partySummaries: List<PartyLedgerSummary>,
    initialPartyId: String?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onRecordPayment: (
        party: Party,
        amount: Double,
        mode: PaymentMode,
        dateMillis: Long,
        note: String
    ) -> Unit
) {
    val semantic = LocalBdEntColors.current
    val lang = LocalAppLanguage.current
    var selectedSummary by remember(partySummaries, initialPartyId) {
        mutableStateOf(
            partySummaries.firstOrNull { it.party.id == initialPartyId }
                ?: partySummaries.firstOrNull { it.pendingDue > 0.01 }
                ?: partySummaries.firstOrNull()
        )
    }
    var partyMenuExpanded by remember { mutableStateOf(false) }
    var amountText by remember(selectedSummary?.party?.id) {
        mutableStateOf(
            selectedSummary?.pendingDue?.takeIf { it > 0.01 }?.let {
                String.format(java.util.Locale.US, "%.2f", it)
            } ?: ""
        )
    }
    var paymentMode by remember { mutableStateOf(PaymentMode.UPI) }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    if (showDatePicker) {
        BdEntDatePickerDialog(
            initialMillis = dateMillis,
            onDismiss = { showDatePicker = false },
            onDateSelected = {
                dateMillis = it
                showDatePicker = false
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = bi("Receive / Record Payment", "भुगतान प्राप्त / दर्ज करें"),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (partySummaries.isEmpty()) {
                    Text(
                        text = bi(
                            "Please add a Party first before recording a payment.",
                            "भुगतान दर्ज करने से पहले कृपया एक पार्टी जोड़ें।"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = selectedSummary?.party?.name ?: bi("Select Party", "पार्टी चुनें"),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(bi("Select Party *", "पार्टी चुनें *")) },
                            trailingIcon = {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = bi("Choose party", "पार्टी चुनें"))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { partyMenuExpanded = true }
                                .testTag("payment_party_selector")
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable { partyMenuExpanded = true }
                        )
                        DropdownMenu(
                            expanded = partyMenuExpanded,
                            onDismissRequest = { partyMenuExpanded = false }
                        ) {
                            partySummaries.forEach { summary ->
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(summary.party.name)
                                            Spacer(Modifier.width(12.dp))
                                            Text(
                                                text = BdEntFormatter.formatInr(summary.pendingDue),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (summary.pendingDue > 0.01) semantic.danger else semantic.success
                                            )
                                        }
                                    },
                                    onClick = {
                                        selectedSummary = summary
                                        partyMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    selectedSummary?.let { summary ->
                        Surface(
                            color = if (summary.pendingDue > 0.01) semantic.dangerContainer else semantic.successContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = bi("Current Pending Due", "वर्तमान बकाया राशि"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (summary.pendingDue > 0.01) semantic.danger else semantic.success
                                )
                                Text(
                                    text = BdEntFormatter.formatInr(summary.pendingDue),
                                    style = MonoCurrencyMedium,
                                    color = if (summary.pendingDue > 0.01) semantic.danger else semantic.success
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it; validationError = null },
                        label = { Text(bi("Amount Received (₹) *", "प्राप्त राशि (₹) *")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payment_amount_input")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = bi("Payment Mode", "भुगतान माध्यम"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PaymentMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = paymentMode == mode,
                                    onClick = { paymentMode = mode },
                                    label = { Text(mode.localizedLabel(lang)) }
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarToday,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("${bi("Date", "तारीख")}: ${BdEntFormatter.formatDate(dateMillis)}")
                    }

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(240) },
                        label = { Text(bi("Reference / UTR / Note (Optional)", "रेफरेंस / UTR / नोट (वैकल्पिक)")) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payment_note_input")
                    )

                    if (validationError != null) {
                        Text(
                            text = validationError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy && selectedSummary != null,
                modifier = Modifier.testTag("confirm_record_payment_button"),
                onClick = {
                    val target = selectedSummary?.party
                    val amt = amountText.trim().toDoubleOrNull()
                    if (target == null) {
                        validationError = biText(lang, "Select a party.", "कृपया पार्टी चुनें।")
                        return@Button
                    }
                    if (amt == null || amt <= 0.0) {
                        validationError = biText(lang, "Enter a payment amount greater than ₹0.", "₹0 से अधिक राशि दर्ज करें।")
                        return@Button
                    }
                    onRecordPayment(target, amt, paymentMode, dateMillis, note.trim())
                }
            ) {
                Text(bi("Record Payment", "भुगतान दर्ज करें"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(bi("Cancel", "रद्द करें")) }
        }
    )
}
