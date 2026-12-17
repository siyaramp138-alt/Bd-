package com.example.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LocalAppLanguage
import com.example.data.bi
import com.example.data.biText
import com.example.ui.theme.LocalBdEntColors

/**
 * Clean pill-shaped catalog search bar with voice mic button, circular options menu button,
 * and quick A-Z / Date & Time / Size search & sort controls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogSearchBar(
    filterState: CatalogFilterState,
    onFilterChange: (CatalogFilterState) -> Unit,
    placeholder: String,
    suggestedSizes: List<String>,
    testTagPrefix: String,
    viewControls: (@Composable () -> Unit)? = null,
    showOptionsButton: Boolean = true,
    showFilterChips: Boolean = true,
    customTrailingButton: (@Composable () -> Unit)? = null,
    onVoiceUnavailable: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var showOptionsMenu by remember { mutableStateOf(false) }
    var showDateFilterDialog by remember { mutableStateOf(false) }
    var showDatePickerDialog by remember { mutableStateOf(false) }
    var showSizeSearchPanel by remember { mutableStateOf(false) }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                onFilterChange(filterState.copy(query = spoken))
            }
        }
    }

    fun launchVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, placeholder)
        }
        runCatching { voiceLauncher.launch(intent) }.onFailure {
            onVoiceUnavailable(
                biText(
                    lang,
                    "Voice search is not available on this device",
                    "इस डिवाइस पर वॉइस सर्च उपलब्ध नहीं है"
                )
            )
        }
    }

    val isAlphaDesc = filterState.sortMode == CatalogSortMode.NAME_DESC
    val isAlphaActive = filterState.sortMode == CatalogSortMode.NAME_ASC || filterState.sortMode == CatalogSortMode.NAME_DESC
    val isDateActive = filterState.dateRange != CatalogDateRange.ALL ||
        filterState.sortMode == CatalogSortMode.DATE_DESC ||
        filterState.sortMode == CatalogSortMode.DATE_ASC
    val isSizeActive = filterState.sizeQuery.isNotBlank() ||
        filterState.sortMode == CatalogSortMode.SIZE_ASC ||
        filterState.sortMode == CatalogSortMode.SIZE_DESC

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top iOS Spotlight Liquid Glass Pill Search Row + Circular Glass Options Button
        val semantic = LocalBdEntColors.current
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = semantic.glassFillStrong,
                border = iosGlassBorderStroke(
                    width = 1.1.dp,
                    accentColor = if (filterState.query.isNotBlank()) IosPalette.SystemBlue else null
                ),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (filterState.query.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = filterState.query,
                            onValueChange = { onFilterChange(filterState.copy(query = it)) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("${testTagPrefix}_search_input")
                        )
                    }
                    if (filterState.query.isNotEmpty()) {
                        IconButton(
                            onClick = { onFilterChange(filterState.copy(query = "")) },
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("${testTagPrefix}_search_clear")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = bi("Clear search", "खोज साफ़ करें"),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = ::launchVoiceSearch,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("${testTagPrefix}_voice_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = bi("Voice search", "बोलकर खोजें"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Circular Glass More / Sort & Filter Options Button
            if (showOptionsButton) {
            Box {
                Surface(
                    onClick = { showOptionsMenu = true },
                    shape = CircleShape,
                    color = if (filterState.hasAnyCustomState) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        semantic.glassFillStrong
                    },
                    border = iosGlassBorderStroke(
                        width = 1.1.dp,
                        accentColor = if (filterState.hasAnyCustomState) IosPalette.SystemBlue else null
                    ),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("${testTagPrefix}_options_menu_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.MoreHoriz,
                            contentDescription = bi("Sort & filter options", "सॉर्ट और फ़िल्टर विकल्प"),
                            tint = if (filterState.hasAnyCustomState) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.size(22.dp)
                        )
                        if (filterState.hasAnyCustomState) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .size(7.dp)
                                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                            )
                        }
                    }
                }

                DropdownMenu(
                    expanded = showOptionsMenu,
                    onDismissRequest = { showOptionsMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(bi("Sort A → Z", "A → Z क्रम")) },
                        leadingIcon = { Icon(Icons.Filled.SortByAlpha, contentDescription = null) },
                        trailingIcon = if (filterState.sortMode == CatalogSortMode.NAME_ASC) {
                            { Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                        } else null,
                        onClick = {
                            onFilterChange(filterState.copy(sortMode = CatalogSortMode.NAME_ASC))
                            showOptionsMenu = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(bi("Sort Z → A", "Z → A क्रम")) },
                        leadingIcon = { Icon(Icons.Filled.SortByAlpha, contentDescription = null) },
                        trailingIcon = if (filterState.sortMode == CatalogSortMode.NAME_DESC) {
                            { Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                        } else null,
                        onClick = {
                            onFilterChange(filterState.copy(sortMode = CatalogSortMode.NAME_DESC))
                            showOptionsMenu = false
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(bi("Date & Time: Newest First", "तारीख व समय: सबसे नए पहले")) },
                        leadingIcon = { Icon(Icons.Filled.Schedule, contentDescription = null) },
                        trailingIcon = if (filterState.sortMode == CatalogSortMode.DATE_DESC) {
                            { Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                        } else null,
                        onClick = {
                            onFilterChange(filterState.copy(sortMode = CatalogSortMode.DATE_DESC))
                            showOptionsMenu = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(bi("Date & Time: Oldest First", "तारीख व समय: सबसे पुराने पहले")) },
                        leadingIcon = { Icon(Icons.Filled.Schedule, contentDescription = null) },
                        trailingIcon = if (filterState.sortMode == CatalogSortMode.DATE_ASC) {
                            { Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                        } else null,
                        onClick = {
                            onFilterChange(filterState.copy(sortMode = CatalogSortMode.DATE_ASC))
                            showOptionsMenu = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(bi("Filter by Date / Pick Day...", "तारीख चुनकर खोजें...")) },
                        leadingIcon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null) },
                        onClick = {
                            showOptionsMenu = false
                            showDateFilterDialog = true
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(bi("Size: Small → Big", "साइज: छोटे से बड़ा")) },
                        leadingIcon = { Icon(Icons.Filled.Straighten, contentDescription = null) },
                        trailingIcon = if (filterState.sortMode == CatalogSortMode.SIZE_ASC) {
                            { Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                        } else null,
                        onClick = {
                            onFilterChange(filterState.copy(sortMode = CatalogSortMode.SIZE_ASC))
                            showSizeSearchPanel = true
                            showOptionsMenu = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(bi("Size: Big → Small", "साइज: बड़े से छोटा")) },
                        leadingIcon = { Icon(Icons.Filled.Straighten, contentDescription = null) },
                        trailingIcon = if (filterState.sortMode == CatalogSortMode.SIZE_DESC) {
                            { Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                        } else null,
                        onClick = {
                            onFilterChange(filterState.copy(sortMode = CatalogSortMode.SIZE_DESC))
                            showSizeSearchPanel = true
                            showOptionsMenu = false
                        }
                    )
                    if (filterState.hasAnyCustomState) {
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(bi("Reset All Filters", "सभी फ़िल्टर रीसेट करें")) },
                            leadingIcon = { Icon(Icons.Filled.RestartAlt, contentDescription = null) },
                            onClick = {
                                onFilterChange(CatalogFilterState())
                                showSizeSearchPanel = false
                                showOptionsMenu = false
                            }
                        )
                    }
                }
            }
            }
            customTrailingButton?.invoke()
        }

        // Quick Filter & Sort Chips Row: View ▾ | A-Z / Z-A | Date & Time | Size | Reset
        if (showFilterChips) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (viewControls != null) {
                viewControls()
            }
            FilterChip(
                selected = isAlphaActive,
                onClick = {
                    val nextMode = if (filterState.sortMode == CatalogSortMode.NAME_ASC) {
                        CatalogSortMode.NAME_DESC
                    } else {
                        CatalogSortMode.NAME_ASC
                    }
                    onFilterChange(filterState.copy(sortMode = nextMode))
                },
                leadingIcon = {
                    Icon(Icons.Filled.SortByAlpha, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = {
                    Text(if (isAlphaDesc) "Z → A" else "A → Z")
                },
                modifier = Modifier.testTag("${testTagPrefix}_chip_alpha")
            )

            val dateChipLabel = when (filterState.dateRange) {
                CatalogDateRange.TODAY -> bi("Today", "आज")
                CatalogDateRange.LAST_7_DAYS -> bi("7 Days", "7 दिन")
                CatalogDateRange.THIS_MONTH -> bi("This Month", "इस महीने")
                CatalogDateRange.CUSTOM_DAY -> CatalogFilterEngine.formatShortDate(filterState.customDateMillis)
                    .ifBlank { bi("Date", "तारीख") }
                CatalogDateRange.ALL -> when (filterState.sortMode) {
                    CatalogSortMode.DATE_DESC -> bi("Newest", "नए पहले")
                    CatalogSortMode.DATE_ASC -> bi("Oldest", "पुराने पहले")
                    else -> bi("Date & Time", "तारीख व समय")
                }
            }
            FilterChip(
                selected = isDateActive,
                onClick = { showDateFilterDialog = true },
                leadingIcon = {
                    Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text(dateChipLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("${testTagPrefix}_chip_date")
            )

            val sizeChipLabel = when {
                filterState.sizeQuery.isNotBlank() -> bi("Size: ${filterState.sizeQuery}", "साइज: ${filterState.sizeQuery}")
                filterState.sortMode == CatalogSortMode.SIZE_ASC -> bi("Size ↑", "साइज ↑")
                filterState.sortMode == CatalogSortMode.SIZE_DESC -> bi("Size ↓", "साइज ↓")
                else -> bi("Size", "साइज")
            }
            FilterChip(
                selected = isSizeActive || showSizeSearchPanel,
                onClick = { showSizeSearchPanel = !showSizeSearchPanel },
                leadingIcon = {
                    Icon(Icons.Filled.Straighten, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text(sizeChipLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("${testTagPrefix}_chip_size")
            )

            if (filterState.hasAnyCustomState) {
                FilterChip(
                    selected = false,
                    onClick = {
                        onFilterChange(CatalogFilterState())
                        showSizeSearchPanel = false
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(bi("Reset", "रीसेट")) },
                    modifier = Modifier.testTag("${testTagPrefix}_chip_reset")
                )
            }
        }
        }

        // Expandable Size Search & Quick Size Chips Panel
        AnimatedVisibility(visible = showFilterChips && (showSizeSearchPanel || filterState.sizeQuery.isNotBlank())) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = filterState.sizeQuery,
                        onValueChange = { onFilterChange(filterState.copy(sizeQuery = it)) },
                        placeholder = {
                            Text(
                                bi("Search size (e.g. 500gm, 1kg, 100ml, 6 inch)...", "साइज खोजें (जैसे 500gm, 1kg, 100ml, 6 inch)..."),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = { Icon(Icons.Filled.Straighten, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (filterState.sizeQuery.isNotBlank()) {
                                IconButton(onClick = { onFilterChange(filterState.copy(sizeQuery = "")) }) {
                                    Icon(Icons.Filled.Close, contentDescription = bi("Clear size", "साइज साफ़ करें"))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${testTagPrefix}_size_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = filterState.sortMode == CatalogSortMode.SIZE_ASC,
                            onClick = {
                                onFilterChange(
                                    filterState.copy(
                                        sortMode = if (filterState.sortMode == CatalogSortMode.SIZE_ASC) {
                                            CatalogSortMode.NAME_ASC
                                        } else {
                                            CatalogSortMode.SIZE_ASC
                                        }
                                    )
                                )
                            },
                            label = { Text(bi("Small → Big", "छोटे से बड़ा")) }
                        )
                        FilterChip(
                            selected = filterState.sortMode == CatalogSortMode.SIZE_DESC,
                            onClick = {
                                onFilterChange(
                                    filterState.copy(
                                        sortMode = if (filterState.sortMode == CatalogSortMode.SIZE_DESC) {
                                            CatalogSortMode.NAME_ASC
                                        } else {
                                            CatalogSortMode.SIZE_DESC
                                        }
                                    )
                                )
                            },
                            label = { Text(bi("Big → Small", "बड़े से छोटा")) }
                        )
                        suggestedSizes.forEach { sizeToken ->
                            val selected = filterState.sizeQuery.equals(sizeToken, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onFilterChange(
                                        filterState.copy(sizeQuery = if (selected) "" else sizeToken)
                                    )
                                },
                                label = { Text(sizeToken) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Date & Time Filter + Sort Dialog
    if (showDateFilterDialog) {
        AlertDialog(
            onDismissRequest = { showDateFilterDialog = false },
            title = {
                Text(
                    text = bi("Date & Time Search / Sort", "तारीख व समय से खोजें / क्रमबद्ध करें"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = bi("Sort by Date & Time", "तारीख व समय क्रम"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = filterState.sortMode == CatalogSortMode.DATE_DESC,
                            onClick = { onFilterChange(filterState.copy(sortMode = CatalogSortMode.DATE_DESC)) },
                            label = { Text(bi("Newest First", "सबसे नए")) }
                        )
                        FilterChip(
                            selected = filterState.sortMode == CatalogSortMode.DATE_ASC,
                            onClick = { onFilterChange(filterState.copy(sortMode = CatalogSortMode.DATE_ASC)) },
                            label = { Text(bi("Oldest First", "सबसे पुराने")) }
                        )
                    }

                    HorizontalDivider()
                    Text(
                        text = bi("Filter by Date", "तारीख फ़िल्टर"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = filterState.dateRange == CatalogDateRange.ALL,
                            onClick = {
                                onFilterChange(filterState.copy(dateRange = CatalogDateRange.ALL, customDateMillis = null))
                            },
                            label = { Text(bi("All Dates", "सभी तारीख")) }
                        )
                        FilterChip(
                            selected = filterState.dateRange == CatalogDateRange.TODAY,
                            onClick = {
                                onFilterChange(filterState.copy(dateRange = CatalogDateRange.TODAY, customDateMillis = null))
                            },
                            label = { Text(bi("Today", "आज")) }
                        )
                        FilterChip(
                            selected = filterState.dateRange == CatalogDateRange.LAST_7_DAYS,
                            onClick = {
                                onFilterChange(filterState.copy(dateRange = CatalogDateRange.LAST_7_DAYS, customDateMillis = null))
                            },
                            label = { Text(bi("Last 7 Days", "पिछले 7 दिन")) }
                        )
                        FilterChip(
                            selected = filterState.dateRange == CatalogDateRange.THIS_MONTH,
                            onClick = {
                                onFilterChange(filterState.copy(dateRange = CatalogDateRange.THIS_MONTH, customDateMillis = null))
                            },
                            label = { Text(bi("This Month", "इस महीने")) }
                        )
                    }

                    Surface(
                        onClick = {
                            showDateFilterDialog = false
                            showDatePickerDialog = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (filterState.dateRange == CatalogDateRange.CUSTOM_DAY && filterState.customDateMillis != null) {
                                    bi(
                                        "Picked Date: ${CatalogFilterEngine.formatShortDate(filterState.customDateMillis)}",
                                        "चुनी तारीख: ${CatalogFilterEngine.formatShortDate(filterState.customDateMillis)}"
                                    )
                                } else {
                                    bi("Pick Specific Date...", "खास तारीख चुनें...")
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDateFilterDialog = false }) {
                    Text(bi("Done", "ठीक है"))
                }
            },
            dismissButton = {
                if (isDateActive) {
                    TextButton(
                        onClick = {
                            val resetSort = if (
                                filterState.sortMode == CatalogSortMode.DATE_DESC ||
                                filterState.sortMode == CatalogSortMode.DATE_ASC
                            ) CatalogSortMode.NAME_ASC else filterState.sortMode
                            onFilterChange(
                                filterState.copy(
                                    sortMode = resetSort,
                                    dateRange = CatalogDateRange.ALL,
                                    customDateMillis = null
                                )
                            )
                            showDateFilterDialog = false
                        }
                    ) {
                        Text(bi("Clear Date", "हटाएं"))
                    }
                }
            }
        )
    }

    if (showDatePickerDialog) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = filterState.customDateMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDatePickerDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = datePickerState.selectedDateMillis
                        if (picked != null) {
                            onFilterChange(
                                filterState.copy(
                                    dateRange = CatalogDateRange.CUSTOM_DAY,
                                    customDateMillis = picked,
                                    sortMode = CatalogSortMode.DATE_DESC
                                )
                            )
                        }
                        showDatePickerDialog = false
                    }
                ) {
                    Text(bi("Apply", "लागू करें"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePickerDialog = false }) {
                    Text(bi("Cancel", "रद्द करें"))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
