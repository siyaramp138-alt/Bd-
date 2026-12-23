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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AnalystStatusPdfType
import com.example.data.AppLanguage
import com.example.data.BdEntFormatter
import com.example.data.DayAnalystPdfBuilder
import com.example.data.DayGodownFullReport
import com.example.data.DayStaffWorkingDetail
import com.example.data.LocalAppLanguage
import com.example.data.Order
import com.example.data.OrderLineItem
import com.example.data.Party
import com.example.data.biText

internal fun AppLanguage.bi(en: String, hi: String): String = biText(this, en, hi)

private val KpiPendingColor = Color(0xFFF85E5A)
private val KpiPendingBorder = Color(0xFFFF9B98)
private val KpiDispatchColor = Color(0xFFF5A623)
private val KpiDispatchBorder = Color(0xFFFFCD73)
private val KpiDeliveredColor = Color(0xFF22C37E)
private val KpiDeliveredBorder = Color(0xFF6FE3B0)
private val KpiNotStockColor = Color(0xFFA864F5)
private val KpiNotStockBorder = Color(0xFFD0A8FF)
private val KpiOrdersColor = Color(0xFF2563EB)
private val KpiOrdersBorder = Color(0xFF7CA4F8)
private val KpiEstimateColor = Color(0xFFEA580C)
private val KpiEstimateBorder = Color(0xFFF8A170)
private val KpiPiColor = Color(0xFF0D9488)
private val KpiPiBorder = Color(0xFF5CD6CB)

private val CardBorderLight = Color(0xFFE2E8F0)
private val SlateDark = Color(0xFF0F172A)
private val SlateMuted = Color(0xFF475569)
private val SlateSoftBg = Color(0xFFF8FAFC)

/**
 * Screenshot-matched pure-white outer card with vibrant rounded colored tiles:
 * Row 1: Pending (coral), Dispatch (amber), Delivered (emerald), Not Stock (purple)
 * Row 2: Orders (royal blue), Estimate (vivid orange), PI (teal)
 */
@Composable
internal fun DayAnalystColorKpiCard(
    periodTitle: String,
    pendingCount: Int,
    dispatchCount: Int,
    deliveredCount: Int,
    notStockCount: Int,
    totalOrdersCount: Int,
    estimateCount: Int,
    piCount: Int,
    onTapPending: () -> Unit,
    onTapDispatch: () -> Unit,
    onTapDelivered: () -> Unit,
    onTapNotStock: () -> Unit,
    onTapOrders: () -> Unit,
    onShareSummaryPdf: () -> Unit,
    onDownloadSummaryPdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("day_analyst_color_kpi_card"),
        shape = RoundedCornerShape(24.dp),
        color = Color.White,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, CardBorderLight)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact header with Period label & quick PDF icons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = lang.bi("Day Order Summary", "दिन ऑर्डर सारांश"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = SlateDark
                    )
                    Text(
                        text = periodTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = onShareSummaryPdf,
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFEFF6FF),
                        border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("day_kpi_share_pdf_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share Report PDF",
                                tint = KpiOrdersColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "PDF",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = KpiOrdersColor
                            )
                        }
                    }
                    Surface(
                        onClick = onDownloadSummaryPdf,
                        shape = RoundedCornerShape(10.dp),
                        color = SlateSoftBg,
                        border = BorderStroke(1.dp, CardBorderLight),
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("day_kpi_download_pdf_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = "Download Report PDF",
                                tint = SlateDark,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Row 1: Exact 4-tile match to user's attached screenshot
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VibrantKpiTile(
                    count = pendingCount,
                    label = lang.bi("Pending", "पेंडिंग"),
                    bgColor = KpiPendingColor,
                    borderColor = KpiPendingBorder,
                    onClick = onTapPending,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_tile_pending")
                )
                VibrantKpiTile(
                    count = dispatchCount,
                    label = lang.bi("Dispatch", "डिस्पैच"),
                    bgColor = KpiDispatchColor,
                    borderColor = KpiDispatchBorder,
                    onClick = onTapDispatch,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_tile_dispatch")
                )
                VibrantKpiTile(
                    count = deliveredCount,
                    label = lang.bi("Delivered", "डिलीवर्ड"),
                    bgColor = KpiDeliveredColor,
                    borderColor = KpiDeliveredBorder,
                    onClick = onTapDelivered,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_tile_delivered")
                )
                VibrantKpiTile(
                    count = notStockCount,
                    label = lang.bi("Not Stock", "नॉट स्टॉक"),
                    bgColor = KpiNotStockColor,
                    borderColor = KpiNotStockBorder,
                    onClick = onTapNotStock,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_tile_not_stock")
                )
            }

            // Row 2: Daily Orders, Estimate, PI counts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VibrantKpiTile(
                    count = totalOrdersCount,
                    label = lang.bi("Orders", "ऑर्डर"),
                    bgColor = KpiOrdersColor,
                    borderColor = KpiOrdersBorder,
                    compact = true,
                    onClick = onTapOrders,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_tile_orders")
                )
                VibrantKpiTile(
                    count = estimateCount,
                    label = lang.bi("Estimate", "एस्टीमेट"),
                    bgColor = KpiEstimateColor,
                    borderColor = KpiEstimateBorder,
                    compact = true,
                    onClick = onTapOrders,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_tile_estimate")
                )
                VibrantKpiTile(
                    count = piCount,
                    label = lang.bi("PI", "पीआई"),
                    bgColor = KpiPiColor,
                    borderColor = KpiPiBorder,
                    compact = true,
                    onClick = onTapOrders,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_tile_pi")
                )
            }
        }
    }
}

@Composable
private fun VibrantKpiTile(
    count: Int,
    label: String,
    bgColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = if (compact) 68.dp else 82.dp),
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(1.5.dp, borderColor),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = if (compact) 10.dp else 13.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = count.toString(),
                color = Color.White,
                fontSize = if (compact) 21.sp else 25.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.96f),
                fontSize = if (compact) 11.sp else 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Filter + PDF share/download action bar for Pending, Dispatch, Delivered, Not Stock tabs.
 */
@Composable
internal fun StatusPdfActionBar(
    statusType: AnalystStatusPdfType,
    orderCount: Int,
    showScopeToggle: Boolean,
    showAllActive: Boolean,
    onScopeChange: (Boolean) -> Unit,
    periodLabel: String,
    availableGodowns: List<String>,
    selectedGodown: String?,
    onSelectGodown: (String?) -> Unit,
    onSharePdf: () -> Unit,
    onDownloadPdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val accent = remember(statusType) { statusAccentColor(statusType) }
    val softBg = remember(statusType) { statusSoftBgColor(statusType) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardBorderLight)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = softBg,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = statusType.badgeLabel,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                    Text(
                        text = "$orderCount ${lang.bi("Orders", "ऑर्डर")}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = SlateDark
                    )
                }
                Text(
                    text = selectedGodown ?: lang.bi("All Godowns", "सभी गोदाम"),
                    style = MaterialTheme.typography.labelMedium,
                    color = SlateMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (showScopeToggle) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = showAllActive,
                        onClick = { onScopeChange(true) },
                        label = {
                            Text(
                                text = lang.bi("All Active", "सभी एक्टिव"),
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("status_scope_all_active")
                    )
                    FilterChip(
                        selected = !showAllActive,
                        onClick = { onScopeChange(false) },
                        label = {
                            Text(
                                text = periodLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.testTag("status_scope_period")
                    )
                }
            }

            if (availableGodowns.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedGodown == null,
                            onClick = { onSelectGodown(null) },
                            label = { Text(lang.bi("All Godowns", "सभी गोदाम"), maxLines = 1) }
                        )
                    }
                    items(availableGodowns) { godown ->
                        FilterChip(
                            selected = selectedGodown == godown,
                            onClick = {
                                onSelectGodown(if (selectedGodown == godown) null else godown)
                            },
                            label = { Text(godown, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSharePdf,
                    enabled = orderCount > 0,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("status_share_pdf_${statusType.fileSlug.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = lang.bi("Share ${statusType.badgeLabel} PDF", "${statusType.badgeLabel} PDF शेयर"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onDownloadPdf,
                    enabled = orderCount > 0,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("status_download_pdf_${statusType.fileSlug.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "Download PDF",
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = lang.bi("Save", "सेव"),
                        color = accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * Clean white card for a single order inside Pending / Dispatch / Delivered / Not Stock tab.
 * Shows clean Party Name & Address (no warehouse mixed into address), Godown, Order By,
 * Delivered By, and exact items matching the status.
 */
@Composable
internal fun AnalystStatusOrderDetailCard(
    order: Order,
    statusType: AnalystStatusPdfType,
    parties: List<Party>,
    onOpenOrder: (Order) -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val accent = remember(statusType) { statusAccentColor(statusType) }
    val softBg = remember(statusType) { statusSoftBgColor(statusType) }
    val cleanAddress = remember(order.id, order.partyGstOrAddress, parties) {
        DayAnalystPdfBuilder.resolveCleanPartyAddress(order, parties)
    }
    val godownLabel = remember(order.id, order.orderLocation) {
        DayAnalystPdfBuilder.resolveGodownLabel(order)
    }
    val orderBy = remember(order.id, order.createdByName) {
        order.createdByName.trim().ifBlank { "Staff" }
    }
    val deliveredBy = remember(order.id, order.deliveryBoyName, order.notes) {
        DayAnalystPdfBuilder.resolveDeliveredByLabel(order)
    }
    val dateStr = remember(order.id, statusType, order.orderDateMillis, order.notes) {
        val ts = if (statusType == AnalystStatusPdfType.DELIVERED && order.deliveredPortionTimestampMillis() > 0L) {
            order.deliveredPortionTimestampMillis()
        } else {
            order.orderDateMillis
        }
        BdEntFormatter.formatDate(ts)
    }
    val matchingItems: List<Pair<OrderLineItem, Double>> = remember(order.id, statusType, order.items) {
        when (statusType) {
            AnalystStatusPdfType.PENDING -> {
                val strict = order.strictPendingItemsWithIndex().map { (_, it) ->
                    it to (order.itemPendingQty(it).takeIf { q -> q > 0.0001 } ?: it.quantity)
                }
                strict.ifEmpty {
                    order.items.filter { !order.isItemDelivered(it) && !it.isFullyTrashed() }
                        .map { it to (order.itemPendingQty(it).takeIf { q -> q > 0.0001 } ?: it.quantity) }
                }
            }
            AnalystStatusPdfType.DISPATCHED -> order.dispatchedItemsWithIndex().map { (_, it) -> it to it.quantity }
            AnalystStatusPdfType.NOT_STOCK -> order.notStockItemsWithIndex().map { (_, it) ->
                it to (order.itemPendingQty(it).takeIf { q -> q > 0.0001 } ?: it.quantity)
            }
            AnalystStatusPdfType.DELIVERED -> {
                val delivered = order.items.mapNotNull { it ->
                    if (it.isFullyTrashed()) return@mapNotNull null
                    val q = if (order.isDeliveredOrderRecord()) {
                        order.itemDeliveredQty(it).takeIf { v -> v > 0.0001 } ?: maxOf(0.0, it.quantity - it.resolvedTrashedQty())
                    } else if (order.isItemDelivered(it) || order.itemDeliveredQty(it) > 0.0001) {
                        order.itemDeliveredQty(it)
                    } else 0.0
                    if (q > 0.0001) it to q else null
                }
                delivered.ifEmpty { order.items.map { it to it.quantity } }
            }
        }
    }

    Surface(
        onClick = { onOpenOrder(order) },
        modifier = modifier
            .fillMaxWidth()
            .testTag("analyst_order_card_${order.id}"),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardBorderLight),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top bar: status badge + order # + date
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = softBg
                    ) {
                        Text(
                            text = statusType.badgeLabel,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                    Text(
                        text = order.orderNumber.ifBlank { "Order" },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = SlateDark
                    )
                }
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMuted
                )
            }

            // Party Name + Clean Address (NO warehouse mixed into address!)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = order.partyName.ifBlank { "Walk-in Party" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = SlateDark
                )
                if (cleanAddress.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = SlateMuted,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(14.dp)
                        )
                        Text(
                            text = cleanAddress,
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted
                        )
                    }
                }
            }

            // Staff & Godown Chips: Godown + Order By + Delivered By
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniInfoChip(
                    icon = Icons.Default.Warehouse,
                    label = godownLabel,
                    bgColor = Color(0xFFF1F5F9),
                    fgColor = SlateDark,
                    modifier = Modifier.weight(1f, fill = false)
                )
                MiniInfoChip(
                    icon = Icons.Default.Person,
                    label = "${lang.bi("By", "द्वारा")}: $orderBy",
                    bgColor = Color(0xFFEFF6FF),
                    fgColor = Color(0xFF1D4ED8),
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
            if (deliveredBy != "Not Assigned" || statusType == AnalystStatusPdfType.DELIVERED || statusType == AnalystStatusPdfType.DISPATCHED) {
                MiniInfoChip(
                    icon = Icons.Default.LocalShipping,
                    label = "${lang.bi("Delivered By", "डिलीवरी")}: $deliveredBy",
                    bgColor = if (order.hasDeliveredPortion()) Color(0xFFF0FDF4) else Color(0xFFFFFBEB),
                    fgColor = if (order.hasDeliveredPortion()) Color(0xFF15803D) else Color(0xFFB45309)
                )
            }

            // Status items strip
            if (matchingItems.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = softBg,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        matchingItems.take(8).forEachIndexed { idx, (item, qty) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}. ${item.productName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = SlateDark,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${BdEntFormatter.formatQty(qty)} ${item.unit}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                            }
                        }
                        if (matchingItems.size > 8) {
                            Text(
                                text = "+ ${matchingItems.size - 8} ${lang.bi("more items (tap to view all)", "और आइटम (देखने के लिए टैप करें)")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Expandable Staff Working Report Card with full working breakdown:
 * Orders Placed, PIs Created, Estimates Created, Deliveries Done, Deleted Entries,
 * plus 1-tap Share Staff PDF & Download Staff PDF (clean Party Name & Address only!).
 */
@Composable
internal fun StaffWorkingDetailCard(
    staff: DayStaffWorkingDetail,
    parties: List<Party>,
    onOpenOrder: (Order) -> Unit,
    onShareStaffPdf: (DayStaffWorkingDetail) -> Unit,
    onDownloadStaffPdf: (DayStaffWorkingDetail) -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    var expanded by remember(staff.staffName) { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("staff_working_card_${staff.staffName.replace(" ", "_").lowercase()}"),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardBorderLight),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Avatar + Name + PDF Actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFDBEAFE)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = staff.staffName.trim().take(2).uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = KpiOrdersColor
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = staff.staffName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = SlateDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${staff.totalWorkingEntries} ${lang.bi("total entries", "कुल एंट्री")} • ${staff.ordersPlaced.size} ${lang.bi("Orders", "ऑर्डर")}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMuted
                    )
                }
                Surface(
                    onClick = { onShareStaffPdf(staff) },
                    shape = RoundedCornerShape(10.dp),
                    color = KpiOrdersColor,
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("staff_share_pdf_${staff.staffName.replace(" ", "_").lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = "Share Staff PDF",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "PDF",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
                IconButton(
                    onClick = { onDownloadStaffPdf(staff) },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "Download Staff PDF",
                        tint = SlateDark,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Summary Count Chips Row
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    CountPill("Orders: ${staff.ordersPlaced.size}", Color(0xFFEFF6FF), KpiOrdersColor)
                }
                item {
                    CountPill("PI: ${staff.pisCreated.size}", Color(0xFFF0FDFA), KpiPiColor)
                }
                item {
                    CountPill("Est: ${staff.estimatesCreated.size}", Color(0xFFFFF7ED), KpiEstimateColor)
                }
                if (staff.deliveriesDone.isNotEmpty()) {
                    item {
                        CountPill("Delivered: ${staff.deliveriesDone.size}", Color(0xFFF0FDF4), Color(0xFF15803D))
                    }
                }
                if (staff.pendingCount > 0) {
                    item {
                        CountPill("Pending: ${staff.pendingCount}", Color(0xFFFEF2F2), Color(0xFFDC2626))
                    }
                }
                if (staff.deletedEntries.isNotEmpty()) {
                    item {
                        CountPill("Deleted: ${staff.deletedEntries.size}", Color(0xFFFEE2E2), Color(0xFFB91C1C))
                    }
                }
            }

            // Expand / Collapse full detail button
            TextButton(
                onClick = { expanded = !expanded },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (expanded) {
                        lang.bi("Hide Full Working Details", "डिटेल्स छुपाएं")
                    } else {
                        lang.bi("View Full Orders, PI, Deliveries & Deleted", "पूरा काम देखें (ऑर्डर, PI, डिलीवरी, डिलीट)")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = KpiOrdersColor
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = KpiOrdersColor,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = CardBorderLight)

                    if (staff.ordersPlaced.isNotEmpty()) {
                        StaffSubSectionHeader(
                            title = "${lang.bi("Orders Placed", "डाले गए ऑर्डर")} (${staff.ordersPlaced.size})",
                            accent = KpiOrdersColor
                        )
                        staff.ordersPlaced.forEach { order ->
                            StaffOrderMiniRow(
                                order = order,
                                parties = parties,
                                showDeliveredBy = true,
                                showOrderBy = false,
                                onClick = { onOpenOrder(order) }
                            )
                        }
                    }

                    if (staff.pisCreated.isNotEmpty()) {
                        StaffSubSectionHeader(
                            title = "${lang.bi("PI Created", "बनाए गए PI")} (${staff.pisCreated.size})",
                            accent = KpiPiColor
                        )
                        staff.pisCreated.forEach { pi ->
                            StaffOrderMiniRow(
                                order = pi,
                                parties = parties,
                                showDeliveredBy = false,
                                showOrderBy = false,
                                onClick = { onOpenOrder(pi) }
                            )
                        }
                    }

                    if (staff.estimatesCreated.isNotEmpty()) {
                        StaffSubSectionHeader(
                            title = "${lang.bi("Estimates Created", "बनाए गए एस्टीमेट")} (${staff.estimatesCreated.size})",
                            accent = KpiEstimateColor
                        )
                        staff.estimatesCreated.forEach { est ->
                            StaffOrderMiniRow(
                                order = est,
                                parties = parties,
                                showDeliveredBy = false,
                                showOrderBy = false,
                                onClick = { onOpenOrder(est) }
                            )
                        }
                    }

                    if (staff.deliveriesDone.isNotEmpty()) {
                        StaffSubSectionHeader(
                            title = "${lang.bi("Orders Delivered by", "डिलीवरी की")} ${staff.staffName} (${staff.deliveriesDone.size})",
                            accent = Color(0xFF15803D)
                        )
                        staff.deliveriesDone.forEach { delOrder ->
                            StaffOrderMiniRow(
                                order = delOrder,
                                parties = parties,
                                showDeliveredBy = false,
                                showOrderBy = true,
                                onClick = { onOpenOrder(delOrder) }
                            )
                        }
                    }

                    if (staff.deletedEntries.isNotEmpty()) {
                        StaffSubSectionHeader(
                            title = "${lang.bi("Deleted Entries", "डिलीट की गई एंट्री")} (${staff.deletedEntries.size})",
                            accent = Color(0xFFDC2626)
                        )
                        staff.deletedEntries.forEach { del ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFFEF2F2),
                                border = BorderStroke(1.dp, Color(0xFFFECACA)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = null,
                                        tint = Color(0xFFDC2626),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "[${del.entityType}] ${del.title.ifBlank { del.subtitle }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF991B1B)
                                        )
                                        if (del.details.isNotBlank()) {
                                            Text(
                                                text = del.details,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SlateMuted
                                            )
                                        }
                                        Text(
                                            text = BdEntFormatter.formatDateTime(del.effectiveDeletedMillis()),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SlateMuted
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

@Composable
private fun StaffOrderMiniRow(
    order: Order,
    parties: List<Party>,
    showDeliveredBy: Boolean,
    showOrderBy: Boolean,
    onClick: () -> Unit
) {
    val cleanAddress = remember(order.id, order.partyGstOrAddress, parties) {
        DayAnalystPdfBuilder.resolveCleanPartyAddress(order, parties)
    }
    val deliveredBy = remember(order.id, order.deliveryBoyName, order.notes) {
        DayAnalystPdfBuilder.resolveDeliveredByLabel(order)
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = SlateSoftBg,
        border = BorderStroke(1.dp, CardBorderLight),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = order.partyName.ifBlank { "Party" },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = SlateDark,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${order.orderNumber} • ${BdEntFormatter.formatDate(order.orderDateMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMuted
                )
            }
            if (cleanAddress.isNotBlank()) {
                Text(
                    text = cleanAddress,
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val metaParts = buildList {
                if (!order.isEstimate() && !order.isPurchaseOrder()) {
                    add("Status: ${order.effectiveOrderStatus().label}")
                }
                if (showOrderBy && order.createdByName.isNotBlank()) {
                    add("Order By: ${order.createdByName}")
                }
                if (showDeliveredBy) {
                    add("Delivered By: $deliveredBy")
                }
            }
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (order.hasDeliveredPortion()) Color(0xFF15803D) else Color(0xFF1D4ED8)
                )
            }
            if (order.items.isNotEmpty()) {
                val itemsText = order.items.take(4).joinToString(", ") {
                    "${it.productName} (${BdEntFormatter.formatQty(it.quantity)} ${it.unit})"
                } + if (order.items.size > 4) " +${order.items.size - 4} more" else ""
                Text(
                    text = itemsText,
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateDark
                )
            }
        }
    }
}

/**
 * Clean Godown-Wise full status card showing Pending, Dispatch, Delivered, Not Stock counts
 * and 1-tap Share PDF buttons for each status + Full Godown PDF.
 */
@Composable
internal fun GodownFullStatusCard(
    godown: DayGodownFullReport,
    onShareFullGodownPdf: (DayGodownFullReport) -> Unit,
    onShareGodownStatusPdf: (DayGodownFullReport, AnalystStatusPdfType) -> Unit,
    onOpenOrder: (Order) -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    var expanded by remember(godown.godownLabel) { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("godown_full_card_${godown.godownLabel.replace(" ", "_").lowercase()}"),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardBorderLight),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (godown.isWarehouseGodown) Color(0xFFEFF6FF) else Color(0xFFF0FDF4),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (godown.isWarehouseGodown) Icons.Default.Warehouse else Icons.Default.Storefront,
                            contentDescription = null,
                            tint = if (godown.isWarehouseGodown) KpiOrdersColor else Color(0xFF15803D),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = godown.godownLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = SlateDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${godown.totalCount} ${lang.bi("status records", "स्टेटस रिकॉर्ड")} • ${godown.pendingItems.size} ${lang.bi("pending items", "पेंडिंग आइटम")}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMuted
                    )
                }
                Surface(
                    onClick = { onShareFullGodownPdf(godown) },
                    shape = RoundedCornerShape(10.dp),
                    color = KpiOrdersColor,
                    modifier = Modifier.heightIn(min = 40.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share Godown PDF",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = lang.bi("Full PDF", "फुल PDF"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            // 4 colorful mini status tiles inside each Godown card — tap to share that status PDF!
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GodownStatusShareTile(
                    label = lang.bi("Pending", "पेंडिंग"),
                    count = godown.pendingOrders.size,
                    accent = KpiPendingColor,
                    onClick = { onShareGodownStatusPdf(godown, AnalystStatusPdfType.PENDING) },
                    modifier = Modifier.weight(1f)
                )
                GodownStatusShareTile(
                    label = lang.bi("Dispatch", "डिस्पैच"),
                    count = godown.dispatchedOrders.size,
                    accent = KpiDispatchColor,
                    onClick = { onShareGodownStatusPdf(godown, AnalystStatusPdfType.DISPATCHED) },
                    modifier = Modifier.weight(1f)
                )
                GodownStatusShareTile(
                    label = lang.bi("Delivered", "डिलीवर्ड"),
                    count = godown.deliveredOrders.size,
                    accent = KpiDeliveredColor,
                    onClick = { onShareGodownStatusPdf(godown, AnalystStatusPdfType.DELIVERED) },
                    modifier = Modifier.weight(1f)
                )
                GodownStatusShareTile(
                    label = lang.bi("Not Stock", "नॉट स्टॉक"),
                    count = godown.notStockOrders.size,
                    accent = KpiNotStockColor,
                    onClick = { onShareGodownStatusPdf(godown, AnalystStatusPdfType.NOT_STOCK) },
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = lang.bi(
                    "Tap any colored tile above to share that status PDF for ${godown.godownLabel}",
                    "${godown.godownLabel} का स्टेटस PDF शेयर करने के लिए ऊपर किसी भी बॉक्स पर टैप करें"
                ),
                style = MaterialTheme.typography.labelSmall,
                color = SlateMuted
            )

            if (godown.pendingItemSummary.isNotEmpty() || godown.pendingOrders.isNotEmpty()) {
                TextButton(
                    onClick = { expanded = !expanded },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (expanded) {
                            lang.bi("Hide Pending Items & Orders", "लिस्ट छुपाएं")
                        } else {
                            lang.bi("View Pending Items (${godown.pendingItemSummary.size}) & Orders", "पेंडिंग आइटम व ऑर्डर देखें")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = KpiOrdersColor,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = KpiOrdersColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = CardBorderLight)
                    if (godown.pendingItemSummary.isNotEmpty()) {
                        Text(
                            text = lang.bi("Pending Item Totals", "कुल पेंडिंग आइटम"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFDC2626)
                        )
                        godown.pendingItemSummary.take(10).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = row.itemName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateDark,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${BdEntFormatter.formatQty(row.pendingQty)} ${row.unit}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFDC2626)
                                )
                            }
                        }
                    }
                    if (godown.pendingOrders.isNotEmpty()) {
                        Text(
                            text = lang.bi("Pending Parties (${godown.pendingOrders.size})", "पेंडिंग पार्टी"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = SlateDark
                        )
                        godown.pendingOrders.take(6).forEach { ord ->
                            Surface(
                                onClick = { onOpenOrder(ord) },
                                shape = RoundedCornerShape(10.dp),
                                color = SlateSoftBg,
                                border = BorderStroke(1.dp, CardBorderLight),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ord.partyName,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = SlateDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "By: ${ord.createdByName.ifBlank { "Staff" }} • ${ord.strictPendingItemCount()} pending",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SlateMuted
                                        )
                                    }
                                    Text(
                                        text = ord.orderNumber,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = KpiOrdersColor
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
private fun GodownStatusShareTile(
    label: String,
    count: Int,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = count > 0
    Surface(
        onClick = onClick,
        enabled = active,
        modifier = modifier.heightIn(min = 60.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (active) accent else Color(0xFFF1F5F9),
        border = BorderStroke(1.dp, if (active) accent else CardBorderLight)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = count.toString(),
                color = if (active) Color.White else SlateMuted,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = label,
                color = if (active) Color.White.copy(alpha = 0.95f) else SlateMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MiniInfoChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    bgColor: Color,
    fgColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bgColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CountPill(
    text: String,
    bgColor: Color,
    fgColor: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fgColor,
            maxLines = 1
        )
    }
}

@Composable
private fun StaffSubSectionHeader(
    title: String,
    accent: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 4.dp, height = 14.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = accent
        )
    }
}

internal fun statusAccentColor(statusType: AnalystStatusPdfType): Color = when (statusType) {
    AnalystStatusPdfType.PENDING -> Color(0xFFDC2626)
    AnalystStatusPdfType.DISPATCHED -> Color(0xFFD97706)
    AnalystStatusPdfType.DELIVERED -> Color(0xFF15803D)
    AnalystStatusPdfType.NOT_STOCK -> Color(0xFF7C3AED)
}

internal fun statusSoftBgColor(statusType: AnalystStatusPdfType): Color = when (statusType) {
    AnalystStatusPdfType.PENDING -> Color(0xFFFEF2F2)
    AnalystStatusPdfType.DISPATCHED -> Color(0xFFFFFBEB)
    AnalystStatusPdfType.DELIVERED -> Color(0xFFF0FDF4)
    AnalystStatusPdfType.NOT_STOCK -> Color(0xFFF5F3FF)
}
