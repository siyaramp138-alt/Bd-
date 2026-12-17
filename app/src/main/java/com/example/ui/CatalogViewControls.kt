package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropDin
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCartCheckout
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.TableRows
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewComfy
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.data.BdEntFormatter
import com.example.data.LocalAppLanguage
import com.example.data.bi
import com.example.data.biText
import com.example.ui.theme.MonoCurrencyMedium

/**
 * Explorer / iOS Files-inspired View modes for Item List and Price List.
 */
enum class CatalogViewLayout(
    val labelEn: String,
    val labelHi: String,
    val icon: ImageVector,
    val columns: Int
) {
    EXTRA_LARGE_ICONS("Extra large icons", "बहुत बड़े आइकन", Icons.Rounded.CropDin, 1),
    LARGE_ICONS("Large icons", "बड़े आइकन", Icons.Rounded.GridView, 2),
    MEDIUM_ICONS("Medium icons", "मध्यम आइकन", Icons.Rounded.ViewModule, 3),
    SMALL_ICONS("Small icons", "छोटे आइकन", Icons.Rounded.Apps, 4),
    LIST("List", "लिस्ट", Icons.AutoMirrored.Rounded.FormatListBulleted, 1),
    DETAILS("Details", "विवरण", Icons.Rounded.TableRows, 1),
    TILES("Tiles", "टाइल्स", Icons.Rounded.ViewComfy, 2),
    CONTENT("Content", "कंटेंट", Icons.AutoMirrored.Rounded.ViewList, 1);

    fun localized(lang: AppLanguage): String = biText(lang, labelEn, labelHi)
    fun isGridLayout(): Boolean = columns > 1 || this == EXTRA_LARGE_ICONS
}

data class CatalogViewSettings(
    val layout: CatalogViewLayout = CatalogViewLayout.CONTENT,
    val detailsPaneEnabled: Boolean = false,
    val previewPaneEnabled: Boolean = false,
    val showDescriptions: Boolean = true,
    val showRatesAndGst: Boolean = true,
    val showDateAndTime: Boolean = false,
    val showCheckboxes: Boolean = true
)

/**
 * Sleek "View ▾" button & dropdown menu mirroring the requested View layout menu:
 * Extra large icons, Large icons, Medium icons, Small icons, List, Details, Tiles, Content,
 * Details pane, Preview pane, and Show sub-options.
 */
@Composable
fun CatalogViewMenuButton(
    settings: CatalogViewSettings,
    onSettingsChange: (CatalogViewSettings) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    var expanded by remember { mutableStateOf(false) }
    var showSubOptions by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        val isCustomView = settings.layout != CatalogViewLayout.CONTENT || settings.detailsPaneEnabled || settings.previewPaneEnabled
        Surface(
            onClick = {
                showSubOptions = false
                expanded = true
            },
            shape = RoundedCornerShape(50),
            color = if (isCustomView) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHighest
            },
            border = BorderStroke(
                width = 1.dp,
                brush = iosGlassBorderBrush(
                    accentTint = if (isCustomView) MaterialTheme.colorScheme.primary else null
                )
            ),
            shadowElevation = 2.dp,
            modifier = Modifier
                .height(40.dp)
                .testTag("${testTagPrefix}_view_menu_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = settings.layout.icon,
                    contentDescription = null,
                    tint = if (settings.layout != CatalogViewLayout.CONTENT) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = bi("View", "व्यू"),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (settings.layout != CatalogViewLayout.CONTENT) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
                showSubOptions = false
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.testTag("${testTagPrefix}_view_dropdown")
        ) {
            CatalogViewLayout.entries.forEach { mode ->
                val isSelected = settings.layout == mode
                DropdownMenuItem(
                    leadingIcon = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(IosPalette.SystemBlue)
                                    )
                                }
                            }
                            Icon(
                                imageVector = mode.icon,
                                contentDescription = null,
                                tint = if (isSelected) IosPalette.SystemBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    text = {
                        Text(
                            text = mode.localized(lang),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) IosPalette.SystemBlue else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    onClick = {
                        onSettingsChange(settings.copy(layout = mode))
                        expanded = false
                    },
                    modifier = Modifier.testTag("${testTagPrefix}_view_${mode.name.lowercase()}")
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            // Details pane toggle
            DropdownMenuItem(
                leadingIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.size(8.dp), contentAlignment = Alignment.Center) {
                            if (settings.detailsPaneEnabled) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(IosPalette.SystemBlue)
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.ViewSidebar,
                            contentDescription = null,
                            tint = if (settings.detailsPaneEnabled) IosPalette.SystemBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                text = {
                    Text(
                        text = bi("Details pane", "डिटेल्स पैन"),
                        fontWeight = if (settings.detailsPaneEnabled) FontWeight.Bold else FontWeight.Normal,
                        color = if (settings.detailsPaneEnabled) IosPalette.SystemBlue else MaterialTheme.colorScheme.onSurface
                    )
                },
                onClick = {
                    onSettingsChange(
                        settings.copy(
                            detailsPaneEnabled = !settings.detailsPaneEnabled,
                            previewPaneEnabled = if (!settings.detailsPaneEnabled) false else settings.previewPaneEnabled
                        )
                    )
                    expanded = false
                },
                modifier = Modifier.testTag("${testTagPrefix}_view_details_pane")
            )

            // Preview pane toggle
            DropdownMenuItem(
                leadingIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.size(8.dp), contentAlignment = Alignment.Center) {
                            if (settings.previewPaneEnabled) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(IosPalette.SystemBlue)
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.Splitscreen,
                            contentDescription = null,
                            tint = if (settings.previewPaneEnabled) IosPalette.SystemBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                text = {
                    Text(
                        text = bi("Preview pane", "प्रीव्यू पैन"),
                        fontWeight = if (settings.previewPaneEnabled) FontWeight.Bold else FontWeight.Normal,
                        color = if (settings.previewPaneEnabled) IosPalette.SystemBlue else MaterialTheme.colorScheme.onSurface
                    )
                },
                onClick = {
                    onSettingsChange(
                        settings.copy(
                            previewPaneEnabled = !settings.previewPaneEnabled,
                            detailsPaneEnabled = if (!settings.previewPaneEnabled) false else settings.detailsPaneEnabled
                        )
                    )
                    expanded = false
                },
                modifier = Modifier.testTag("${testTagPrefix}_view_preview_pane")
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            // Show > submenu toggle
            DropdownMenuItem(
                leadingIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Spacer(Modifier.size(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                text = {
                    Text(
                        text = bi("Show", "दिखाएं"),
                        fontWeight = FontWeight.Medium
                    )
                },
                trailingIcon = {
                    Icon(
                        imageVector = if (showSubOptions) Icons.Rounded.KeyboardArrowDown else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                onClick = { showSubOptions = !showSubOptions },
                modifier = Modifier.testTag("${testTagPrefix}_view_show_toggle")
            )

            if (showSubOptions) {
                DropdownMenuItem(
                    text = { Text(bi("Item descriptions", "आइटम विवरण"), style = MaterialTheme.typography.bodySmall) },
                    trailingIcon = if (settings.showDescriptions) {
                        { Icon(Icons.Rounded.Check, contentDescription = null, tint = IosPalette.SystemBlue, modifier = Modifier.size(17.dp)) }
                    } else null,
                    onClick = {
                        onSettingsChange(settings.copy(showDescriptions = !settings.showDescriptions))
                    }
                )
                DropdownMenuItem(
                    text = { Text(bi("Rates & GST", "दर और GST"), style = MaterialTheme.typography.bodySmall) },
                    trailingIcon = if (settings.showRatesAndGst) {
                        { Icon(Icons.Rounded.Check, contentDescription = null, tint = IosPalette.SystemBlue, modifier = Modifier.size(17.dp)) }
                    } else null,
                    onClick = {
                        onSettingsChange(settings.copy(showRatesAndGst = !settings.showRatesAndGst))
                    }
                )
                DropdownMenuItem(
                    text = { Text(bi("Date & Time", "तारीख व समय"), style = MaterialTheme.typography.bodySmall) },
                    trailingIcon = if (settings.showDateAndTime) {
                        { Icon(Icons.Rounded.Check, contentDescription = null, tint = IosPalette.SystemBlue, modifier = Modifier.size(17.dp)) }
                    } else null,
                    onClick = {
                        onSettingsChange(settings.copy(showDateAndTime = !settings.showDateAndTime))
                    }
                )
                DropdownMenuItem(
                    text = { Text(bi("Item checkboxes", "चयन बॉक्स"), style = MaterialTheme.typography.bodySmall) },
                    trailingIcon = if (settings.showCheckboxes) {
                        { Icon(Icons.Rounded.Check, contentDescription = null, tint = IosPalette.SystemBlue, modifier = Modifier.size(17.dp)) }
                    } else null,
                    onClick = {
                        onSettingsChange(settings.copy(showCheckboxes = !settings.showCheckboxes))
                    }
                )
            }
        }
    }
}

/**
 * Unified display model for Items (Product) and Price List Items inside multi-view grid/list/tile/details renderers
 * and the Details/Preview Inspector Pane.
 */
data class CatalogDisplayItemModel(
    val id: String,
    val name: String,
    val groupName: String,
    val subGroupName: String,
    val unit: String,
    val rate: Double,
    val gstPercent: Double,
    val mrp: Double = 0.0,
    val skuOrMoqLabel: String = "",
    val skuOrMoqValue: String = "",
    val description: String = "",
    val photoBase64: String = "",
    val dateLabel: String = ""
) {
    fun rateWithGst(): Double = if (gstPercent > 0.0) rate + (rate * gstPercent / 100.0) else rate
}

/**
 * Folder visual cell for Extra large / Large / Medium / Small icons, List, Details, and Tiles modes.
 */
@Composable
fun CatalogFolderViewCell(
    layout: CatalogViewLayout,
    folderName: String,
    itemCount: Int,
    subGroupCount: Int,
    previewNames: String,
    photoBase64: String,
    isSubGroup: Boolean,
    isNewItemsFolder: Boolean,
    canEditGroupPhoto: Boolean,
    onOpen: () -> Unit,
    onPhotoClick: () -> Unit,
    onEditGroupPhoto: () -> Unit,
    onShareGroupPdf: () -> Unit,
    canEditGroupName: Boolean = false,
    onEditGroupName: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    when (layout) {
        CatalogViewLayout.EXTRA_LARGE_ICONS,
        CatalogViewLayout.LARGE_ICONS,
        CatalogViewLayout.MEDIUM_ICONS,
        CatalogViewLayout.SMALL_ICONS -> {
            val iconSize: Dp = when (layout) {
                CatalogViewLayout.EXTRA_LARGE_ICONS -> 132.dp
                CatalogViewLayout.LARGE_ICONS -> 88.dp
                CatalogViewLayout.MEDIUM_ICONS -> 64.dp
                else -> 48.dp
            }
            val cardPadding = when (layout) {
                CatalogViewLayout.EXTRA_LARGE_ICONS -> 16.dp
                CatalogViewLayout.LARGE_ICONS -> 12.dp
                CatalogViewLayout.MEDIUM_ICONS -> 9.dp
                else -> 6.dp
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isNewItemsFolder) {
                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
                shadowElevation = 1.dp,
                modifier = modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpen)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(cardPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (layout == CatalogViewLayout.SMALL_ICONS) 4.dp else 7.dp)
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        IosFolderIcon(
                            photoBase64 = photoBase64,
                            folderName = folderName,
                            isSubGroup = isSubGroup,
                            isNewItemsFolder = isNewItemsFolder,
                            size = iconSize,
                            onClick = onOpen
                        )
                        if ((layout == CatalogViewLayout.EXTRA_LARGE_ICONS || layout == CatalogViewLayout.LARGE_ICONS) &&
                            (canEditGroupPhoto && !isSubGroup || canEditGroupName)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(4.dp)
                            ) {
                                if (canEditGroupName) {
                                    Surface(
                                        onClick = onEditGroupName,
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                        shadowElevation = 2.dp,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = bi("Edit group", "ग्रुप बदलें"),
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                if (canEditGroupPhoto && !isSubGroup) {
                                    Surface(
                                        onClick = onEditGroupPhoto,
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                        shadowElevation = 2.dp,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.AddAPhoto,
                                                contentDescription = bi("Group photo", "ग्रुप फोटो"),
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text = folderName,
                        style = when (layout) {
                            CatalogViewLayout.EXTRA_LARGE_ICONS -> MaterialTheme.typography.titleMedium
                            CatalogViewLayout.LARGE_ICONS -> MaterialTheme.typography.titleSmall
                            CatalogViewLayout.MEDIUM_ICONS -> MaterialTheme.typography.labelLarge
                            else -> MaterialTheme.typography.labelSmall
                        },
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (layout == CatalogViewLayout.SMALL_ICONS) {
                            "$itemCount"
                        } else {
                            bi("$itemCount items", "$itemCount आइटम")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }

        CatalogViewLayout.LIST -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpen)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IosFolderIcon(
                        photoBase64 = photoBase64,
                        folderName = folderName,
                        isSubGroup = isSubGroup,
                        isNewItemsFolder = isNewItemsFolder,
                        size = 34.dp,
                        onClick = onPhotoClick
                    )
                    Text(
                        text = folderName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = bi("$itemCount items", "$itemCount आइटम"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (canEditGroupName) {
                        IconButton(
                            onClick = onEditGroupName,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = bi("Edit group", "ग्रुप बदलें"),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        CatalogViewLayout.DETAILS -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpen)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IosFolderIcon(
                        photoBase64 = photoBase64,
                        folderName = folderName,
                        isSubGroup = isSubGroup,
                        isNewItemsFolder = isNewItemsFolder,
                        size = 28.dp
                    )
                    Text(
                        text = folderName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1.6f)
                    )
                    Text(
                        text = if (subGroupCount > 0) bi("$subGroupCount sub", "$subGroupCount सब") else "Folder",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.weight(0.75f)
                    )
                    Text(
                        text = "$itemCount",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(42.dp)
                    )
                    if (canEditGroupName) {
                        IconButton(
                            onClick = onEditGroupName,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = bi("Edit group", "ग्रुप बदलें"),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        CatalogViewLayout.TILES, CatalogViewLayout.CONTENT -> {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
                shadowElevation = 1.dp,
                modifier = modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpen)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IosFolderIcon(
                        photoBase64 = photoBase64,
                        folderName = folderName,
                        isSubGroup = isSubGroup,
                        isNewItemsFolder = isNewItemsFolder,
                        size = 46.dp,
                        onClick = onPhotoClick
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = folderName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = bi("$itemCount items", "$itemCount आइटम"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                        if (previewNames.isNotBlank()) {
                            Text(
                                text = previewNames,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (canEditGroupName) {
                        IconButton(
                            onClick = onEditGroupName,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = bi("Edit group", "ग्रुप बदलें"),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Item cell for Extra large / Large / Medium / Small icons, List, Details, and Tiles modes.
 */
@Composable
fun CatalogItemViewCell(
    item: CatalogDisplayItemModel,
    settings: CatalogViewSettings,
    canCreateOrder: Boolean,
    isSelected: Boolean,
    isInspected: Boolean,
    onPrimaryClick: () -> Unit,
    onToggleSelect: () -> Unit,
    onShareItem: () -> Unit,
    onShareItemPdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = when {
        isSelected -> IosPalette.SystemBlue
        isInspected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
    }
    val bgColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        isInspected -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)
        else -> MaterialTheme.colorScheme.surface
    }

    when (settings.layout) {
        CatalogViewLayout.EXTRA_LARGE_ICONS,
        CatalogViewLayout.LARGE_ICONS,
        CatalogViewLayout.MEDIUM_ICONS,
        CatalogViewLayout.SMALL_ICONS -> {
            val iconSize: Dp = when (settings.layout) {
                CatalogViewLayout.EXTRA_LARGE_ICONS -> 136.dp
                CatalogViewLayout.LARGE_ICONS -> 88.dp
                CatalogViewLayout.MEDIUM_ICONS -> 62.dp
                else -> 46.dp
            }
            val pad = when (settings.layout) {
                CatalogViewLayout.EXTRA_LARGE_ICONS -> 14.dp
                CatalogViewLayout.LARGE_ICONS -> 10.dp
                CatalogViewLayout.MEDIUM_ICONS -> 8.dp
                else -> 5.dp
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = bgColor,
                border = BorderStroke(if (isSelected || isInspected) 1.5.dp else 1.dp, borderColor),
                shadowElevation = 1.dp,
                modifier = modifier
                    .fillMaxWidth()
                    .clickable(onClick = onPrimaryClick)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(pad),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (settings.layout == CatalogViewLayout.SMALL_ICONS) 4.dp else 6.dp)
                ) {
                    Box {
                        IosProductIcon(
                            photoBase64 = item.photoBase64,
                            productName = item.name,
                            category = item.groupName,
                            size = iconSize,
                            onClick = onPrimaryClick
                        )
                        if (canCreateOrder && settings.showCheckboxes && settings.layout != CatalogViewLayout.SMALL_ICONS) {
                            Surface(
                                onClick = onToggleSelect,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(4.dp)
                                    .size(26.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = bi("Select", "चुनें"),
                                        tint = if (isSelected) IosPalette.SystemBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = item.name,
                        style = when (settings.layout) {
                            CatalogViewLayout.EXTRA_LARGE_ICONS -> MaterialTheme.typography.titleMedium
                            CatalogViewLayout.LARGE_ICONS -> MaterialTheme.typography.labelLarge
                            CatalogViewLayout.MEDIUM_ICONS -> MaterialTheme.typography.labelMedium
                            else -> MaterialTheme.typography.labelSmall
                        },
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (settings.showRatesAndGst) {
                        Text(
                            text = if (settings.layout == CatalogViewLayout.SMALL_ICONS) {
                                BdEntFormatter.formatInr(item.rate, showDecimals = false)
                            } else {
                                "${BdEntFormatter.formatInr(item.rate)}/${item.unit.ifBlank { "Pcs" }}"
                            },
                            style = if (settings.layout == CatalogViewLayout.SMALL_ICONS) {
                                MaterialTheme.typography.labelSmall
                            } else {
                                MonoCurrencyMedium
                            },
                            fontWeight = FontWeight.Bold,
                            color = IosPalette.SystemBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (settings.layout == CatalogViewLayout.EXTRA_LARGE_ICONS) {
                        if (settings.showDescriptions && item.description.isNotBlank()) {
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(
                            onClick = onShareItem,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.height(38.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(bi("Share", "शेयर"), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        CatalogViewLayout.LIST -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = bgColor,
                border = BorderStroke(if (isSelected || isInspected) 1.3.dp else 0.8.dp, borderColor),
                modifier = modifier
                    .fillMaxWidth()
                    .clickable(onClick = onPrimaryClick)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (canCreateOrder && settings.showCheckboxes) {
                        IconButton(onClick = onToggleSelect, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = bi("Select", "चुनें"),
                                tint = if (isSelected) IosPalette.SystemBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IosProductIcon(
                        photoBase64 = item.photoBase64,
                        productName = item.name,
                        category = item.groupName,
                        size = 34.dp
                    )
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (settings.showRatesAndGst) {
                        Text(
                            text = BdEntFormatter.formatInr(item.rate),
                            style = MonoCurrencyMedium,
                            fontWeight = FontWeight.Bold,
                            color = IosPalette.SystemBlue
                        )
                    }
                    IconButton(onClick = onShareItem, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = bi("Share", "शेयर"),
                            tint = IosPalette.SystemBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        CatalogViewLayout.DETAILS -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = bgColor,
                border = BorderStroke(if (isSelected || isInspected) 1.3.dp else 0.8.dp, borderColor),
                modifier = modifier
                    .fillMaxWidth()
                    .clickable(onClick = onPrimaryClick)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IosProductIcon(
                        photoBase64 = item.photoBase64,
                        productName = item.name,
                        category = item.groupName,
                        size = 28.dp
                    )
                    Column(modifier = Modifier.weight(1.7f)) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (settings.showDescriptions && item.description.isNotBlank()) {
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(0.95f)) {
                        Text(
                            text = item.groupName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (settings.showDateAndTime && item.dateLabel.isNotBlank()) {
                            Text(
                                text = item.dateLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = item.unit.ifBlank { "Pcs" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                maxLines = 1
                            )
                        }
                    }
                    if (settings.showRatesAndGst) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = BdEntFormatter.formatInr(item.rate),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = IosPalette.SystemBlue
                            )
                            if (item.gstPercent > 0.0) {
                                Text(
                                    text = "GST ${BdEntFormatter.formatQty(item.gstPercent)}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    IconButton(onClick = onShareItem, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = bi("Share", "शेयर"),
                            tint = IosPalette.SystemBlue,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        CatalogViewLayout.TILES, CatalogViewLayout.CONTENT -> {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = bgColor,
                border = BorderStroke(if (isSelected || isInspected) 1.5.dp else 1.dp, borderColor),
                shadowElevation = 1.dp,
                modifier = modifier
                    .fillMaxWidth()
                    .clickable(onClick = onPrimaryClick)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    IosProductIcon(
                        photoBase64 = item.photoBase64,
                        productName = item.name,
                        category = item.groupName,
                        size = 48.dp,
                        onClick = onPrimaryClick
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.groupName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (settings.showRatesAndGst) {
                            Text(
                                text = "${BdEntFormatter.formatInr(item.rate)} / ${item.unit.ifBlank { "Pcs" }}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = IosPalette.SystemBlue,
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

/**
 * Live Preview Pane / Details Pane card rendered when the user turns on "Details pane" or "Preview pane"
 * from the View menu. Allows instant full inspection, photo preview, Share, Share PDF, Order, Edit, Delete.
 */
@Composable
fun CatalogInspectorPane(
    item: CatalogDisplayItemModel?,
    isPreviewMode: Boolean,
    isAdmin: Boolean,
    canDelete: Boolean,
    canCreateOrder: Boolean,
    onClosePane: () -> Unit,
    onPhotoClick: () -> Unit,
    onShareText: () -> Unit,
    onSharePdf: () -> Unit,
    onQuickOrder: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.2.dp, IosPalette.SystemBlue.copy(alpha = 0.4f)),
        shadowElevation = 3.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("catalog_inspector_pane")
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isPreviewMode) Icons.Rounded.Splitscreen else Icons.Rounded.ViewSidebar,
                        contentDescription = null,
                        tint = IosPalette.SystemBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isPreviewMode) {
                            bi("Preview Pane", "प्रीव्यू पैन")
                        } else {
                            bi("Details Pane", "डिटेल्स पैन")
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = IosPalette.SystemBlue
                    )
                }
                IconButton(onClick = onClosePane, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = bi("Close pane", "पैन बंद करें"),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (item == null) {
                Text(
                    text = bi(
                        "Tap any item below to view its live ${if (isPreviewMode) "preview" else "details"} or share.",
                        "लाइव ${if (isPreviewMode) "प्रीव्यू" else "विवरण"} या शेयर के लिए नीचे किसी भी आइटम पर टैप करें।"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                if (isPreviewMode) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IosProductIcon(
                            photoBase64 = item.photoBase64,
                            productName = item.name,
                            category = item.groupName,
                            size = 128.dp,
                            onClick = if (item.photoBase64.isNotBlank()) onPhotoClick else null
                        )
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "${BdEntFormatter.formatInr(item.rate)} / ${item.unit.ifBlank { "Pcs" }}" +
                                if (item.gstPercent > 0.0) " • GST ${BdEntFormatter.formatQty(item.gstPercent)}%" else "",
                            style = MonoCurrencyMedium,
                            fontWeight = FontWeight.Bold,
                            color = IosPalette.SystemBlue
                        )
                        if (item.description.isNotBlank()) {
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        IosProductIcon(
                            photoBase64 = item.photoBase64,
                            productName = item.name,
                            category = item.groupName,
                            size = 64.dp,
                            onClick = if (item.photoBase64.isNotBlank()) onPhotoClick else null
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = buildString {
                                    append(item.groupName)
                                    if (item.subGroupName.isNotBlank()) append(" › ${item.subGroupName}")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${BdEntFormatter.formatInr(item.rate)} / ${item.unit.ifBlank { "Pcs" }}" +
                                    if (item.gstPercent > 0.0) " (Incl: ${BdEntFormatter.formatInr(item.rateWithGst())})" else "",
                                style = MonoCurrencyMedium,
                                fontWeight = FontWeight.Bold,
                                color = IosPalette.SystemBlue
                            )
                            if (item.mrp > 0.0) {
                                Text(
                                    text = "MRP: ${BdEntFormatter.formatInr(item.mrp)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (item.skuOrMoqValue.isNotBlank()) {
                                Text(
                                    text = "${item.skuOrMoqLabel}: ${item.skuOrMoqValue}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (item.dateLabel.isNotBlank()) {
                                Text(
                                    text = "${bi("Updated", "अपडेट")}: ${item.dateLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (item.description.isNotBlank()) {
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Direct Share / Order / Edit / Delete action row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = onShareText,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(bi("Share", "शेयर"), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                    if (canCreateOrder) {
                        Button(
                            onClick = onQuickOrder,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1.1f)
                                .height(42.dp)
                        ) {
                            Icon(Icons.Rounded.ShoppingCartCheckout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(bi("Order", "ऑर्डर"), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                    if (isAdmin) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(42.dp)) {
                            Icon(Icons.Rounded.Edit, contentDescription = bi("Edit", "बदलें"), tint = IosPalette.SystemBlue)
                        }
                    }
                    if (canDelete) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(42.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = bi("Delete", "हटाएं"), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}
