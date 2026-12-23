package com.example.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BdEntFormatter
import com.example.data.Order
import com.example.data.OrderItemSplitSelection
import com.example.data.bi
import com.example.data.formatQtyByUnitSummary
import com.example.ui.theme.LocalBdEntColors

private data class WholeSplitItemDraft(
    val dispatchQtyText: String,
    val markRemainingNotStock: Boolean = false
)

/**
 * Whole-order split sheet allowing Main Admin / Extra Admin to set Dispatch vs Pending / Not Stock
 * quantities across ALL items of an order together in one screen:
 * - All dispatched items stay together in the Main/Dispatched order (so Delivery Boy gets ALL dispatched items, never just 1 single item).
 * - All remaining Pending / Less / Not Stock items move together into ONE duplicate order for the same party.
 * - Live side-by-side summary shows exact Dispatched (Gaya) vs Pending (Baki) totals before confirming.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OrderWholeSplitSheet(
    order: Order,
    isBusy: Boolean = false,
    initialOverrideIndex: Int? = null,
    initialOverrideDispatchQty: Double? = null,
    onDismiss: () -> Unit,
    onConfirmSplit: (List<OrderItemSplitSelection>) -> Unit
) {
    val semantic = LocalBdEntColors.current
    val colorScheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val drafts = remember(order.id, order.items.size, initialOverrideIndex, initialOverrideDispatchQty) {
        val hasExplicitDispatched = order.items.any { order.isItemDispatched(it) || order.isItemDelivered(it) }
        mutableStateMapOf<Int, WholeSplitItemDraft>().apply {
            order.items.forEachIndexed { idx, item ->
                if (order.isItemCancelled(item)) {
                    put(idx, WholeSplitItemDraft(dispatchQtyText = "0", markRemainingNotStock = false))
                    return@forEachIndexed
                }
                val safeTotal = maxOf(0.0, item.quantity)
                val initialDispatch = when {
                    initialOverrideIndex == idx && initialOverrideDispatchQty != null ->
                        initialOverrideDispatchQty.coerceIn(0.0, safeTotal)
                    order.isItemNotStock(item) -> 0.0
                    order.isItemPartiallyDelivered(item) -> order.itemDeliveredQty(item).coerceIn(0.0, safeTotal)
                    order.isItemDispatched(item) || order.isItemDelivered(item) -> safeTotal
                    !hasExplicitDispatched -> safeTotal // Default untouched items to Full Dispatch so user only adjusts short/pending items
                    else -> 0.0
                }
                put(
                    idx,
                    WholeSplitItemDraft(
                        dispatchQtyText = BdEntFormatter.formatQty(initialDispatch),
                        markRemainingNotStock = order.isItemNotStock(item)
                    )
                )
            }
        }
    }

    val selections = order.items.mapIndexedNotNull { idx, item ->
        if (order.isItemCancelled(item)) return@mapIndexedNotNull null
        val safeTotal = maxOf(0.0, item.quantity)
        val draft = drafts[idx]
        val parsedDispatch = (draft?.dispatchQtyText?.toDoubleOrNull() ?: 0.0).coerceIn(0.0, safeTotal)
        OrderItemSplitSelection(
            itemIndex = idx,
            dispatchQty = parsedDispatch,
            markRemainingNotStock = draft?.markRemainingNotStock ?: false
        )
    }

    val previewPlan = order.buildCustomSplitPlan(selections)
    val dispatchItems = previewPlan?.availableDispatchItems.orEmpty()
    val pendingItems = previewPlan?.duplicatePendingItems.orEmpty()

    val dispatchQtyByUnit = linkedMapOf<String, Double>()
    val pendingQtyByUnit = linkedMapOf<String, Double>()
    selections.forEach { sel ->
        val item = order.items.getOrNull(sel.itemIndex) ?: return@forEach
        if (order.isItemCancelled(item)) return@forEach
        val unit = item.unit.trim().ifBlank { "Pcs" }
        val rem = maxOf(0.0, item.quantity - sel.dispatchQty)
        if (sel.dispatchQty > 0.0001) {
            dispatchQtyByUnit[unit] = (dispatchQtyByUnit[unit] ?: 0.0) + sel.dispatchQty
        }
        if (rem > 0.0001) {
            pendingQtyByUnit[unit] = (pendingQtyByUnit[unit] ?: 0.0) + rem
        }
    }
    val dispatchQtySummary = formatQtyByUnitSummary(dispatchQtyByUnit).ifBlank { "0" }
    val pendingQtySummary = formatQtyByUnitSummary(pendingQtyByUnit).ifBlank { "0" }
    val dispatchTotalValue = dispatchItems.sumOf { it.totalWithGst() }
    val pendingTotalValue = pendingItems.sumOf { it.totalWithGst() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CallSplit,
                            contentDescription = null,
                            tint = Color(0xFFE66A12),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = bi("Split Whole Order (All Items)", "पूरा ऑर्डर स्प्लिट करें (सभी आइटम)"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "${order.orderNumber} • ${order.partyName} (${order.items.size} ${bi("items", "आइटम")})",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Bulk 1-Tap Helpers: All Dispatch / All Pending
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        order.items.forEachIndexed { idx, item ->
                            if (order.isItemCancelled(item)) return@forEachIndexed
                            drafts[idx] = WholeSplitItemDraft(
                                dispatchQtyText = BdEntFormatter.formatQty(maxOf(0.0, item.quantity)),
                                markRemainingNotStock = false
                            )
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("whole_split_all_dispatch_btn")
                ) {
                    Icon(Icons.Filled.LocalShipping, contentDescription = null, modifier = Modifier.size(15.dp), tint = semantic.success)
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = bi("All Full Dispatch", "सभी पूरा डिस्पैच"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = {
                        order.items.forEachIndexed { idx, _ ->
                            drafts[idx] = WholeSplitItemDraft(
                                dispatchQtyText = "0",
                                markRemainingNotStock = false
                            )
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("whole_split_all_pending_btn")
                ) {
                    Icon(Icons.Filled.PendingActions, contentDescription = null, modifier = Modifier.size(15.dp), tint = semantic.danger)
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = bi("All Pending", "सभी पेंडिंग"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            HorizontalDivider()

            // Scrollable Active-Items List (excluding already-cancelled items)
            val splittableItems = remember(order.items, order.status) {
                order.items.mapIndexedNotNull { idx, item ->
                    if (order.isItemCancelled(item)) null else idx to item
                }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(splittableItems, key = { (idx, item) -> "whole_split_item_${idx}_${item.productName}" }) { (idx, item) ->
                    val safeTotal = maxOf(0.0, item.quantity)
                    val unitLabel = item.unit.ifBlank { "Pcs" }
                    val draft = drafts[idx] ?: WholeSplitItemDraft(BdEntFormatter.formatQty(safeTotal), false)
                    val dispatchQty = (draft.dispatchQtyText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, safeTotal)
                    val remQty = maxOf(0.0, safeTotal - dispatchQty)
                    val isFullDispatch = remQty <= 0.0001 && dispatchQty > 0.0001
                    val isFullPending = dispatchQty <= 0.0001 && !draft.markRemainingNotStock
                    val isNotStock = dispatchQty <= 0.0001 && draft.markRemainingNotStock
                    val isPartial = dispatchQty > 0.0001 && remQty > 0.0001

                    val cardAccent = when {
                        isFullDispatch -> semantic.success
                        isPartial -> Color(0xFFE66A12)
                        isNotStock -> IosPalette.SystemPurple
                        else -> semantic.danger
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = cardAccent.copy(alpha = 0.06f),
                        border = BorderStroke(1.dp, cardAccent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("whole_split_item_card_$idx")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${idx + 1}. ${item.productName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = bi(
                                            "Ordered: ${BdEntFormatter.formatQty(safeTotal)} $unitLabel",
                                            "ऑर्डर: ${BdEntFormatter.formatQty(safeTotal)} $unitLabel"
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    text = when {
                                        isFullDispatch -> bi("DISPATCH FULL", "पूरा डिस्पैच")
                                        isPartial -> bi(
                                            "${BdEntFormatter.formatQty(dispatchQty)} Go • ${BdEntFormatter.formatQty(remQty)} Rem",
                                            "${BdEntFormatter.formatQty(dispatchQty)} गया • ${BdEntFormatter.formatQty(remQty)} बाकी"
                                        )
                                        isNotStock -> bi("NOT STOCK", "स्टॉक नहीं")
                                        else -> bi("FULL PENDING", "पूरा पेंडिंग")
                                    },
                                    containerColor = cardAccent.copy(alpha = 0.14f),
                                    contentColor = cardAccent
                                )
                            }

                            // 3-Mode Quick Buttons: Full Dispatch | Pending | Not Stock
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                val modeChips = listOf(
                                    Triple("FULL", bi("Full Dispatch", "पूरा डिस्पैच"), semantic.success),
                                    Triple("PEND", bi("Pending", "पेंडिंग"), semantic.danger),
                                    Triple("NS", bi("Not Stock", "स्टॉक नहीं"), IosPalette.SystemPurple)
                                )
                                modeChips.forEach { (key, label, accent) ->
                                    val selected = when (key) {
                                        "FULL" -> isFullDispatch
                                        "PEND" -> isFullPending
                                        else -> isNotStock
                                    }
                                    Surface(
                                        onClick = {
                                            drafts[idx] = when (key) {
                                                "FULL" -> WholeSplitItemDraft(BdEntFormatter.formatQty(safeTotal), false)
                                                "PEND" -> WholeSplitItemDraft("0", false)
                                                else -> WholeSplitItemDraft("0", true)
                                            }
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (selected) accent else accent.copy(alpha = 0.10f),
                                        border = BorderStroke(1.dp, accent.copy(alpha = if (selected) 1f else 0.35f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(34.dp)
                                            .testTag("whole_split_mode_${idx}_${key.lowercase()}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) Color.White else accent,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            // Direct Dispatch Qty Stepper & Input (auto-calculates Remaining Pending!)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val next = maxOf(0.0, dispatchQty - 1.0)
                                        drafts[idx] = draft.copy(
                                            dispatchQtyText = BdEntFormatter.formatQty(next),
                                            markRemainingNotStock = if (next >= safeTotal - 0.0001) false else draft.markRemainingNotStock
                                        )
                                    },
                                    contentPadding = PaddingValues(0.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .size(38.dp)
                                        .testTag("whole_split_minus_$idx")
                                ) {
                                    Text("-", fontWeight = FontWeight.ExtraBold)
                                }

                                OutlinedTextField(
                                    value = draft.dispatchQtyText,
                                    onValueChange = { raw ->
                                        val filtered = raw.filter { it.isDigit() || it == '.' }
                                        if (filtered.count { it == '.' } <= 1) {
                                            val parsed = (filtered.toDoubleOrNull() ?: 0.0).coerceIn(0.0, safeTotal)
                                            val clampedText = if (filtered.isEmpty() || filtered.endsWith(".")) {
                                                filtered.take(8)
                                            } else if ((filtered.toDoubleOrNull() ?: 0.0) > safeTotal + 0.0001) {
                                                BdEntFormatter.formatQty(safeTotal)
                                            } else {
                                                filtered.take(8)
                                            }
                                            drafts[idx] = draft.copy(
                                                dispatchQtyText = clampedText,
                                                markRemainingNotStock = if (parsed >= safeTotal - 0.0001) false else draft.markRemainingNotStock
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            bi("Dispatch ($unitLabel)", "डिस्पैच ($unitLabel)"),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("whole_split_qty_input_$idx")
                                )

                                OutlinedButton(
                                    onClick = {
                                        val next = minOf(safeTotal, dispatchQty + 1.0)
                                        drafts[idx] = draft.copy(
                                            dispatchQtyText = BdEntFormatter.formatQty(next),
                                            markRemainingNotStock = if (next >= safeTotal - 0.0001) false else draft.markRemainingNotStock
                                        )
                                    },
                                    contentPadding = PaddingValues(0.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .size(38.dp)
                                        .testTag("whole_split_plus_$idx")
                                ) {
                                    Text("+", fontWeight = FontWeight.ExtraBold)
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (remQty > 0.0001) semantic.danger.copy(alpha = 0.10f) else semantic.success.copy(alpha = 0.10f),
                                    border = BorderStroke(
                                        0.8.dp,
                                        if (remQty > 0.0001) semantic.danger.copy(alpha = 0.35f) else semantic.success.copy(alpha = 0.30f)
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = if (draft.markRemainingNotStock && remQty > 0.0001) {
                                                bi("Not Stock", "स्टॉक नहीं")
                                            } else {
                                                bi("Pending", "बाकी")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (remQty > 0.0001) semantic.danger else semantic.success
                                        )
                                        Text(
                                            text = "${BdEntFormatter.formatQty(remQty)} $unitLabel",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (remQty > 0.0001) semantic.danger else semantic.success
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Live Side-by-Side Preview: DISPATCH ORDER (Main) vs PENDING ORDER (Duplicate)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.successContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, semantic.success.copy(alpha = 0.40f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = bi("DISPATCH (Gaya)", "डिस्पैच (गया)"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = semantic.success
                        )
                        Text(
                            text = "${dispatchItems.size} ${bi("item(s)", "आइटम")} • $dispatchQtySummary",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = BdEntFormatter.formatInr(dispatchTotalValue, showDecimals = false),
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.success,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.danger.copy(alpha = 0.09f),
                    border = BorderStroke(1.dp, semantic.danger.copy(alpha = 0.35f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = bi("PENDING (Baki)", "पेंडिंग (बाकी)"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = semantic.danger
                        )
                        Text(
                            text = "${pendingItems.size} ${bi("item(s)", "आइटम")} • $pendingQtySummary",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = BdEntFormatter.formatInr(pendingTotalValue, showDecimals = false),
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.danger,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (previewPlan == null) {
                Text(
                    text = bi(
                        "Keep at least 1 item (or qty) in Dispatch and at least 1 item (or qty) in Pending/Not Stock to split.",
                        "स्प्लिट करने के लिए कम से कम 1 आइटम डिस्पैच में और 1 आइटम पेंडिंग/स्टॉक नहीं में रखें।"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(0.4f)
                ) {
                    Text(bi("Cancel", "रद्द"))
                }
                Button(
                    onClick = { onConfirmSplit(selections) },
                    enabled = !isBusy && previewPlan != null,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE66A12),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(0.6f)
                        .testTag("confirm_whole_order_split_btn")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = bi(
                            "Split (${dispatchItems.size} Go / ${pendingItems.size} Rem)",
                            "स्प्लिट (${dispatchItems.size} गया / ${pendingItems.size} बाकी)"
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
